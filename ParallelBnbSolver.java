package kakuro;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * Algorithm 3: parallel heuristic-guided best-first branch and bound.
 * Branch: one child per digit of the cell chosen by MRV, ties broken by connectivity.
 * Bound:  drop a child if any run's clue is outside [lowest, highest] reachable total.
 * Select: expand the live board with the lowest heuristic score (estimated search space left).
 * The heuristics only decide the order. Only the bound is allowed to remove a board.
 */
public class ParallelBnbSolver extends Solver {

    private record Live(int[] values, int[] domains, int filled, double cost, Node node)
            implements Comparable<Live> {
        public int compareTo(Live other) {
            int byCost = Double.compare(cost, other.cost);
            return byCost != 0 ? byCost : other.filled - filled;
        }
    }

    private final AtomicInteger maxLive = new AtomicInteger();
    private final AtomicReference<int[]> answer = new AtomicReference<>();   // first solution wins

    ParallelBnbSolver() { super("Parallel tasks", "Threads", "Dead ends", "Largest live list"); }

    @Override
    protected int[] search() {
        int[] values = new int[puzzle.size], domains = new int[puzzle.size];
        for (int i = 0; i < puzzle.size; i++) {
            domains[i] = puzzle.candidates(values, i);
            if (domains[i] == 0) return null;
        }
        for (Puzzle.Run run : puzzle.runs) if (!puzzle.withinBounds(run, domains)) return null;

        int threads = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors()));
        count("Threads", threads);

        // Step 1: expand on one thread until there is enough independent work
        PriorityQueue<Live> frontier = new PriorityQueue<>();
        frontier.add(new Live(values, domains, 0, 0, null));
        while (!frontier.isEmpty() && frontier.size() < threads * 4 && answer.get() == null && !stop()) {
            expand(frontier.poll(), frontier);
        }

        // Step 2: each waiting board becomes a task with its own private live list
        if (answer.get() == null && !frontier.isEmpty()) {
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            List<Future<?>> futures = new ArrayList<>();
            try {
                while (!frontier.isEmpty()) {
                    Live start = frontier.poll();
                    count("Parallel tasks", 1);
                    futures.add(pool.submit(() -> {
                        PriorityQueue<Live> own = new PriorityQueue<>();
                        own.add(start);
                        while (!own.isEmpty() && answer.get() == null && !stop()) expand(own.poll(), own);
                    }));
                }
                for (Future<?> future : futures) future.get();   // also reports task errors
            } catch (InterruptedException | ExecutionException e) {
                throw new IllegalStateException("Parallel search failed", e);
            } finally {
                pool.shutdownNow();
            }
        }
        count("Largest live list", maxLive.get());
        return answer.get();
    }

    private void expand(Live board, PriorityQueue<Live> list) {
        if (board.filled == puzzle.size) {
            answer.compareAndSet(null, board.values);
            return;
        }
        int cell = chooseCell(board);
        event("node", board.node, cell, 0, "branch on this cell");

        int added = 0;
        for (int m = board.domains[cell]; m != 0 && answer.get() == null; m &= m - 1) {
            int d = Integer.numberOfTrailingZeros(m);
            int[] values = board.values.clone(), domains = board.domains.clone();
            values[cell] = d;
            domains[cell] = 1 << d;
            Node child = new Node(board.node, cell, d);
            String failure = bound(values, domains, cell);
            if (failure != null) {
                event("prune", child, cell, d, failure);
                continue;
            }
            double cost = score(values, domains);
            list.add(new Live(values, domains, board.filled + 1, cost, child));
            added++;
            event("place", child, cell, d, "kept, within bounds, heuristic score " + Math.round(cost * 10) / 10.0);
        }
        if (added == 0) count("Dead ends", 1);   // best-first never rolls back
        maxLive.accumulateAndGet(list.size(), Math::max);
    }

    /** Heuristic 1 (MRV): fewest digits. Heuristic 2 (connectivity): most filled crossing cells. */
    private int chooseCell(Live board) {
        int best = -1, bestCount = 10, bestLinks = -1;
        for (int i = 0; i < puzzle.size; i++) {
            if (board.values[i] != 0) continue;
            int count = Integer.bitCount(board.domains[i]);
            if (count > bestCount) continue;
            int links = 0;
            for (int j : puzzle.neighbours[i]) if (board.values[j] != 0) links++;
            if (count < bestCount || links > bestLinks) {
                best = i;
                bestCount = count;
                bestLinks = links;
            }
        }
        return best;
    }

    /** Heuristic 3: log of the number of digit combinations still open. Lower is better. */
    private double score(int[] values, int[] domains) {
        double total = 0;
        for (int i = 0; i < puzzle.size; i++) {
            if (values[i] == 0) total += Math.log(Integer.bitCount(domains[i]));
        }
        return total;
    }

    /** Narrows the crossing cells, then checks the bounds of every run that changed. */
    private String bound(int[] values, int[] domains, int cell) {
        Set<Puzzle.Run> changed = new LinkedHashSet<>(Arrays.asList(puzzle.runsOf[cell]));
        for (int j : puzzle.neighbours[cell]) {
            if (values[j] != 0) continue;
            int narrowed = domains[j] & puzzle.candidates(values, j);
            if (narrowed == 0) return "a crossing cell would have no digit";
            if (narrowed != domains[j]) {
                domains[j] = narrowed;
                changed.addAll(Arrays.asList(puzzle.runsOf[j]));
            }
        }
        for (Puzzle.Run run : changed) {
            if (!puzzle.withinBounds(run, domains)) return "clue " + run.target() + " is outside the run's bounds";
        }
        return null;
    }
}
