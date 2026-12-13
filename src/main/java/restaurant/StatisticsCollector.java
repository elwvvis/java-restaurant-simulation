package restaurant;

import restaurant.Order.Completion;
import restaurant.SimulationReport.CookLoad;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Общие данные смены. Все обращения защищены монитором одного сборщика. */
public final class StatisticsCollector {
    private int generated;
    private int accepted;
    private final List<Completion> completions = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final TreeMap<Integer, CookLoad> loads = new TreeMap<>();

    public synchronized void generated() {
        generated++;
    }

    public synchronized void accepted() {
        accepted++;
    }

    public synchronized void completed(Completion completion) {
        completions.add(completion);
    }

    public synchronized void error(String reason) {
        errors.add(Thread.currentThread().getName() + " — " + reason);
    }

    /** Повар вызывает этот метод один раз при выходе из run(). */
    public synchronized void cookFinished(int cookId, long busyNanos, long lifetimeNanos) {
        long count = completions.stream().filter(c -> c.cookId() == cookId).count();
        loads.put(cookId, new CookLoad(cookId, count, busyNanos, lifetimeNanos));
    }

    /** Вызывается управляющим потоком после завершения смены. */
    public synchronized SimulationReport report(SimulationConfig config, long durationNanos) {
        return new SimulationReport(config, durationNanos, generated, accepted,
                completions, List.copyOf(loads.values()), errors);
    }
}
