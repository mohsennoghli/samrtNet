package ir.negahdar.salamat.modules.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.notification.model.NotificationChannel;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * ارسال پیامک از طریق پنل کاوه‌نگار:
 * POST {base}/v1/{apiKey}/sms/send.json با receptor و sender و message.
 * کلید API فقط از متغیر محیطی KAVENEGAR_API_KEY خوانده می‌شود.
 */
@Component
public class KavenegarSmsSender implements ChannelSender {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final NotificationProperties properties;
    private final RestClient restClient;

    public KavenegarSmsSender(NotificationProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.SMS;
    }

    @Override
    public boolean isConfigured() {
        return properties.isSmsConfigured();
    }

    @Override
    public void send(String destination, String subject, String message) throws Exception {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("receptor", destination);
        if (properties.getKavenegarSender() != null && !properties.getKavenegarSender().isBlank()) {
            form.add("sender", properties.getKavenegarSender());
        }
        form.add("message", message);

        String body = restClient.post()
                .uri(properties.getKavenegarBaseUrl() + "/v1/"
                        + properties.getKavenegarApiKey() + "/sms/send.json")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(String.class);

        // پاسخ کاوه‌نگار: {"return":{"status":200,"message":"..."},"entries":[...]}
        JsonNode root = MAPPER.readTree(body == null ? "{}" : body);
        int status = root.path("return").path("status").asInt(0);
        if (status != 200) {
            String detail = root.path("return").path("message").asText("");
            throw new IllegalStateException(
                    "پنل پیامک خطا داد (کد " + status + ")" + (detail.isBlank() ? "" : ": " + detail));
        }
    }
}
