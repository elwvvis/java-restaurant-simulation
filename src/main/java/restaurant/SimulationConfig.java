package restaurant;

import java.util.EnumMap;
import java.util.Map;

/** Неизменяемые параметры одной смены. Границы интервалов включены. */
public record SimulationConfig(
        int waiters,
        int cooks,
        int capacity,
        int durationSeconds,
        int minIntervalMs,
        int maxIntervalMs,
        Map<EquipmentType, Integer> units) {

    public static final int MAX_WORKERS_PER_ROLE = 50;
    public static final int MAX_CAPACITY = 1_000;
    public static final int MAX_DURATION_SECONDS = 3_600;
    public static final int MAX_INTERVAL_MS = 60_000;
    public static final int MAX_UNITS_PER_TYPE = 50;

    public SimulationConfig {
        checkRange("Число официантов", waiters, 1, MAX_WORKERS_PER_ROLE);
        checkRange("Число поваров", cooks, 1, MAX_WORKERS_PER_ROLE);
        checkRange("Вместимость очереди", capacity, 1, MAX_CAPACITY);
        checkRange("Продолжительность смены в секундах", durationSeconds, 1, MAX_DURATION_SECONDS);
        checkRange("Минимальный интервал в мс", minIntervalMs, 1, MAX_INTERVAL_MS);
        checkRange("Максимальный интервал в мс", maxIntervalMs, minIntervalMs, MAX_INTERVAL_MS);

        if (units == null) {
            throw new IllegalArgumentException("Укажите количество кухонного оборудования");
        }
        Map<EquipmentType, Integer> snapshot = new EnumMap<>(EquipmentType.class);
        for (EquipmentType type : EquipmentType.values()) {
            Integer count = units.get(type);
            if (count == null) {
                throw new IllegalArgumentException("Не задано количество единиц оборудования «" + type + "»");
            }
            checkRange("Количество единиц оборудования «" + type + "»", count, 1, MAX_UNITS_PER_TYPE);
            snapshot.put(type, count);
        }
        units = Map.copyOf(snapshot);
    }

    private static void checkRange(String name, int value, int min, int max) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " вне диапазона от " + min + " до " + max);
        }
    }

    /** Стандартная смена с одним грилем, одной плитой и одной духовкой. */
    public static SimulationConfig defaults() {
        Map<EquipmentType, Integer> units = new EnumMap<>(EquipmentType.class);
        for (EquipmentType type : EquipmentType.values()) {
            units.put(type, 1);
        }
        return new SimulationConfig(2, 3, 5, 5, 600, 1_200, units);
    }
}
