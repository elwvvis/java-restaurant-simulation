package restaurant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import restaurant.SimulationReport.CookLoad;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.concurrent.TimeUnit.SECONDS;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(value = 12, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class RestaurantTest {
    private static SimulationConfig config(int waiters, int cooks, int capacity, int interval) {
        return new SimulationConfig(waiters, cooks, capacity, 1, interval, interval,
                SimulationConfig.defaults().units());
    }

    private static void await(CountDownLatch latch) throws InterruptedException {
        assertTrue(latch.await(5, SECONDS), "Событие не произошло до таймаута");
    }

    @Test
    void closesWithNoOrdersAndMoreCooksThanSlots() {
        SimulationReport report = new Restaurant(config(2, 5, 1, 60_000), event -> {}).run();
        assertTrue(report.successful());
        assertEquals(0, report.generated());
        assertEquals(0, report.accepted());
        assertEquals(0, report.averageWait());
        assertEquals(0, report.maxWait());
        assertEquals(0, report.averageProcessing());
        assertEquals(0, report.averageTotal());
        assertEquals(5, report.loads().size());
        assertTrue(report.loads().stream().allMatch(load -> load.utilization() == 0));
    }

    @Test
    void closesFullQueueAndFinishesBothOrdersInMenuSequence() {
        CountDownLatch thirdCreated = new CountDownLatch(3);
        CountDownLatch closed = new CountDownLatch(1);
        List<Integer> delays = new ArrayList<>();
        OrderGenerator menu = new OrderGenerator(() -> List.of(Dish.SOUP, Dish.STEAK, Dish.SOUP));
        Restaurant restaurant = new Restaurant(config(1, 1, 1, 1), event -> {
            if (event.startsWith("Создан")) {
                thirdCreated.countDown();
            } else if (event.startsWith("Ресторан закрыт")) {
                closed.countDown();
            }
        });
        // Пока повар держит первый заказ, второй занимает единственное место.
        // Создание третьего доказывает, что второй уже принят.
        SimulationReport report = restaurant.run(menu, ms -> {
            if (!closed.await(5, SECONDS)) {
                throw new IllegalStateException("Нет события закрытия");
            }
            delays.add(ms);
        }, () -> await(thirdCreated));
        assertTrue(report.successful(), report.errors().toString());
        assertEquals(3, report.generated());
        assertEquals(1, report.rejected());
        assertEquals(2, report.accepted());
        assertEquals(List.of(1L, 2L), report.completions().stream().map(c -> c.order().id()).toList());
        assertEquals(List.of(800, 1500, 800, 800, 1500, 800), delays);
    }

    @Test
    void stressChecksEachAcceptedIdAndEveryWorker() {
        CountDownLatch target = new CountDownLatch(3_000);
        Set<Long> accepted = ConcurrentHashMap.newKeySet();
        Set<Thread> workers = ConcurrentHashMap.newKeySet();
        AtomicBoolean closed = new AtomicBoolean();
        AtomicBoolean invalidAdmission = new AtomicBoolean();
        String prefix = "Принят заказ №";
        Restaurant restaurant = new Restaurant(config(12, 6, 3, 1), event -> {
            if (event.startsWith("Ресторан закрыт")) {
                closed.set(true);
            } else {
                workers.add(Thread.currentThread());
            }
            if (closed.get() && event.startsWith("Создан")) {
                invalidAdmission.set(true);
            }
            if (event.startsWith(prefix)) {
                if (closed.get() || !accepted.add(Long.parseLong(event.substring(prefix.length())))) {
                    invalidAdmission.set(true);
                }
                target.countDown();
            }
        });
        SimulationReport report = restaurant.run(new OrderGenerator(() -> List.of(Dish.SOUP)),
                ms -> {}, () -> await(target));
        assertTrue(report.successful(), report.errors().toString());
        assertFalse(invalidAdmission.get());
        assertEquals(18, workers.size());
        assertTrue(workers.stream().noneMatch(Thread::isAlive));
        assertEquals(6, report.loads().size());
        assertEquals(accepted.size(), report.accepted());
        assertEquals(accepted.size(), report.completed());
        assertEquals(accepted, report.completions().stream().map(c -> c.order().id()).collect(toSet()));
        assertEquals(report.completed(), report.loads().stream().mapToLong(CookLoad::completed).sum());
        for (CookLoad load : report.loads()) {
            assertTrue(load.busyNanos() <= load.lifetimeNanos());
            assertTrue(load.utilization() >= 0 && load.utilization() <= 100);
        }
    }

    @Test
    void failedDishIsReportedAndCookContinuesWithNextOrder() {
        AtomicBoolean first = new AtomicBoolean(true);
        CountDownLatch recovered = new CountDownLatch(1);
        Restaurant restaurant = new Restaurant(config(1, 1, 2, 1), event -> {});
        SimulationReport report = restaurant.run(new OrderGenerator(() -> List.of(Dish.STEAK)), ms -> {
            if (first.getAndSet(false)) {
                throw new IllegalStateException("Нет нагрева");
            }
            recovered.countDown();
        }, () -> await(recovered));
        assertFalse(report.successful());
        assertEquals(1, report.unfinished());
        assertTrue(report.completed() >= 1);
        assertTrue(report.errors().get(0).contains("№1"));
        assertTrue(report.errors().get(0).contains("Нет нагрева"));
    }

    @Test
    void interruptedShiftStillDrainsPendingOrders() {
        CountDownLatch accepted = new CountDownLatch(3);
        CountDownLatch closed = new CountDownLatch(1);
        Restaurant restaurant = new Restaurant(config(1, 1, 10, 5), event -> {
            if (event.startsWith("Принят")) {
                accepted.countDown();
            } else if (event.startsWith("Ресторан закрыт")) {
                closed.countDown();
            }
        });
        SimulationReport report = restaurant.run(new OrderGenerator(() -> List.of(Dish.SOUP)), ms -> {
            if (!closed.await(5, SECONDS)) {
                throw new IllegalStateException("Ожидание закрытия затянулось");
            }
        }, () -> {
            await(accepted);
            Thread.currentThread().interrupt();
            new CountDownLatch(1).await();
        });
        assertTrue(Thread.interrupted());
        assertFalse(report.successful());
        assertTrue(report.accepted() >= 3);
        assertEquals(report.accepted(), report.completed());
        assertTrue(report.errors().get(0).contains("Смена прервана"));
    }

    @Test
    void interruptedCookMarksFailedOrderAndKeepsConsuming() {
        CountDownLatch secondDish = new CountDownLatch(1);
        AtomicBoolean first = new AtomicBoolean(true);
        Restaurant restaurant = new Restaurant(config(1, 1, 1, 1), event -> {});
        SimulationReport report = restaurant.run(new OrderGenerator(() -> List.of(Dish.PIZZA)), ms -> {
            if (first.getAndSet(false)) {
                Thread.currentThread().interrupt();
                Thread.sleep(ms);
            }
            secondDish.countDown();
        }, () -> await(secondDish));
        assertFalse(report.successful());
        assertEquals(1, report.unfinished());
        assertTrue(report.completed() >= 1);
        assertTrue(report.errors().get(0).contains("Прерван заказ №1"));
    }

    @Test
    void interruptionDuringClosingDoesNotSkipMarkersOrJoins() {
        CountDownLatch accepted = new CountDownLatch(2);
        Thread manager = Thread.currentThread();
        Restaurant restaurant = new Restaurant(config(1, 2, 1, 1), event -> {
            if (event.startsWith("Принят")) {
                accepted.countDown();
            }
            if (event.startsWith("Ресторан закрыт")) {
                manager.interrupt();
            }
        });
        SimulationReport report = restaurant.run(new OrderGenerator(() -> List.of(Dish.SOUP)),
                ms -> {}, () -> await(accepted));
        assertTrue(Thread.interrupted(), "Статус управляющего потока восстановлен");
        assertFalse(report.successful());
        assertFalse(report.errors().isEmpty());
        assertEquals(report.accepted(), report.completed());
        assertEquals(2, report.loads().size());
    }
}
