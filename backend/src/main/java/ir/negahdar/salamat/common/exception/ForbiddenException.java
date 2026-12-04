package ir.negahdar.salamat.common.exception;

/** دسترسی به منبعی که کاربر مالک آن نیست یا نقش لازم را ندارد → 403 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
