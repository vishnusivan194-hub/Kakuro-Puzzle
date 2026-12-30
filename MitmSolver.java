package kakuro;

import java.util.*;
import java.util.function.Predicate;

/**
 * Algorithm 4: meet-in-the-middle branch and bound.
 * The cells are cut into groups A and B. Every valid assignment of A is stored in a
 * hash table keyed by its sums on the runs that cross the cut. Each assignment of B
 * looks up the complementary sums, then the used-digit masks must not overlap.
 */
public class MitmSolver extends Solver {
    private static final int MAX_STORED = 200_000;

    private record Partial(int[] values, int[] used) {}

    private final Map<List<Integer>, List<Partial>> table = new HashMap<>();
    private final List<Puzzle.Run> crossing = new ArrayList<>();
    private int[] group, values, answer;
    private int stored;

    MitmSolver() {
        super("Partials A", "Partials B", "Pairs tested", "Pairs rejected", "Successful matches");
    }

    @Override
    protected int[] search() {
        split();
        values = new int[puzzle.size];
        enumerate(0, null, this::store);
        if (stored == 0 || stopped()) return null;
        values = new int[puzzle.size];
        enumerate(1, null, this::probe);
        return answer;
    }

    /** Row-major cut near the middle (40% to 60%) that crosses the fewest runs. */
    private void split() {
        int cut = puzzle.size / 2, fewest = Integer.MAX_VALUE;
        for (int c = Math.max(1, puzzle.size * 2 / 5); c <= puzzle.size * 3 / 5; c++) {
            int n = 0;
            for (Puzzle.Run run : puzzle.runs) if (crosses(run, c)) n++;
            if (n < fewest) { fewest = n; cut = c; }
        }
        group = new int[puzzle.size];
        for (int i = cut; i < puzzle.size; i++) group[i] = 1;
        for (Puzzle.Run run : puzzle.runs) if (crosses(run, cut)) crossing.add(run);
    }

    private static boolean crosses(Puzzle.Run run, int cut) {
        return Arrays.stream(run.cells()).anyMatch(i -> i < cut)
                && Arrays.stream(run.cells()).anyMatch(i -> i >= cut);
    }

    /** Depth-first over one group. Returns true when the whole search should end. */
    private boolean enumerate(int side, Node node, Predicate<Node> complete) {
        int cell = -1, mask = 0;
        for (int i = 0; i < puzzle.size; i++) {
            if (group[i] != side || values[i] != 0) continue;
            int m = puzzle.candidates(values, i);
            if (cell < 0 || Integer.bitCount(m) < Integer.bitCount(mask)) { cell = i; mask = m; }
        }
        if (cell < 0) return complete.test(node);
        event("node", node, cell, 0, "group " + (side == 0 ? "A" : "B"));
        for (int m = mask; m != 0; m &= m - 1) {
            if (stop()) return true;
            int d = Integer.numberOfTrailingZeros(m);
            values[cell] = d;
            Node child = new Node(node, cell, d);
            int c = cell;
            if (Arrays.stream(puzzle.neighbours[c]).anyMatch(j -> values[j] == 0 && puzzle.candidates(values, j) == 0)) {
                event("prune", child, cell, d, "sum bounds leave a crossing cell empty");
            } else {
                event("place", child, cell, d, "within bounds");
                if (enumerate(side, child, complete)) return true;
                event("undo", node, cell, d, "group branch finished, try the next digit");
            }
            values[cell] = 0;
        }
        return false;
    }

    private Partial partial(int side) {
        int[] used = new int[crossing.size()];
        for (int k = 0; k < used.length; k++)
            for (int i : crossing.get(k).cells()) if (group[i] == side) used[k] |= 1 << values[i];
        return new Partial(values.clone(), used);
    }

    private static int sum(int mask) {
        int total = 0;
        for (int m = mask; m != 0; m &= m - 1) total += Integer.numberOfTrailingZeros(m);
        return total;
    }

    private static String describe(Partial p) {
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < p.used.length; k++) {
            out.append(" [sum ").append(sum(p.used[k])).append(", used ");
            for (int d = 1; d <= 9; d++) if ((p.used[k] & 1 << d) != 0) out.append(d);
            out.append(']');
        }
        return out.toString();
    }

    private boolean store(Node node) {
        Partial p = partial(0);
        List<Integer> key = new ArrayList<>();
        for (int mask : p.used) key.add(sum(mask));
        table.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
        count("Partials A", 1);
        event("partialA", node, -1, 0, "#" + ++stored + describe(p));
        if (stored >= MAX_STORED) { halt(); return true; }   // memory guard
        return false;
    }

    private boolean probe(Node node) {
        Partial b = partial(1);
        count("Partials B", 1);
        event("partialB", node, -1, 0, describe(b));
        List<Integer> need = new ArrayList<>();
        for (int k = 0; k < b.used.length; k++) need.add(crossing.get(k).target() - sum(b.used[k]));
        for (Partial a : table.getOrDefault(need, List.of())) {
            count("Pairs tested", 1);
            boolean overlap = false;
            for (int k = 0; k < b.used.length; k++) overlap |= (a.used[k] & b.used[k]) != 0;
            int[] joined = values.clone();
            Node both = node;
            for (int i = 0; i < puzzle.size; i++) {
                if (group[i] != 0) continue;
                joined[i] = a.values[i];
                both = new Node(both, i, joined[i]);
            }
            if (!overlap && puzzle.isSolution(joined)) {
                count("Successful matches", 1);
                event("match", both, -1, 0, "sums complement, digits distinct");
                answer = joined;
                return true;
            }
            count("Pairs rejected", 1);
            event("mismatch", both, -1, 0, "a digit repeats across the cut");
        }
        return false;
    }

    @Override
    protected Map<String, Object> extras() {
        return group == null ? Map.of() : Map.of("groups", Arrays.stream(group).boxed().toList());
    }
}
