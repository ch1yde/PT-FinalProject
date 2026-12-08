package src;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Scanner;

/*
 * CPU Scheduling Simulator (console-based)
 * Algorithms: FCFS, SJF (non-preemptive), SRTF (preemptive SJF), Round Robin
 *
 * Formulas (Chapter 2 slides):
 *   TAT = CT - AT
 *   WT  = TAT - BT
 *   RT  = First Start Time - AT
 */

// One object = one process
class Proc {
    int id;                 // process number (1, 2, 3, ...)
    int arrival, burst;     // AT, BT (given)
    int remaining;          // time left (used by SRTF and Round Robin)
    int start = -1;         // first time the process got the CPU (-1 = not yet)
    int completion, turnaround, waiting, response;

    Proc(int id, int arrival, int burst) {
        this.id = id;
        this.arrival = arrival;
        this.burst = burst;
        this.remaining = burst;
    }

    // Steps 5, 6, 7 of the standard process: TAT, WT, RT
    void computeMetrics() {
        turnaround = completion - arrival;
        waiting = turnaround - burst;
        response = start - arrival;
    }
}

// Stores the Gantt chart as a list of {processId, startTime, endTime}
// processId 0 means the CPU was idle
class Gantt {
    private ArrayList<int[]> slices = new ArrayList<>();

    void add(int id, int from, int to) {
        if (from == to) return;
        // merge with the previous slice if it is the same process and continuous
        if (!slices.isEmpty()) {
            int[] last = slices.get(slices.size() - 1);
            if (last[0] == id && last[2] == from) {
                last[2] = to;
                return;
            }
        }
        slices.add(new int[]{id, from, to});
    }

    void print() {
        // cell width depends on how many digits the biggest time has
        int maxTime = slices.get(slices.size() - 1)[2];
        int w = Math.max(6, String.valueOf(maxTime).length() + 3);

        StringBuilder bars = new StringBuilder();
        StringBuilder times = new StringBuilder();

        for (int[] s : slices) {
            String label = (s[0] == 0) ? "Idle" : "P" + s[0];
            bars.append("|").append(center(label, w - 1));
            times.append(padRight(String.valueOf(s[1]), w));
        }
        bars.append("|");
        times.append(slices.get(slices.size() - 1)[2]);

        System.out.println(bars);
        System.out.println(times);
    }

    private static String center(String text, int width) {
        int left = (width - text.length()) / 2;
        int right = width - text.length() - left;
        return " ".repeat(Math.max(0, left)) + text + " ".repeat(Math.max(0, right));
    }

    private static String padRight(String text, int width) {
        return text + " ".repeat(Math.max(0, width - text.length()));
    }
}

public class Main {

    // ---------------------------------------------------------------
    //  INPUT HELPERS
    // ---------------------------------------------------------------

    // Keeps asking until the user types a whole number that is >= min
    static int readInt(Scanner input, String prompt, int min) {
        while (true) {
            System.out.print(prompt);
            if (input.hasNextInt()) {
                int value = input.nextInt();
                if (value >= min) return value;
                System.out.println("  Invalid. Value must be at least " + min + ".");
            } else {
                input.next(); // throw away the bad input
                System.out.println("  Invalid. Please enter a whole number.");
            }
        }
    }

    // Builds a fresh set of processes so every algorithm starts from the same input
    static Proc[] makeProcesses(int[] arrivalTime, int[] burstTime) {
        Proc[] ps = new Proc[arrivalTime.length];
        for (int i = 0; i < ps.length; i++) {
            ps[i] = new Proc(i + 1, arrivalTime[i], burstTime[i]);
        }
        return ps;
    }

    // Copy of the array sorted by arrival time (ties: lower process number first = FCFS)
    static Proc[] sortedByArrival(Proc[] ps) {
        Proc[] sorted = ps.clone();
        Arrays.sort(sorted, (a, b) -> a.arrival != b.arrival ? a.arrival - b.arrival : a.id - b.id);
        return sorted;
    }

    // ---------------------------------------------------------------
    //  ALGORITHMS  (each one fills in start + completion and the Gantt chart)
    // ---------------------------------------------------------------

    // FCFS: first to arrive runs first, non-preemptive
    static Gantt fcfs(Proc[] ps) {
        Gantt gantt = new Gantt();
        int time = 0;

        for (Proc p : sortedByArrival(ps)) {
            if (time < p.arrival) {              // CPU waits for the next arrival
                gantt.add(0, time, p.arrival);
                time = p.arrival;
            }
            p.start = time;
            gantt.add(p.id, time, time + p.burst);
            time += p.burst;
            p.completion = time;
            p.remaining = 0;
        }
        return gantt;
    }

    // SJF (non-preemptive): among arrived processes, pick the smallest burst time
    static Gantt sjf(Proc[] ps) {
        Gantt gantt = new Gantt();
        int time = 0, done = 0, n = ps.length;

        while (done < n) {
            Proc pick = null;
            for (Proc p : ps) {
                if (p.remaining > 0 && p.arrival <= time) {
                    if (pick == null
                            || p.burst < pick.burst
                            || (p.burst == pick.burst && p.arrival < pick.arrival)
                            || (p.burst == pick.burst && p.arrival == pick.arrival && p.id < pick.id)) {
                        pick = p;
                    }
                }
            }

            if (pick == null) {                  // nobody has arrived yet -> idle
                int next = Integer.MAX_VALUE;
                for (Proc p : ps) {
                    if (p.remaining > 0 && p.arrival < next) next = p.arrival;
                }
                gantt.add(0, time, next);
                time = next;
                continue;
            }

            pick.start = time;
            gantt.add(pick.id, time, time + pick.burst);
            time += pick.burst;
            pick.completion = time;
            pick.remaining = 0;
            done++;
        }
        return gantt;
    }

    // SRTF (preemptive SJF): every time unit, run the process with the least time left
    static Gantt srtf(Proc[] ps) {
        Gantt gantt = new Gantt();
        int time = 0, done = 0, n = ps.length;

        while (done < n) {
            Proc pick = null;
            for (Proc p : ps) {
                if (p.remaining > 0 && p.arrival <= time) {
                    if (pick == null
                            || p.remaining < pick.remaining
                            || (p.remaining == pick.remaining && p.arrival < pick.arrival)
                            || (p.remaining == pick.remaining && p.arrival == pick.arrival && p.id < pick.id)) {
                        pick = p;
                    }
                }
            }

            if (pick == null) {                  // idle for 1 time unit
                gantt.add(0, time, time + 1);
                time++;
                continue;
            }

            if (pick.start == -1) pick.start = time;   // first time on the CPU
            gantt.add(pick.id, time, time + 1);        // run for 1 time unit
            time++;
            pick.remaining--;

            if (pick.remaining == 0) {
                pick.completion = time;
                done++;
            }
        }
        return gantt;
    }

    // Round Robin: each process gets at most one time quantum, then goes to the back of the queue
    static Gantt roundRobin(Proc[] ps, int quantum) {
        Gantt gantt = new Gantt();
        Proc[] order = sortedByArrival(ps);
        boolean[] queued = new boolean[order.length];
        Queue<Proc> ready = new LinkedList<>();
        int time = 0, done = 0, n = ps.length;

        while (done < n) {
            // put every process that has arrived by now into the ready queue
            for (int i = 0; i < n; i++) {
                if (!queued[i] && order[i].arrival <= time) {
                    ready.add(order[i]);
                    queued[i] = true;
                }
            }

            if (ready.isEmpty()) {               // idle until the next process arrives
                int next = Integer.MAX_VALUE;
                for (int i = 0; i < n; i++) {
                    if (!queued[i] && order[i].arrival < next) next = order[i].arrival;
                }
                gantt.add(0, time, next);
                time = next;
                continue;
            }

            Proc p = ready.poll();
            if (p.start == -1) p.start = time;

            int run = Math.min(quantum, p.remaining);
            gantt.add(p.id, time, time + run);
            time += run;
            p.remaining -= run;

            // processes that arrived during this slice enter the queue BEFORE the preempted one
            for (int i = 0; i < n; i++) {
                if (!queued[i] && order[i].arrival <= time) {
                    ready.add(order[i]);
                    queued[i] = true;
                }
            }

            if (p.remaining == 0) {
                p.completion = time;
                done++;
            } else {
                ready.add(p);                    // not finished -> back of the queue
            }
        }
        return gantt;
    }

    // ---------------------------------------------------------------
    //  OUTPUT
    // ---------------------------------------------------------------

    static void showResults(String title, Proc[] ps, Gantt gantt) {
        double totalTAT = 0, totalWT = 0, totalRT = 0;

        System.out.println();
        System.out.println("=== " + title + " ===");
        System.out.println();
        System.out.println("Gantt Chart:");
        gantt.print();
        System.out.println();

        System.out.printf("%-8s%-6s%-6s%-6s%-6s%-6s%-6s%n",
                "Process", "AT", "BT", "CT", "TAT", "WT", "RT");

        for (Proc p : ps) {
            p.computeMetrics();
            System.out.printf("%-8s%-6d%-6d%-6d%-6d%-6d%-6d%n",
                    "P" + p.id, p.arrival, p.burst, p.completion,
                    p.turnaround, p.waiting, p.response);
            totalTAT += p.turnaround;
            totalWT += p.waiting;
            totalRT += p.response;
        }

        System.out.println();
        System.out.printf("Average TAT = %.2f%n", totalTAT / ps.length);
        System.out.printf("Average WT  = %.2f%n", totalWT / ps.length);
        System.out.printf("Average RT  = %.2f%n", totalRT / ps.length);
    }

    // ---------------------------------------------------------------
    //  MAIN
    // ---------------------------------------------------------------

    public static void main(String[] args) {
        Scanner input = new Scanner(System.in);

        System.out.println("===== CPU SCHEDULING SIMULATOR =====");

        int processNum = readInt(input, "Enter number of process: ", 1);
        int[] arrivalTime = new int[processNum];
        int[] burstTime = new int[processNum];

        // inputs
        for (int i = 0; i < processNum; i++) {
            arrivalTime[i] = readInt(input, "Enter arrival time (P" + (i + 1) + "): ", 0);
            burstTime[i] = readInt(input, "Enter burst time (P" + (i + 1) + "): ", 1);
        }

        // menu
        int choice;
        do {
            System.out.println();
            System.out.println("Choose a scheduling algorithm:");
            System.out.println("  1. FCFS (First Come, First Served)");
            System.out.println("  2. SJF  (Shortest Job First)");
            System.out.println("  3. SRTF (Shortest Remaining Time First)");
            System.out.println("  4. Round Robin");
            System.out.println("  5. Enter new processes");
            System.out.println("  0. Exit");
            choice = readInt(input, "Choice: ", 0);

            // a fresh copy of the processes for every run
            Proc[] ps = makeProcesses(arrivalTime, burstTime);

            switch (choice) {
                case 1:
                    showResults("FCFS", ps, fcfs(ps));
                    break;
                case 2:
                    showResults("SJF (Non-Preemptive)", ps, sjf(ps));
                    break;
                case 3:
                    showResults("SRTF (Preemptive)", ps, srtf(ps));
                    break;
                case 4:
                    int quantum = readInt(input, "Enter time quantum: ", 1);
                    showResults("Round Robin (TQ = " + quantum + ")", ps, roundRobin(ps, quantum));
                    break;
                case 5:
                    processNum = readInt(input, "Enter number of process: ", 1);
                    arrivalTime = new int[processNum];
                    burstTime = new int[processNum];
                    for (int i = 0; i < processNum; i++) {
                        arrivalTime[i] = readInt(input, "Enter arrival time (P" + (i + 1) + "): ", 0);
                        burstTime[i] = readInt(input, "Enter burst time (P" + (i + 1) + "): ", 1);
                    }
                    break;
                case 0:
                    System.out.println("Goodbye!");
                    break;
                default:
                    System.out.println("Invalid choice. Pick 0 to 5.");
            }
        } while (choice != 0);

        input.close();
    }
}