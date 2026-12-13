package restaurant;

import java.util.List;

/** Неизменяемый заказ. Все отметки времени относятся к одной шкале System.nanoTime(). */
public record Order(long id, int waiterId, List<Dish> dishes, long createdAt) {
    public Order {
        if (id <= 0 || waiterId <= 0) {
            throw new IllegalArgumentException("Идентификаторы должны быть положительными");
        }
        dishes = List.copyOf(dishes);
        if (dishes.isEmpty()) {
            throw new IllegalArgumentException("Заказ должен содержать хотя бы одно блюдо");
        }
    }

    /** Сумма задержек без учёта ожидания оборудования. */
    public long cookingMs() {
        return dishes.stream().mapToLong(Dish::cookingMs).sum();
    }

    /** Результат создаётся поваром после приготовления последнего блюда. */
    public record Completion(Order order, int cookId, long startedAt, long finishedAt) {
        public Completion {
            if (cookId <= 0 || startedAt - order.createdAt() < 0 || finishedAt - startedAt < 0) {
                throw new IllegalArgumentException("Неверный номер повара или порядок событий");
            }
        }

        public long waitingNanos() {
            return startedAt - order.createdAt();
        }

        public long processingNanos() {
            return finishedAt - startedAt;
        }

        public long totalNanos() {
            return finishedAt - order.createdAt();
        }
    }
}
