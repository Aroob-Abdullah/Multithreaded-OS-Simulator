# Multithreaded OS Simulator

![Java 11+](https://img.shields.io/badge/Java-11+-E76F00)
![Dependencies: none](https://img.shields.io/badge/dependencies-none-2ea44f)
![Tests: 55 checks](https://img.shields.io/badge/tests-55_checks-4f46b5)

**Simulates how an operating system shares one CPU and 2 GB of memory between processes.** It covers long-term, medium-term and CPU scheduling, coordinated with semaphores.

```mermaid
---
displayMode: compact
config:
  gantt:
    leftPadding: 95
    barHeight: 24
    barGap: 8
    fontSize: 13
    sectionFontSize: 14
  themeVariables:
    taskBkgColor: "#4f46b5"
    taskBorderColor: "#ffffff"
    taskTextColor: "#ffffff"
    critBkgColor: "#b45309"
    critBorderColor: "#ffffff"
    sectionBkgColor: "transparent"
    sectionBkgColor2: "transparent"
    altSectionBkgColor: "transparent"
---
gantt
    dateFormat x
    axisFormat %-L ms
    tickInterval 10millisecond
    todayMarker off
    section SJF
    P2 :0, 8
    P4 :8, 12
    P6 :12, 20
    P5 :20, 30
    P3 :30, 44
    P1 :crit, 44, 64
    section Round Robin
    P2 :0, 5
    P3 :5, 10
    P4 :10, 14
    P2 :14, 17
    P5 :17, 22
    P6 :22, 27
    P1 :crit, 27, 32
    P5 :32, 37
    P6 :37, 40
    P1 :crit, 40, 45
    P3 :45, 50
    P1 :crit, 50, 55
    P3 :55, 59
    P1 :crit, 59, 64
    section Priority
    P2 :0, 8
    P4 :8, 12
    P6 :12, 20
    P5 :20, 30
    P1 :crit, 30, 50
    P3 :50, 64
```

*The same six processes under each algorithm, with swapping on. P1 is the longest job: SJF leaves it for last, while Round Robin gives it the CPU in turns.*

## Highlights

- **Three levels of scheduling in one simulation:** jobs are admitted to memory, swapped out when it fills up, and given the CPU by SJF, Round Robin or Priority
- **Synchronized with semaphores.** Three threads share the queues and the memory, take turns every millisecond, and give the same result on every run
- **Found and fixed thrashing.** One extra check in the swap-in rule cut swaps by 74% over 300 random workloads
- **Starvation is detected and handled** by raising the priority of processes that wait too long

## Which algorithm is best?

It depends on what matters. Averages over 300 random workloads of 8 jobs each:

| | Waiting | Turnaround | First response | Context switches |
|---|---|---|---|---|
| **SJF** | **34.2 ms** | **47.3 ms** | 34.2 ms | **7.0** |
| **Round Robin** (q = 5 ms) | 53.2 ms | 66.3 ms | **32.3 ms** | 22.1 |
| **Priority** with aging | 45.5 ms | 58.6 ms | 45.5 ms | **7.0** |

- **SJF** has the shortest waits, 36% below Round Robin, but it needs to know every burst time in advance
- **Round Robin** responds first, and pays for it with three times as many context switches
- **Priority** runs important work first, and aging keeps the rest from waiting forever

## How it works

Every simulated millisecond follows the same order. Semaphores hand the turn from one thread to the next, so two threads never touch the queues at the same time.

```mermaid
flowchart LR
    A["<b>Main thread</b><br/>Finish the process<br/>and free its memory"] --> B["<b>Thread 2: long-term</b><br/>Admit jobs<br/>while they fit"]
    B --> C["<b>Thread 3: medium-term</b><br/>Swap out above 90%<br/>Swap in below 70%"]
    C --> D["<b>Main thread</b><br/>Run the CPU<br/>for 1 ms"]
    D -->|next ms| A
```

Thread 1 reads and validates the job file before the clock starts.

| Part | File |
|---|---|
| Threads, semaphores and the clock loop | [`Simulation.java`](src/osscheduler/Simulation.java) |
| Swapping | [`MediumTermScheduler.java`](src/osscheduler/MediumTermScheduler.java) |
| SJF and Round Robin | [`SJFScheduler.java`](src/osscheduler/SJFScheduler.java), [`RRScheduler.java`](src/osscheduler/RRScheduler.java) |
| Priority, starvation and aging | [`PriorityScheduler.java`](src/osscheduler/PriorityScheduler.java) |
| The table above | [`Benchmark.java`](src/osscheduler/Benchmark.java) |

## The thrashing bug

The first swap-in rule brought a process back whenever memory was below 70% and the process fit. Sometimes that pushed memory above 90% again, so the same process was swapped out 1 ms later, over and over:

```
Time   Process  Mem Before  Mem After  Action
0      P1       97.7%       53.7%      Swap Out
1      P1       53.7%       97.7%      Swap In
2      P1       97.7%       53.7%      Swap Out
3      P1       53.7%       97.7%      Swap In
```

Now a process comes back only if memory stays at 90% or less afterwards. Average swaps per workload fell from 14.1 to 3.6. A process larger than 90% of memory can still return when memory is empty, so nothing is left suspended forever.

## Run

Java 11 or newer.

```
javac -d out src/osscheduler/*.java test/osscheduler/*.java

java -cp out osscheduler.SchedulerSimulator                  # jobs from job.txt
java -cp out osscheduler.SchedulerSimulator heavy_jobs.txt   # jobs from another file
java -cp out osscheduler.Benchmark                           # 300 random workloads
java -cp out osscheduler.SchedulerTest                       # tests
java -cp out osscheduler.PriorityTest
```

The menu runs one algorithm or compares all three, with the medium-term scheduler on or off. Each line of a job file is `id:burst:priority:memory`.

The tests compare Gantt charts, waiting times and swaps with values worked out by hand. They also check on 200 random workloads that every process gets its full CPU time and that all memory is released.

## Limitations

- All jobs arrive at time 0 and only use the CPU, with no waiting for disk or network. The CPU is therefore never idle, and swapping controls memory use without making the workload finish sooner.
- Swapping and context switches cost no time in the simulation.
