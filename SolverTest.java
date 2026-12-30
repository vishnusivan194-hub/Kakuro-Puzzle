import java.util.*;

/**
 * Reads puzzles (one JSON object per line: {"name":..., "expect":true, "grid":...})
 * and runs all four algorithms on each. Puzzles come from the JavaScript generator.
 */
public class SolverTest {
    public static void main(String[] args) throws Exception {
        var input = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
        String[] names = {"forward", "mrv", "parallel", "mitm"};
        int failures = 0;
        for (String line; (line = input.readLine()) != null; ) {
            Map<?, ?> test = (Map<?, ?>) kakuro.Json.parse(line);
            for (String name : names) {
                Map<String, Object> r = kakuro.TestAccess.run(name, test.get("grid"));
                boolean ok = r.get("solved").equals(test.get("expect")) && !(Boolean) r.get("stopped");
                if (!ok) failures++;
                System.out.println(test.get("name") + " | " + name + " | " + (ok ? "ok" : "FAIL") + " | " + r.get("stats"));
            }
        }
        System.out.println("Failures: " + failures);
        if (failures > 0) System.exit(1);
    }
}
