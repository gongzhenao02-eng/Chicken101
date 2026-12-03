import java.awt.image.BufferedImage;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

public final class TileLoadQueueTest {
    public static void main(String[] args) throws Exception {
        var began = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var staleDecodes = new AtomicInteger();
        var currentDecodes = new AtomicInteger();
        var failureDecodes = new AtomicInteger();
        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB_PRE);
        try (var queue = new TileLoadQueue(32, key -> {
            switch (key) {
                case "old" -> {
                    staleDecodes.incrementAndGet();
                    began.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Blocked decoder");
                    } catch (InterruptedException ex) { throw new IllegalStateException(ex); }
                }
                case "current" -> currentDecodes.incrementAndGet();
                case "broken" -> {
                    failureDecodes.incrementAndGet();
                    throw new IllegalArgumentException("Invalid PNG");
                }
            }
            return image;
        })) {
            queue.submit(Set.of("old"), Set.of("queued-old"), Set.of());
            check(began.await(5, TimeUnit.SECONDS), "Decoder did not start");
            queue.submit(Set.of("fallback"), Set.of("current", "broken"), Set.of("prefetch"));
            queue.submit(Set.of("fallback"), Set.of("current", "broken"), Set.of("prefetch"));
            release.countDown();
            await(() -> queue.get("current") != null && failureDecodes.get() == 1);
            queue.submit(Set.of("fallback"), Set.of("current", "broken"), Set.of());
            await(() -> queue.get("fallback") != null);
            check(queue.get("old") == null && queue.get("queued-old") == null, "Stale viewport tiles survived");
            check(queue.get("broken") == null && queue.get("fallback") != null, "Failure removed fallback");
            check(staleDecodes.get() == 1 && currentDecodes.get() == 1 && failureDecodes.get() == 1,
                    "A duplicate request was decoded");
            check(queue.bytes() == 32 && queue.get("prefetch") == null, "Prefetch displaced visible tiles");
            queue.submit(Set.of("new"), Set.of(), Set.of());
            await(() -> queue.get("new") != null);
            check(queue.bytes() == 32, "Cache exceeded its pixel budget");
        }
        System.out.println("PASS: tile request deduplication, stale viewport, failure fallback and byte budget");
    }

    private static void await(BooleanSupplier ready) throws InterruptedException {
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!ready.getAsBoolean() && System.nanoTime() < limit) Thread.sleep(5);
        check(ready.getAsBoolean(), "Timed out waiting for tile");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
