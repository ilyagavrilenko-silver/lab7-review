import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Исправленная версия формирования наряда локомотивных бригад.
 *
 * Запуск демонстрации:
 *   javac ShiftPlanFixed.java
 *   java ShiftPlanFixed
 *
 * Запуск встроенных самопроверок:
 *   java ShiftPlanFixed --test
 */
public class ShiftPlanFixed {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final List<String> LOG = new ArrayList<>();

    public static void main(String[] args) {
        if (args.length > 0 && "--test".equals(args[0])) {
            runSelfTests();
            return;
        }

        List<Brigade> brigades = new ArrayList<>();
        brigades.add(new Brigade("Иванов", 11.0, true));
        brigades.add(new Brigade("Петров", 0.0, true));
        brigades.add(new Brigade("Сидоров", 4.5, false));
        brigades.add(new Brigade("Козлов", 8.0, true));
        brigades.add(new Brigade("Смирнов", 6.0, true));

        String plan = make(brigades, 3);
        System.out.println("Сформированный наряд: " + plan);
        System.out.println("Журнал: " + LOG);
        System.out.println("Файл наряда: наряд.txt");
    }

    /**
     * Формирует наряд и сохраняет его в файл наряд.txt.
     */
    public static String make(List<Brigade> brigades, int need) {
        return make(brigades, need, Path.of("наряд.txt"));
    }

    /**
     * Перегрузка метода позволяет указать путь для сохранения.
     * Используется также во встроенных самопроверках.
     */
    static String make(List<Brigade> brigades, int need, Path outputFile) {
        Objects.requireNonNull(brigades, "Список бригад не должен быть null");
        Objects.requireNonNull(outputFile, "Путь к файлу не должен быть null");

        if (need <= 0) {
            throw new IllegalArgumentException(
                    "Количество требуемых бригад должно быть больше нуля");
        }

        // Создаём отдельный список, не изменяя исходный.
        List<Brigade> eligible = brigades.stream()
                .filter(Objects::nonNull)
                .filter(Brigade::isEligible)
                .toList();

        if (eligible.size() < need) {
            throw new IllegalArgumentException(
                    "Недостаточно подходящих бригад: требуется " + need
                            + ", доступно " + eligible.size());
        }

        StringBuilder result = new StringBuilder();
        for (int i = 0; i < need; i++) {
            if (i > 0) {
                result.append("; ");
            }
            result.append(eligible.get(i).getLastName());
        }

        String plan = result.toString();

        // try-with-resources гарантирует закрытие файла.
        try (var writer = Files.newBufferedWriter(
                outputFile, StandardCharsets.UTF_8)) {
            writer.write(plan);
        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Не удалось сохранить наряд в файл: " + outputFile, e);
        }

        LOG.add(LocalDate.now().format(DATE_FORMAT)
                + " наряд сформирован");
        return plan;
    }

    private static void runSelfTests() {
        int[] passed = {0};

        runTest("Формирование наряда из подходящих бригад", passed, () -> {
            Path file = Files.createTempFile("shift-plan-", ".txt");
            try {
                List<Brigade> list = sampleBrigades();
                String actual = make(list, 2, file);
                check("Петров; Козлов".equals(actual),
                        "Получен неожиданный наряд: " + actual);
                check(Files.readString(file).equals(actual),
                        "Содержимое файла не совпадает с нарядом");
            } finally {
                Files.deleteIfExists(file);
            }
        });

        runTest("Проверка null вместо списка", passed, () ->
                expectThrows(NullPointerException.class,
                        () -> make(null, 1, Path.of("test.txt"))));

        runTest("Проверка нулевого количества бригад", passed, () ->
                expectThrows(IllegalArgumentException.class,
                        () -> make(sampleBrigades(), 0, Path.of("test.txt"))));

        runTest("Проверка отрицательного количества бригад", passed, () ->
                expectThrows(IllegalArgumentException.class,
                        () -> make(sampleBrigades(), -1, Path.of("test.txt"))));

        runTest("Проверка недостаточного количества подходящих бригад",
                passed, () ->
                        expectThrows(IllegalArgumentException.class,
                                () -> make(sampleBrigades(), 4,
                                        Path.of("test.txt"))));

        runTest("Исходный список не изменяется", passed, () -> {
            List<Brigade> list = sampleBrigades();
            int originalSize = list.size();
            Path file = Files.createTempFile("shift-plan-", ".txt");
            try {
                make(list, 2, file);
                check(list.size() == originalSize,
                        "Исходный список был изменён");
            } finally {
                Files.deleteIfExists(file);
            }
        });

        runTest("Отклонение пустой фамилии", passed, () ->
                expectThrows(IllegalArgumentException.class,
                        () -> new Brigade("   ", 5.0, true)));

        System.out.println();
        System.out.println("Результат самопроверки: " + passed[0] + "/7 успешно.");
    }

    private static List<Brigade> sampleBrigades() {
        List<Brigade> list = new ArrayList<>();
        list.add(new Brigade("Иванов", 11.0, true)); // превышен лимит часов
        list.add(new Brigade("Петров", 0.0, true));
        list.add(new Brigade("Сидоров", 4.5, false)); // нет допуска
        list.add(new Brigade("Козлов", 8.0, true));
        return list;
    }

    private static void runTest(String name, int[] passed, TestAction action) {
        try {
            action.run();
            passed[0]++;
            System.out.println("[OK] " + name);
        } catch (Throwable error) {
            System.out.println("[FAIL] " + name + " — " + error.getMessage());
            throw new AssertionError("Самопроверка не пройдена: " + name, error);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void expectThrows(
            Class<? extends Throwable> expected, TestAction action) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (expected.isInstance(actual)) {
                return;
            }
            throw new AssertionError(
                    "Ожидалось " + expected.getSimpleName()
                            + ", но получено " + actual.getClass().getSimpleName(),
                    actual);
        }
        throw new AssertionError(
                "Ожидалось исключение " + expected.getSimpleName());
    }

    @FunctionalInterface
    private interface TestAction {
        void run() throws Exception;
    }
}

/**
 * Модель локомотивной бригады.
 * Поля закрыты от прямого изменения и проверяются при создании объекта.
 */
class Brigade {
    private final String lastName;
    private final double hoursPerShift;
    private final boolean admitted;

    Brigade(String lastName, double hoursPerShift, boolean admitted) {
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException(
                    "Фамилия бригады не должна быть пустой");
        }
        if (!Double.isFinite(hoursPerShift) || hoursPerShift < 0) {
            throw new IllegalArgumentException(
                    "Количество часов должно быть конечным неотрицательным числом");
        }

        this.lastName = lastName.trim();
        this.hoursPerShift = hoursPerShift;
        this.admitted = admitted;
    }

    String getLastName() {
        return lastName;
    }

    boolean isEligible() {
        return hoursPerShift <= 10.0 && admitted;
    }
}
