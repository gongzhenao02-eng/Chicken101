import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Local account index. A profile is visible only after its initial files and index have been saved. */
final class LocalProfiles {
    record Profile(UUID id, String nickname, String avatar, Path directory) { }
    record Registration(String username, String nickname) { }

    private static final int ITERATIONS = 600_000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<String> GUEST_FILES = List.of("save.properties", "companion.properties");
    private final Path root;
    private final Path index;

    LocalProfiles(Path root) {
        this.root = root;
        index = root.resolve("players.properties");
    }

    static Registration registration(String username, String nickname, char[] password) {
        username = username.strip();
        usernameKey(username);
        nickname = nickname.strip();
        if (nickname.isEmpty() || nickname.codePointCount(0, nickname.length()) > 24
                || nickname.codePoints().anyMatch(c -> Character.isISOControl(c) || c == '<' || c == '>')) {
            throw new IllegalArgumentException("昵称须为 1–24 个有效字符。");
        }
        if (password.length < 8 || password.length > 128) {
            throw new IllegalArgumentException("密码须为 8–128 个字符。");
        }
        return new Registration(username, nickname);
    }

    void checkAvailable(Registration registration) throws IOException {
        if (readIndex().containsKey(usernameKey(registration.username) + ".id")) {
            throw new IllegalArgumentException("这个用户名已经存在。");
        }
    }

    boolean hasGuestProgress() {
        return GUEST_FILES.stream().anyMatch(name -> Files.isRegularFile(root.resolve(name)));
    }

    Profile create(Registration registration, char[] password, PlayableAvatar avatar, boolean copyGuest) throws IOException {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] hash = null;
        try {
            registration = registration(registration.username, registration.nickname, password);
            String key = usernameKey(registration.username);
            hash = derive(password, salt);
            Files.createDirectories(root.resolve("players"));
            try (var channel = FileChannel.open(root.resolve("players.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.tryLock()) {
                if (lock == null) throw new IOException("另一窗口正在创建玩家，请稍后重试。");
                Properties accounts = readIndex();
                if (accounts.containsKey(key + ".id")) throw new IllegalArgumentException("这个用户名已经存在。");
                UUID id = UUID.randomUUID();
                Path directory = Files.createDirectory(root.resolve("players").resolve(id.toString()));
                try {
                    if (copyGuest) importGuest(directory);
                    accounts.setProperty(key + ".id", id.toString());
                    accounts.setProperty(key + ".nickname", registration.nickname);
                    accounts.setProperty(key + ".avatar", avatar.id);
                    accounts.setProperty(key + ".salt", Base64.getEncoder().encodeToString(salt));
                    accounts.setProperty(key + ".hash", Base64.getEncoder().encodeToString(hash));
                    write(index, accounts);
                } catch (IOException | RuntimeException failure) {
                    for (String name : GUEST_FILES) Files.deleteIfExists(directory.resolve(name));
                    Files.deleteIfExists(directory);
                    throw failure;
                }
                return new Profile(id, registration.nickname, avatar.id, directory);
            } catch (OverlappingFileLockException busy) {
                throw new IOException("另一窗口正在创建玩家，请稍后重试。", busy);
            }
        } finally {
            Arrays.fill(password, '\0');
            if (hash != null) Arrays.fill(hash, (byte) 0);
        }
    }

    Profile login(String username, char[] password) throws IOException {
        byte[] actual = null;
        try {
            String key;
            try { key = usernameKey(username); }
            catch (IllegalArgumentException invalid) { return null; }
            if (password.length == 0 || password.length > 128) return null;
            Properties accounts = readIndex();
            String id = accounts.getProperty(key + ".id");
            if (id == null) return null;
            byte[] salt = decode(accounts, key + ".salt", 16);
            actual = derive(password, salt);
            if (!MessageDigest.isEqual(actual, decode(accounts, key + ".hash", 32))) return null;
            UUID uuid = UUID.fromString(id);
            Path directory = root.resolve("players").resolve(uuid.toString());
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("本机玩家的存档目录无法读取，原数据已保留。");
            }
            return new Profile(uuid, accounts.getProperty(key + ".nickname"), accounts.getProperty(key + ".avatar"), directory);
        } finally {
            Arrays.fill(password, '\0');
            if (actual != null) Arrays.fill(actual, (byte) 0);
        }
    }

    String rememberedUsername() {
        try { return read(root.resolve("last-player.properties")).getProperty("username", ""); }
        catch (IOException | IllegalArgumentException | SecurityException failure) { return ""; }
    }

    void remember(String username) {
        var properties = new Properties();
        properties.setProperty("username", username.strip());
        try { write(root.resolve("last-player.properties"), properties); }
        catch (IOException | SecurityException ignored) { /* A convenience preference does not block login. */ }
    }

    private void importGuest(Path directory) throws IOException {
        for (String name : GUEST_FILES) {
            Path guest = root.resolve(name);
            if (Files.notExists(guest, LinkOption.NOFOLLOW_LINKS)) continue;
            Properties copy;
            try { copy = read(guest); }
            catch (IllegalArgumentException malformed) { throw new IOException("游客进度无法读取，原档已保留。", malformed); }
            if (copy.isEmpty()) throw new IOException("游客进度无法读取，原档已保留。");
            if (name.equals("companion.properties")) {
                PlayerJournal journal;
                try { journal = PlayerJournal.restore("VISITOR", copy); }
                catch (IllegalArgumentException malformed) { throw new IOException("游客个人档案无法读取，原档已保留。", malformed); }
                if (journal.readOnly || !journal.warning.isEmpty()) throw new IOException("游客个人档案无法复制，原档已保留。");
                copy.setProperty("role", "PLAYER");
            } else copy.remove("avatar");
            write(directory.resolve(name), copy);
        }
    }

    private Properties readIndex() throws IOException {
        if (Files.notExists(index, LinkOption.NOFOLLOW_LINKS)) {
            var empty = new Properties();
            empty.setProperty("version", "1");
            return empty;
        }
        try {
            var accounts = read(index);
            if (!"1".equals(accounts.getProperty("version"))) throw new IllegalArgumentException("version");
            var ids = new HashSet<UUID>();
            int count = 0;
            for (String field : accounts.stringPropertyNames()) {
                if (!field.endsWith(".id")) continue;
                String key = field.substring(0, field.length() - 3);
                if (!ids.add(UUID.fromString(accounts.getProperty(field)))
                        || accounts.getProperty(key + ".nickname", "").isBlank()
                        || accounts.getProperty(key + ".avatar") == null) throw new IllegalArgumentException("account");
                decode(accounts, key + ".salt", 16);
                decode(accounts, key + ".hash", 32);
                count++;
            }
            if (accounts.size() != 1 + 5 * count) throw new IllegalArgumentException("account fields");
            return accounts;
        } catch (IllegalArgumentException malformed) {
            throw new IOException("本机账号文件无法读取，原文件已保留。", malformed);
        }
    }

    private static byte[] decode(Properties properties, String key, int length) {
        byte[] data = Base64.getDecoder().decode(properties.getProperty(key, ""));
        if (data.length != length) throw new IllegalArgumentException("Invalid credential record");
        return data;
    }

    private static String usernameKey(String username) {
        String key = Normalizer.normalize(username.strip(), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        if (!key.matches("[\\p{L}\\p{N}_-]{3,24}")) {
            throw new IllegalArgumentException("用户名须为 3–24 个汉字、字母、数字、下划线或连字符。");
        }
        return key;
    }

    private static byte[] derive(char[] password, byte[] salt) throws IOException {
        var specification = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specification).getEncoded(); }
        catch (GeneralSecurityException failure) { throw new IOException("无法验证本机密码。", failure); }
        finally { specification.clearPassword(); }
    }

    private static Properties read(Path path) throws IOException {
        var properties = new Properties();
        try (var in = Files.newInputStream(path)) { properties.load(in); }
        return properties;
    }

    private static void write(Path path, Properties properties) throws IOException {
        Path temporary = Files.createTempFile(path.getParent(), ".player-", ".tmp");
        try {
            try (var out = Files.newOutputStream(temporary)) { properties.store(out, "DKU Online local player storage"); }
            try (var file = FileChannel.open(temporary, StandardOpenOption.WRITE)) { file.force(true); }
            JournalStore.replace(temporary, path);
        } finally { Files.deleteIfExists(temporary); }
    }
}
