package vn.edu.competency;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Gọi Gemini. Không khai báo công cụ (tools) nào, nên mô hình chỉ trả được chữ, không sửa được gì. */
@Component
class Gemini {

    record Turn(boolean fromUser, String text) {}

    private final String keyFile;
    private final RestClient http;

    Gemini(@Value("${app.gemini.key-file:}") String keyFile, @Value("${app.gemini.base-url}") String baseUrl) {
        this.keyFile = keyFile;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(30)); // lâu hơn thì trả lời theo luật còn hơn bắt người hỏi chờ
        this.http = RestClient.builder().requestFactory(factory).baseUrl(baseUrl).build();
    }

    boolean isConfigured() {
        return !keyFile.isBlank() && Files.isReadable(Path.of(keyFile));
    }

    /** schema: khuôn JSON câu trả lời phải theo; chữ trả về là JSON đó. */
    String reply(String model, String instruction, List<Turn> turns, Map<String, Object> schema) {
        var contents = new ArrayList<Map<String, Object>>();
        for (var t : turns) {
            contents.add(Map.of("role", t.fromUser() ? "user" : "model", "parts", List.of(Map.of("text", t.text()))));
        }
        var body = Map.of(
                "system_instruction", Map.of("parts", List.of(Map.of("text", instruction))),
                "contents", contents,
                // Câu hỏi tra cứu không cần suy luận dài.
                "generationConfig", Map.of("maxOutputTokens", 4096, "thinkingConfig", Map.of("thinkingLevel", "low"),
                        "responseMimeType", "application/json", "responseSchema", schema));
        JsonNode response;
        try {
            response = generate(model, body);
        } catch (HttpServerErrorException.ServiceUnavailable busy) { // quá tải thường chỉ thoáng qua: thử thêm một lần
            pause();
            response = generate(model, body);
        }
        var text = new StringBuilder();
        if (response != null) {
            for (var part : response.path("candidates").path(0).path("content").path("parts")) {
                if (!part.path("thought").asBoolean(false)) {
                    text.append(part.path("text").asString(""));
                }
            }
        }
        if (text.isEmpty()) {
            throw new IllegalStateException("Gemini không trả về chữ nào");
        }
        return text.toString().strip();
    }

    private JsonNode generate(String model, Map<String, Object> body) {
        return http.post()
                .uri("/v1beta/models/{model}:generateContent", model)
                .header("x-goog-api-key", key())
                .body(body)
                .retrieve()
                .body(JsonNode.class);
    }

    private static void pause() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Đọc mỗi lần gọi: đổi khóa trong tệp là có tác dụng ngay, khóa không nằm trong cấu hình hay log.
    private String key() {
        try {
            return Files.readString(Path.of(keyFile)).strip();
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được tệp khóa Gemini");
        }
    }
}
