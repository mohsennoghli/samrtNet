package ir.negahdar.salamat.modules.prediction.service;

import java.net.Proxy;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * کلاینت محاسبه امتیاز خطر خرابی در ai-service پایتون (گام ۱۹).
 *
 * <p>جاوا ویژگی‌های هر دستگاه را از داده واقعی برنامه حساب و برای
 * پایتون می‌فرستد؛ پایتون فقط امتیاز عامل‌ها را برمی‌گرداند و به
 * دیتابیس دست نمی‌زند. اگر سرویس خاموش باشد یا پاسخ ندهد،
 * {@code null} برمی‌گردد تا جاوا با همان قواعد
 * ({@link FailureRiskScoring}) خودش حساب کند و صفحه از کار نیفتد.</p>
 */
@Service
public class PredictionPythonClient {

    private static final Logger LOG =
            LoggerFactory.getLogger(PredictionPythonClient.class);

    private final RestClient restClient;

    public PredictionPythonClient(
            @Value("${assistant.python.base-url:}") String baseUrl,
            @Value("${assistant.python.timeout-ms:1500}") int timeoutMs) {
        if (baseUrl == null || baseUrl.isBlank()) {
            this.restClient = null;
        } else {
            SimpleClientHttpRequestFactory factory =
                    new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
            factory.setReadTimeout(Duration.ofMillis(timeoutMs));
            // ai-service کنار خود برنامه است؛ پروکسی محیط نباید وسط بیاید.
            factory.setProxy(Proxy.NO_PROXY);
            this.restClient = RestClient.builder()
                    .baseUrl(baseUrl.replaceAll("/+$", ""))
                    .requestFactory(factory)
                    .build();
        }
    }

    public record Result(Long equipmentId, int score,
                         Map<String, Integer> factors) {
    }

    public record Response(String engine, List<Result> results) {
    }

    /**
     * امتیاز عامل‌های همه دستگاه‌ها از پایتون؛ در هر خطایی null
     * (یعنی fallback جاوا با همان قواعد).
     */
    public Map<Long, Map<String, Integer>> scoreAll(
            List<FailureRiskScoring.Features> features) {
        if (restClient == null || features.isEmpty()) {
            return null;
        }
        try {
            List<Map<String, Object>> items = features.stream()
                    .map(PredictionPythonClient::toItem).toList();
            Response response = restClient.post()
                    .uri("/predict/failure-risk")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("items", items))
                    .retrieve()
                    .body(Response.class);
            if (response == null || response.results() == null
                    || response.results().size() != features.size()) {
                return null;
            }
            Map<Long, Map<String, Integer>> byEquipment =
                    new LinkedHashMap<>();
            for (Result result : response.results()) {
                if (result.equipmentId() == null
                        || result.factors() == null) {
                    return null;
                }
                byEquipment.put(result.equipmentId(), result.factors());
            }
            return byEquipment;
        } catch (Exception e) {
            // خاموش بودن ai-service نباید صفحه پیش‌بینی را از کار بیندازد.
            LOG.warn("محاسبه امتیاز خطر در ai-service ناموفق بود؛ "
                    + "fallback جاوا استفاده می‌شود: {}", e.toString());
            return null;
        }
    }

    private static Map<String, Object> toItem(
            FailureRiskScoring.Features f) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("equipmentId", f.equipmentId());
        item.put("ageRatio", f.ageRatio());
        item.put("failures12", f.failures12());
        item.put("failuresPrev12", f.failuresPrev12());
        item.put("mtbfDays", f.mtbfDays());
        item.put("daysSinceLastFailure", f.daysSinceLastFailure());
        item.put("hasActivePmPlan", f.hasActivePmPlan());
        item.put("pmOverdueDays", f.pmOverdueDays());
        item.put("pmDueInDays", f.pmDueInDays());
        item.put("aemScore", f.aemScore());
        item.put("deviceRiskClass", f.deviceRiskClass());
        item.put("costRatio12", f.costRatio12());
        item.put("sameModelFailures90", f.sameModelFailures90());
        item.put("repeatCauseCount12", f.repeatCauseCount12());
        return item;
    }
}
