package kakuro;

import java.util.*;

/** Shared parts: statistics, the replay trace and the search limits. */
public abstract class Solver {
    static final int MAX_STEPS = 5000;

    /** One placed digit, linked to the placement before it. */
    static class Node {
        final Node parent;
        final int cell, value;
        int id = -1;                              // set only if the replay needs it
        Node(Node parent, int cell, int value) {
            this.parent = parent;
            this.cell = cell;
            this.value = value;
        }
    }

    protected Puzzle puzzle;
    private final Map<String, Long> counters = new LinkedHashMap<>();
    private final List<List<Object>> traceNodes = new ArrayList<>(), steps = new ArrayList<>();
    private long totalSteps, deadline, nodeLimit = 3_000_000;
    private volatile long visited;
    private volatile boolean stopped;

    protected Solver(String... extra) {
        for (String s : new String[] {"Nodes visited", "Assignments tried", "Branches explored",
                "Branches pruned", "Backtracks"}) counters.put(s, 0L);
        for (String s : extra) counters.put(s, 0L);
    }

    protected synchronized void count(String name, long n) {
        counters.merge(name, n, Long::sum);
    }

    /** Returns the digits of a solution, or null if none was found. */
    protected abstract int[] search();

    protected Map<String, Object> extras() { return Map.of(); }

    protected boolean stop() {
        if (!stopped && (visited > nodeLimit || System.nanoTime() > deadline)) stopped = true;
        return stopped;
    }

    protected boolean stopped() { return stopped; }

    protected void halt() { stopped = true; }

    /**
     * The only place the shared counters change. Each step stores a snapshot, so the
     * replay always shows exactly what the backend counted.
     * node: a state is expanded. place: a digit passed the checks. prune: a digit was
     * tried and rejected. undo: an accepted digit was rolled back.
     */
    protected synchronized void event(String type, Node node, int cell, int value, String note) {
        switch (type) {
            case "node" -> { count("Nodes visited", 1); visited++; }
            case "place" -> { count("Assignments tried", 1); count("Branches explored", 1); }
            case "prune" -> { count("Assignments tried", 1); count("Branches pruned", 1); }
            case "undo" -> count("Backtracks", 1);
            default -> { }
        }
        totalSteps++;
        if (steps.size() < MAX_STEPS || type.equals("solved")) record(type, node, cell, value, note);
    }

    private void record(String type, Node node, int cell, int value, String note) {
        String at = cell < 0 ? "" : " at row " + puzzle.row[cell] + ", column " + puzzle.col[cell];
        String text = type + (value > 0 ? " " + value : "") + at + (note == null ? "" : ": " + note);
        String thread = Thread.currentThread().getName();
        steps.add(List.of(type, id(node), cell, value, text, new ArrayList<>(counters.values()), thread));
    }

    private int id(Node node) {
        if (node == null) return -1;
        if (node.id < 0) {
            int parent = id(node.parent);
            node.id = traceNodes.size();
            traceNodes.add(List.of(parent, node.cell, node.value));
        }
        return node.id;
    }

    public Map<String, Object> solve(Puzzle input, long timeLimitMs) {
        puzzle = input;
        long start = System.nanoTime();
        deadline = start + timeLimitMs * 1_000_000;
        int[] values = search();
        double ms = (System.nanoTime() - start) / 1e6;
        boolean solved = values != null && puzzle.isSolution(values);

        if (solved) {                             // the replay always ends on the solution
            Node end = null;
            for (int i = 0; i < puzzle.size; i++) end = new Node(end, i, values[i]);
            event("solved", end, -1, 0, null);
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("Time (ms)", Math.round(ms * 100) / 100.0);
        stats.putAll(counters);

        List<Object> cells = new ArrayList<>(), answer = new ArrayList<>();
        for (int i = 0; i < puzzle.size; i++) {
            cells.add(List.of(puzzle.row[i], puzzle.col[i]));
            if (solved) answer.add(values[i]);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("solved", solved);
        result.put("stopped", !solved && stopped);
        result.put("cells", cells);
        result.put("counterNames", new ArrayList<>(counters.keySet()));
        result.put("solution", answer);
        result.put("nodes", traceNodes);
        result.put("steps", steps);
        result.put("totalSteps", totalSteps);
        result.put("stats", stats);
        result.putAll(extras());
        return result;
    }
}
