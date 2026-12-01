import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class SjfScheduler {

    public static class CpuProcess {
        public final String id;
        public final int arrivalTime;
        public final int burstTime;

        public CpuProcess(String id, int arrivalTime, int burstTime) {
            this.id = id;
            this.arrivalTime = arrivalTime;
            this.burstTime = burstTime;
        }
    }

    public static class Segment {
        public final String processId; // null means the CPU is idle
        public final int start;
        public final int end;

        public Segment(String processId, int start, int end) {
            this.processId = processId;
            this.start = start;
            this.end = end;
        }
    }

    public static class Metric {
        public final String processId;
        public final int startTime;
        public final int completionTime;
        public final int waitingTime;
        public final int turnaroundTime;

        public Metric(
                String processId,
                int startTime,
                int completionTime,
                int waitingTime,
                int turnaroundTime
        ) {
            this.processId = processId;
            this.startTime = startTime;
            this.completionTime = completionTime;
            this.waitingTime = waitingTime;
            this.turnaroundTime = turnaroundTime;
        }
    }

    public static class Result {
        public final List<Segment> gantt;
        public final List<Metric> metrics;
        public final double averageWaitingTime;
        public final double averageTurnaroundTime;

        public Result(
                List<Segment> gantt,
                List<Metric> metrics,
                double averageWaitingTime,
                double averageTurnaroundTime
        ) {
            this.gantt = gantt;
            this.metrics = metrics;
            this.averageWaitingTime = averageWaitingTime;
            this.averageTurnaroundTime = averageTurnaroundTime;
        }
    }

    private static class PendingProcess {
        CpuProcess process;
        int order;

        PendingProcess(CpuProcess process, int order) {
            this.process = process;
            this.order = order;
        }
    }

    public static Result runSjf(List<CpuProcess> processes) {
        List<PendingProcess> pending = new ArrayList<>();

        for (int i = 0; i < processes.size(); i++) {
            CpuProcess process = processes.get(i);

            if (process.arrivalTime < 0) {
                throw new IllegalArgumentException(
                        "Arrival time cannot be negative for " + process.id
                );
            }

            if (process.burstTime <= 0) {
                throw new IllegalArgumentException(
                        "Burst time must be positive for " + process.id
                );
            }

            pending.add(new PendingProcess(process, i));
        }

        List<Segment> gantt = new ArrayList<>();
        List<Metric> metrics = new ArrayList<>();
        int currentTime = 0;

        // Tie-break by earlier arrival, then original input order.
        Comparator<PendingProcess> byArrival =
                Comparator.comparingInt(
                        (PendingProcess item) -> item.process.arrivalTime
                ).thenComparingInt(item -> item.order);

        // Choose the shortest burst among processes that have arrived.
        Comparator<PendingProcess> byShortestJob =
                Comparator.comparingInt(
                        (PendingProcess item) -> item.process.burstTime
                ).thenComparing(byArrival);

        while (!pending.isEmpty()) {
            List<PendingProcess> ready = new ArrayList<>();

            for (PendingProcess item : pending) {
                if (item.process.arrivalTime <= currentTime) {
                    ready.add(item);
                }
            }

            if (ready.isEmpty()) {
                // Nothing is ready, so record idle time until the next arrival.
                PendingProcess nextProcess =
                        Collections.min(pending, byArrival);

                if (nextProcess.process.arrivalTime > currentTime) {
                    gantt.add(new Segment(
                            null,
                            currentTime,
                            nextProcess.process.arrivalTime
                    ));
                }

                currentTime = nextProcess.process.arrivalTime;
                continue;
            }

            ready.sort(byShortestJob);
            PendingProcess selected = ready.get(0);
            CpuProcess process = selected.process;

            int startTime = currentTime;
            int completionTime = startTime + process.burstTime;
            int waitingTime = startTime - process.arrivalTime;
            int turnaroundTime = completionTime - process.arrivalTime;

            gantt.add(new Segment(process.id, startTime, completionTime));

            metrics.add(new Metric(
                    process.id,
                    startTime,
                    completionTime,
                    waitingTime,
                    turnaroundTime
            ));

            currentTime = completionTime;
            pending.remove(selected);
        }

        int totalWaitingTime = 0;
        int totalTurnaroundTime = 0;

        for (Metric metric : metrics) {
            totalWaitingTime += metric.waitingTime;
            totalTurnaroundTime += metric.turnaroundTime;
        }

        double averageWaitingTime = metrics.isEmpty()
                ? 0.0
                : (double) totalWaitingTime / metrics.size();

        double averageTurnaroundTime = metrics.isEmpty()
                ? 0.0
                : (double) totalTurnaroundTime / metrics.size();

        return new Result(
                gantt,
                metrics,
                averageWaitingTime,
                averageTurnaroundTime
        );
    }

    public static void main(String[] args) {
        List<CpuProcess> processes = Arrays.asList(
                new CpuProcess("J1", 0, 8),
                new CpuProcess("J2", 1, 2),
                new CpuProcess("J3", 2, 5),
                new CpuProcess("J4", 3, 4)
        );

        Result result = runSjf(processes);

        System.out.print("Gantt chart: ");
        if (!result.gantt.isEmpty()) {
            System.out.print(result.gantt.get(0).start);

            for (Segment segment : result.gantt) {
                String label = segment.processId == null
                        ? "IDLE"
                        : segment.processId;

                System.out.print(" | " + label + " | " + segment.end);
            }
        }
        System.out.println();

        for (Metric metric : result.metrics) {
            System.out.println(
                    metric.processId
                    + ": waiting=" + metric.waitingTime
                    + ", turnaround=" + metric.turnaroundTime
            );
        }

        System.out.println(
                "Average waiting time: " + result.averageWaitingTime
        );
        System.out.println(
                "Average turnaround time: " + result.averageTurnaroundTime
        );
    }
}
