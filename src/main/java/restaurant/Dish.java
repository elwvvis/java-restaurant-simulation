package restaurant;

/** Меню с модельным временем приготовления в миллисекундах. */
public enum Dish {
    STEAK("Стейк", EquipmentType.GRILL, 1500),
    PASTA("Паста", EquipmentType.STOVE, 1000),
    PIZZA("Пицца", EquipmentType.OVEN, 2000),
    SOUP("Суп", EquipmentType.STOVE, 800),
    BURGER("Бургер", EquipmentType.GRILL, 1200);

    private final String title;
    private final EquipmentType equipment;
    private final int cookingMs;

    Dish(String title, EquipmentType equipment, int cookingMs) {
        this.title = title;
        this.equipment = equipment;
        this.cookingMs = cookingMs;
    }

    public EquipmentType equipment() {
        return equipment;
    }

    public int cookingMs() {
        return cookingMs;
    }

    @Override
    public String toString() {
        return title;
    }
}
