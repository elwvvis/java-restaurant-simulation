package restaurant;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintStream;
import java.util.EnumMap;
import java.util.Map;

import static restaurant.SimulationConfig.MAX_CAPACITY;
import static restaurant.SimulationConfig.MAX_DURATION_SECONDS;
import static restaurant.SimulationConfig.MAX_INTERVAL_MS;
import static restaurant.SimulationConfig.MAX_UNITS_PER_TYPE;
import static restaurant.SimulationConfig.MAX_WORKERS_PER_ROLE;

/** Построчный ввод с повторным запросом только ошибочного поля. */
public final class ConsoleInput {
    private final BufferedReader reader;
    private final PrintStream out;

    public ConsoleInput(BufferedReader reader, PrintStream out) {
        this.reader = reader;
        this.out = out;
    }

    /** Читает номер пункта меню. При окончании ввода выбрасывает EOFException. */
    public int readChoice() throws IOException {
        return readInt("Пункт меню", 1, 4);
    }

    /** Запрашивает параметры смены. При окончании ввода выбрасывает EOFException. */
    public SimulationConfig readConfig() throws IOException {
        int waiters = readInt("Число официантов", 1, MAX_WORKERS_PER_ROLE);
        int cooks = readInt("Число поваров", 1, MAX_WORKERS_PER_ROLE);
        int capacity = readInt("Вместимость очереди", 1, MAX_CAPACITY);
        int duration = readInt("Время приёма заказов, с", 1, MAX_DURATION_SECONDS);
        int minInterval = readInt("Минимальный интервал между заказами, мс", 1, MAX_INTERVAL_MS);
        int maxInterval = readInt("Максимальный интервал между заказами, мс", minInterval, MAX_INTERVAL_MS);
        Map<EquipmentType, Integer> units = new EnumMap<>(EquipmentType.class);
        for (EquipmentType type : EquipmentType.values()) {
            units.put(type, readInt("Оборудование «" + type + "», шт.", 1, MAX_UNITS_PER_TYPE));
        }
        return new SimulationConfig(waiters, cooks, capacity, duration, minInterval, maxInterval, units);
    }

    private int readInt(String prompt, int min, int max) throws IOException {
        while (true) {
            out.printf("%s [%d–%d] > ", prompt, min, max);
            out.flush();
            String line = reader.readLine();
            if (line == null) {
                throw new EOFException("Ввод завершён");
            }
            try {
                int value = Integer.parseInt(line.strip());
                if (value >= min && value <= max) {
                    return value;
                }
                out.printf("Значение вне диапазона. Введите число от %d до %d.%n", min, max);
            } catch (NumberFormatException e) {
                out.printf("Введите целое число от %d до %d.%n", min, max);
            }
        }
    }
}
