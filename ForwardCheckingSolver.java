package kakuro;

/**
 * Algorithm 1: constraint-guided backtracking.
 * The cell order is fixed before searching. After each digit, forward checking
 * updates the domains of the crossing cells and fails as soon as one is empty.
 */
public class ForwardCheckingSolver extends Solver {
    private int[] order, values;

    ForwardCheckingSolver() { super("Candidates eliminated", "Domain failures"); }

    @Override
    protected int[] search() {
        values = new int[puzzle.size];
        int[] domains = new int[puzzle.size];
        for (int i = 0; i < puzzle.size; i++) {
            domains[i] = puzzle.candidates(values, i);
            if (domains[i] == 0) return null;
        }
        order = kakuroOrder();
        return place(0, domains, null) ? values : null;
    }

    /** Stay inside the runs already started, then take the tightest clue first. */
    private int[] kakuroOrder() {
        int[] result = new int[puzzle.size], started = new int[puzzle.size];
        boolean[] taken = new boolean[puzzle.size];
        for (int pos = 0; pos < puzzle.size; pos++) {
            int best = -1;
            for (int i = 0; i < puzzle.size; i++) {
                if (taken[i]) continue;
                if (best < 0 || started[i] > started[best]
                        || started[i] == started[best] && slack(i) < slack(best)) best = i;
            }
            result[pos] = best;
            taken[best] = true;
            for (int j : puzzle.neighbours[best]) started[j]++;
        }
        return result;
    }

    /** How far the clues of a cell are from their extreme totals. Small = few combinations. */
    private int slack(int cell) {
        int total = 0;
        for (Puzzle.Run run : puzzle.runsOf[cell]) {
            int n = run.cells().length;
            int min = n * (n + 1) / 2, max = n * (19 - n) / 2;
            total += Math.min(run.target() - min, max - run.target());
        }
        return total;
    }

    private boolean place(int pos, int[] domains, Node node) {
        if (pos == order.length) return true;
        int cell = order[pos];
        event("node", node, cell, 0, null);

        for (int m = domains[cell]; m != 0 && !stop(); m &= m - 1) {
            int d = Integer.numberOfTrailingZeros(m);
            values[cell] = d;
            Node child = new Node(node, cell, d);
            int[] next = domains.clone();
            if (forwardCheck(cell, next)) {
                event("place", child, cell, d, "forward check passed");
                if (place(pos + 1, next, child)) return true;
                if (!stopped()) event("undo", node, cell, d, "no completion below it");
            } else {
                event("prune", child, cell, d, "a crossing cell has no digit left");
            }
            values[cell] = 0;
        }
        return false;
    }

    private boolean forwardCheck(int cell, int[] domains) {
        for (int j : puzzle.neighbours[cell]) {
            if (values[j] != 0) continue;
            int before = domains[j];
            domains[j] &= puzzle.candidates(values, j);
            count("Candidates eliminated", Integer.bitCount(before ^ domains[j]));
            if (domains[j] == 0) { count("Domain failures", 1); return false; }
        }
        return true;
    }
}
