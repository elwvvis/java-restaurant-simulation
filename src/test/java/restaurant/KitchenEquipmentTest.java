package restaurant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static restaurant.EquipmentType.GRILL;
import static restaurant.EquipmentType.OVEN;
import static restaurant.EquipmentType.STOVE;

@Timeout(5)
class KitchenEquipmentTest {
    private final KitchenEquipment kitchen = new KitchenEquipment(Map.of(GRILL, 2, STOVE, 1, OVEN, 1));

    @Test
    void rejectsMissingOrNonPositiveUnits() {
        assertThrows(IllegalArgumentException.class, () -> new KitchenEquipment(Map.of(GRILL, 1, STOVE, 1)));
        for (int count : List.of(0, -1)) {
            assertThrows(IllegalArgumentException.class,
                    () -> new KitchenEquipment(Map.of(GRILL, 1, STOVE, count, OVEN, 1)));
        }
    }

    @Test
    void interruptedAcquireDoesNotAddPermits() throws Exception {
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, () -> kitchen.use(GRILL, () -> fail("Вход без разрешения")));
        assertTwoGrillsAndIndependentStove();
    }

    @Test
    void releasesPermitOnException() throws Exception {
        assertThrows(IllegalStateException.class, () -> kitchen.use(OVEN, () -> {
            throw new IllegalStateException("Духовка выключена");
        }));
        CountDownLatch reused = new CountDownLatch(1);
        kitchen.use(OVEN, reused::countDown);
        assertEquals(0, reused.getCount());
    }

    @Test
    void releasesPermitWhenCookingIsInterrupted() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        FutureTask<Void> task = new FutureTask<>(() -> {
            kitchen.use(OVEN, () -> {
                started.countDown();
                finish.await();
            });
            return null;
        });
        Thread cook = new Thread(task);
        cook.start();
        try {
            assertTrue(started.await(1, SECONDS));
            cook.interrupt();
            ExecutionException error = assertThrows(ExecutionException.class, () -> task.get(1, SECONDS));
            assertInstanceOf(InterruptedException.class, error.getCause());
            kitchen.use(OVEN, finish::countDown);
            assertEquals(0, finish.getCount());
        } finally {
            finish.countDown();
            cook.interrupt();
            cook.join();
        }
    }

    @Test
    void enforcesCapacityPerType() throws Exception {
        assertTwoGrillsAndIndependentStove();
    }

    private void assertTwoGrillsAndIndependentStove() throws Exception {
        ExecutorService cooks = Executors.newFixedThreadPool(3);
        CountDownLatch occupied = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch attempting = new CountDownLatch(1);
        CountDownLatch entered = new CountDownLatch(1);
        List<Future<Void>> tasks = new ArrayList<>();
        try {
            for (int i = 0; i < 2; i++) {
                tasks.add(cooks.submit(() -> {
                    kitchen.use(GRILL, () -> {
                        occupied.countDown();
                        release.await();
                    });
                    return null;
                }));
            }
            assertTrue(occupied.await(1, SECONDS), "Два повара должны занять оба гриля");
            tasks.add(cooks.submit(() -> {
                attempting.countDown();
                kitchen.use(GRILL, entered::countDown);
                return null;
            }));
            assertTrue(attempting.await(1, SECONDS));
            assertFalse(entered.await(100, MILLISECONDS), "Третий повар должен ждать");
            kitchen.use(STOVE, release::countDown);
            assertTrue(entered.await(1, SECONDS), "Освободившийся гриль должен достаться третьему повару");
            for (Future<Void> task : tasks) {
                task.get(1, SECONDS);
            }
        } finally {
            release.countDown();
            cooks.shutdownNow();
            assertTrue(cooks.awaitTermination(1, SECONDS));
        }
    }
}
