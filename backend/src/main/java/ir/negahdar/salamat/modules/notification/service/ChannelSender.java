package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.modules.notification.model.NotificationChannel;

/**
 * ارسال‌کننده یک کانال (پیامک یا ایمیل). اگر کانال پیکربندی نشده باشد
 * isConfigured=false برمی‌گردد تا سرویس یادآوری بدون کرش، وضعیت
 * «پیکربندی نشده» را در لاگ ثبت کند.
 */
public interface ChannelSender {

    NotificationChannel channel();

    boolean isConfigured();

    /** ارسال واقعی؛ در صورت خطا Exception پرتاب می‌شود و متن آن در لاگ می‌نشیند. */
    void send(String destination, String subject, String message) throws Exception;
}
