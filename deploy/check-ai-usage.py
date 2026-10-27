#!/usr/bin/env python3
"""Read-only AI usage and conservative peak-price estimate; never reads chat text or keys."""

import argparse
import datetime as dt
import json
import sqlite3
from decimal import Decimal
from pathlib import Path


def estimate_usd(row):
    def tokens(prefix, field):
        return int(row[f"{prefix}_{field}_tokens"] or 0)

    total = Decimal(0)
    for prefix, miss_price, hit_price, out_price in (
        ("flash", Decimal("0.30"), Decimal("0.006"), Decimal("1.20")),
        ("pro", Decimal("1.32"), Decimal("0.044"), Decimal("3.96")),
    ):
        prompt = tokens(prefix, "prompt")
        cached = min(prompt, tokens(prefix, "cached"))
        output = tokens(prefix, "completion")
        total += ((prompt - cached) * miss_price + cached * hit_price + output * out_price) / 1_000_000
    # Count search at its announced paid rate even before the free period ends.
    total += Decimal(int(row["successful_searches"] or 0)) * Decimal("0.00075")
    return total


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--database", required=True, type=Path)
    parser.add_argument("--day", default=dt.date.today().isoformat())
    parser.add_argument("--max-attempts", type=int, default=300)
    parser.add_argument("--warn-attempts-percent", type=int, default=80)
    parser.add_argument("--warn-estimate-usd", type=Decimal, default=Decimal("5"))
    args = parser.parse_args()
    if args.max_attempts < 1 or not 1 <= args.warn_attempts_percent <= 100:
        parser.error("attempt limit and warning percentage must be positive")

    with sqlite3.connect(f"file:{args.database.resolve().as_posix()}?mode=ro", uri=True) as db:
        db.row_factory = sqlite3.Row
        row = db.execute("""SELECT attempts, flash_prompt_tokens, flash_cached_tokens,
            flash_completion_tokens, pro_prompt_tokens, pro_cached_tokens,
            pro_completion_tokens, successful_searches
            FROM ai_provider_daily_budgets WHERE day = ?""", (args.day,)).fetchone()
        refund_due = db.execute("SELECT COUNT(*) FROM commerce_orders WHERE status = 'REFUND_DUE'").fetchone()[0]

    attempts = int(row["attempts"]) if row else 0
    cost = estimate_usd(row) if row else Decimal(0)
    alerts = []
    if attempts >= args.max_attempts:
        alerts.append("daily_attempt_limit_reached")
    elif attempts * 100 >= args.max_attempts * args.warn_attempts_percent:
        alerts.append("daily_attempts_near_limit")
    if cost >= args.warn_estimate_usd:
        alerts.append("estimated_peak_cost_threshold_reached")
    if refund_due:
        alerts.append("commerce_refund_due")
    print(json.dumps({"day": args.day, "attempts": attempts, "max_attempts": args.max_attempts,
        "estimated_peak_usd": str(cost.quantize(Decimal("0.0001"))),
        "pricing_checked_on": "2026-10-27", "estimate_excludes_failed_or_missing_usage": True,
        "refund_due_orders": refund_due,
        "alerts": alerts}, ensure_ascii=False))
    return 2 if alerts else 0


if __name__ == "__main__":
    raise SystemExit(main())
