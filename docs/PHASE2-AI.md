# فاز ۲ هوش مصنوعی نگهدار سلامت

دو فاز، در یک مخزن (`samrtNet`) اما دو سرویس:

## فاز مقدماتی — چت دستیار (اسپرینگ)

- بک‌اند: ماژول `assistant` در `backend/src/main/java/ir/negahdar/salamat/modules/assistant/`
  - `AssistantController`: `POST /api/assistant/chat`
  - `AssistantTools`: ابزارها (جستجوی تجهیز، صدور دستور کار، گزارش اعتباربخشی،
    دستور کارهای باز، سرویس‌های سررسیدگذشته، راهنما)
  - `AssistantServiceImpl`: مفسر قانون‌محور فارسی (مدل محلی فعلی)
- فرانت‌اند: `src/components/AssistantChat.tsx` — دکمه شناور + پنل چت با
  دستورهای آماده (یک ضربه) و دکمه «مشاهده» روی نتیجه هر کار.

مدل فعلی بدون سرویس بیرونی و بدون کلید کار می‌کند. وقتی مدل زبانی انتخاب
شد، فقط همین لایه تفسیر جایگزین می‌شود:

1. به `backend/pom.xml` اضافه کن (Spring AI 1.1 برای Spring Boot 4):
   `org.springframework.ai:spring-ai-starter-model-openai` یا
   `spring-ai-starter-model-ollama`
2. کلید را در `application.yml` بگذار (`spring.ai.openai.api-key`) یا آدرس
   Ollama محلی (`spring.ai.ollama.base-url`)؛ داده بیمارستان با Ollama از
   سرور بیرون نمی‌رود.
3. متدهای `AssistantTools` را با `@Tool` به `ChatClient` وصل کن و
   `AssistantServiceImpl` را با فراخوانی مدل جایگزین کن؛ امضای ابزارها
   عوض نمی‌شود.

## فاز کامل — سرویس پایتون (FastAPI)

- پوشه `ai-service/` — تحلیل و پیش‌بینی، نه چت.
- endpointها: `GET /health` ،`GET /stats/mtbf` ،`GET /stats/pareto` ،
  `GET /predict/next-service/{equipment_id}` ،`GET /equipment/{id}/history`
- اجرا: `docker compose up ai-service` (پورت 8000) یا محلی با uvicorn.
- نقشه راه: مدل scikit-learn برای پیش‌بینی خرابی، بعداً RAG روی دفترچه‌های
  راهنما برای راهنمای تعمیر مرحله‌به‌مرحله.

## اجرا

```sh
docker compose up -d          # postgres + backend + frontend + ai-service
```

سرویس `ai-service` اختیاری است؛ اگر بالا نباشد، برنامه اصلی و چت دستیار
بدون مشکل کار می‌کنند.
