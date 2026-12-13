package restaurant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleInputTest {
    private final ByteArrayOutputStream messages = new ByteArrayOutputStream();

    private ConsoleInput input(String lines) {
        return new ConsoleInput(new BufferedReader(new StringReader(lines)),
                new PrintStream(messages, true, StandardCharsets.UTF_8));
    }

    @ParameterizedTest
    @ValueSource(strings = {"буквы", "-3", "0", "1.5", "2,5", "", "  ", "999999999999999", "5"})
    void retriesInvalidMenuChoice(String invalid) throws IOException {
        ConsoleInput input = input(invalid + "\n 2 \n4\n");
        assertEquals(2, input.readChoice());
        assertTrue(messages.toString(StandardCharsets.UTF_8).contains("Введите"));
        assertEquals(4, input.readChoice());
    }

    @Test
    void retriesOnlyInvalidFieldsIncludingMaximumInterval() throws IOException {
        ConsoleInput input = input("51\n2\n3\n1001\n5\n3601\n6\n250\n249\n250\n0\n1\n2\n3\n");
        Map<EquipmentType, Integer> expected = Map.of(
                EquipmentType.GRILL, 1, EquipmentType.STOVE, 2, EquipmentType.OVEN, 3);
        assertEquals(new SimulationConfig(2, 3, 5, 6, 250, 250, expected), input.readConfig());
        assertTrue(messages.toString(StandardCharsets.UTF_8).contains("от 250 до 60000"));
    }

    @Test
    void stopsOnEofInMenuAndDuringSetup() {
        assertThrows(EOFException.class, () -> input("").readChoice());
        assertThrows(EOFException.class, () -> input("2\n3\n").readConfig());
    }

    @ParameterizedTest
    @CsvSource({
            "0, 1, 1, 1, 1, 1", "51, 1, 1, 1, 1, 1",
            "1, -1, 1, 1, 1, 1", "1, 51, 1, 1, 1, 1",
            "1, 1, 0, 1, 1, 1", "1, 1, 1001, 1, 1, 1",
            "1, 1, 1, 0, 1, 1", "1, 1, 1, 3601, 1, 1",
            "1, 1, 1, 1, 0, 1", "1, 1, 1, 1, 2, 1", "1, 1, 1, 1, 1, 60001"
    })
    void rejectsInvalidConfigWithoutConsole(int waiters, int cooks, int capacity,
                                            int duration, int min, int max) {
        Map<EquipmentType, Integer> units = SimulationConfig.defaults().units();
        assertThrows(IllegalArgumentException.class,
                () -> new SimulationConfig(waiters, cooks, capacity, duration, min, max, units));
    }

    @Test
    void requiresPositiveBoundedCountForEveryType() {
        Map<EquipmentType, Integer> units = new EnumMap<>(SimulationConfig.defaults().units());
        units.remove(EquipmentType.OVEN);
        assertThrows(IllegalArgumentException.class, () -> new SimulationConfig(1, 1, 1, 1, 1, 1, units));
        units.put(EquipmentType.OVEN, 0);
        assertThrows(IllegalArgumentException.class, () -> new SimulationConfig(1, 1, 1, 1, 1, 1, units));
        units.put(EquipmentType.OVEN, 51);
        assertThrows(IllegalArgumentException.class, () -> new SimulationConfig(1, 1, 1, 1, 1, 1, units));
    }

    @Test
    void keepsImmutableEquipmentSnapshotAtUpperBounds() {
        Map<EquipmentType, Integer> units = new EnumMap<>(SimulationConfig.defaults().units());
        units.put(EquipmentType.GRILL, 50);
        SimulationConfig config = new SimulationConfig(50, 50, 1_000, 3_600, 60_000, 60_000, units);
        units.clear();
        assertEquals(50, config.units().get(EquipmentType.GRILL));
        assertThrows(UnsupportedOperationException.class, config.units()::clear);
    }
}
