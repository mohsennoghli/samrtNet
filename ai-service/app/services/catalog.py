"""کاتالوگ خرابی؛ معادل FailureCatalogServiceImpl جاوا."""

from app.infrastructure.db import read_conn


def get_systems() -> list:
    """سیستم‌ها با حالت‌ها و علت‌های تو در تو."""
    with read_conn() as cur:
        cur.execute("SELECT id, code, name FROM failure_systems ORDER BY id")
        systems = [dict(r) for r in cur.fetchall()]
        cur.execute("SELECT id, system_id, code, name FROM failure_modes ORDER BY id")
        modes = [dict(r) for r in cur.fetchall()]
        cur.execute("SELECT id, mode_id, code, name FROM failure_causes ORDER BY id")
        causes = [dict(r) for r in cur.fetchall()]

    causes_by_mode: dict[int, list] = {}
    for cause in causes:
        causes_by_mode.setdefault(cause["mode_id"], []).append(
            {"id": cause["id"], "code": cause["code"], "name": cause["name"]}
        )
    modes_by_system: dict[int, list] = {}
    for mode in modes:
        modes_by_system.setdefault(mode["system_id"], []).append(
            {
                "id": mode["id"],
                "code": mode["code"],
                "name": mode["name"],
                "causes": causes_by_mode.get(mode["id"], []),
            }
        )
    return [
        {
            "id": system["id"],
            "code": system["code"],
            "name": system["name"],
            "modes": modes_by_system.get(system["id"], []),
        }
        for system in systems
    ]
