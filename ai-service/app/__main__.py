"""اجرای مستقیم سرویس: python -m app

معادل uvicorn app.main:app --host 0.0.0.0 --port 8000 است؛
برای توسعه با بارگذاری خودکار همان دستور uvicorn با --reload را بزنید.
"""

import uvicorn

if __name__ == "__main__":
    uvicorn.run("app.main:app", host="0.0.0.0", port=8000)
