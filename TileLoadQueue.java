import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

/** The latest viewport replaces pending work. Decoding never holds the cache lock. */
final class TileLoadQueue implements AutoCloseable {
    private static final int MAX_PENDING = 384;
    private final long budget;
    private final Function<String, BufferedImage> decoder;
    private final LinkedHashMap<String, BufferedImage> images = new LinkedHashMap<>(128, .75f, true);
    private final Set<String> failed = new HashSet<>();
    private final LinkedHashSet<String> pending = new LinkedHashSet<>();
    private Set<String> visible = Set.of();
    private Set<String> wanted = Set.of();
    private long bytes;
    private long hits, misses, decodes, decodeNanos, evictions, discarded, failures;
    record Metrics(long hits, long misses, long decodes, long decodeNanos, long evictions,
                   long discarded, long failures, long bytes) {}

    synchronized Metrics metrics() {
        return new Metrics(hits, misses, decodes, decodeNanos, evictions, discarded, failures, bytes);
    }
    private Thread worker;
    private String loading;
    private boolean closed;

    TileLoadQueue(long budget, Function<String, BufferedImage> decoder) {
        this.budget = budget;
        this.decoder = decoder;
    }

    synchronized BufferedImage get(String path) {
        BufferedImage image = images.get(path);
        if (image == null) misses++; else hits++;
        return image;
    }

    synchronized long bytes() {
        return bytes;
    }

    synchronized void submit(Set<String> fallback, Set<String> detail, Set<String> nearby) {
        if (closed) return;
        var urgent = new LinkedHashSet<>(fallback);
        urgent.addAll(detail);
        visible = Set.copyOf(urgent);
        urgent.addAll(nearby);
        wanted = Set.copyOf(urgent);
        pending.clear();
        for (String path : urgent) {
            if (!images.containsKey(path) && !failed.contains(path) && !path.equals(loading)) {
                pending.add(path);
                if (pending.size() == MAX_PENDING) break;
            }
        }
        if (worker == null && !pending.isEmpty()) {
            worker = new Thread(this::load, "campus-tile-decoder");
            worker.setDaemon(true);
            worker.start();
        }
        notifyAll();
    }

    private void load() {
        while (true) {
            String path;
            synchronized (this) {
                while (!closed && pending.isEmpty()) {
                    try {
                        wait();
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
                if (closed) return;
                var next = pending.iterator();
                path = next.next();
                next.remove();
                loading = path;
            }

            long started = System.nanoTime();
            BufferedImage image;
            try {
                image = decoder.apply(path);
            } catch (RuntimeException ex) {
                image = null;
            }

            synchronized (this) {
                decodes++;
                decodeNanos += System.nanoTime() - started;
                loading = null;
                if (closed) return;
                if (image == null || size(image) > budget) {
                    failures++;
                    failed.add(path);
                } else if (wanted.contains(path)) {
                    put(path, image);
                } else {
                    discarded++;
                }
            }
        }
    }

    private void put(String path, BufferedImage image) {
        long incoming = size(image);
        while (bytes + incoming > budget) {
            String oldest = images.keySet().iterator().next();
            String victim = images.keySet().stream().filter(key -> !visible.contains(key)).findFirst().orElse(null);
            if (victim == null && !visible.contains(path)) return;
            if (victim == null) victim = oldest;
            bytes -= size(images.remove(victim));
            evictions++;
        }
        images.put(path, image);
        bytes += incoming;
    }

    private static long size(BufferedImage image) {
        return 4L * image.getWidth() * image.getHeight();
    }

    @Override public synchronized void close() {
        closed = true;
        pending.clear();
        failed.clear();
        images.clear();
        bytes = 0;
        notifyAll();
    }
}
