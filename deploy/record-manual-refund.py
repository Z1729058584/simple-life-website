#!/usr/bin/env python3
"""Record an already-confirmed Alipay refund. This script never issues a refund."""

import argparse
import datetime as dt
import json
import os
import sqlite3
from contextlib import closing
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--database", required=True, type=Path)
    parser.add_argument("--backup", required=True, type=Path)
    parser.add_argument("--order-id", required=True)
    parser.add_argument("--trade-no", required=True)
    parser.add_argument("--refund-reference", required=True)
    args = parser.parse_args()
    if not args.database.is_file():
        parser.error("database does not exist")
    if not args.refund_reference.strip() or len(args.refund_reference) > 128:
        parser.error("refund reference must contain 1–128 characters")

    with closing(sqlite3.connect(args.database)) as db:
        order = db.execute("""SELECT status, alipay_trade_no, refund_reference
            FROM commerce_orders WHERE id = ?""", (args.order_id,)).fetchone()
        if order is None or order[1] != args.trade_no:
            parser.error("order and Alipay trade number do not match")
        if order[0] == "REFUNDED" and order[2] == args.refund_reference:
            print(json.dumps({"order_id": args.order_id, "status": "REFUNDED", "already_recorded": True}))
            return 0
        if order[0] != "REFUND_DUE":
            parser.error("order is not awaiting a manual refund")
        if args.backup.exists():
            parser.error("backup path already exists")

        descriptor = os.open(args.backup, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        os.close(descriptor)
        try:
            with closing(sqlite3.connect(args.backup)) as backup:
                db.backup(backup)
                if backup.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
                    parser.error("database backup failed integrity check")
            db.execute("BEGIN IMMEDIATE")
            changed = db.execute("""UPDATE commerce_orders
                SET status = 'REFUNDED', refund_reference = ?, refunded_at = ?
                WHERE id = ? AND status = 'REFUND_DUE' AND alipay_trade_no = ?""",
                (args.refund_reference, dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d %H:%M:%S.%f"),
                 args.order_id, args.trade_no)).rowcount
            if changed != 1:
                raise RuntimeError("order changed during reconciliation")
            db.commit()
        except Exception:
            db.rollback()
            raise
    print(json.dumps({"order_id": args.order_id, "status": "REFUNDED", "already_recorded": False}))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
