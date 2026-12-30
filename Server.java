package kakuro;

import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.Executors;

/** Serves the frontend files and the solving API on http://localhost:8080 */
public class Server {
    private static final long TIME_LIMIT_MS = 20_000;
    private static Path root;

    public static void main(String[] args) throws IOException {
        root = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8080), 0);
        server.createContext("/api/solve", Server::solve);
        server.createContext("/", Server::file);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("Kakuro running at http://localhost:8080");
    }

    static Solver create(Object name) {
        return switch (String.valueOf(name)) {
            case "forward" -> new ForwardCheckingSolver();
            case "mrv" -> new MrvDegreeSolver();
            case "parallel" -> new ParallelBnbSolver();
            case "mitm" -> new MitmSolver();
            default -> throw new IllegalArgumentException("Unknown algorithm");
        };
    }

    private static void solve(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!exchange.getRequestMethod().equals("POST")) {
                send(exchange, 405, "application/json", "{\"error\":\"Use POST\"}".getBytes());
                return;
            }
            int status = 200;
            Object reply;
            try {
                byte[] body = exchange.getRequestBody().readNBytes(1_000_001);
                if (body.length > 1_000_000) throw new IllegalArgumentException("Request too large");
                Object request = Json.parse(new String(body, StandardCharsets.UTF_8));
                if (!(request instanceof Map<?, ?> map)) throw new IllegalArgumentException("Expected an object");
                Solver solver = create(map.get("algorithm"));
                reply = solver.solve(new Puzzle(map.get("grid")), TIME_LIMIT_MS);
            } catch (IllegalArgumentException e) {
                status = 400;
                reply = Map.of("error", e.getMessage());
            } catch (RuntimeException e) {
                e.printStackTrace();
                status = 500;
                reply = Map.of("error", "The solver failed. See the server window.");
            }
            send(exchange, status, "application/json", Json.write(reply).getBytes(StandardCharsets.UTF_8));
        }
    }

    // Only the frontend files can be downloaded
    private static void file(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            path = path.equals("/") ? "index.html" : path.substring(1);
            Path file = root.resolve(path).normalize();
            boolean allowed = file.equals(root.resolve("index.html")) || file.equals(root.resolve("style.css"))
                    || file.startsWith(root.resolve("js"));
            if (!allowed || !Files.isRegularFile(file)) {
                send(exchange, 404, "text/plain", "Not found".getBytes());
                return;
            }
            String type = path.endsWith(".js") ? "text/javascript"
                    : path.endsWith(".css") ? "text/css" : "text/html";
            send(exchange, 200, type + "; charset=utf-8", Files.readAllBytes(file));
        }
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
