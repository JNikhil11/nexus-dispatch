import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Paths;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;

public class NexusDispatchEngine {
    // Keep your API key here!
    private static final String API_KEY = "AIzaSyCLWX11O1wgVULLjnG3LX6v4hnuSQk8pVA"; 
    private static final String GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3-flash-preview:generateContent?key=" + API_KEY;

    public static void main(String[] args) throws Exception {
        // Read the port Google assigns, or default to 8080
        String portEnv = System.getenv("PORT");
        int port = (portEnv != null) ? Integer.parseInt(portEnv) : 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/simulate", new MyHandler());
        server.setExecutor(null); 
        server.start();
        System.out.println("Nexus Backend running! Listening on http://localhost:8081");
        System.out.println("Waiting for you to click the button in Chrome...");
    }

    static class MyHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange t) {
            try {
                System.out.println("\n[SERVER] --> Incoming request received from dashboard!");
                
               // Handle CORS preflight (Browser safety check)
                if (t.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
                    t.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                    t.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
                    t.getResponseHeaders().add("Access-Control-Allow-Headers", "*"); // <-- ADD THIS LINE
                    t.sendResponseHeaders(204, -1);
                    return;
                }

                String scheduleState = new String(Files.readAllBytes(Paths.get("schedule_state.json")));
                String disruptionEvent = new String(Files.readAllBytes(Paths.get("disruption_event.json")));

                String prompt = "Analyze this logistics state and resolve all active disruptions:\\n" 
                              + scheduleState + "\\n\\n" + disruptionEvent;
                
                // Bulletproof cleaner for hidden text characters
                String safeText = prompt.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "").replace("\n", "\\n");

                String requestBody = "{\n" +
                        "  \"system_instruction\": {\n" +
                        "    \"parts\": [\n" +
                        "      {\n" +
                        "        \"text\": \"You are Nexus, an elite logistics AI. You must respond ONLY with a raw JSON object. Do not use markdown formatting. You MUST use this exact schema:\\n{ \\\"critical_interventions\\\": [ { \\\"truck_id\\\": \\\"...\\\", \\\"status_update\\\": \\\"...\\\", \\\"new_destination\\\": \\\"...\\\", \\\"target_arrival_time\\\": \\\"...\\\", \\\"ai_reasoning\\\": \\\"...\\\" } ] }\"\n" +
                        "      }\n" +
                        "    ]\n" +
                        "  },\n" +
                        "  \"contents\": [{\n" +
                        "    \"parts\": [{\n" +
                        "      \"text\": \"" + safeText + "\"\n" +
                        "    }]\n" +
                        "  }]\n" +
                        "}";

                System.out.println("[SERVER] --> Calling Gemini API...");
                HttpClient client = HttpClient.newHttpClient();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(GEMINI_URL))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                String responseBody = response.body();
                
                System.out.println("[SERVER] --> Gemini replied with Status: " + response.statusCode());
                
                // If Google rejects it, print the exact reason
                if (response.statusCode() != 200) {
                    System.out.println("[SERVER] --> API ERROR DETAILS: " + responseBody);
                }

                t.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
                t.getResponseHeaders().add("Content-Type", "application/json");
                t.sendResponseHeaders(200, responseBody.length());
                
                OutputStream os = t.getResponseBody();
                os.write(responseBody.getBytes());
                os.close();
                System.out.println("[SERVER] --> Data successfully sent back to Dashboard!");

            } catch (Exception e) {
                System.out.println("[SERVER ERROR] --> " + e.getMessage());
                e.printStackTrace();
            }
        }
    }
}