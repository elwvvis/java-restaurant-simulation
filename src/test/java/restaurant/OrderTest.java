package restaurant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static restaurant.Dish.*;
import static restaurant.EquipmentType.*;

class OrderTest {
    @Test
    void snapshotsDishesAndCountsRepeatedItems() {
        List<Dish> dishes = new ArrayList<>(List.of(STEAK, SOUP, SOUP));
        Order order = new Order(25, 2, dishes, 10);
        dishes.clear();
        assertEquals(25, order.id());
        assertEquals(2, order.waiterId());
        assertEquals(10, order.createdAt());
        assertEquals(List.of(STEAK, SOUP, SOUP), order.dishes());
        assertEquals(3_100, order.cookingMs());
        assertThrows(UnsupportedOperationException.class, () -> order.dishes().clear());
    }

    @Test
    void menuDefinesDurationAndEquipment() {
        List<Dish> menu = List.of(STEAK, PASTA, PIZZA, SOUP, BURGER);
        assertEquals(List.of(1500, 1000, 2000, 800, 1200), menu.stream().map(Dish::cookingMs).toList());
        assertEquals(List.of(GRILL, STOVE, OVEN, STOVE, GRILL), menu.stream().map(Dish::equipment).toList());
    }

    @Test
    void rejectsInvalidOrderAndCompletion() {
        assertThrows(IllegalArgumentException.class, () -> new Order(0, 1, List.of(SOUP), 10));
        assertThrows(IllegalArgumentException.class, () -> new Order(1, -1, List.of(SOUP), 10));
        assertThrows(IllegalArgumentException.class, () -> new Order(1, 1, List.of(), 10));
        Order order = new Order(1, 1, List.of(SOUP), 10);
        assertThrows(IllegalArgumentException.class, () -> new Order.Completion(order, 0, 11, 12));
        assertThrows(IllegalArgumentException.class, () -> new Order.Completion(order, 1, 9, 12));
        assertThrows(IllegalArgumentException.class, () -> new Order.Completion(order, 1, 12, 11));
    }

    @Test
    @Timeout(10)
    void concurrentWaitersGetUniqueIds() throws Exception {
        int waiters = 8;
        int perWaiter = 1_000;
        OrderGenerator generator = new OrderGenerator(() -> List.of(PIZZA));
        Set<Long> ids = ConcurrentHashMap.newKeySet();
        CountDownLatch ready = new CountDownLatch(waiters);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(waiters);
        List<Future<Void>> tasks = new ArrayList<>();
        try {
            for (int i = 1; i <= waiters; i++) {
                int waiter = i;
                tasks.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    for (int j = 0; j < perWaiter; j++) {
                        Order order = generator.create(waiter);
                        assertEquals(waiter, order.waiterId());
                        assertTrue(ids.add(order.id()), "Повторный номер заказа");
                    }
                    return null;
                }));
            }
            assertTrue(ready.await(3, SECONDS));
            start.countDown();
            for (Future<Void> task : tasks) {
                task.get();
            }
            assertEquals(waiters * perWaiter, ids.size());
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(2, SECONDS));
        }
    }
}
