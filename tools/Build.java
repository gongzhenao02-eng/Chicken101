import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.regex.Pattern;

/** Dependency-free build: java tools/Build.java [--run]. Run from the project root. */
public class Build {
    public static void main(String[] args) {
        try {
            build(List.of(args).contains("--run"), List.of(args).contains("--require-hd"));
        } catch (Exception exception) {
            System.err.println("Build failed: " + exception.getMessage());
            System.exit(1);
        }
    }

    private static void build(boolean run, boolean requireHd) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IOException("A JDK 17 or newer is needed to compile the source. "
                    + "The prebuilt DKU-Online.jar only needs Java 17 or newer.");
        }
        Path root = Path.of("").toAbsolutePath();
        Path desktopSrc = root.resolve("desktop/src");
        if (!Files.isRegularFile(desktopSrc.resolve("Main.java"))) {
            throw new IOException("Run this command in the DKU-Online project folder.");
        }
        if (requireHd) {
            Path atlases = root.resolve("data/campus-model");
            if (!Files.isRegularFile(atlases.resolve("oblique-hd/tiles.tsv"))
                    || Files.readAllLines(atlases.resolve("oblique-hd/tiles.tsv")).size()
                    != Files.readAllLines(atlases.resolve("oblique/origins.tsv")).size()) {
                throw new IOException("Incomplete HD atlases. Run node tools/bake_oblique.mjs --hd.");
            }
        }
        // Refuse to produce a package with missing photos or music.
        List<Path> resources = new ArrayList<>();
        if (!Files.isRegularFile(root.resolve("data/campus-resources.tsv"))) {
            throw new IOException("Missing campus resource catalog: data/campus-resources.tsv");
        }
        if (!Files.isRegularFile(root.resolve("data/campus-places.tsv"))) {
            throw new IOException("Missing campus location guide: data/campus-places.tsv");
        }
        if (!Files.isRegularFile(root.resolve("data/clubs.tsv"))) {
            throw new IOException("Missing club directory: data/clubs.tsv");
        }
        if (!Files.isRegularFile(root.resolve("images/dku-emblem.png"))) {
            throw new IOException("Missing announcement emblem: images/dku-emblem.png");
        }
        var references = Pattern.compile("\"((?:assets/)?images/[^\"]+\\.png)\"")
                .matcher(Files.readString(desktopSrc.resolve("CampusWorld.java")));
        while (references.find()) {
            Path asset = root.resolve(references.group(1));
            if (!Files.isRegularFile(asset)) throw new IOException("Missing image: " + asset);
        }
        for (String track : List.of("carefree.wav", "dream-culture.wav")) {
            Path asset = root.resolve("music").resolve(track);
            if (!Files.isRegularFile(asset)) throw new IOException("Missing music: " + asset);
        }
        for (String folder : List.of("images", "music", "data", "dku-online")) {
            try (var paths = Files.walk(root.resolve(folder))) {
                resources.addAll(paths.filter(Files::isRegularFile).sorted().toList());
            }
        }

        Path classes = root.resolve("build/classes");
        if (Files.exists(classes)) {
            try (var paths = Files.walk(classes)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        Files.createDirectories(classes);
        List<String> options = new ArrayList<>(List.of(
                "-encoding", "UTF-8", "--release", "17",
                "-d", classes.toString()));
        try (var paths = Files.list(desktopSrc)) {
            options.addAll(paths.filter(path -> path.toString().endsWith(".java"))
                    .sorted().map(Path::toString).toList());
        }
        System.out.println("Compiling DKU Campus Explorer...");
        if (compiler.run(null, System.out, System.err, options.toArray(String[]::new)) != 0) {
            throw new IOException("Compilation failed. See the errors above.");
        }

        Path dist = root.resolve("dist");
        Files.createDirectories(dist);
        Path jar = dist.resolve("DKU-Online.jar");
        Path temporary = dist.resolve("DKU-Online.jar.tmp");
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "Main");
        try (var output = new JarOutputStream(Files.newOutputStream(temporary), manifest)) {
            try (var paths = Files.walk(classes)) {
                for (Path path : paths.filter(Files::isRegularFile).sorted().toList()) {
                    addFile(output, path, classes.relativize(path).toString().replace('\\', '/'));
                }
            }
            for (Path resource : resources) {
                addFile(output, resource, root.relativize(resource).toString().replace('\\', '/'));
            }
            addFile(output, root.resolve("README.md"), "README.md");
        }
        Files.move(temporary, jar, StandardCopyOption.REPLACE_EXISTING);
        for (String file : List.of("run.sh", "ClickMeToStart.command", "Start-DKU.bat", "README.md")) {
            Files.copy(root.resolve(file), dist.resolve(file), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.COPY_ATTRIBUTES);
        }
        Path editablePaving = Path.of("data", "campus-model", "library-paving.properties");
        Files.createDirectories(dist.resolve(editablePaving).getParent());
        Files.copy(root.resolve(editablePaving), dist.resolve(editablePaving), StandardCopyOption.REPLACE_EXISTING);
        if (Files.isDirectory(root.resolve("docs"))) {
            Path surveyData = Path.of("data","campus-model","plans.tsv");
            Files.createDirectories(dist.resolve(surveyData).getParent());
            Files.copy(root.resolve(surveyData),dist.resolve(surveyData),StandardCopyOption.REPLACE_EXISTING);
            Files.createDirectories(dist.resolve("docs"));
            for (String file : List.of("campus-companion-plan.md","campus-companion-content.md","campus-companion-test-report.md",
                    "campus-survey.md", "campus-survey.jpg", "pedestrian-view.md", "campus-oblique-views.jpg",
                    "hd-campus.md", "channel-handoff.md", "cloud-campus.md")) {
                Path doc = root.resolve("docs").resolve(file);
                if (Files.isRegularFile(doc)) Files.copy(doc,dist.resolve("docs").resolve(file),StandardCopyOption.REPLACE_EXISTING);
            }
            for (String directory : List.of("campus-calibration","model-calibration","campus-walk","library-paving")) {
                Path calibration = root.resolve("docs").resolve(directory);
                if (Files.isDirectory(calibration)) {
                    try (var paths = Files.walk(calibration)) {
                        for (Path source : paths.filter(Files::isRegularFile).toList()) {
                            Path target = dist.resolve(root.relativize(source));
                            Files.createDirectories(target.getParent());
                            Files.copy(source,target,StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
            }
        }
        System.out.println("Built " + jar + " (" + resources.size() + " bundled assets)");
        if (run) {
            String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
            Path java = Path.of(System.getProperty("java.home"), "bin", executable);
            System.exit(new ProcessBuilder(java.toString(), "-jar", jar.toString()).inheritIO().start().waitFor());
        }
    }

    private static void addFile(JarOutputStream output, Path file, String name) throws IOException {
        output.putNextEntry(new JarEntry(name));
        Files.copy(file, output);
        output.closeEntry();
    }
}
