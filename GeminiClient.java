import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

/**
 * The LLM component: sends a prompt to the Gemini API and returns the reply text.
 */
public class GeminiClient {
    // Check Google AI Studio for the current model names if this one gives a 404 or a rate-limit error
    private static final String MODEL = "gemini-3.8-flash";

    private static final String API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent";

    // Read from an environment variable (quick alternative: put your key in quotes here)
    private static final String API_KEY = System.getenv("GEMINI_API_KEY");

    @SuppressWarnings("unchecked")
    public static String ask(String prompt) throws Exception {
        String body = "{\"contents\":[{\"parts\":[{\"text\":" + jsonString(prompt) + "}]}]}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .header("x-goog-api-key", API_KEY)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {   // helps debug a bad key / wrong model / rate limit
            return "Gemini API returned HTTP " + response.statusCode() + ": " + response.body();
        }

        // Response shape: { "candidates": [ { "content": { "parts": [ { "text": "..." } ] } } ] }
        Map<String, Object> root = (Map<String, Object>) MiniJson.parse(response.body());
        List<Object> candidates = (List<Object>) root.get("candidates");
        Map<String, Object> content = (Map<String, Object>) ((Map<String, Object>) candidates.get(0)).get("content");
        List<Object> parts = (List<Object>) content.get("parts");

        StringBuilder reply = new StringBuilder();
        for (Object part : parts) {
            Object text = ((Map<String, Object>) part).get("text");
            if (text != null) {
                reply.append(text);
            }
        }
        return reply.toString();
    }

    /** Wraps text in quotes and escapes it so it is safe inside a JSON body. */
    private static String jsonString(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append("\"").toString();
    }
}
