package edu.team.cpuscheduler.algorithmsV3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;
import java.util.Locale;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;


/*Non-preemptive priority scheduling simulator.
The process with the highest priority process gets the CPU first.
If two processes have equal priority, FCFS is use.
A lower priority number indicates a higher priority
*/

public class ProcessingUnit {

    public int puid; //the ID of this processing unit

    private ProcessingType processingType;

    private ArrayList<ProcessingUnit> nextMainProcessingUnits = new ArrayList<>();

    private ArrayList<ProcessingUnit> supportingProcessingUnits = new ArrayList<>();

    private ArrayList<ProcessingUnit> processingUnitsReceivedFrom = new ArrayList<>();

    private int maxQueueSize;

    private double timeQuantum;

    public double totalStallTime = 0.0;

    private double mostRecentStallTime = 0.0;

    private double mostRecentCompletionTime = 0.0;

    public boolean processing = false;

    private Map<String, Boolean> processingUnitConditions = new HashMap<>();

    private String GanttChartString = "";

    private ArrayList<Package> preemptedPackages = new ArrayList<>();
    private ArrayList<Package> nonPreemptedPackages = new ArrayList<>();

    private enum ProcessingType{
        INPUT, INTERIOR, SUPPORTING, OUTPUT
    }

    public ProcessingUnit(){}

    public ProcessingUnit(int puid, int processingType, int maxQueueSize, double timeQuantum, Map<String, Boolean> processingUnitConditions){
        this.puid = puid;
        this.processingType = ProcessingType.values()[processingType];
        this.maxQueueSize = maxQueueSize;
        this.timeQuantum = timeQuantum;
        this.processingUnitConditions = processingUnitConditions;
        GanttChartString = "%s Processing Unit %d\n\n".formatted(this.processingType.toString(), puid);
        GanttChartString += "---------------------------------------\n";
    }

    public ProcessingType getProcessingType(){ return processingType; }

    public static class Package {
        int pid; // Process ID
        double arrivalTime; // Time when the process arrives
        final double burstTime; // Total CPU time needed to complete the process
        double contemporaryBurstTime;
        int priority; // Priority Level (Lower the number = higher priority)

        // Variables to calculate
        double startTime; // Time when  the process first starts running
        double completionTime = 0.0; // Time when the process finishes execution

        double turnaroundTime; // Total time from arrival to completion (completionTime - arrivalTime)
        double waitingTime; // Total time spent waiting for the CPU (turnaroundTime - burstTime);

        /* Constructor to initialize a new process */
        public Package(int pid, double arrivalTime, double burstTime, int priority) {
            this.pid = pid;
            this.arrivalTime = arrivalTime;
            this.burstTime = burstTime;
            contemporaryBurstTime = burstTime;
            this.priority = priority;
        }

        public void resetBurstTime(){
            contemporaryBurstTime = burstTime;
        }
    }

    /* GanttEntry class tracks the start and end times of
    each process's execution, which helps build the Gantt chart. */
    public static class GanttEntry {
        int pid; // The process id
        double startTime; // Time when the process starts executing
        double endTime; // Time when the process ends execution


        public GanttEntry(int pid, double startTime, double endTime) {
            this.pid = pid;
            this.startTime = startTime;
            this.endTime = endTime;
        }

        public int packageId() { return pid; }
        public double start() { return startTime; }
        public double end() { return endTime; }
    }

    public List<GanttEntry> schedule(Package[] packages) {
        if (roundRobinEnabled()) {
            return scheduleRoundRobin(packages, 0);
        }

        int n = packages.length; // Total number of packages
        boolean[] executionCompleted = new boolean[n]; // Tracks which packages have finished execution
        int completedCount = 0; // Keeps count of packages that have finished execution
        double currentTime = 0; // Current time in the scheduling

        List<GanttEntry> gantt = new ArrayList<>(); // Stores each process's in the Gant chart entry

        ArrayList<Package> packagesAsList = new ArrayList<>(Arrays.asList(packages));

        while (completedCount < n) {

            int index = -1; // Means no process has been selected yet

            if (processingUnitConditions.get("FCFS")) {
                //code here?
                //default

                if (packages[completedCount].arrivalTime <= currentTime) {
                    index = completedCount;
                }

            }else if (processingUnitConditions.get("SJF")){
                //firstly, get all values within the current time
                double shortestJob = Double.MAX_VALUE;

                int arrayListIndex = -1;

                for (int i = 0; i < packagesAsList.size(); i++){

                    if (packagesAsList.get(i).contemporaryBurstTime < shortestJob && packagesAsList.get(i).arrivalTime <= currentTime){
                        shortestJob = packagesAsList.get(i).contemporaryBurstTime;
                        arrayListIndex = i;

                        for (int j = 0; j < packages.length; j++){
                            if (packages[j].pid == packagesAsList.get(i).pid){
                                index = j;
                                break;
                            }
                        }
                    }
                }

                if (arrayListIndex != -1) {
                    packagesAsList.remove(arrayListIndex);
                }

            }else if (processingUnitConditions.get("PR")) {
                double bestPriority = Double.MAX_VALUE;
                double bestArrival = Double.MAX_VALUE;

                //Finds the highest-priority
                for (int i = 0; i < n; i++) {
                    if (!executionCompleted[i] && packages[i].arrivalTime <= currentTime) {
                        boolean isBetter = (packages[i].priority < bestPriority) ||
                                (packages[i].priority == bestPriority && packages[i].arrivalTime < bestArrival);

                        if (isBetter) {
                            bestPriority = packages[i].priority;
                            bestArrival = packages[i].arrivalTime;
                            index = i; //Stores the index of the highest-priority found so far
                        }
                    }
                }

            }
            //Round-Robin is a passive scheduling mechanism, meaning it does not sort the array until after
            // a condition has been met

            //Handles the CPU idle time
            if (index == -1) {
                double nextArrival = Double.POSITIVE_INFINITY;
                for (int i = 0; i < packages.length; i++) {
                    if (!executionCompleted[i] && packages[i].arrivalTime > currentTime) {
                        nextArrival = Math.min(nextArrival, packages[i].arrivalTime);
                    }
                }
                if (!Double.isFinite(nextArrival)) {
                    throw new IllegalStateException("No eligible package for the configured scheduling policy");
                }
                gantt.add(new GanttEntry(-1, currentTime, nextArrival));
                currentTime = nextArrival;
            } else {
                Package p = packages[index];
                p.startTime = currentTime;
                p.completionTime = currentTime + p.contemporaryBurstTime;

                gantt.add(new GanttEntry(p.pid, currentTime, p.completionTime));
                currentTime = p.completionTime;
                executionCompleted[index] = true;
                completedCount++;
            }
        }
        return gantt;
    }

    private boolean roundRobinEnabled() {
        return processingUnitConditions.getOrDefault("RR", false);
    }

    private List<GanttEntry> scheduleRoundRobin(Package[] packages, double currentTime) {
        if (!Double.isFinite(timeQuantum) || timeQuantum <= 0) {
            throw new IllegalArgumentException("Round Robin time quantum must be finite and positive");
        }

        Package[] arrivals = packages.clone();
        for (Package pack : arrivals) {
            if (pack.pid < 0 || !Double.isFinite(pack.arrivalTime) || pack.arrivalTime < 0
                    || !Double.isFinite(pack.burstTime) || pack.burstTime <= 0) {
                throw new IllegalArgumentException(
                        "Round Robin requires nonnegative IDs and arrivals, and finite positive bursts");
            }
        }
        Comparator<Package> arrivalOrder = Comparator.comparingDouble(pack -> pack.arrivalTime);
        // A selected base policy orders simultaneous arrivals, then the ready queue runs FIFO.
        if (processingUnitConditions.getOrDefault("SJF", false)) {
            arrivalOrder = arrivalOrder.thenComparingDouble(pack -> pack.burstTime);
        } else if (processingUnitConditions.getOrDefault("PR", false)) {
            arrivalOrder = arrivalOrder.thenComparingInt(pack -> pack.priority);
        }
        Arrays.sort(arrivals, arrivalOrder);

        List<GanttEntry> gantt = new ArrayList<>();
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        double[] remaining = new double[arrivals.length];
        int nextArrival = 0;
        while (nextArrival < arrivals.length || !ready.isEmpty()) {
            if (ready.isEmpty() && arrivals[nextArrival].arrivalTime > currentTime) {
                double arrivalTime = arrivals[nextArrival].arrivalTime;
                gantt.add(new GanttEntry(-1, currentTime, arrivalTime));
                currentTime = arrivalTime;
            }
            nextArrival = enqueueArrivals(arrivals, nextArrival, currentTime, ready, remaining);

            int index = ready.removeFirst();
            Package pack = arrivals[index];
            if (remaining[index] == pack.burstTime) {
                pack.startTime = currentTime;
            }
            double slice = Math.min(remaining[index], timeQuantum);
            double endTime = currentTime + slice;
            double remainingAfterSlice = remaining[index] - slice;
            if (!Double.isFinite(endTime) || endTime <= currentTime
                    || remainingAfterSlice == remaining[index]) {
                throw new IllegalArgumentException("Round Robin time values exceed simulation precision");
            }
            gantt.add(new GanttEntry(pack.pid, currentTime, endTime));
            currentTime = endTime;
            remaining[index] = remainingAfterSlice;

            // A package arriving exactly at the boundary joins before the expired package.
            nextArrival = enqueueArrivals(arrivals, nextArrival, currentTime, ready, remaining);
            if (remaining[index] > 0) {
                ready.addLast(index);
            } else {
                pack.completionTime = currentTime;
                pack.turnaroundTime = pack.completionTime - pack.arrivalTime;
                pack.waitingTime = pack.turnaroundTime - pack.burstTime;
            }
        }
        return gantt;
    }

    private int enqueueArrivals(Package[] arrivals, int next, double time, ArrayDeque<Integer> ready,
                                double[] remaining) {
        while (next < arrivals.length && arrivals[next].arrivalTime <= time) {
            remaining[next] = arrivals[next].burstTime;
            ready.addLast(next++);
        }
        return next;
    }

    // In non-preemptive the response time is mathematically identical to waiting time
    //Calculates the waiting time for each process
    public void findWaitingTime(Package[] packages) {
        for (Package p : packages) {
            p.waitingTime = p.turnaroundTime - p.contemporaryBurstTime;
        }
    }


    //Calculates the turnaround time for each process
    public void findTurnaroundTime(Package[] packages) {
        for (Package p : packages) {
            p.turnaroundTime = p.completionTime - p.arrivalTime;
        }
    }

    //Calculates the average time for each process
    public void findAverageTime(Package[] packages){
        double totalWT = 0;
        double totalTAT = 0;

        for (Package p: packages){
            totalWT += p.waitingTime;
            totalTAT += p.turnaroundTime;
        }

        if (packages.length == 0) {
            return;
        }
        String averages = String.format(Locale.ROOT,
                "%nAverage Waiting Time   : %.2f%nAverage Turnaround Time: %.2f%n",
                totalWT / packages.length, totalTAT / packages.length);
        System.out.print(averages);
        GanttChartString += averages;
    }

    public void printGanttChart(List<GanttEntry> gantt){
        if (gantt.isEmpty()) {
            return;
        }
        GanttChartString += "\n=== Gantt Chart ===\n";
        System.out.println("\n=== Gantt Chart ===");
        StringBuilder top = new StringBuilder();
        StringBuilder middle = new StringBuilder();
        StringBuilder bottom = new StringBuilder();

        for (GanttEntry e: gantt){
            String label = (e.pid == -1) ? " IDLE " : " P" + e.pid + " ";
            String time = Double.toString(e.startTime);
            int width = Math.max(label.length(), time.length());
            middle.append("|").append(label).append(" ".repeat(width - label.length()));
            top.append("+").append("-".repeat(width));
            bottom.append("|").append(time).append(" ".repeat(width - time.length()));
        }
        top.append("+");
        bottom.append("|").append(gantt.get(gantt.size() - 1).endTime);

        System.out.println(top);
        System.out.println(middle.append("|"));
        System.out.println(top);
        System.out.println(bottom);

        GanttChartString += top.toString() + "\n";
        GanttChartString += middle.toString() + "\n";
        GanttChartString += top.toString() + "\n";
        GanttChartString += bottom.toString() + "\n";
    }
    public void printPackageTable(Package[] packages){

        GanttChartString += "\n=== Process Details ===\n";
        System.out.println("\n=== Process Details ===");

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-5s %-10s %-10s %-10s %-10s %-10s %-10s %-10s%n",
                "PID", "Arrival", "Burst", "Priority", "Start", "Complete", "TAT", "WT"));
        System.out.printf("%-5s %-10s %-10s %-10s %-10s %-10s %-10s %-10s%n",
                "PID", "Arrival", "Burst", "Priority", "Start", "Complete", "TAT", "WT");

        sb.append("-".repeat(75)).append(System.lineSeparator());
        System.out.println("-".repeat(75));

        for (Package p : packages){
            sb.append(String.format("%-5d %-10.2f %-10.2f %-10d %-10.2f %-10.2f %-10.2f %-10.2f%n",
                    p.pid, p.arrivalTime, p.contemporaryBurstTime, p.priority,
                    p.startTime, p.completionTime, p.turnaroundTime, p.waitingTime));

            System.out.printf("%-5d %-10.2f %-10.2f %-10d %-10.2f %-10.2f %-10.2f %-10.2f%n",
                    p.pid, p.arrivalTime, p.contemporaryBurstTime, p.priority,
                    p.startTime, p.completionTime, p.turnaroundTime, p.waitingTime);
        }

        GanttChartString += sb.toString() + "\n";
    }

    public void setNextMainProcessingUnit(ProcessingUnit procUnit){

        if (!nextMainProcessingUnits.contains(procUnit)) {
            nextMainProcessingUnits.add(procUnit);
            procUnit.processingUnitsReceivedFrom.add(this);
        }
    }

    public void setSupportingProcessingUnit(ProcessingUnit procUnit){

        if (!supportingProcessingUnits.contains(procUnit)) {
            supportingProcessingUnits.add(procUnit);
            procUnit.processingUnitsReceivedFrom.add(this);
        }
    }


    public Package[] sortPackages(Package[] packages){
        /*
        Package[] sortedPackages = Arrays.copyOf(packages, packages.length);
        Arrays.sort(sortedPackages, Comparator.comparingDouble(p -> p.completionTime));
        return sortedPackages;
         */

        return Arrays.stream(packages)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingDouble(p -> p.completionTime))
                .toArray(Package[]::new);
    }



    //Run the simulation
    public void packageProcessingSetUp(Package[] packages){
        if (packages.length == 0) {
            return;
        }
        if (roundRobinEnabled()) {
            processing = true;
            try {
                runRoundRobin(packages);
            } finally {
                processing = false;
            }
            return;
        }

        processing = true;

        List<GanttEntry> rawGantt = schedule(packages);

        //need to sort packages in terms which was completed first

        switch(getProcessingType()){
            case INPUT:

                int indexLastChecked = 0;

                //the below should be placed in a loop

                while (indexLastChecked < packages.length) {

                    Package[] queue = new Package[Math.min(maxQueueSize, packages.length - indexLastChecked)];
                    for (int i = 0; i < queue.length; i++) {
                        queue[i] = packages[indexLastChecked + i];
                    }

                    indexLastChecked += queue.length;

                    queue = sortPackages(queue);

                    processPackages(queue, rawGantt);

                    /* A way to track stall time for input nodes
                    double localMostRecentCompletionTime = 0.0;

                    for (Package pack : queue){
                        if (pack.completionTime > localMostRecentCompletionTime){
                            localMostRecentCompletionTime = pack.completionTime;
                        }
                    }

                    double localStallTime = packages[indexLastChecked].arrivalTime - localMostRecentCompletionTime;

                    if (localStallTime < 0){
                        localStallTime = 0;
                    }

                    mostRecentStallTime += localStallTime;

                     */
                }

                break;

            //INTERIOR and OUTPUT are separated to allow for specialized functionality in the future
            case INTERIOR:

                processPackages(packages, rawGantt);

                break;

            case OUTPUT:

                processPackages(packages, rawGantt);

                break;

            default:
                break;
        }

        processing = false;
    }

    private void runRoundRobin(Package[] packages) {
        List<GanttEntry> gantt = scheduleRoundRobin(packages, mostRecentCompletionTime);
        mostRecentCompletionTime = gantt.get(gantt.size() - 1).endTime;
        printGanttChart(gantt);
        printPackageTable(packages);
        findAverageTime(packages);

        if (!nextMainProcessingUnits.isEmpty()) {
            // Downstream stations mutate their own arrival times and metrics.
            Package[] downstream = sortPackages(packages);
            for (int i = 0; i < downstream.length; i++) {
                Package pack = downstream[i];
                Package copy = new Package(pack.pid, pack.arrivalTime, pack.burstTime, pack.priority);
                copy.completionTime = pack.completionTime;
                downstream[i] = copy;
            }
            packageHandOff(processingType.toString(), downstream, "main");
        }
    }

    /*
    The point of this method is to see how much work this processing unit actually did
    before delegating it to other processing units, if it did so.

    The Gantt chart

     */
    public void processPackages(Package[] packages, List<GanttEntry> rawGantt){

        String procUnitType = "";

        switch (processingType.ordinal()){
            case 0:
                procUnitType = "INPUT";
                break;

            case 1:
                procUnitType = "INTERIOR";
                break;

            case 2:
                procUnitType = "SUPPORTING";
                break;

            case 3:
                procUnitType = "OUTPUT";
                break;

            default:
                break;
        }

        String progressHeader = "%s Processing Unit #%d is processing...' \n".formatted(procUnitType, puid);

        String finishedHeader = "%s Processing Unit #%d has finished processing!\n".formatted(procUnitType, puid);

        double mostRecentCompletionTime = 0.0;

        //if preemption is allowed
        if (processingUnitConditions.get("Preemptive")) {

            preemptedPackages.clear();
            nonPreemptedPackages.clear();

            //The raw completion time of each node needs to potentially be adjusted for preemption. The packages
            // that have a burst time over the time quantum will be "ejected" at the time quantum and the difference
            // between its burst time and the time quantum, and the accumulation of this very difference for other packages,
            // will be subtracted from the burst time of the nodes coming after it

            double timeBack = 0.0;

            for (int i = 0; i < packages.length; i++) {

                packages[i].completionTime -= timeBack;

                if (packages[i].contemporaryBurstTime - timeQuantum > 0) {
                    timeBack += packages[i].contemporaryBurstTime - timeQuantum;
                    packages[i].contemporaryBurstTime -= timeQuantum;
                    preemptedPackages.add(packages[i]);

                } else {
                    nonPreemptedPackages.add(packages[i]);
                }
            }
        }

        //if preemption is allowed and no Round-Robin then pass it off to the supporting processing unit
        if (supportingProcessingUnits.size() > 0 && processingUnitConditions.get("Preemptive")) {

            int packageSize = 0;

            packageSize = preemptedPackages.size();

            //share what this processing unit did to progress the packages its sending off to the supporting
            // processing unit
            if (packageSize > 0) {

                System.out.println(progressHeader);

                Package[] localPackages = preemptedPackages.toArray(new Package[packageSize]);

                findTurnaroundTime(localPackages);
                findWaitingTime(localPackages);

                List<GanttEntry> gantt = new ArrayList<>();

                //the pid for the GanttEntry is the pid of the package that took up said GanttEntry
                for (GanttEntry e: rawGantt){

                    for (Package p: localPackages){
                        if (e.pid == p.pid){
                            gantt.add(new GanttEntry(p.pid, p.arrivalTime, p.completionTime));
                            break;
                        }
                    }
                }

                printGanttChart(gantt); //only show gantt chart of packages relevant to this branch
                printPackageTable(localPackages);
                findAverageTime(localPackages);

                //eventually do the below in threads
                //handoff the packages that got ejected due to Round-Robin

                //arrival time = completion time + stall time of next unit

                //should be guarenteed to have processing unit(s)
                if (!supportingProcessingUnits.isEmpty()) {
                    packageHandOff(procUnitType, localPackages, "supporting");
                }else{
                    GanttChartString += "Stall Time for this Cycle: 0.0000\n\n";
                }

                System.out.println(finishedHeader);
            }


            //share what this processing unit did to progress the packages its sending off to the next main
            // processing unit
            packageSize = nonPreemptedPackages.size();


            if (packageSize > 0) {

                System.out.println(progressHeader);

                Package[] localPackages = nonPreemptedPackages.toArray(new Package[packageSize]);

                findTurnaroundTime(localPackages);
                findWaitingTime(localPackages);

                List<GanttEntry> gantt = new ArrayList<>();

                //the pid for the GanttEntry is the pid of the package that took up said GanttEntry
                for (GanttEntry e: rawGantt){

                    for (Package p: localPackages){
                        if (e.pid == p.pid){
                            gantt.add(new GanttEntry(p.pid, p.arrivalTime, p.completionTime));
                            break;
                        }
                    }
                }

                printGanttChart(gantt); //only show gantt chart of packages relevant to this branch
                printPackageTable(localPackages);
                findAverageTime(localPackages);

                //eventually do the below in threads
                //handoff the packages that were fully processed to the next main processing unit
                //arrival time = completion time + stall time of next unit

                //should be guarenteed to have processing unit(s)
                if (!nextMainProcessingUnits.isEmpty()) {
                    packageHandOff(procUnitType, localPackages, "main");
                }else{
                    GanttChartString += "Stall Time for this Cycle: 0.0000\n\n";
                }

                System.out.println(finishedHeader);
            }


        }else{

            System.out.println(progressHeader);

            findTurnaroundTime(packages);
            findWaitingTime(packages);

            List<GanttEntry> gantt = new ArrayList<>();

            //the pid for the GanttEntry is the pid of the package that took up said GanttEntry
            for (GanttEntry e: rawGantt){

                for (Package p: packages){
                    if (e.pid == p.pid){
                        gantt.add(new GanttEntry(p.pid, p.arrivalTime, p.completionTime));
                        break;
                    }
                }
            }

            printGanttChart(gantt);
            printPackageTable(packages);
            findAverageTime(packages);

            //should be guarenteed to have processing unit(s)
            if (!nextMainProcessingUnits.isEmpty()) {
                packageHandOff(procUnitType, packages, "main");
            }else{
                GanttChartString += "Stall Time for this Cycle: 0.0000\n\n";
            }

            System.out.println(finishedHeader);
        }
    }

    public void packageHandOff(String procUnitType, Package[] packages, String handOffType){
        if (packages.length == 0) {
            return;
        }
        double localStallTime = Double.MAX_VALUE;

        double earliestArrivalTime = packages[0].arrivalTime;

        int chosenIndex = -1;

        boolean selecting = true;

        for (int j = 0; j < packages.length; j++){
            if (packages[j].completionTime > mostRecentCompletionTime){
                mostRecentCompletionTime = packages[j].completionTime;
            }
        }

        while (selecting) {
            int i = 0;

            if (handOffType.equals("main")) {
                for (ProcessingUnit procUnit : nextMainProcessingUnits) {
                    if (!procUnit.processing && chosenIndex == -1) {
                        localStallTime = procUnit.mostRecentStallTime;
                        chosenIndex = i;

                    }else if (procUnit.mostRecentStallTime < localStallTime && !procUnit.processing) {
                        localStallTime = procUnit.mostRecentStallTime;
                        chosenIndex = i;
                    }
                    i++;
                }

                if (chosenIndex == -1){
                    System.out.printf("%s is looking for a Main Processing Unit for hand off.\n", procUnitType);


                }else{
                    System.out.printf("%s passing aforementioned packages off to Main Processing Unit of ID #%d!\n", procUnitType, nextMainProcessingUnits.get(chosenIndex).puid);

                    mostRecentStallTime = earliestArrivalTime - nextMainProcessingUnits.get(chosenIndex).mostRecentCompletionTime;

                    if (mostRecentStallTime < 0){
                        mostRecentStallTime = 0;
                    }

                    totalStallTime+=mostRecentStallTime;

                    //updating package arrival time to next unit
                    for (Package pack : packages) {
                        pack.arrivalTime = pack.completionTime + nextMainProcessingUnits.get(chosenIndex).mostRecentStallTime;
                    }

                    resetPackageBurstTime(packages);

                    updatePackageArrivalTime(packages);

                    nextMainProcessingUnits.get(chosenIndex).packageProcessingSetUp(packages);

                    selecting = false;
                }

            } else if (handOffType.equals("supporting")) {
                localStallTime = supportingProcessingUnits.get(0).mostRecentStallTime;

                for (ProcessingUnit procUnit : supportingProcessingUnits) {
                    if (!procUnit.processing && chosenIndex == -1) {
                        localStallTime = procUnit.mostRecentStallTime;
                        chosenIndex = i;

                    }else if (procUnit.mostRecentStallTime < localStallTime && !procUnit.processing) {
                        localStallTime = procUnit.mostRecentStallTime;
                        chosenIndex = i;
                    }
                    i++;
                }

                if (chosenIndex == -1){
                    System.out.printf("%s is looking for a Supporting Processing Unit for hand off.\n", procUnitType);

                }else{

                    System.out.printf("%s passing aforementioned packages off to Supporting Processing Unit of ID #%d!\n", procUnitType, supportingProcessingUnits.get(chosenIndex).puid);

                    mostRecentStallTime = earliestArrivalTime - supportingProcessingUnits.get(chosenIndex).mostRecentCompletionTime;

                    if (mostRecentStallTime < 0){
                        mostRecentStallTime = 0;
                    }

                    totalStallTime+=mostRecentStallTime;

                    //updating package arrival time to next unit
                    for (Package pack : packages) {
                        pack.arrivalTime = pack.completionTime + supportingProcessingUnits.get(chosenIndex).mostRecentStallTime;
                    }

                    resetPackageBurstTime(packages);

                    updatePackageArrivalTime(packages);

                    supportingProcessingUnits.get(chosenIndex).packageProcessingSetUp(packages);

                    selecting = false;
                }
            }
        }

        GanttChartString += "Stall Time for this Cycle: %.4f\n\n".formatted(mostRecentStallTime);
    }

    public void resetPackageBurstTime(Package[] packages){
        for (Package pack: packages){
            pack.resetBurstTime();
        }
    }

    public void updatePackageArrivalTime(Package[] packages){
        for (Package pack: packages){
            pack.arrivalTime = pack.completionTime;
        }
    }

    public void writeConnections(){
        String generalStatement = "Can pass packages to:\n";
        String inputConnections = "";
        String interiorConnections = "";
        String supportingConnections = "";
        String outputConnections = "";

        for (ProcessingUnit procUnit : nextMainProcessingUnits){
            switch(procUnit.processingType){
                case INPUT:
                    inputConnections += "Input Processing Unit %d\n".formatted(procUnit.puid);
                    break;

                case INTERIOR:
                    interiorConnections += "Interior Processing Unit %d\n".formatted(procUnit.puid);
                    break;

                case OUTPUT:
                    outputConnections += "Output Processing Unit %d\n".formatted(procUnit.puid);
                    break;

                default:
                    ;
            }
        }

        for (ProcessingUnit procUnit : supportingProcessingUnits){
            supportingConnections += "Supporting Processing Unit %d\n".formatted(procUnit.puid);
        }

        inputConnections = "The following input stations:\n" + ((inputConnections.equals("")) ? "None" : inputConnections) + "\n\n";
        interiorConnections = "The following interior stations:\n" + ((interiorConnections.equals("")) ? "None" : interiorConnections) + "\n\n";
        supportingConnections = "The following supporting stations:\n" + ((supportingConnections.equals("")) ? "None" : supportingConnections) + "\n\n";
        outputConnections = "The following output stations:\n" + ((outputConnections.equals("")) ? "None" : outputConnections) + "\n\n";

        GanttChartString += generalStatement + inputConnections + interiorConnections + supportingConnections + outputConnections;

        generalStatement = "\nCan receive packages from:\n";
        inputConnections = "";
        interiorConnections = "";
        supportingConnections = "";
        outputConnections = "";

        for (ProcessingUnit procUnit : processingUnitsReceivedFrom){
            switch(procUnit.processingType){
                case INPUT:
                    inputConnections += "Input Processing Unit %d\n".formatted(procUnit.puid);
                    break;

                case INTERIOR:
                    interiorConnections += "Interior Processing Unit %d\n".formatted(procUnit.puid);
                    break;

                case SUPPORTING:
                    supportingConnections += "Supporting Processing Unit %d\n".formatted(procUnit.puid);
                    break;

                case OUTPUT:
                    outputConnections += "Output Processing Unit %d\n".formatted(procUnit.puid);
                    break;

                default:
                    ;
            }
        }

        inputConnections = "The following input stations:\n" + ((inputConnections.equals("")) ? "None" : inputConnections) + "\n\n";
        interiorConnections = "The following interior stations:\n" + ((interiorConnections.equals("")) ? "None" : interiorConnections) + "\n\n";
        supportingConnections = "The following supporting stations:\n" + ((supportingConnections.equals("")) ? "None" : supportingConnections) + "\n\n";
        outputConnections = "The following output stations:\n" + ((outputConnections.equals("")) ? "None" : outputConnections) + "\n\n";

        GanttChartString += generalStatement + inputConnections + interiorConnections + supportingConnections + outputConnections;
    }

    public void writeToFile(String folderPath){
        try{
            Path filePath = Path.of(folderPath+"/%s_Processing_Unit_%d.txt".formatted(processingType.toString(), puid));

            GanttChartString += "Total %s Processing Unit %d Stall Time: %.4f\n".formatted(processingType.toString(), puid, totalStallTime);
            Files.writeString(filePath, GanttChartString);
        }catch (IOException e){
            System.out.printf("%s Processing Unit %d unable to upload Gantt Charts and tables!\n", processingType.toString(), puid);

        }
    }
}
