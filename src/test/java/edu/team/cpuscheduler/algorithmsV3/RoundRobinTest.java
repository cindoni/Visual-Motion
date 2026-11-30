package edu.team.cpuscheduler.algorithmsV3;

import edu.team.cpuscheduler.algorithmsV3.ProcessingUnit.GanttEntry;
import edu.team.cpuscheduler.algorithmsV3.ProcessingUnit.Package;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoundRobinTest {
    @Test
    void tracksEverySliceAndAllMetricsAcrossMultipleRounds() {
        Package p1 = new Package(1, 0, 5, 3);
        Package p2 = new Package(2, 1, 3, 2);
        Package p3 = new Package(3, 2, 1, 1);
        Package[] input = {p3, p1, p2};
        ProcessingUnit station = station(2);

        assertEquals(List.of(
                new Slice(1, 0, 2), new Slice(2, 2, 4), new Slice(3, 4, 5),
                new Slice(1, 5, 7), new Slice(2, 7, 8), new Slice(1, 8, 9)
        ), slices(station.schedule(input)));
        assertArrayEquals(new Package[]{p3, p1, p2}, input);
        assertMetrics(p1, 0, 9, 4, 9);
        assertMetrics(p2, 2, 8, 4, 7);
        assertMetrics(p3, 4, 5, 2, 3);

        String report = captureOutput(() -> station.packageProcessingSetUp(input));
        assertTrue(report.contains("=== Gantt Chart ==="));
        assertTrue(report.contains("| P1 | P2 | P3 | P1 | P2 | P1 |"));
        assertTrue(report.contains("Average Waiting Time   : 3.33"));
        assertTrue(report.contains("Average Turnaround Time: 6.33"));
    }

    @Test
    void keepsInputOrderForSameArrivalAndHandlesShortAndExactBursts() {
        Package first = new Package(9, 0, 1, 3);
        Package second = new Package(4, 0, 2, 1);
        Package third = new Package(2, 0, 3, 2);
        ProcessingUnit station = new ProcessingUnit(0, 0, 3, 2, Map.of("FCFS", true, "RR", true));

        assertEquals(List.of(
                new Slice(9, 0, 1), new Slice(4, 1, 3),
                new Slice(2, 3, 5), new Slice(2, 5, 6)
        ), slices(station.schedule(new Package[]{first, second, third})));
        assertMetrics(first, 0, 1, 0, 1);
        assertMetrics(second, 1, 3, 1, 3);
        assertMetrics(third, 3, 6, 3, 6);
    }

    @Test
    void jumpsToFractionalArrivalAndPreservesSinglePackagesFirstStart() {
        Package pack = new Package(1, 0.25, 2.5, 1);
        assertEquals(List.of(new Slice(-1, 0, 0.25), new Slice(1, 0.25, 2.25),
                new Slice(1, 2.25, 2.75)), slices(station(2).schedule(new Package[]{pack})));
        assertMetrics(pack, 0.25, 2.75, 0, 2.5);
    }

    @Test
    void recordsIdleTimeBetweenPackages() {
        Package[] input = {new Package(1, 0, 1, 1), new Package(2, 4, 1, 1)};
        assertEquals(List.of(new Slice(1, 0, 1), new Slice(-1, 1, 4),
                new Slice(2, 4, 5)), slices(station(2).schedule(input)));
    }

    @Test
    void supportsEmptyInput() {
        ProcessingUnit station = station(2);
        Package[] input = {};
        assertTrue(station.schedule(input).isEmpty());
        assertEquals("", captureOutput(() -> station.packageProcessingSetUp(input)));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -2, Double.NaN, Double.POSITIVE_INFINITY})
    void rejectsInvalidQuantum(double quantum) {
        Package[] input = {new Package(1, 0, 1, 1)};
        assertThrows(IllegalArgumentException.class, () -> station(quantum).schedule(input));
    }

    @Test
    void retainsTheBaseSelectionAndQuantumWhenMenuChoicesChange() {
        double[] settings = new double[5];
        try (Scanner input = new Scanner("1\n4\n2\n2\n3\n4\n")) {
            captureOutput(() -> {
                Main.chooseSchedulingType(input, settings);
                Main.chooseSchedulingType(input, settings);
                assertArrayEquals(new double[]{1, 0, 0, 1, 2}, settings);
                Main.chooseSchedulingType(input, settings);
                assertArrayEquals(new double[]{0, 1, 0, 1, 2}, settings);
                Main.chooseSchedulingType(input, settings);
                assertArrayEquals(new double[]{0, 0, 1, 1, 2}, settings);
                Main.chooseSchedulingType(input, settings);
                assertArrayEquals(new double[]{0, 0, 1, 0, 0}, settings);
            });
        }
    }

    @Test
    void appliesSjfOrPriorityToSimultaneousArrivals() {
        Package longUrgent = new Package(1, 0, 3, 1);
        Package shortStandard = new Package(2, 0, 1, 3);
        Package[] input = {longUrgent, shortStandard};
        ProcessingUnit sjf = new ProcessingUnit(0, 0, 2, 2, Map.of("RR", true, "SJF", true));
        ProcessingUnit priority = new ProcessingUnit(0, 0, 2, 2, Map.of("RR", true, "PR", true));
        assertEquals(List.of(new Slice(2, 0, 1), new Slice(1, 1, 3), new Slice(1, 3, 4)),
                slices(sjf.schedule(input)));
        assertEquals(List.of(new Slice(1, 0, 2), new Slice(2, 2, 3), new Slice(1, 3, 4)),
                slices(priority.schedule(input)));
    }

    @Test
    void passesCompletedPackagesForwardAndKeepsTheStationsClocks() {
        ProcessingUnit first = station(2);
        ProcessingUnit second = new ProcessingUnit(0, 1, 3, 2, Map.of("RR", true));
        first.setNextMainProcessingUnit(second);
        Package original = new Package(1, 0, 3, 1);
        Package next = new Package(2, 1, 1, 1);

        String report = captureOutput(() -> {
            first.packageProcessingSetUp(new Package[]{original});
            first.packageProcessingSetUp(new Package[]{next});
        });
        assertMetrics(original, 0, 3, 0, 3);
        assertMetrics(next, 3, 4, 2, 3);
        assertEquals(4, report.split("=== Gantt Chart ===", -1).length - 1);
        assertTrue(report.contains("|6.0 |7.0"));
    }

    private static ProcessingUnit station(double quantum) {
        return new ProcessingUnit(0, 0, 3, quantum, Map.of("RR", true));
    }

    private static List<Slice> slices(List<GanttEntry> gantt) {
        return gantt.stream().map(entry -> new Slice(entry.pid, entry.startTime, entry.endTime)).toList();
    }

    private static void assertMetrics(Package pack, double start, double completion, double waiting,
                                      double turnaround) {
        assertEquals(start, pack.startTime);
        assertEquals(completion, pack.completionTime);
        assertEquals(waiting, pack.waitingTime);
        assertEquals(turnaround, pack.turnaroundTime);
    }

    private static String captureOutput(Runnable action) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try (PrintStream captured = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            action.run();
        } finally {
            System.setOut(previous);
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private record Slice(int pid, double start, double end) {}
}
