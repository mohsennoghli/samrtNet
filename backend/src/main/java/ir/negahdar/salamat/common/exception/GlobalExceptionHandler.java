package ir.negahdar.salamat.common.exception;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** پاسخ خطای یکدست: {message, timestamp} */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(NotFoundException ex) {
        return error(ex.getMessage(), HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(ConflictException ex) {
        return error(ex.getMessage(), HttpStatus.CONFLICT);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Map<String, Object>> handleForbidden(ForbiddenException ex) {
        return error(ex.getMessage(), HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        return error(ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    /** خطای احراز هویت Spring Security (ورود ناموفق، کاربر غیرفعال) → 401 */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> handleAuthentication(AuthenticationException ex) {
        String message = ex instanceof DisabledException
                ? "این کاربر غیرفعال شده است"
                : ex.getMessage();
        return error(message, HttpStatus.UNAUTHORIZED);
    }

    /** حساب موقتاً قفل شده است → 423 */
    @ExceptionHandler(LockedException.class)
    public ResponseEntity<Map<String, Object>> handleLocked(LockedException ex) {
        return error(ex.getMessage(), HttpStatus.LOCKED);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalState(IllegalStateException ex) {
        return error(ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    /** خطای اعتبارسنجی فرم: فقط پیام‌های فارسی فیلدها، بدون نام انگلیسی فیلد */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getDefaultMessage())
                .distinct()
                .collect(Collectors.joining("؛ "));
        return error(message, HttpStatus.BAD_REQUEST);
    }

    /** بدنه درخواست خوانا نیست (مثلاً تاریخ یا وضعیت نامعتبر) → 400 فارسی به‌جای 500 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleNotReadable(HttpMessageNotReadableException ex) {
        return error("داده ارسالی معتبر نیست؛ تاریخ‌ها و مقادیر انتخابی فرم را بررسی کنید",
                HttpStatus.BAD_REQUEST);
    }

    /** تداخل یکتایی در دیتابیس (مثلاً ثبت هم‌زمان دو دستگاه با یک کد) → 409 فارسی */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrity(DataIntegrityViolationException ex) {
        return error("این اطلاعات با رکورد دیگری تداخل دارد؛ کد دستگاه و شماره سریال را بررسی کنید",
                HttpStatus.CONFLICT);
    }

    /** فایل بزرگ‌تر از سقف کلی آپلود سرور → 413 فارسی */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxUpload(
            org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        return error("حجم فایل بیشتر از سقف مجاز آپلود است؛ فایل کوچک‌تری انتخاب کنید",
                HttpStatus.PAYLOAD_TOO_LARGE);
    }

    /** بخش اجباری فرم آپلود (فایل/نوع سند) فرستاده نشده است → 400 فارسی */
    @ExceptionHandler({org.springframework.web.multipart.support.MissingServletRequestPartException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, Object>> handleMissingPart(Exception ex) {
        return error("فایل و نوع سند را انتخاب کنید و دوباره تلاش کنید", HttpStatus.BAD_REQUEST);
    }

    /** مقدار انتخابی نامعتبر (مثلاً نوع سند ناشناخته) → 400 فارسی */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ex) {
        return error("مقدار انتخابی معتبر نیست؛ نوع سند را از فهرست انتخاب کنید", HttpStatus.BAD_REQUEST);
    }

    private ResponseEntity<Map<String, Object>> error(String message, HttpStatus status) {
        return ResponseEntity.status(status).body(Map.of(
                "message", message,
                "timestamp", LocalDateTime.now().toString()
        ));
    }
}
