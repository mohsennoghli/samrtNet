-- V6: ثبت نتیجه کار در دستور کار (تاریخ انجام، علت تأخیر، شرح نتیجه)
ALTER TABLE work_orders ADD COLUMN completed_at TIMESTAMP;
ALTER TABLE work_orders ADD COLUMN delay_reason VARCHAR(500);
ALTER TABLE work_orders ADD COLUMN completion_notes TEXT;
