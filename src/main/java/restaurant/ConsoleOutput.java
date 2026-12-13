package restaurant;

import restaurant.SimulationReport.CookLoad;

import java.io.PrintStream;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Русскоязычный журнал и итоговый отчёт. */
public final class ConsoleOutput {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final Locale RU = Locale.forLanguageTag("ru");
    private final PrintStream out;

    public ConsoleOutput(PrintStream out) {
        this.out = out;
    }

    public void menu() {
        out.println("""

                РЕСТОРАН  |  Главное меню
                1. Запустить симуляцию со стандартными параметрами
                2. Настроить параметры и запустить симуляцию
                3. Просмотреть описание модели
                4. Выйти""");
    }

    public void describe() {
        out.println("""
                Официанты случайно выбирают от одного до трёх блюд.
                Если очередь заполнена, официант ждёт свободного места.
                Повара берут заказы по очереди и готовят блюда последовательно.
                На время каждого блюда повар занимает одну единицу оборудования.
                При закрытии кухня заканчивает все принятые заказы.

                Блюдо        Оборудование   Время""");
        for (Dish dish : Dish.values()) {
            out.printf("%-12s %-14s %d мс%n", dish, dish.equipment(), dish.cookingMs());
        }
    }

    public void opening(SimulationConfig config) {
        out.printf("%nОфицианты: %d | Повара: %d | Мест в очереди: %d%n",
                config.waiters(), config.cooks(), config.capacity());
        out.printf("Интервалы: %d–%d мс | Оборудование: %s%n",
                config.minIntervalMs(), config.maxIntervalMs(), config.units());
        event("Ресторан открыт на " + config.durationSeconds() + " с");
    }

    /** Вся строка, включая время и имя потока, выводится под одной блокировкой. */
    public synchronized void event(String message) {
        out.printf("[%s] [%-10s] %s%n", LocalTime.now().format(CLOCK), Thread.currentThread().getName(), message);
    }

    public void report(SimulationReport report) {
        out.println("\nИТОГИ СМЕНЫ  |  " + (report.successful() ? "Завершена успешно" : "Завершена с ошибками"));
        out.printf(RU, "Официанты: %d | Повара: %d | Длительность: %.3f с%n",
                report.config().waiters(), report.config().cooks(), report.durationNanos() / 1e9);
        out.printf("Создано: %d | Принято: %d | Выполнено: %d%n",
                report.generated(), report.accepted(), report.completed());
        out.printf("Не принято: %d | Не выполнено из принятых: %d%n", report.rejected(), report.unfinished());
        out.printf(RU, "Ожидание: в среднем %.2f мс, максимум %.2f мс%n",
                report.averageWait() / 1e6, report.maxWait() / 1e6);
        out.printf(RU, "Приготовление с ожиданием оборудования: в среднем %.2f мс%n", report.averageProcessing() / 1e6);
        out.printf(RU, "Полное время заказа: в среднем %.2f мс%n", report.averageTotal() / 1e6);
        for (CookLoad load : report.loads()) {
            out.printf(RU, "Повар-%d | Заказов: %d | Занят: %.2f мс | Загрузка: %.2f%%%n",
                    load.cookId(), load.completed(), load.busyNanos() / 1e6, load.utilization());
        }
        report.errors().forEach(reason -> out.println("Ошибка: " + reason));
    }
}
