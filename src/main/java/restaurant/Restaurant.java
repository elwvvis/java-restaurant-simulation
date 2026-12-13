package restaurant;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Запускает работников и закрывает ресторан по окончании смены. */
public final class Restaurant {
    private final SimulationConfig config;
    private final Consumer<String> events;

    /** Обработчик событий вызывается из разных потоков и должен быстро возвращать управление. */
    public Restaurant(SimulationConfig config, Consumer<String> events) {
        this.config = Objects.requireNonNull(config);
        this.events = Objects.requireNonNull(events);
    }

    /** Возвращает отчёт только после завершения всех работников. */
    public SimulationReport run() {
        return run(new OrderGenerator(), Thread::sleep, () -> TimeUnit.SECONDS.sleep(config.durationSeconds()));
    }

    // В тестах можно остановить приём по сигналу и заменить паузы приготовления.
    SimulationReport run(OrderGenerator generator, Cook.Delay cooking, InterruptibleAction shift) {
        StatisticsCollector stats = new StatisticsCollector();
        Consumer<String> log = message -> {
            try {
                events.accept(message);
            } catch (RuntimeException e) {
                stats.error("Ошибка журнала: " + e);
            }
        };
        OrderQueue queue = new OrderQueue(config.capacity(), stats, log);
        KitchenEquipment kitchen = new KitchenEquipment(config.units());
        List<Thread> cooks = new ArrayList<>();
        List<Thread> waiters = new ArrayList<>();
        for (int id = 1; id <= config.cooks(); id++) {
            Cook cook = new Cook(id, queue, kitchen, stats, log, cooking);
            cooks.add(new Thread(cook, "Повар-" + id));
        }
        for (int id = 1; id <= config.waiters(); id++) {
            Waiter waiter = new Waiter(id, config, generator, queue, stats);
            waiters.add(new Thread(waiter, "Официант-" + id));
        }

        long start = System.nanoTime();
        boolean interrupted = false;
        int startedCooks = 0;
        try {
            for (Thread cook : cooks) {
                cook.start();
                startedCooks++;
            }
            waiters.forEach(Thread::start);
            shift.run();
        } catch (InterruptedException e) {
            interrupted = true;
            stats.error("Смена прервана управляющим потоком");
        } catch (RuntimeException e) {
            stats.error("Ошибка смены: " + e);
        } finally {
            queue.close();
            waiters.forEach(Thread::interrupt);
            for (Thread waiter : waiters) {
                interrupted |= finish(waiter::join, stats);
            }
            for (int i = 0; i < startedCooks; i++) {
                interrupted |= finish(queue::putStop, stats);
            }
            for (Thread cook : cooks) {
                interrupted |= finish(cook::join, stats);
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        return stats.report(config, System.nanoTime() - start);
    }

    /** Повторяет прерванный join или put. Возвращает true, если было прерывание. */
    private static boolean finish(InterruptibleAction action, StatisticsCollector stats) {
        boolean interrupted = false;
        while (true) {
            try {
                action.run();
                return interrupted;
            } catch (InterruptedException e) {
                interrupted = true;
                stats.error("Прерывание во время закрытия, продолжаем завершение смены");
            }
        }
    }
}
