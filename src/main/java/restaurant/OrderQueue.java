package restaurant;

import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Очередь заказов. Пустой Optional служит сигналом завершения для одного повара. */
public final class OrderQueue {
    private final BlockingQueue<Optional<Order>> queue;
    private final ReentrantLock admission = new ReentrantLock(true);
    private final Condition space = admission.newCondition();
    private final StatisticsCollector stats;
    private final Consumer<String> events;
    private volatile boolean open = true;

    public OrderQueue(int capacity, StatisticsCollector stats, Consumer<String> events) {
        queue = new ArrayBlockingQueue<>(capacity, true);
        this.stats = stats;
        this.events = events;
    }

    public boolean isOpen() {
        return open;
    }

    /** Создаёт заказ, пока приём открыт. Возвращает false, если очередь закрылась до вставки. */
    public boolean submit(Supplier<Order> factory) throws InterruptedException {
        admission.lockInterruptibly();
        try {
            if (!open) {
                return false;
            }
            Order order = factory.get();
            stats.generated();
            events.accept("Создан заказ №" + order.id() + " " + order.dishes()
                    + ", по меню " + order.cookingMs() + " мс");
            Optional<Order> item = Optional.of(order);
            while (open) {
                if (queue.offer(item)) {
                    stats.accepted();
                    events.accept("Принят заказ №" + order.id());
                    return true;
                }
                // Ожидание освобождает admission, поэтому закрытию не мешает полная очередь.
                space.await();
            }
            return false;
        } finally {
            admission.unlock();
        }
    }

    /** Ждёт заказ без блокировки приёма, затем сообщает официанту о свободном месте. */
    public Optional<Order> take() throws InterruptedException {
        Optional<Order> item = queue.take();
        admission.lock();
        try {
            space.signal();
        } finally {
            admission.unlock();
        }
        return item;
    }

    public void close() {
        admission.lock();
        try {
            open = false;
            space.signalAll();
            events.accept("Ресторан закрыт. Завершаем принятые заказы.");
        } finally {
            admission.unlock();
        }
    }

    /** Только после join всех официантов, по одному маркеру на повара. */
    public void putStop() throws InterruptedException {
        queue.put(Optional.empty());
    }
}
