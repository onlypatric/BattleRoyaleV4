#!/usr/bin/env python3
from pathlib import Path

def count_lines(root: Path) -> int:
    total = 0
    for path in root.rglob("*"):
        if path.is_file() and path.suffix in {".java", ".kt", ".kts", ".py", ".yml", ".md"}:
            with path.open("r", encoding="utf-8", errors="ignore") as fh:
                total += sum(1 for _ in fh)
    return total

if __name__ == "__main__":
    src_root = Path(__file__).resolve().parents[1] / "src"
    if not src_root.exists():
        raise SystemExit("src directory not found")
    print(count_lines(src_root))
