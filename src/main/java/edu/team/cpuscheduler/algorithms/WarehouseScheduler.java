package edu.team.cpuscheduler.algorithms;

import edu.team.cpuscheduler.algorithmsV3.ProcessingUnit;
import edu.team.cpuscheduler.model.Process;
import edu.team.cpuscheduler.model.ScheduleResult;
import edu.team.cpuscheduler.model.WarehousePackage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Runs any of the four policies on the same single-station workload. */
public final class WarehouseScheduler {
    public enum Algorithm { FCFS, SJF, PRIORITY, RR }

    /** A half-open interval. Package ID zero denotes an idle station. */
    public record Slice(int packageId, int start, int end) {
        public String label() {
            return packageId == 0 ? "IDLE" : "P" + packageId;
        }
    }

    public record Result(List<Slice> timeline, List<ScheduleResult> packages) {
        public Result {
            timeline = List.copyOf(timeline);
            packages = List.copyOf(packages);
        }

        public double averageWaiting() {
            return packages.stream().mapToInt(ScheduleResult::waitingTime).average().orElse(0);
        }

        public double averageTurnaround() {
            return packages.stream().mapToInt(ScheduleResult::turnaroundTime).average().orElse(0);
        }
    }

    public Result schedule(Algorithm algorithm, List<WarehousePackage> packages, int quantum) {
        Map<String, Integer> ids = new HashMap<>();
        for (WarehousePackage pack : packages) {
            if (ids.putIfAbsent(pack.asProcess().id(), pack.id()) != null) {
                throw new IllegalArgumentException("Duplicate package ID P" + pack.id());
            }
        }
        List<Slice> timeline = switch (algorithm) {
            case FCFS -> fcfsSlices(packages, ids);
            case PRIORITY -> prioritySlices(packages);
            case SJF, RR -> v3Slices(algorithm, packages, quantum);
        };

        Map<Integer, Integer> firstStarts = new HashMap<>();
        Map<Integer, Integer> completions = new HashMap<>();
        for (Slice slice : timeline) {
            if (slice.packageId() != 0) {
                firstStarts.putIfAbsent(slice.packageId(), slice.start());
                completions.put(slice.packageId(), slice.end());
            }
        }
        List<ScheduleResult> metrics = packages.stream()
                .map(pack -> new ScheduleResult(pack.asProcess(), firstStarts.get(pack.id()), completions.get(pack.id())))
                .toList();
        return new Result(timeline, metrics);
    }

    private List<Slice> fcfsSlices(List<WarehousePackage> packages, Map<String, Integer> ids) {
        List<Process> input = packages.stream().map(WarehousePackage::asProcess).toList();
        List<Slice> timeline = new ArrayList<>();
        int clock = 0;
        for (ScheduleResult result : new FcfsScheduler().schedule(input)) {
            if (clock < result.startTime()) {
                timeline.add(new Slice(0, clock, result.startTime()));
            }
            timeline.add(new Slice(ids.get(result.process().id()), result.startTime(), result.completionTime()));
            clock = result.completionTime();
        }
        return timeline;
    }

    private List<Slice> prioritySlices(List<WarehousePackage> packages) {
        PriorityScheduling.Process[] input = packages.stream()
                .map(pack -> new PriorityScheduling.Process(
                        pack.id(), pack.arrivalTime(), pack.burstTime(), pack.priority()))
                .toArray(PriorityScheduling.Process[]::new);
        return PriorityScheduling.schedule(input).stream()
                .map(entry -> new Slice(entry.pid, entry.startTime, entry.endTime))
                .toList();
    }

    private List<Slice> v3Slices(Algorithm algorithm, List<WarehousePackage> packages, int quantum) {
        ProcessingUnit.Package[] input = packages.stream()
                .sorted(Comparator.comparingInt(WarehousePackage::arrivalTime))
                .map(pack -> new ProcessingUnit.Package(
                        pack.id(), pack.arrivalTime(), pack.burstTime(), pack.priority()))
                .toArray(ProcessingUnit.Package[]::new);
        Map<String, Boolean> options = Map.of(
                "FCFS", false, "SJF", algorithm == Algorithm.SJF, "PR", false, "RR", algorithm == Algorithm.RR);
        return new ProcessingUnit(0, 0, input.length, quantum, options).schedule(input).stream()
                .map(entry -> new Slice(Math.max(0, entry.packageId()), tick(entry.start()), tick(entry.end())))
                .toList();
    }

    private int tick(double time) {
        int ticks = (int) time;
        if (ticks != time) {
            throw new ArithmeticException("Schedule time is outside the integer tick range");
        }
        return ticks;
    }
}
