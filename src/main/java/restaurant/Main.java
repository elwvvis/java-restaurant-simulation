package restaurant;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/** Точка входа. Для каждой смены создаётся новый ресторан. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        Charset charset = System.console() == null ? StandardCharsets.UTF_8 : System.console().charset();
        PrintStream out = new PrintStream(System.out, true, charset);
        ConsoleInput input = new ConsoleInput(new BufferedReader(new InputStreamReader(System.in, charset)), out);
        ConsoleOutput output = new ConsoleOutput(out);
        try {
            while (!Thread.currentThread().isInterrupted()) {
                output.menu();
                int choice = input.readChoice();
                if (choice == 4) {
                    return;
                }
                if (choice == 3) {
                    output.describe();
                    continue;
                }
                SimulationConfig config = choice == 1 ? SimulationConfig.defaults() : input.readConfig();
                output.opening(config);
                Restaurant restaurant = new Restaurant(config, output::event);
                output.report(restaurant.run());
            }
        } catch (EOFException e) {
            out.println("\nВвод завершён. Выход.");
        } catch (IOException e) {
            out.println("\nОшибка чтения: " + e.getMessage());
        }
    }
}
