package restaurant;

import restaurant.Order.Completion;

import java.util.List;

/** Снимок после join всех работников. Время измеряется в наносекундах. */
public record SimulationReport(
        SimulationConfig config, long durationNanos, int generated, int accepted,
        List<Completion> completions, List<CookLoad> loads, List<String> errors) {

    public SimulationReport {
        completions = List.copyOf(completions);
        loads = List.copyOf(loads);
        errors = List.copyOf(errors);
    }

    /** Занятость включает только время приготовления с полученным разрешением. */
    public record CookLoad(int cookId, long completed, long busyNanos, long lifetimeNanos) {
        public double utilization() {
            return lifetimeNanos == 0 ? 0 : 100.0 * busyNanos / lifetimeNanos;
        }
    }

    public int completed() {
        return completions.size();
    }

    public int rejected() {
        return generated - accepted;
    }

    public int unfinished() {
        return accepted - completed();
    }

    public boolean successful() {
        return errors.isEmpty() && unfinished() == 0;
    }

    public double averageWait() {
        return completions.stream().mapToLong(Completion::waitingNanos).average().orElse(0);
    }

    public long maxWait() {
        return completions.stream().mapToLong(Completion::waitingNanos).max().orElse(0);
    }

    public double averageProcessing() {
        return completions.stream().mapToLong(Completion::processingNanos).average().orElse(0);
    }

    public double averageTotal() {
        return completions.stream().mapToLong(Completion::totalNanos).average().orElse(0);
    }
}
