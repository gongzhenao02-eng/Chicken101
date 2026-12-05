import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

final class JournalStore implements AutoCloseable {
    private final Path file;
    private final Path backup;
    private final ScheduledExecutorService queue = Executors.newSingleThreadScheduledExecutor(job -> {
        var thread = new Thread(job,"campus-profile");
        thread.setDaemon(true);
        return thread;
    });
    private ScheduledFuture<?> pending;
    private volatile boolean preserveOriginal;
    private volatile boolean knownGood;
    private volatile String error = "";

    JournalStore(Path file) {
        this.file = file;
        backup = file.resolveSibling(file.getFileName() + ".bak");
    }

    PlayerJournal load(String role) {
        if (!Files.exists(file)) {
            if (!Files.exists(backup)) return new PlayerJournal(role);
            return recover(role);
        }
        try {
            PlayerJournal journal = read(file,role);
            knownGood = !journal.readOnly && journal.warning.isEmpty();
            return journal;
        } catch (IOException | IllegalArgumentException e) {
            preserveOriginal = true;
            return recover(role);
        }
    }

    private PlayerJournal recover(String role) {
        try {
            PlayerJournal journal = read(backup,role);
            if (!journal.readOnly) journal.warning = "个人档案无法读取，已恢复最近的有效备份。";
            return journal;
        } catch (IOException | IllegalArgumentException failure) {
            PlayerJournal journal = new PlayerJournal(role);
            journal.warning = "个人档案与备份无法读取，原文件已保留，当前使用空白档案。";
            return journal;
        }
    }

    private static PlayerJournal read(Path path, String role) throws IOException {
        var properties = new Properties();
        try (var input = Files.newInputStream(path)) { properties.load(input); }
        if (properties.isEmpty()) throw new IOException("Empty profile");
        return PlayerJournal.restore(role,properties);
    }

    void submit(PlayerJournal journal, Consumer<String> failed) {
        if (journal.readOnly) return;
        if (pending != null) pending.cancel(false);
        Properties snapshot = journal.snapshot();
        pending = queue.schedule(() -> {
            if (!write(snapshot)) failed.accept(error);
        },350,TimeUnit.MILLISECONDS);
    }

    boolean flush(PlayerJournal journal) { return flush(journal,() -> true); }

    boolean flush(PlayerJournal journal, java.util.function.BooleanSupplier legacyWrite) {
        if (pending != null) pending.cancel(false);
        var snapshot = journal.readOnly ? null : journal.snapshot();
        try { return queue.submit(() -> combined(snapshot,legacyWrite)).get(5,TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
        catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) { return false; }
    }

    void autosave(PlayerJournal journal, java.util.function.BooleanSupplier legacyWrite, Consumer<String> failed) {
        var snapshot = journal.readOnly ? null : journal.snapshot();
        if (pending != null) pending.cancel(false);
        // This write is sequenced independently of later personal edits; the newer personal snapshot wins.
        queue.submit(() -> {
            if (!combined(snapshot,legacyWrite)) failed.accept(error.isEmpty() ? "地图进度保存失败。" : error);
        });
    }

    void finish(PlayerJournal journal, java.util.function.BooleanSupplier legacyWrite, Consumer<Boolean> done) {
        var snapshot = journal.readOnly ? null : journal.snapshot();
        if (pending != null) pending.cancel(false);
        queue.submit(() -> {
            boolean saved = false;
            try { saved = combined(snapshot, legacyWrite); }
            finally { done.accept(saved); }
        });
    }

    private boolean combined(Properties snapshot, java.util.function.BooleanSupplier legacyWrite) {
        boolean legacy = legacyWrite.getAsBoolean();
        boolean personal = snapshot == null || write(snapshot);
        return legacy && personal;
    }

    private boolean write(Properties snapshot) {
        Path temporary = null, temporaryBackup = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(),file.getFileName().toString(),".tmp");
            try (var output = Files.newOutputStream(temporary)) { snapshot.store(output,"DKU Campus Companion"); }
            if (preserveOriginal && Files.exists(file)) {
                Path preserved = Files.createTempFile(file.getParent(),file.getFileName().toString(),".damaged");
                Files.copy(file,preserved,StandardCopyOption.REPLACE_EXISTING);
                preserveOriginal = false;
            }
            if (knownGood && Files.exists(file)) {
                temporaryBackup = Files.createTempFile(file.getParent(),file.getFileName().toString(),".bak.tmp");
                Files.copy(file,temporaryBackup,StandardCopyOption.REPLACE_EXISTING);
                replace(temporaryBackup,backup);
            }
            replace(temporary,file);
            knownGood = true;
            error = "";
            return true;
        } catch (IOException | RuntimeException e) {
            error = "个人档案保存失败。上一次成功保存的数据仍可用。";
            return false;
        } finally {
            remove(temporary); remove(temporaryBackup);
        }
    }

    private static void remove(Path path) {
        if (path == null) return;
        try { Files.deleteIfExists(path); } catch (IOException ignored) { }
    }

    static void replace(Path source, Path target) throws IOException {
        try { Files.move(source,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException e) { Files.move(source,target,StandardCopyOption.REPLACE_EXISTING); }
    }

    @Override public void close() { queue.shutdown(); }
}
