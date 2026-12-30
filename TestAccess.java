package kakuro;

/** Lets the test call the solvers without starting the server. */
public class TestAccess {
    public static java.util.Map<String, Object> run(String algorithm, Object grid) {
        return Server.create(algorithm).solve(new Puzzle(grid), 20_000);
    }
}
