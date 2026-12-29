package osscheduler;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Thread 1: reads the jobs in file order.
 *
 * Each line is "ID:Burst:Priority:Memory". A ";" is also accepted as a separator.
 * One invalid line rejects the whole file, so a simulation never runs on part of it.
 */
public class JobReader implements Runnable {
    private final String fileName;
    private final List<PCB> jobs = new ArrayList<>();

    public JobReader(String fileName) {
        this.fileName = fileName;
    }

    // The jobs that were read. Empty if the file is missing or invalid.
    public List<PCB> getJobs() {
        return jobs;
    }

    @Override
    public void run() {
        try (Scanner file = new Scanner(new File(fileName))) {
            while (file.hasNextLine()) {
                String line = file.nextLine().trim();
                if (line.isEmpty()) continue;
                jobs.add(parse(line));
            }
        } catch (FileNotFoundException e) {
            System.out.println("Could not find " + fileName);
            jobs.clear();
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid input: " + e.getMessage());
            jobs.clear();
        }
    }

    private PCB parse(String line) {
        String[] parts = line.split("[:;]", -1);
        if (parts.length != 4)
            throw new IllegalArgumentException("Invalid job: " + line);

        int id = Integer.parseInt(parts[0].trim());
        int burstTime = Integer.parseInt(parts[1].trim());
        int priority = Integer.parseInt(parts[2].trim());
        int memoryRequired = Integer.parseInt(parts[3].trim());
        if (id <= 0 || burstTime <= 0 || priority < 1 || priority > 30
                || memoryRequired <= 0 || memoryRequired > MemoryManager.TOTAL_MEMORY)
            throw new IllegalArgumentException("Invalid job: " + line);

        for (PCB job : jobs) {
            if (job.id == id)
                throw new IllegalArgumentException("Duplicate process ID: " + id);
        }
        return new PCB(id, burstTime, priority, memoryRequired);
    }
}
