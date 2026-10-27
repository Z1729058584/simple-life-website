import json
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from contextlib import closing
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "record-manual-refund.py"


class ManualRefundTest(unittest.TestCase):
    def test_requires_matching_paid_trade_and_writes_backup_before_marking_refunded(self):
        with tempfile.TemporaryDirectory() as directory:
            database = Path(directory) / "orders.db"
            backup = Path(directory) / "orders-before-refund.db"
            with closing(sqlite3.connect(database)) as db:
                db.execute("""CREATE TABLE commerce_orders (
                    id TEXT PRIMARY KEY, status TEXT, alipay_trade_no TEXT,
                    refund_reference TEXT, refunded_at TEXT)""")
                db.execute("INSERT INTO commerce_orders VALUES ('order-one', 'REFUND_DUE', 'trade-one', NULL, NULL)")
                db.commit()

            command = [sys.executable, str(SCRIPT), "--database", str(database),
                "--backup", str(backup), "--order-id", "order-one",
                "--trade-no", "trade-one", "--refund-reference", "refund-one"]
            mismatch = command.copy()
            mismatch[mismatch.index("trade-one")] = "wrong-trade"
            self.assertNotEqual(0, subprocess.run(mismatch, capture_output=True).returncode)
            self.assertFalse(backup.exists())

            result = subprocess.run(command, check=True, capture_output=True, text=True)
            self.assertEqual("REFUNDED", json.loads(result.stdout)["status"])
            with closing(sqlite3.connect(backup)) as db:
                self.assertEqual("REFUND_DUE", db.execute("SELECT status FROM commerce_orders").fetchone()[0])
            with closing(sqlite3.connect(database)) as db:
                self.assertEqual("REFUNDED", db.execute("SELECT status FROM commerce_orders").fetchone()[0])
            self.assertTrue(json.loads(subprocess.run(command, check=True, capture_output=True,
                text=True).stdout)["already_recorded"])


if __name__ == "__main__":
    unittest.main()
