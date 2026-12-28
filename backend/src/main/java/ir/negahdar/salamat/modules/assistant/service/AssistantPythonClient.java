package ir.negahdar.salamat.modules.assistant.service;

import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * کلاینت endpoint تفسیر فرمان در ai-service پایتون.
 *
 * <p>پایتون فقط جمله فارسی را به intent و موجودیت‌ها تبدیل می‌کند و
 * هیچ داده‌ای نمی‌خواند یا اجرا نمی‌کند. اگر سرویس خاموش باشد یا
 * پاسخ ندهد، {@code null} برمی‌گردد تا مفسر قانون‌محور جاوا ادامه دهد
 * و چت از کار نیفتد.</p>
 */
@Service
public class AssistantPythonClient {

    private final RestClient restClient;

    public AssistantPythonClient(
            @Value("${assistant.python.base-url:}") String baseUrl,
            @Value("${assistant.python.timeout-ms:1500}") int timeoutMs) {
        if (baseUrl == null || baseUrl.isBlank()) {
            this.restClient = null;
        } else {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
            factory.setReadTimeout(Duration.ofMillis(timeoutMs));
            this.restClient = RestClient.builder()
                    .baseUrl(baseUrl.replaceAll("/+$", ""))
                    .requestFactory(factory)
                    .build();
        }
    }

    /** تفسیر فرمان با پایتون؛ در هر خطایی null (یعنی fallback جاوا). */
    public ParsedCommand parse(String message) {
        if (restClient == null) {
            return null;
        }
        try {
            ParsedCommand parsed = restClient.post()
                    .uri("/api/assistant/parse-command")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("message", message))
                    .retrieve()
                    .body(ParsedCommand.class);
            return parsed != null && parsed.intent() != null ? parsed : null;
        } catch (Exception e) {
            // خاموش بودن ai-service نباید چت را از کار بیندازد.
            return null;
        }
    }
}
