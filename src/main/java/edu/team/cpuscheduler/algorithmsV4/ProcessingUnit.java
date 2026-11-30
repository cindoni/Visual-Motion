//import java.util.*;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.*;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.*;

import java.io.FileOutputStream;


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

    private Sheet sheet = null;

    private int rowNum = 1;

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
        double burstTime; // Total CPU time needed to complete the process
        double contemporaryBurstTime;
        int priority; // Priority Level (Lower the number = higher priority)

        // Variables to calculate
        double startTime; // Time when  the process first starts running
        double completionTime = 0.0; // Time when the process finishes execution

        double turnaroundTime; // Total time from arrival to completion (completionTime - arrivalTime)
        double waitingTime; // Total time spent waiting for the CPU (turnaroundTime - burstTime);

        double stallTime = 0.0; //stall time within local processing group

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
    }

    public List<GanttEntry> schedule(Package[] packages) {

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
                //No process has arrived yet.
                gantt.add(new GanttEntry(-1, currentTime, currentTime + 1));
                currentTime++;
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

        int n = packages.length;;
        System.out.printf("\nAverage Waiting Time   : %.2f%n", totalWT/n);
        System.out.printf("Average Turnaround Time: %.2f%n", totalTAT/n);
    }

    public void printGanttChart(List<GanttEntry> gantt){
        GanttChartString += "\n=== Gantt Chart ===\n";
        System.out.println("\n=== Gantt Chart ===");
        StringBuilder top = new StringBuilder();
        StringBuilder middle = new StringBuilder();
        StringBuilder bottom = new StringBuilder();

        for (GanttEntry e: gantt){
            String label = (e.pid == -1) ? " IDLE " : " P" + e.pid + " "; //-1?
            middle.append("|").append(label);
            top.append("+").append("-".repeat(label.length()));

            String timeStr = String.format("%.2f", e.startTime);
            bottom.append("|").append(timeStr);
            int padding = label.length() - timeStr.length();
            if(padding > 0 ) bottom.append(" ".repeat(padding));
        }
        top.append("+");
        bottom.append("|").append(String.format("%.2f", gantt.get(gantt.size() - 1).endTime));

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

    public void findLocalDelays(Package[] packages){
        //find delays within local package
        packages = sortPackages(packages);

        for (int i = 0; i < packages.length; i++){

            if (i == 0){
                packages[0].stallTime = 0;
                continue;
            }

            double stallTime = packages[i].arrivalTime - packages[i-1].completionTime;

            stallTime = (stallTime > 0) ? 0 : Math.abs(stallTime);

            packages[i].stallTime = stallTime;

            mostRecentStallTime += stallTime;
        }
    }

    //Run the simulation
    public void packageProcessingSetUp(Package[] packages){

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
            case INTERIOR, SUPPORTING, OUTPUT:

                processPackages(packages, rawGantt);

                break;


            default:
                break;
        }

        processing = false;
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

        mostRecentStallTime = 0.0;

        //if preemption is allowed
        if (processingUnitConditions.get("Preemptive") || processingUnitConditions.get("RR")) {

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
                    double difference = packages[i].contemporaryBurstTime - timeQuantum;
                    difference = (difference <= 0) ? 0 : difference;
                    timeBack += difference;
                    packages[i].contemporaryBurstTime = difference;
                    preemptedPackages.add(packages[i]);

                } else {
                    nonPreemptedPackages.add(packages[i]);
                }
            }
        }
        //if preemption is allowed and no Round-Robin then pass it off to the supporting processing unit
        if (supportingProcessingUnits.size() > 0 && processingUnitConditions.get("Preemptive") && !processingUnitConditions.get("RR")) {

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

                //find delays within local package
                findLocalDelays(localPackages);

                //add row in Gantt Chart
                addPackageRow(localPackages);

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

                //find delays within local package
                findLocalDelays(localPackages);

                //add row in Gantt Chart
                addPackageRow(localPackages);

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

            //if processing unit can use Round-Robin...
        }else if (processingUnitConditions.get("RR")){

            Package[] localPackages = nonPreemptedPackages.toArray(new Package[nonPreemptedPackages.size()]);

            List<GanttEntry> gantt = new ArrayList<>();

            //display the packages that were completed during the initial time quantum period
            if (localPackages.length > 0) {

                findTurnaroundTime(localPackages);
                findWaitingTime(localPackages);

                //the pid for the GanttEntry is the pid of the package that took up said GanttEntry
                for (GanttEntry e : rawGantt) {

                    for (Package p : localPackages) {
                        if (e.pid == p.pid) {
                            gantt.add(new GanttEntry(p.pid, p.arrivalTime, p.completionTime));
                            break;
                        }
                    }
                }

                printGanttChart(gantt); //only show gantt chart of packages relevant to this branch
                printPackageTable(localPackages);
                findAverageTime(localPackages);
            }


            //If there are preempted packages then keep processing them until they are finished via
            // Round-Robin strategy
            localPackages = preemptedPackages.toArray(new Package[preemptedPackages.size()]);

            System.out.printf("Size of preempted array: %d\nTime Quantum: %f", localPackages.length, timeQuantum);

            while (localPackages.length > 0){

                System.out.println("Inside RR loop");

                gantt = schedule(localPackages);

                preemptedPackages.clear();

                //The raw completion time of each node needs to potentially be adjusted for preemption. The packages
                // that have a burst time over the time quantum will be "ejected" at the time quantum and the difference
                // between its burst time and the time quantum, and the accumulation of this very difference for other packages,
                // will be subtracted from the burst time of the nodes coming after it

                double timeBack = 0.0;

                for (int i = 0; i < localPackages.length; i++) {

                    localPackages[i].completionTime -= timeBack;

                    if (localPackages[i].contemporaryBurstTime - timeQuantum > 0) {
                        double difference = localPackages[i].contemporaryBurstTime - timeQuantum;
                        difference = (difference <= 0) ? 0 : difference;
                        timeBack += difference;
                        localPackages[i].contemporaryBurstTime = difference;
                        preemptedPackages.add(localPackages[i]);

                    } else {
                        nonPreemptedPackages.add(localPackages[i]);
                    }
                }

                //If there are still preempted packages, show their progress and repeat the process
                // of Round-Robin
                localPackages = preemptedPackages.toArray(new Package[preemptedPackages.size()]);

                if (localPackages.length == 0) break;

                findTurnaroundTime(localPackages);
                findWaitingTime(localPackages);

                System.out.println("New size of localPackages in RR:" + localPackages.length);

                List<GanttEntry> refinedGantt = new ArrayList<>();

                //the pid for the GanttEntry is the pid of the package that took up said GanttEntry
                for (GanttEntry e: gantt){

                    for (Package p: localPackages){
                        if (e.pid == p.pid){
                            refinedGantt.add(new GanttEntry(p.pid, p.arrivalTime, p.completionTime));
                            break;
                        }
                    }
                }

                printGanttChart(refinedGantt);
                printPackageTable(localPackages);
                findAverageTime(localPackages);
            }

            //show the full, completed Round-Robin Gantt chart report
            packages = nonPreemptedPackages.toArray(new Package[nonPreemptedPackages.size()]);

            findTurnaroundTime(packages);
            findWaitingTime(packages);

            System.out.println("Completed Round-Robin Report:" + packages.length);

            List<GanttEntry> finalRRGantt = new ArrayList<>();

            //the pid for the GanttEntry is the pid of the package that took up said GanttEntry
            for (GanttEntry e: gantt){

                for (Package p: packages){
                    if (e.pid == p.pid){
                        finalRRGantt.add(new GanttEntry(p.pid, p.arrivalTime, p.completionTime));
                        break;
                    }
                }
            }

            printGanttChart(finalRRGantt);
            printPackageTable(packages);
            findAverageTime(packages);

            //find delays within local package
            findLocalDelays(packages);

            //add row in Gantt Chart
            addPackageRow(packages);


            //should be guarenteed to have processing unit(s)
            if (!nextMainProcessingUnits.isEmpty()) {
                packageHandOff(procUnitType, packages, "main");
            }else{
                GanttChartString += "Stall Time for this Cycle: 0.0000\n\n";
            }

            System.out.println(finishedHeader);

        }else{ //FCFS or Priority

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

            //find delays within local package
            findLocalDelays(packages);

            //add row in Gantt Chart
            addPackageRow(packages);

            //should be guaranteed to have processing unit(s)
            if (!nextMainProcessingUnits.isEmpty()) {
                packageHandOff(procUnitType, packages, "main");
            }else{
                GanttChartString += "Stall Time for this Cycle: 0.0000\n\n";
            }

            System.out.println(finishedHeader);
        }
    }

    public void packageHandOff(String procUnitType, Package[] packages, String handOffType){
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

                    double localDelayTime = earliestArrivalTime - nextMainProcessingUnits.get(chosenIndex).mostRecentCompletionTime;

                    localDelayTime = (localDelayTime >= 0) ? 0 : Math.abs(localDelayTime);

                    mostRecentStallTime += localDelayTime;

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

                    double localDelayTime = earliestArrivalTime - supportingProcessingUnits.get(chosenIndex).mostRecentCompletionTime;

                    localDelayTime = (localDelayTime >= 0) ? 0 : Math.abs(localDelayTime);

                    mostRecentStallTime += localDelayTime;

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

    public boolean isProcessing(){
        return processing;
    }

    public double getTotalStallTime(){
        return totalStallTime;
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

    public void createProcessingUnitSheet(Workbook workbook){
        String sheetName = "%s PU %d".formatted(processingType.toString(), puid);
        int sheetIndex = workbook.getSheetIndex(sheetName);

        if (sheetIndex == -1) {
            sheet = workbook.createSheet(sheetName);

        }else{ //erase current data on sheet to reuse it

            workbook.removeSheetAt(sheetIndex);
            sheet = workbook.createSheet(sheetName);
            workbook.setSheetOrder(sheetName, sheetIndex);
        }
        generateHeaderRow(workbook);
    }

    public void setColumnWidth(int numColumns){
        for (int i = 0; i < numColumns; i++){
            sheet.setColumnWidth(i, 10_000);
        }
    }

    public void generateHeaderRow(Workbook workbook){
        Row headerRow = sheet.createRow(0);
        String[] headers = {"Package ID", "Priority", "Arrival Time", "Waiting Time", "Start Processing Cycle", "End Processing Cycle", "Burst Time", "Turnaround Time", "Stall Time"};

        for (int i = 0; i < headers.length; i++){
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(getCellStyle(workbook));
        }

        rowNum = 1;

        setColumnWidth(headers.length);
    }

    public CellStyle getCellStyle(Workbook workbook){
        CellStyle headerStyle = workbook.createCellStyle();
        Font boldFont = workbook.createFont();
        boldFont.setBold(true);
        headerStyle.setFont(boldFont);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        return headerStyle;
    }

    public void addPackageRow(Package[] packages){
        for (Package pack : packages){
            Row row = sheet.createRow(rowNum);
            row.createCell(0).setCellValue(pack.pid); //pid
            row.createCell(1).setCellValue(pack.priority); //priority

            double roundedValue = Math.round(pack.arrivalTime * 10000.0) / 10000.0;
            row.createCell(2).setCellValue(roundedValue); //arrival time

            double waitingTime = pack.startTime - pack.arrivalTime - pack.stallTime;
            waitingTime = (waitingTime < 0) ? 0 : waitingTime;
            roundedValue = Math.round(waitingTime * 10000.0) / 10000.0;
            row.createCell(3).setCellValue(roundedValue); //waiting time

            roundedValue = Math.round(pack.startTime * 10000.0) / 10000.0;
            row.createCell(4).setCellValue(roundedValue); //start processing cycle

            roundedValue = Math.round(pack.completionTime * 10000.0) / 10000.0;
            row.createCell(5).setCellValue(roundedValue); //end processing cycle

            roundedValue = Math.round((pack.completionTime - pack.startTime) * 10000.0) / 10000.0;
            row.createCell(6).setCellValue(roundedValue); //effective burst time

            roundedValue = Math.round((pack.completionTime - pack.arrivalTime) * 10000.0) / 10000.0;
            row.createCell(7).setCellValue(roundedValue); //turnaround time

            roundedValue = Math.round(pack.stallTime * 10000.0) / 10000.0;
            row.createCell(8).setCellValue(roundedValue); //stall time

            rowNum++;
        }
    }

    public void createGanttChartExcel(Workbook workbook, double systemStallTime){ //used help of AI for this method
        XSSFSheet xssfSheet = (XSSFSheet) sheet;

        // 1. Create the drawing canvas and anchor (cols D to M, rows 1 to 20)
        XSSFDrawing drawing = xssfSheet.createDrawingPatriarch();
        XSSFClientAnchor anchor = drawing.createAnchor(0, 0, 0, 0, 3, 1, 13, 20);

        XSSFChart chart = drawing.createChart(anchor);
        chart.setTitleText("%s Processing Unit %d Gantt Chart".formatted(processingType.toString(), puid));
        chart.setTitleOverlay(false);

        // 2. Configure Axes (Category on Left, Value on Bottom for horizontal bars)
        XDDFCategoryAxis leftAxis = chart.createCategoryAxis(AxisPosition.LEFT);
        leftAxis.setTitle("Packages");
        leftAxis.setOrientation(AxisOrientation.MAX_MIN); // Orders tasks top-to-bottom
        leftAxis.setCrosses(AxisCrosses.MAX);             // Forces the X-axis to stay at the bottom!


        XDDFValueAxis bottomAxis = chart.createValueAxis(AxisPosition.BOTTOM);
        bottomAxis.setTitle("Time (Seconds)");
        bottomAxis.setCrosses(AxisCrosses.AUTO_ZERO);
        bottomAxis.setCrossBetween(AxisCrossBetween.BETWEEN);

        // 3. Map cell ranges (Rows 1 to rowNum, skipping header row 0)
        XDDFDataSource<String> tasks = XDDFDataSourcesFactory.fromStringCellRange(
                xssfSheet, new CellRangeAddress(1, rowNum, 0, 0));

        XDDFNumericalDataSource<Double> arrivalTimes = XDDFDataSourcesFactory.fromNumericCellRange(
                xssfSheet, new CellRangeAddress(1, rowNum, 2, 2));

        XDDFNumericalDataSource<Double> waitDurations = XDDFDataSourcesFactory.fromNumericCellRange(
                xssfSheet, new CellRangeAddress(1, rowNum, 3, 3));

        XDDFNumericalDataSource<Double> stallDurations = XDDFDataSourcesFactory.fromNumericCellRange(
                xssfSheet, new CellRangeAddress(1, rowNum, 8, 8));

        XDDFNumericalDataSource<Double> processingDurations = XDDFDataSourcesFactory.fromNumericCellRange(
                xssfSheet, new CellRangeAddress(1, rowNum, 6, 6));

        // 4. Create Stacked Horizontal Bar Chart
        XDDFBarChartData data = (XDDFBarChartData) chart.createData(
                ChartTypes.BAR, leftAxis, bottomAxis);
        data.setBarDirection(BarDirection.BAR); // BAR = horizontal, COL = vertical
        data.setBarGrouping(BarGrouping.STACKED);
        data.setOverlap((byte) 100); // Required in OOXML for stacked bars to align properly

        XDDFChartData.Series arrivalSeries = data.addSeries(tasks, arrivalTimes);
        arrivalSeries.setTitle("Arrival", null);

        XDDFChartData.Series waitSeries = data.addSeries(tasks, waitDurations);
        waitSeries.setTitle("Wait Time", null);

        XDDFChartData.Series stallSeries = data.addSeries(tasks, stallDurations);
        stallSeries.setTitle("Stall Time", null);

        XDDFChartData.Series processingSeries = data.addSeries(tasks, processingDurations);
        processingSeries.setTitle("Burst Time", null);

        chart.plot(data);

        // 5. Make the "Start" series invisible so duration bars float
        XDDFShapeProperties noFillProps = new XDDFShapeProperties();
        noFillProps.setFillProperties(new XDDFNoFillProperties());
        noFillProps.setLineProperties(new XDDFLineProperties(new XDDFNoFillProperties()));
        arrivalSeries.setShapeProperties(noFillProps);

        //wait time color - orange
        XDDFShapeProperties waitProps = new XDDFShapeProperties();
        waitProps.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(new byte[]{(byte) 255, (byte) 165, (byte) 0})));
        waitSeries.setShapeProperties(waitProps);

        //stall time color - red
        XDDFShapeProperties stallProps = new XDDFShapeProperties();
        stallProps.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(new byte[]{(byte) 255, (byte) 0, (byte) 0})));
        stallSeries.setShapeProperties(stallProps);

        //processing time color - green
        XDDFShapeProperties processingProps = new XDDFShapeProperties();
        processingProps.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(new byte[]{(byte) 0, (byte) 255, (byte) 0})));
        processingSeries.setShapeProperties(processingProps);

        // Series titles determine the legend labels
        arrivalSeries.setTitle("Arrival", null);
        waitSeries.setTitle("Wait Time", null);
        stallSeries.setTitle("Stall Time", null);
        processingSeries.setTitle("Processing Time", null);

        // Configure Legend
        XDDFChartLegend legend = chart.getOrAddLegend();
        legend.setPosition(LegendPosition.BOTTOM);
        legend.setOverlay(false);

        // Hide index 0 ("Arrival") from legend
        chart.getCTChart().getLegend().addNewLegendEntry().addNewIdx().setVal(0);
        chart.getCTChart().getLegend().getLegendEntryArray(0).addNewDelete().setVal(true);

        rowNum += 2;
        Row headerRow2 = sheet.createRow(rowNum);
        String[] headers = {"Relative Stall Time", "System Stall Time"};

        for (int i = 0; i < headers.length; i++){
            Cell cell = headerRow2.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(getCellStyle(workbook));
        }

        Row row = sheet.createRow(rowNum+1);

        double roundedValue = Math.round(totalStallTime * 10000.0) / 10000.0;
        row.createCell(0).setCellValue(roundedValue);

        roundedValue = Math.round(systemStallTime * 10000.0) / 10000.0;
        row.createCell(1).setCellValue(roundedValue);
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