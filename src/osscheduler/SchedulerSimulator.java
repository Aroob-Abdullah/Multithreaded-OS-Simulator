package osscheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Starts the program: asks what to run, reads the jobs and prints the results.
 * The jobs come from job.txt, or from the file given on the command line.
 */
public class SchedulerSimulator {
    public static void main(String[] args) throws InterruptedException {
        String fileName = args.length > 0 ? args[0] : "job.txt";

        Scanner input = new Scanner(System.in);
        int choice = readChoice(input, "Select CPU scheduling algorithm:\n"
                + "1. SJF\n2. Round Robin\n3. Priority with Aging\n4. Compare all three", 1, 4);
        boolean mediumTerm = readChoice(input,
                "Enable Medium-Term Scheduler? (1 = Yes, 0 = No)", 0, 1) == 1;

        // Thread 1: read the jobs in file order.
        JobReader reader = new JobReader(fileName);
        Thread thread1 = new Thread(reader);
        thread1.start();
        thread1.join();
        List<PCB> jobs = reader.getJobs();
        if (jobs.isEmpty()) {
            System.out.println("No jobs to schedule.");
            return;
        }

        if (choice <= 3)
            runOne(jobs, Algorithm.values()[choice - 1], mediumTerm);
        else
            compareAll(jobs, mediumTerm);
    }

    private static void runOne(List<PCB> jobs, Algorithm algorithm, boolean mediumTerm)
            throws InterruptedException {
        Simulation run = new Simulation(jobs, algorithm, mediumTerm).run();

        ResultPrinter.printAll(run.getResult());
        if (run.getPriorityScheduler() != null)
            run.getPriorityScheduler().printStarvedProcesses();
        ResultPrinter.printMediumTermLog(run.getSwaps());
        System.out.println("Available memory: " + run.getAvailableMemory() + " MB");
        System.out.println("Simulation ended at: " + run.getEndTime() + " ms");
    }

    // Runs the three algorithms on the same jobs and prints them side by side.
    private static void compareAll(List<PCB> jobs, boolean mediumTerm) throws InterruptedException {
        List<Simulation> runs = new ArrayList<>();
        for (Algorithm algorithm : Algorithm.values())
            runs.add(new Simulation(jobs, algorithm, mediumTerm).run());
        ResultPrinter.printComparison(runs);
    }

    // Keeps asking until the user enters a whole number from min to max.
    private static int readChoice(Scanner input, String question, int min, int max) {
        while (true) {
            System.out.println(question);
            if (input.hasNextInt()) {
                int value = input.nextInt();
                if (value >= min && value <= max)
                    return value;
            } else if (input.hasNext()) {
                input.next(); // skip wrong input such as "abc"
            } else {
                System.exit(0); // no more input
            }
            System.out.println("Invalid choice. Please enter a number from " + min + " to " + max + ".");
        }
    }
}
