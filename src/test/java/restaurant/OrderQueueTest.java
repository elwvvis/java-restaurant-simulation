package restaurant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeoutException;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(5)
class OrderQueueTest {
    private final StatisticsCollector stats = new StatisticsCollector();
    private final ExecutorService workers = Executors.newFixedThreadPool(4);
    private final OrderQueue queue = new OrderQueue(1, stats, event -> {});

    @AfterEach
    void stopWorkers() throws InterruptedException {
        workers.shutdownNow();
        assertTrue(workers.awaitTermination(1, SECONDS));
    }

    private Order order(long id) {
        return new Order(id, 1, List.of(Dish.SOUP), System.nanoTime());
    }

    @Test
    void preservesInsertionOrderIncludingStopMarker() throws InterruptedException {
        OrderQueue fifo = new OrderQueue(3, stats, event -> {});
        Order first = order(12);
        Order second = order(4);
        assertTrue(fifo.submit(() -> first));
        assertTrue(fifo.submit(() -> second));
        fifo.close();
        fifo.putStop();
        assertEquals(Optional.of(first), fifo.take());
        assertEquals(Optional.of(second), fifo.take());
        assertTrue(fifo.take().isEmpty());
    }

    @Test
    void fullQueueBlocksUntilCookTakesOrder() throws Exception {
        Order first = order(1);
        Order second = order(2);
        assertTrue(queue.submit(() -> first));
        CountDownLatch attempting = new CountDownLatch(1);
        Future<Boolean> waiting = workers.submit(() -> {
            attempting.countDown();
            return queue.submit(() -> second);
        });
        assertTrue(attempting.await(1, SECONDS));
        assertThrows(TimeoutException.class, () -> waiting.get(100, MILLISECONDS));
        assertEquals(1, stats.report(SimulationConfig.defaults(), 0).accepted());
        assertEquals(Optional.of(first), queue.take());
        assertTrue(waiting.get(1, SECONDS));
        assertEquals(Optional.of(second), queue.take());
        assertEquals(2, stats.report(SimulationConfig.defaults(), 0).accepted());
    }

    @Test
    void closingFullQueueWakesAllWaitersAndRejectsLateOrders() throws Exception {
        Order first = order(1);
        assertTrue(queue.submit(() -> first));
        CountDownLatch attempting = new CountDownLatch(3);
        List<Future<Boolean>> waiting = new ArrayList<>();
        for (int id = 2; id <= 4; id++) {
            Order next = order(id);
            waiting.add(workers.submit(() -> {
                attempting.countDown();
                return queue.submit(() -> next);
            }));
        }
        assertTrue(attempting.await(1, SECONDS));
        for (Future<Boolean> result : waiting) {
            assertThrows(TimeoutException.class, () -> result.get(50, MILLISECONDS));
        }
        workers.submit(queue::close).get(1, SECONDS);
        assertFalse(queue.isOpen());
        for (Future<Boolean> result : waiting) {
            assertFalse(result.get(1, SECONDS));
        }
        assertEquals(Optional.of(first), queue.take());
        assertFalse(queue.submit(() -> { throw new AssertionError("Генерация после закрытия"); }));
        assertEquals(1, stats.report(SimulationConfig.defaults(), 0).accepted());
    }

    @Test
    void emptyQueueBlocksUntilWaiterSubmits() throws Exception {
        CountDownLatch attempting = new CountDownLatch(1);
        Future<Optional<Order>> next = workers.submit(() -> {
            attempting.countDown();
            return queue.take();
        });
        assertTrue(attempting.await(1, SECONDS));
        assertThrows(TimeoutException.class, () -> next.get(100, MILLISECONDS));
        Order first = order(1);
        assertTrue(queue.submit(() -> first));
        assertEquals(Optional.of(first), next.get(1, SECONDS));
    }
}
