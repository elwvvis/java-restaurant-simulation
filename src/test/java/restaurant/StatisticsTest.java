package restaurant;

import org.junit.jupiter.api.Test;
import restaurant.SimulationReport.CookLoad;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StatisticsTest {
    @Test
    void calculatesFromActualIntervalsIncludingTimeBeforeAdmission() {
        StatisticsCollector stats = new StatisticsCollector();
        Order first = new Order(1, 1, List.of(Dish.SOUP), 10);
        Order second = new Order(2, 1, List.of(Dish.PIZZA), 30);
        stats.generated();
        stats.accepted();
        stats.generated();
        stats.accepted();
        stats.generated();
        stats.completed(new Order.Completion(second, 2, 40, 90));
        stats.completed(new Order.Completion(first, 1, 35, 115));
        stats.cookFinished(2, 30, 120);
        stats.cookFinished(1, 60, 120);
        stats.cookFinished(3, 0, 0);
        SimulationReport report = stats.report(SimulationConfig.defaults(), 120);
        assertTrue(report.successful());
        assertEquals(1, report.rejected());
        assertEquals(0, report.unfinished());
        assertEquals(17.5, report.averageWait());
        assertEquals(25, report.maxWait());
        assertEquals(65, report.averageProcessing());
        assertEquals(82.5, report.averageTotal());
        assertEquals(List.of(1L, 1L, 0L), report.loads().stream().map(CookLoad::completed).toList());
        assertEquals(List.of(50.0, 25.0, 0.0), report.loads().stream().map(CookLoad::utilization).toList());
        stats.error("Поздняя запись");
        assertTrue(report.errors().isEmpty());
        assertThrows(UnsupportedOperationException.class, report.completions()::clear);
    }
}
