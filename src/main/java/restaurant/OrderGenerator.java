package restaurant;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Все официанты одной смены получают номера заказов из общего счётчика. */
public final class OrderGenerator {
    private static final int MAX_DISHES = 3;
    private final AtomicLong lastId = new AtomicLong();
    private final Supplier<List<Dish>> menu;

    public OrderGenerator() {
        this(OrderGenerator::randomDishes);
    }

    public OrderGenerator(Supplier<List<Dish>> menu) {
        this.menu = Objects.requireNonNull(menu);
    }

    public Order create(int waiterId) {
        List<Dish> dishes = menu.get();
        return new Order(lastId.incrementAndGet(), waiterId, dishes, System.nanoTime());
    }

    private static List<Dish> randomDishes() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Dish[] options = Dish.values();
        int count = random.nextInt(1, MAX_DISHES + 1);
        List<Dish> dishes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            dishes.add(options[random.nextInt(options.length)]);
        }
        return dishes;
    }
}
