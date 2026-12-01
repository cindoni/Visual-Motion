# Warehouse Packaging Station Scheduling Simulator

Java Operating Systems Group Project

Team members: Sidney, Sarai, Jeremy, and Jonathan

## Warehouse scheduling problem

A warehouse has one packing station and receives packages at different times. Packages vary in how long they take to pack and how urgently they need to ship. The warehouse needs a way to decide which package to handle next and to measure the trade-off between shorter average delays and faster service for urgent shipments.

The simulator treats the station as a single CPU. Package arrival is process arrival, packing duration is CPU burst, and waiting packages form the ready queue. Shipping classes are Overnight/Urgent (1), Express (2), and Standard (3). Each simulation tick is a unit of modeled time. The workload is a hypothetical example, and each policy receives the same inputs.

## Scheduling policies

| Policy | Dispatch rule |
| --- | --- |
| FCFS | Run packages to completion in arrival order. |
| SJF | At each dispatch, run the shortest burst among packages that have arrived. |
| Priority | At each dispatch, run the available package with the lowest priority number. |
| Round Robin | Run the head of the FIFO ready queue for at most two ticks and return it to the tail if it still needs time. Arrivals at the slice boundary join before the expired package. |

SJF and Priority are non-preemptive. For equal burst or priority, the earlier arrival wins, and simultaneous ties retain input order. SJF assumes the packing duration can be estimated before dispatch. Round Robin models work that can be paused and resumed without a setup cost.

The application adapts the existing FCFS and Priority implementations and the SJF and Round Robin logic in V3 to one package model. Each result includes a timeline of slices and one timing record per package. A package can appear in several slices, so its first start and final completion are calculated from separate endpoints.

## Workload

| Package | Arrival | Burst | Shipping priority |
| --- | ---: | ---: | --- |
| P1 | 1 | 5 | 3 Standard |
| P2 | 2 | 3 | 2 Express |
| P3 | 3 | 1 | 3 Standard |
| P4 | 4 | 2 | 1 Overnight/Urgent |
| P5 | 15 | 2 | 3 Standard |

P4 is the urgent shipment. P5 arrives after the first batch has finished, so the example also checks that the station records an idle gap.

## Gantt charts

Each label between two times shows what the station does during that interval.

```text
FCFS      0 | IDLE | 1 | P1 | 6 | P2 | 9 | P3 | 10 | P4 | 12 | IDLE | 15 | P5 | 17
SJF       0 | IDLE | 1 | P1 | 6 | P3 | 7 | P4 |  9 | P2 | 12 | IDLE | 15 | P5 | 17
Priority  0 | IDLE | 1 | P1 | 6 | P4 | 8 | P2 | 11 | P3 | 12 | IDLE | 15 | P5 | 17
RR        0 | IDLE | 1 | P1 | 3 | P2 | 5 | P3 | 6 | P1 | 8 | P4 | 10 | P2 | 11 | P1 | 12 | IDLE | 15 | P5 | 17
```

## Timing calculations

Turnaround is final completion minus arrival. Waiting is turnaround minus the original burst. In Round Robin, waiting includes time spent back in the ready queue between slices.

For example, Round Robin runs P1 during ticks 1–3, 6–8, and 11–12. It first starts at tick 1, receives five ticks of packing in total, and finishes at tick 12. Its turnaround is `12 − 1 = 11` ticks, and its waiting time is `11 − 5 = 6` ticks. The launcher prints first start, final completion, waiting, and turnaround for every package under each policy.

## Results and warehouse recommendation

| Policy | Average waiting | Average turnaround | P4 start | P4 completion | P4 waiting |
| --- | ---: | ---: | ---: | ---: | ---: |
| FCFS | 3.20 | 5.80 | 10 | 12 | 6 |
| SJF | 2.60 | 5.20 | 7 | 9 | 3 |
| Priority | 3.20 | 5.80 | 6 | 8 | 2 |
| Round Robin | 3.60 | 6.20 | 8 | 10 | 4 |

All values are in ticks. SJF gave the lowest average wait and turnaround on this workload by finishing short packages before longer waiting ones. Priority finished P4 four ticks earlier than FCFS at the same overall average wait, while P3 waited longer. Round Robin gave P2 its first service at tick 3, earlier than in the other runs, but its repeated slices led to the highest average waiting time on this workload.

For a station focused on urgent shipping cutoffs, Priority is the best fit in this example. SJF is a better fit when average package delay drives the decision and packing durations are predictable. The comparison covers one workload on one station. It assumes full availability, no interruptions other than scheduled Round Robin preemption, and zero switching cost.

## Validation and reproduction

The Java 17 Maven build passed 32 test cases, including 13 integration cases. Tests check the expected timelines and averages for all four policies, initial and later idle gaps, simultaneous arrivals, input ordering, empty workloads, invalid input and quantum, and preservation of each package's total burst across all its slices.

```sh
mvn clean package
java -cp target/classes edu.team.cpuscheduler.Main
```

The default launch reproduces the results and prints the full per-package timing tables.
