# Warehouse Packaging Station Scheduling Simulator

This Java operating systems project models one warehouse packaging station as a CPU and incoming packages as processes. Run FCFS, non-preemptive SJF, non-preemptive Priority, and Round Robin on the same five-package workload. Each run prints a Gantt chart, per-package timing, and both averages.

## Build and run

Use JDK 17 or newer. Run the commands from the repository root, where `pom.xml` and `run.cmd` are located.

### Windows CMD

```cmd
run.cmd
```

The script compiles the launcher and the Java classes it depends on, then runs the demo. It uses the JDK directly, so Maven is optional for this command. Use `run.cmd rr 2` to select Round Robin with a two-tick quantum.

If `javac Main.java` reports that the `edu.team.cpuscheduler` packages do not exist, use the script or the Maven build below. Both tell the compiler where to find the rest of the source files.

### Maven on any platform

Use Maven 3.8 or newer to build the project and run its tests.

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

The active simulator lives in [`src/`](src/). [Supporting materials](supporting-materials/legacy/) contain older versions and standalone examples. Maven builds the sources under `src/main/java`.

## Project report

[Read the final project report](FINAL_REPORT.md) for the warehouse example, input data, Gantt timelines, comparison, and validation.

## Additional demo charts

These two examples show ten-package runs at the Interior packaging station. Both timelines are measured in seconds.

- [Interior station with a longer timeline](docs/gantt/interior-station-long-timeline.png)
- [Interior station with a shorter timeline](docs/gantt/interior-station-short-timeline.png)

## Implementation Credits

These credits describe the work included in this version of the simulator.

| Contribution | Credit | Git history |
| --- | --- | --- |
| FCFS scheduler, original process and result models, waiting and turnaround calculations, and FCFS tests | Sidney Pham (`cindoni`) | [FCFS implementation](https://github.com/cindoni/Visual-Motion/commit/feea37c) |
| Original standalone SJF scheduler | Jeremy | [Original SJF upload](supporting-materials/legacy/SJF) |
| SJF selection logic used by the final simulator | Jonathan (`Jman181`) | [V3 upload](https://github.com/cindoni/Visual-Motion/commit/82831b7) |
| Original standalone Priority scheduler | Sarai (`Saraitr`) | [Original Priority upload](https://github.com/cindoni/Visual-Motion/commit/a0b0747) |
| Original Round Robin simulator and V3 implementation | Jonathan (`Jman181`) | [Initial simulator](https://github.com/cindoni/Visual-Motion/commit/3fe5cfd), [V3 upload](https://github.com/cindoni/Visual-Motion/commit/82831b7) |
| Priority source relocation and packaging | Sidney Pham | [Priority source move](https://github.com/cindoni/Visual-Motion/commit/3a7276d) |
| Java 17 Round Robin repair, timing and Gantt fixes, and Round Robin tests | Sidney Pham | [Round Robin repair](https://github.com/cindoni/Visual-Motion/commit/4e542fc) |
| Four-policy integration, shared workload and metrics, command-line demo, Gantt output, integration tests, and final report preparation | Sidney Pham | [Final integration](https://github.com/cindoni/Visual-Motion/commit/a596246) |
