package restaurant;

import java.util.Optional;
import java.util.function.Consumer;

/** Потребитель. Счётчик занятости принадлежит только потоку этого повара. */
public final class Cook implements Runnable {
    /** В приложении это Thread.sleep, в тестах можно управлять длительностью каждого блюда. */
    @FunctionalInterface
    public interface Delay {
        void pause(int milliseconds) throws InterruptedException;
    }

    private final int id;
    private final OrderQueue queue;
    private final KitchenEquipment kitchen;
    private final StatisticsCollector stats;
    private final Consumer<String> events;
    private final Delay delay;
    private long busyNanos;

    public Cook(int id, OrderQueue queue, KitchenEquipment kitchen, StatisticsCollector stats,
                Consumer<String> events, Delay delay) {
        this.id = id;
        this.queue = queue;
        this.kitchen = kitchen;
        this.stats = stats;
        this.events = events;
        this.delay = delay;
    }

    @Override
    public void run() {
        long entered = System.nanoTime();
        boolean interrupted = false;
        try {
            while (true) {
                Optional<Order> next;
                try {
                    next = queue.take();
                } catch (InterruptedException e) {
                    // Если повар выйдет до маркера, управляющий поток может зависнуть на putStop().
                    interrupted = true;
                    stats.error("Прервано ожидание заказа");
                    continue;
                }
                if (next.isEmpty()) {
                    return;
                }
                Order order = next.get();
                try {
                    process(order);
                } catch (InterruptedException e) {
                    interrupted = true;
                    stats.error("Прерван заказ №" + order.id());
                } catch (RuntimeException e) {
                    stats.error("Ошибка обработки заказа №" + order.id() + ": " + e);
                }
            }
        } finally {
            stats.cookFinished(id, busyNanos, System.nanoTime() - entered);
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void process(Order order) throws InterruptedException {
        long start = System.nanoTime();
        events.accept("Получен заказ №" + order.id());
        for (Dish dish : order.dishes()) {
            events.accept("№" + order.id() + " · ожидаю оборудование «" + dish.equipment() + "»");
            kitchen.use(dish.equipment(), () -> {
                events.accept("№" + order.id() + " · готовлю «" + dish + "» (" + dish.cookingMs() + " мс)");
                long before = System.nanoTime();
                try {
                    delay.pause(dish.cookingMs());
                } finally {
                    busyNanos += System.nanoTime() - before;
                }
            });
        }
        stats.completed(new Order.Completion(order, id, start, System.nanoTime()));
        events.accept("Готов заказ №" + order.id());
    }
}
