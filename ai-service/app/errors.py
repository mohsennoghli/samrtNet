"""خطاهای برنامه؛ معادل GlobalExceptionHandler جاوا.

پاسخ خطا یکدست است: {"message": ..., "timestamp": ...}
و وضعیت HTTP مثل جاوا است: 404 یافت نشد، 409 تعارض، 400 درخواست
نامعتبر/وضعیت نامجاز، 401 احراز هویت، 403 دسترسی، 423 قفل حساب.
"""

from datetime import datetime


class ApiError(Exception):
    """خطای برنامه با وضعیت HTTP و پیام فارسی."""

    def __init__(self, status: int, message: str):
        super().__init__(message)
        self.status = status
        self.message = message


class NotFoundError(ApiError):
    def __init__(self, message: str):
        super().__init__(404, message)


class ConflictError(ApiError):
    def __init__(self, message: str):
        super().__init__(409, message)


class BadRequestError(ApiError):
    def __init__(self, message: str):
        super().__init__(400, message)


class UnauthorizedError(ApiError):
    def __init__(self, message: str = "توکن نامعتبر است یا منقضی شده است"):
        super().__init__(401, message)


class ForbiddenError(ApiError):
    def __init__(self, message: str = "دسترسی ندارید"):
        super().__init__(403, message)


class LockedError(ApiError):
    def __init__(self, message: str):
        super().__init__(423, message)


def error_body(message: str) -> dict:
    """بدنه خطا مثل GlobalExceptionHandler جاوا."""
    return {"message": message, "timestamp": datetime.now().isoformat()}
