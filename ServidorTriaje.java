import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

public class ServidorTriaje {

    // 🔑 PON AQUÍ TU TOKEN REAL DE HUGGING FACE (debe empezar con hf_)
    private static final String HF_TOKEN = System.getenv("HF_TOKEN");

    private static final String API_URL = "https://api-inference.huggingface.co/models/MoritzLaurer/mDeBERTa-v3-base-mnli-xnli";

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/api/triaje", new TriajeHandler());
        server.setExecutor(null);
        System.out.println("==================================================");
        System.out.println("🚀 Servidor Java de Triaje activo en http://localhost:8080");
        System.out.println("==================================================");
        server.start();
    }

    static class TriajeHandler implements HttpHandler {
        private final HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                InputStream is = exchange.getRequestBody();
                String requestBody = new String(is.readAllBytes(), StandardCharsets.UTF_8);

                String sintomasText = extraerTexto(requestBody);
                System.out.println("📩 Síntomas recibidos: " + sintomasText);

                String respuestaIA = llamarApiHuggingFace(sintomasText);

                byte[] responseBytes = respuestaIA.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(200, responseBytes.length);

                OutputStream os = exchange.getResponseBody();
                os.write(responseBytes);
                os.close();
            }
        }

        private String extraerTexto(String json) {
            try {
                if (json != null && json.contains("\"sintomas\":")) {
                    int start = json.indexOf("\"sintomas\":") + 11;
                    int end = json.indexOf("\"", start + 1);
                    if (start > 10 && end > start) {
                        return json.substring(start + 1, end);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error extrayendo texto: " + e.getMessage());
            }
            return (json != null && !json.isBlank()) ? json : "sin sintomas";
        }

        private String llamarApiHuggingFace(String texto) {
            if (HF_TOKEN.contains("TU_TOKEN_AQUI") || HF_TOKEN.isBlank()) {
                System.err.println("⚠️ ATENCIÓN: No has configurado tu HF_TOKEN en el código Java. Usando respaldo local.");
                return generarRespaldoLocal(texto);
            }

            try {
                String textoLimpio = texto.replace("\\", "\\\\")
                                          .replace("\"", "\\\"")
                                          .replace("\n", " ")
                                          .replace("\r", " ");

                String jsonInput = String.format(
                    "{\"inputs\": \"%s\", \"parameters\": {\"candidate_labels\": [\"Urgencia Medica\", \"Consulta Prioritaria\", \"Cuidado en Casa\"]}}",
                    textoLimpio
                );

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(API_URL))
                        .header("Authorization", "Bearer " + HF_TOKEN.trim())
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(20))
                        .POST(HttpRequest.BodyPublishers.ofString(jsonInput, StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

                if (response != null && response.statusCode() == 200 && response.body() != null) {
                    System.out.println("✅ Respuesta exitosa de Hugging Face.");
                    return response.body();
                } else {
                    int statusCode = (response != null) ? response.statusCode() : 500;
                    String body = (response != null && response.body() != null) ? response.body() : "Sin respuesta del servidor";
                    System.err.println("⚠️ Error en Hugging Face (HTTP " + statusCode + "): " + body);
                    return generarRespaldoLocal(texto);
                }

            } catch (Exception e) {
                System.err.println("⚠️ Excepción al conectar con la API: " + e.getMessage());
                return generarRespaldoLocal(texto);
            }
        }

        
private String generarRespaldoLocal(String texto) {

    String txt = (texto != null) ? texto.toLowerCase(Locale.ROOT) : "";

    double pUrg = 0.05, pPrio = 0.15, pCasa = 0.80;

    // 1. URGENCIA MEDICA
    if (txt.contains("pecho") ||
        txt.contains("dificultad para respirar") ||
        txt.contains("falta de aire") ||
        txt.contains("ahogo") ||
        txt.contains("desmayo") ||
        txt.contains("inconsciente") ||
        txt.contains("no despierta") ||
        txt.contains("convulsion") ||
        txt.contains("sangrado abundante") ||
        txt.contains("hemorragia") ||
        txt.contains("vomito con sangre") ||
        txt.contains("heces negras") ||
        txt.contains("fractura abierta") ||
        txt.contains("hueso salido") ||
        txt.contains("golpe fuerte en la cabeza") ||
        txt.contains("accidente grave") ||
        txt.contains("herida profunda") ||
        txt.contains("intoxicacion") ||
        txt.contains("sobredosis") ||
        txt.contains("labios morados") ||
        txt.contains("hinchazon de garganta") ||
        txt.contains("dificultad para hablar")) {

        pUrg = 0.92;
        pPrio = 0.06;
        pCasa = 0.02;

    // 2. CONSULTA PRIORITARIA
    } else if (txt.contains("fiebre") ||
               txt.contains("dolor de cabeza") ||
               txt.contains("dolor abdominal") ||
               txt.contains("dolor de estomago") ||
               txt.contains("vomito") ||
               txt.contains("mareo") ||
               txt.contains("diarrea") ||
               txt.contains("dolor de oido") ||
               txt.contains("dolor al orinar") ||
               txt.contains("tos persistente") ||
               txt.contains("dolor de garganta") ||
               txt.contains("posible fractura") ||
               txt.contains("esguince") ||
               txt.contains("hinchazon") ||
               txt.contains("herida") ||
               txt.contains("dolor intenso")) {

        pUrg = 0.10;
        pPrio = 0.81;
        pCasa = 0.09;

    // 3. CUIDADO EN CASA: molestias leves
    } else if (txt.contains("estornudos") ||
               txt.contains("congestion nasal") ||
               txt.contains("moqueo") ||
               txt.contains("picazon leve") ||
               txt.contains("dolor muscular leve") ||
               txt.contains("cansancio leve") ||
               txt.contains("resfriado leve") ||
               txt.contains("tos leve") ||
               txt.contains("acidez leve") ||
               txt.contains("piel reseca") ||
               txt.contains("labios resecos") ||
               txt.contains("molestia leve")) {

        pUrg = 0.02;
        pPrio = 0.08;
        pCasa = 0.90;

    // 4. SINTOMA NO RECONOCIDO
    } else {
        pUrg = 0.10;
        pPrio = 0.80;
        pCasa = 0.10;
    }

    // Generar respuesta JSON
    return String.format(Locale.US,
        "{\"labels\": [\"Urgencia Medica\", \"Consulta Prioritaria\", \"Cuidado en Casa\"], \"scores\": [%.2f, %.2f, %.2f]}",
        pUrg, pPrio, pCasa);
    }
    }
}
 