package kakuro;

import java.util.*;

/**
 * Reads the grid sent by the frontend and holds the Kakuro rules.
 * Digits are stored as bit masks: bit d is set when digit d is in the set.
 */
public class Puzzle {
    static final int ALL = 0b1111111110;          // digits 1..9

    record Run(int target, int[] cells, boolean across) {}

    final int size;                               // number of white cells
    final int[] row, col;
    final Run[][] runsOf;                         // the across and down run of each cell
    final int[][] neighbours;                     // cells sharing a run
    final List<Run> runs = new ArrayList<>();

    public Puzzle(Object gridJson) {
        List<?> grid = asList(gridJson);
        int height = grid.size();
        check(height >= 2 && height <= 41, "Grid must have 2 to 41 rows");
        int width = asList(grid.get(0)).size();
        check(width >= 2 && width <= 41, "Grid must have 2 to 41 columns");

        Map<?, ?>[][] cells = new Map<?, ?>[height][width];
        int[][] id = new int[height][width];
        List<int[]> positions = new ArrayList<>();
        for (int r = 0; r < height; r++) {
            List<?> line = asList(grid.get(r));
            check(line.size() == width, "All rows must have the same length");
            for (int c = 0; c < width; c++) {
                check(line.get(c) instanceof Map, "Every cell must be an object");
                cells[r][c] = (Map<?, ?>) line.get(c);
                Object type = cells[r][c].get("type");
                check("white".equals(type) || "clue".equals(type) || "block".equals(type), "Unknown cell type");
                id[r][c] = -1;
                if ("white".equals(type)) {
                    id[r][c] = positions.size();
                    positions.add(new int[] {r, c});
                }
            }
        }

        size = positions.size();
        check(size > 0, "The puzzle has no white cells");
        row = new int[size];
        col = new int[size];
        for (int i = 0; i < size; i++) {
            row[i] = positions.get(i)[0];
            col[i] = positions.get(i)[1];
        }

        runsOf = new Run[size][2];
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                if (!"clue".equals(cells[r][c].get("type"))) continue;
                addRun(cells[r][c].get("right"), id, r, c, 0, 1);
                addRun(cells[r][c].get("down"), id, r, c, 1, 0);
            }
        }

        neighbours = new int[size][];
        for (int i = 0; i < size; i++) {
            check(runsOf[i][0] != null && runsOf[i][1] != null, "A white cell is missing an across or down clue");
            Set<Integer> set = new LinkedHashSet<>();
            for (Run run : runsOf[i]) for (int j : run.cells()) if (j != i) set.add(j);
            neighbours[i] = set.stream().mapToInt(Integer::intValue).toArray();
        }
    }

    private void addRun(Object clue, int[][] id, int r, int c, int dr, int dc) {
        List<Integer> found = new ArrayList<>();
        for (int y = r + dr, x = c + dc; y < id.length && x < id[0].length && id[y][x] >= 0; y += dr, x += dc) {
            found.add(id[y][x]);
        }
        if (clue == null) return;                 // white cells without a clue are caught later
        check(clue instanceof Double d && d == Math.floor(d) && d >= 1 && d <= 45, "Clues must be 1 to 45");
        check(!found.isEmpty() && found.size() <= 9, "A run must have 1 to 9 cells");
        Run run = new Run(((Double) clue).intValue(), found.stream().mapToInt(Integer::intValue).toArray(), dr == 0);
        runs.add(run);
        for (int i : run.cells()) runsOf[i][dr] = run;
    }

    private static List<?> asList(Object value) {
        check(value instanceof List, "The grid must be a 2D array");
        return (List<?>) value;
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    // ---------- Rules ----------

    /** Why digit d cannot go in this cell, judging by one run. Null means it can. */
    private String problem(Run run, int[] values, int cell, int d) {
        int sum = d, used = 1 << d, empty = 0;
        for (int j : run.cells()) {
            if (j == cell) continue;
            int v = values[j];
            if (v == 0) { empty++; continue; }
            if (v == d) return "it repeats in the " + name(run) + " run";
            sum += v;
            used |= 1 << v;
        }
        // Smallest and largest totals the empty cells can still add, using different digits
        int min = 0, max = 0;
        for (int x = 1, n = 0; n < empty; x++) if ((used & 1 << x) == 0) { min += x; n++; }
        for (int x = 9, n = 0; n < empty; x--) if ((used & 1 << x) == 0) { max += x; n++; }
        if (sum + min > run.target()) return "the " + name(run) + " sum would pass " + run.target();
        if (sum + max < run.target()) return "the " + name(run) + " run could not reach " + run.target();
        return null;
    }

    private static String name(Run run) { return run.across() ? "across" : "down"; }

    String reason(int[] values, int cell, int d) {
        String first = problem(runsOf[cell][0], values, cell, d);
        return first != null ? first : problem(runsOf[cell][1], values, cell, d);
    }

    /** Digits allowed in an empty cell: no repeats and both sums still reachable. */
    int candidates(int[] values, int cell) {
        int mask = 0;
        for (int d = 1; d <= 9; d++) if (reason(values, cell, d) == null) mask |= 1 << d;
        return mask;
    }

    /**
     * Run bound: the lowest and highest totals the run can really reach when every
     * cell must take a different digit from its own domain. If the clue lies outside
     * [lowest, highest], no completion of this board can satisfy it.
     */
    boolean withinBounds(Run run, int[] domains) {
        int[] low = new int[1024], high = new int[1024];
        boolean[] done = new boolean[1024];
        bounds(run, domains, 0, 0, low, high, done);
        return low[0] <= run.target() && run.target() <= high[0];
    }

    private void bounds(Run run, int[] domains, int k, int used, int[] low, int[] high, boolean[] done) {
        if (done[used]) return;                   // k is always the number of digits in 'used'
        done[used] = true;
        if (k == run.cells().length) return;      // low = high = 0
        low[used] = 1000;
        high[used] = -1000;
        for (int m = domains[run.cells()[k]] & ~used; m != 0; m &= m - 1) {
            int d = Integer.numberOfTrailingZeros(m), next = used | 1 << d;
            bounds(run, domains, k + 1, next, low, high, done);
            low[used] = Math.min(low[used], d + low[next]);
            high[used] = Math.max(high[used], d + high[next]);
        }
    }

    /** Independent final check of a finished board. */
    boolean isSolution(int[] values) {
        for (Run run : runs) {
            int sum = 0, used = 0;
            for (int i : run.cells()) {
                int v = values[i];
                if (v < 1 || v > 9 || (used & 1 << v) != 0) return false;
                used |= 1 << v;
                sum += v;
            }
            if (sum != run.target()) return false;
        }
        return true;
    }
}
