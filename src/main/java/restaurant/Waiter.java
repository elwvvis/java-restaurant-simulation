package restaurant;

import java.util.concurrent.ThreadLocalRandom;

/** Официант делает случайные паузы между заказами до закрытия ресторана. */
public record Waiter(int id, SimulationConfig config, OrderGenerator generator, OrderQueue queue,
                     StatisticsCollector stats) implements Runnable {

    @Override
    public void run() {
        try {
            while (queue.isOpen()) {
                int delay = ThreadLocalRandom.current().nextInt(config.minIntervalMs(), config.maxIntervalMs() + 1);
                Thread.sleep(delay);
                if (!queue.submit(() -> generator.create(id))) {
                    break;
                }
            }
        } catch (InterruptedException e) {
            if (queue.isOpen()) {
                stats.error("Приём неожиданно прерван");
            }
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            stats.error("Ошибка создания или передачи заказа: " + e);
        }
    }
}
