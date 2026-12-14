package software.ulpgc.kata5;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class Main {
    private static final int PORT = 8080;

    public static void main(String[] args) throws IOException, InterruptedException {
        String node = System.getenv("NODE_ID");
        String version = System.getenv("CATALOG_VERSION");
        String service = "catalogo-" + version;
        String address = InetAddress.getLocalHost().getHostAddress();

        String catalog = """
                {"version":"%s","libros":["La torre","El jardin"]}
                """.formatted(version);

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/health", exchange -> respond(exchange, node, "{\"status\":\"ok\"}"));
        server.createContext("/libros", exchange -> respond(exchange, node, catalog));
        server.start();

        try {
            register(service, node, address);
            System.out.println("Registrado en Consul: " + node + " (" + service + ")");
        } catch (IOException | InterruptedException error) {
            server.stop(0);
            throw error;
        }
    }

    private static void respond(HttpExchange exchange, String node, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        try (exchange) {
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.getResponseHeaders().set("X-Node", node);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private static void register(String service, String node, String address)
            throws IOException, InterruptedException {
        String json = """
                {
                  "ID": "%s",
                  "Name": "%s",
                  "Address": "%s",
                  "Port": %d,
                  "Check": {
                    "HTTP": "http://%s:%d/health",
                    "Interval": "2s",
                    "Timeout": "1s"
                  }
                }
                """.formatted(node, service, address, PORT, address, PORT);

        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://consul:8500/v1/agent/service/register"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();

        try (HttpClient client = HttpClient.newHttpClient()) {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("Consul devolvió HTTP " + response.statusCode()
                        + ": " + response.body());
            }
        }
    }
}