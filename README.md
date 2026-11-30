# Warehouse Packaging Station Scheduling Simulator

This Java operating systems project models one warehouse packaging station as a CPU and incoming packages as processes. Run FCFS, non-preemptive SJF, non-preemptive Priority, and Round Robin on the same five-package workload. Each run prints a Gantt chart, per-package timing, and both averages.

## Build and run

Use JDK 17 or newer and Maven 3.8 or newer. Run these commands from the repository root.

```sh
mvn clean package
java -cp target/classes edu.team.cpuscheduler.Main
```

With no arguments, the launcher runs all four policies. Pass `fcfs`, `sjf`, `priority`, or `rr` to run one policy. The optional second argument is a positive integer quantum. The default is two ticks.

```sh
java -cp target/classes edu.team.cpuscheduler.Main rr 2
mvn test
```

The CLI uses a fixed workload so results can be reproduced. To use a different workload in Java, pass a list of `WarehousePackage` records to `WarehouseScheduler.schedule`. Each package has a unique positive ID, a nonnegative arrival tick, a positive burst, and a shipping priority of 1 (Overnight/Urgent), 2 (Express), or 3 (Standard).

## Project report

[Read the final project report](FINAL_REPORT.md) for the warehouse example, input data, Gantt timelines, comparison, and validation.

## Team

| Member | Assigned policy |
| --- | --- |
| Sidney | First-Come, First-Served |
| Jeremy | Shortest Job First |
| Sarai | Priority Scheduling |
| Jonathan | Round Robin |
