package edu.team.cpuscheduler;

import edu.team.cpuscheduler.algorithms.WarehouseScheduler;
import edu.team.cpuscheduler.algorithms.WarehouseScheduler.Algorithm;
import edu.team.cpuscheduler.algorithms.WarehouseScheduler.Result;
import edu.team.cpuscheduler.model.ScheduleResult;
import edu.team.cpuscheduler.model.WarehousePackage;

import java.util.List;
import java.util.Locale;

public final class Main {
    private static final List<WarehousePackage> DEMO = List.of(
            new WarehousePackage(1, 1, 5, 3),
            new WarehousePackage(2, 2, 3, 2),
            new WarehousePackage(3, 3, 1, 3),
            new WarehousePackage(4, 4, 2, 1),
            new WarehousePackage(5, 15, 2, 3));

    private Main() {
    }

    public static void main(String[] args) {
        if (args.length > 2) {
            throw new IllegalArgumentException("Usage: Main [all|fcfs|sjf|priority|rr] [positive quantum]");
        }
        String selection = args.length == 0 ? "ALL" : args[0].toUpperCase(Locale.ROOT);
        Algorithm[] algorithms = selection.equals("ALL")
                ? Algorithm.values() : new Algorithm[]{Algorithm.valueOf(selection)};
        int quantum = args.length == 2 ? Integer.parseInt(args[1]) : 2;
        if (quantum <= 0) {
            throw new IllegalArgumentException("Round Robin quantum must be positive");
        }

        System.out.println("Warehouse Packaging Station Scheduling Simulator");
        System.out.println("Priority 1 = Overnight/Urgent, 2 = Express, 3 = Standard");
        WarehouseScheduler scheduler = new WarehouseScheduler();
        for (Algorithm algorithm : algorithms) {
            printSchedule(algorithm, scheduler.schedule(algorithm, DEMO, quantum), quantum);
        }
    }

    private static void printSchedule(Algorithm algorithm, Result result, int quantum) {
        System.out.printf("%n%s%s%n", algorithm, algorithm == Algorithm.RR ? " (quantum " + quantum + ")" : "");
        StringBuilder gantt = new StringBuilder("Gantt: 0");
        for (WarehouseScheduler.Slice slice : result.timeline()) {
            gantt.append(" | ").append(slice.label()).append(" | ").append(slice.end());
        }
        System.out.println(gantt);
        System.out.printf("%-8s %7s %6s %8s %6s %10s %8s %10s%n",
                "Package", "Arrival", "Burst", "Priority", "Start", "Completion", "Waiting", "Turnaround");
        for (int i = 0; i < DEMO.size(); i++) {
            WarehousePackage pack = DEMO.get(i);
            ScheduleResult metrics = result.packages().get(i);
            System.out.printf("%-8s %7d %6d %8d %6d %10d %8d %10d%n",
                    metrics.process().id(), pack.arrivalTime(), pack.burstTime(), pack.priority(),
                    metrics.startTime(), metrics.completionTime(), metrics.waitingTime(), metrics.turnaroundTime());
        }
        System.out.printf(Locale.ROOT, "Average waiting: %.2f ticks%nAverage turnaround: %.2f ticks%n",
                result.averageWaiting(), result.averageTurnaround());
    }
}
