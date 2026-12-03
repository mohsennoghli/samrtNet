package ir.negahdar.salamat.common.exception;

/** حساب به دلیل ورودهای ناموفق متوالی موقتاً قفل شده است (HTTP 423). */
public class LockedException extends RuntimeException {
    public LockedException(String message) {
        super(message);
    }
}
