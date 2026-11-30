package edu.team.cpuscheduler.model;

/** A package waiting for one packaging station. Times are integer simulation ticks. */
public record WarehousePackage(int id, int arrivalTime, int burstTime, int priority) {
    public WarehousePackage {
        if (id <= 0 || arrivalTime < 0 || burstTime <= 0 || priority < 1 || priority > 3) {
            throw new IllegalArgumentException(
                    "Package ID and burst must be positive, arrival nonnegative, and priority 1 through 3");
        }
    }

    public Process asProcess() {
        return new Process("P" + id, arrivalTime, burstTime);
    }
}
