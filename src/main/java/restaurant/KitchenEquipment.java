package restaurant;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Semaphore;

/** Общий для всех поваров набор оборудования. У каждого типа свой семафор. */
public final class KitchenEquipment {
    private final Map<EquipmentType, Semaphore> permits = new EnumMap<>(EquipmentType.class);

    /** Для каждого типа нужна хотя бы одна единица, иначе повар мог бы ждать бесконечно. */
    public KitchenEquipment(Map<EquipmentType, Integer> units) {
        Objects.requireNonNull(units, "Не задано количество оборудования");
        for (EquipmentType type : EquipmentType.values()) {
            Integer count = units.get(type);
            if (count == null || count <= 0) {
                throw new IllegalArgumentException("Требуется хотя бы одна единица оборудования: " + type);
            }
            permits.put(type, new Semaphore(count, true));
        }
    }

    /**
     * Занимает одну единицу оборудования на время действия и возвращает её даже при ошибке.
     * @throws InterruptedException при прерывании ожидания или самого действия
     */
    public void use(EquipmentType type, InterruptibleAction action) throws InterruptedException {
        Objects.requireNonNull(action, "Не задано действие");
        Semaphore semaphore = permits.get(Objects.requireNonNull(type, "Не задан тип оборудования"));
        // Если acquire прерван, разрешение не получено и выполнять release нельзя.
        semaphore.acquire();
        try {
            action.run();
        } finally {
            semaphore.release();
        }
    }
}
