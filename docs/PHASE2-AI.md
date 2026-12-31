# فاز ۲ هوش مصنوعی نگهدار سلامت

دو فاز، در یک مخزن (`samrtNet`) اما دو سرویس:

## فاز مقدماتی — چت دستیار (اسپرینگ)

- بک‌اند: ماژول `assistant` در `backend/src/main/java/ir/negahdar/salamat/modules/assistant/`
  - `AssistantController`: `POST /api/assistant/chat`
  - `AssistantTools`: ابزارها (جستجوی تجهیز، صدور دستور کار، گزارش اعتباربخشی،
    دستور کارهای باز، سرویس‌های سررسیدگذشته، راهنما)
  - `AssistantServiceImpl`: مفسر قانون‌محور فارسی (مدل محلی فعلی)
- فرانت‌اند: `src/features/assistant/components/AssistantChat.tsx` — دکمه شناور + پنل چت با
  دستورهای آماده (یک ضربه) و دکمه «مشاهده» روی نتیجه هر کار.

مدل: OpenAI با کلید (انتخاب کاربر، ۲۰۲۶-۱۲-۰۴)؛ مدل پیش‌فرض `gpt-4o-mini`
(ارزان و سریع؛ برای چت ابزارمحور کافی است).

نحوه وصل — هر دو طرف همین الگو را دارند (اول مدل؛ اگر کلید نبود یا تماس
خطا داد، مفسر قانون‌محور جایگزین می‌شود):
- اسپرینگ: `spring-ai-starter-model-openai` (BOM 1.1.8) در pom؛ متدهای
  `AssistantTools` با `@Tool` علامت خورده‌اند؛ `AssistantServiceImpl`
  کلاینت را فقط وقتی می‌سازد که `OPENAI_API_KEY` تنظیم شده باشد.
- پایتون: بسته `openai` در requirements؛ `app/assistant/llm.py` با همان ابزارها و
  همان system prompt؛ اگر کلید یا بسته نباشد، `llm_chat` مقدار None
  برمی‌گرداند و مفسر قانون‌محور جایگزین می‌شود.

کلید (فقط روی سرور، هرگز در مخزن):
1. در platform.openai.com یک API key بساز (حساب OpenAI باید billing فعال داشته باشد).
2. کنار docker-compose.yml یک فایل `.env` بساز (در git نیست) با این خط:
   `OPENAI_API_KEY=sk-...`
   (اختیاری: `OPENAI_MODEL=gpt-4o-mini` — پیش‌فرض همین است.)
3. بک‌اند و ai-service را ری‌استارت کن.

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
