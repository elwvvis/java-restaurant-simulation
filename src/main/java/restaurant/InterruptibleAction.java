package restaurant;

/** Действие, которое может прерваться при ожидании ресурса или завершения потока. */
@FunctionalInterface
public interface InterruptibleAction {
    void run() throws InterruptedException;
}
