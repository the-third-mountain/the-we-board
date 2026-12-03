"""Find the inputs provided by independently installed book projects."""

import os
from pathlib import Path


def book_input(project, relative):
    app = Path(__file__).resolve().parents[1]
    prefix = Path(os.environ.get("PREFIX") or Path.home() / ".global").expanduser()
    installed = prefix / "lib" / project / relative
    candidates = (
        app.parent / project / relative,
        app.parent.parent / "alpha-omega" / project / relative,
        installed,
    )
    return next((candidate for candidate in candidates if candidate.exists()), installed)
