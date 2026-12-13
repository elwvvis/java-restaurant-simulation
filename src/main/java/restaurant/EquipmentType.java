package restaurant;

/** Типы общих ресурсов кухни. */
public enum EquipmentType {
    GRILL("Гриль"), STOVE("Плита"), OVEN("Духовка");

    private final String title;

    EquipmentType(String title) {
        this.title = title;
    }

    @Override
    public String toString() {
        return title;
    }
}
