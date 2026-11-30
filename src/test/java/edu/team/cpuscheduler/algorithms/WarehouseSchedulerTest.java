package edu.team.cpuscheduler.algorithms;

import edu.team.cpuscheduler.algorithms.WarehouseScheduler.Algorithm;
import edu.team.cpuscheduler.algorithms.WarehouseScheduler.Result;
import edu.team.cpuscheduler.algorithms.WarehouseScheduler.Slice;
import edu.team.cpuscheduler.model.ScheduleResult;
import edu.team.cpuscheduler.model.WarehousePackage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WarehouseSchedulerTest {
    private static final List<WarehousePackage> WORKLOAD = List.of(
            new WarehousePackage(1, 1, 5, 3),
            new WarehousePackage(2, 2, 3, 2),
            new WarehousePackage(3, 3, 1, 3),
            new WarehousePackage(4, 4, 2, 1),
            new WarehousePackage(5, 15, 2, 3));

    private final WarehouseScheduler scheduler = new WarehouseScheduler();

    @Test
    void fcfsUsesArrivalOrderEvenWithUnsortedInput() {
        List<WarehousePackage> unsorted = List.of(
                WORKLOAD.get(4), WORKLOAD.get(1), WORKLOAD.get(0), WORKLOAD.get(3), WORKLOAD.get(2));
        Result result = scheduler.schedule(Algorithm.FCFS, unsorted, 2);
        assertEquals(List.of(new Slice(0, 0, 1), new Slice(1, 1, 6), new Slice(2, 6, 9),
                new Slice(3, 9, 10), new Slice(4, 10, 12), new Slice(0, 12, 15), new Slice(5, 15, 17)),
                result.timeline());
        assertAverages(result, 3.2, 5.8);
    }

    @Test
    void sjfChoosesTheShortestAvailablePackage() {
        Result result = scheduler.schedule(Algorithm.SJF, WORKLOAD, 2);
        assertEquals(List.of(new Slice(0, 0, 1), new Slice(1, 1, 6), new Slice(3, 6, 7),
                new Slice(4, 7, 9), new Slice(2, 9, 12), new Slice(0, 12, 15), new Slice(5, 15, 17)),
                result.timeline());
        assertAverages(result, 2.6, 5.2);
    }

    @Test
    void priorityPromotesOvernightAheadOfEarlierWaitingPackages() {
        Result result = scheduler.schedule(Algorithm.PRIORITY, WORKLOAD, 2);
        assertEquals(List.of(new Slice(0, 0, 1), new Slice(1, 1, 6), new Slice(4, 6, 8),
                new Slice(2, 8, 11), new Slice(3, 11, 12), new Slice(0, 12, 15), new Slice(5, 15, 17)),
                result.timeline());
        assertAverages(result, 3.2, 5.8);
    }

    @Test
    void roundRobinRetainsFirstStartAndFinalCompletionAcrossSlices() {
        Result result = scheduler.schedule(Algorithm.RR, WORKLOAD, 2);
        assertEquals(List.of(new Slice(0, 0, 1), new Slice(1, 1, 3), new Slice(2, 3, 5),
                new Slice(3, 5, 6), new Slice(1, 6, 8), new Slice(4, 8, 10), new Slice(2, 10, 11),
                new Slice(1, 11, 12), new Slice(0, 12, 15), new Slice(5, 15, 17)), result.timeline());
        ScheduleResult p1 = result.packages().get(0);
        assertEquals(1, p1.startTime());
        assertEquals(12, p1.completionTime());
        assertEquals(6, p1.waitingTime());
        assertEquals(11, p1.turnaroundTime());
        assertAverages(result, 3.6, 6.2);
    }

    @ParameterizedTest
    @EnumSource(Algorithm.class)
    void everyPolicyAccountsForTheFullBurstAndNeverExecutesBeforeArrival(Algorithm algorithm) {
        Result result = scheduler.schedule(algorithm, WORKLOAD, 2);
        assertEquals(0, result.timeline().get(0).start());
        for (int i = 1; i < result.timeline().size(); i++) {
            assertEquals(result.timeline().get(i - 1).end(), result.timeline().get(i).start());
        }
        for (WarehousePackage pack : WORKLOAD) {
            List<Slice> slices = result.timeline().stream()
                    .filter(slice -> slice.packageId() == pack.id())
                    .toList();
            assertTrue(slices.get(0).start() >= pack.arrivalTime());
            assertTrue(slices.stream().allMatch(slice -> slice.end() > slice.start()));
            assertEquals(pack.burstTime(), slices.stream().mapToInt(slice -> slice.end() - slice.start()).sum());
        }
    }

    @ParameterizedTest
    @EnumSource(Algorithm.class)
    void emptyAndEqualArrivalWorkloadsHaveDefinedResults(Algorithm algorithm) {
        Result empty = scheduler.schedule(algorithm, List.of(), 2);
        assertTrue(empty.timeline().isEmpty());
        assertTrue(empty.packages().isEmpty());
        assertAverages(empty, 0, 0);

        List<WarehousePackage> tied = List.of(
                new WarehousePackage(9, 3, 1, 2), new WarehousePackage(2, 3, 1, 2));
        assertEquals(List.of(new Slice(0, 0, 3), new Slice(9, 3, 4), new Slice(2, 4, 5)),
                scheduler.schedule(algorithm, tied, 2).timeline());
    }

    @Test
    void rejectsInvalidWorkloadsAndQuantum() {
        assertThrows(IllegalArgumentException.class, () -> new WarehousePackage(1, 0, 1, 4));
        assertThrows(IllegalArgumentException.class, () -> new WarehousePackage(1, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new WarehousePackage(1, 0, 0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> scheduler.schedule(Algorithm.FCFS, List.of(WORKLOAD.get(0), WORKLOAD.get(0)), 2));
        assertThrows(IllegalArgumentException.class, () -> scheduler.schedule(Algorithm.RR, WORKLOAD, 0));
    }

    private static void assertAverages(Result result, double waiting, double turnaround) {
        assertEquals(waiting, result.averageWaiting(), 0.000001);
        assertEquals(turnaround, result.averageTurnaround(), 0.000001);
    }
}
