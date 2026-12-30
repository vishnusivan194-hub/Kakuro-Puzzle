package kakuro;

/**
 * Algorithm 2: MRV + degree heuristic backtracking.
 * The next cell is chosen again at every step: fewest remaining digits (MRV),
 * ties broken by the most empty crossing cells (degree).
 */
public class MrvDegreeSolver extends Solver {
    private int[] values;

    MrvDegreeSolver() { super("Variable selections", "Candidate evaluations", "Candidates eliminated", "Domain failures"); }

    @Override
    protected int[] search() {
        values = new int[puzzle.size];
        return fill(0, null) ? values : null;
    }

    private boolean fill(int filled, Node node) {
        if (filled == puzzle.size) return true;
        event("node", node, -1, 0, null);

        int best = -1, bestMask = 0, bestCount = 10, bestDegree = -1;
        for (int i = 0; i < puzzle.size; i++) {
            if (values[i] != 0) continue;
            int mask = puzzle.candidates(values, i);
            int count = Integer.bitCount(mask);
            if (count == 0) {                     // early failure
                count("Domain failures", 1);
                event("fail", node, i, 0, "this empty cell has no digit left");
                return false;
            }
            if (count > bestCount) continue;
            int degree = 0;
            for (int j : puzzle.neighbours[i]) if (values[j] == 0) degree++;
            if (count < bestCount || degree > bestDegree) {
                best = i;
                bestMask = mask;
                bestCount = count;
                bestDegree = degree;
            }
        }

        count("Variable selections", 1);
        event("select", node, best, 0, "MRV " + bestCount + " choice(s), degree " + bestDegree);
        for (int d = 1; d <= 9 && !stop(); d++) {
            count("Candidate evaluations", 1);
            if ((bestMask & 1 << d) == 0) {
                count("Candidates eliminated", 1);
                event("reject", node, best, d, puzzle.reason(values, best, d));
                continue;
            }
            values[best] = d;
            Node child = new Node(node, best, d);
            event("place", child, best, d, null);
            if (fill(filled + 1, child)) return true;
            values[best] = 0;
            if (!stopped()) event("undo", node, best, d, "no completion below it");
        }
        return false;
    }
}
