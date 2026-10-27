import json
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from contextlib import closing
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "check-ai-usage.py"


class UsageMonitorTest(unittest.TestCase):
    def test_reports_peak_estimate_and_attempt_alert_without_reading_chat(self):
        with tempfile.TemporaryDirectory() as directory:
            database = Path(directory) / "usage.db"
            with closing(sqlite3.connect(database)) as db:
                db.execute("""CREATE TABLE ai_provider_daily_budgets (
                    day TEXT PRIMARY KEY, attempts INTEGER, flash_prompt_tokens INTEGER,
                    flash_cached_tokens INTEGER, flash_completion_tokens INTEGER,
                    pro_prompt_tokens INTEGER, pro_cached_tokens INTEGER,
                    pro_completion_tokens INTEGER, successful_searches INTEGER)""")
                db.execute("""INSERT INTO ai_provider_daily_budgets VALUES
                    ('2026-10-27', 8, 1000000, 200000, 100000, 0, 0, 0, 10)""")
                db.execute("CREATE TABLE commerce_orders (id TEXT PRIMARY KEY, status TEXT)")
                db.execute("INSERT INTO commerce_orders VALUES ('refund-one', 'REFUND_DUE')")
                db.commit()
            result = subprocess.run([sys.executable, str(SCRIPT), "--database", str(database),
                "--day", "2026-10-27", "--max-attempts", "10"],
                check=False, capture_output=True, text=True)
            self.assertEqual(2, result.returncode)
            report = json.loads(result.stdout)
            self.assertEqual("0.3687", report["estimated_peak_usd"])
            self.assertEqual(["daily_attempts_near_limit", "commerce_refund_due"], report["alerts"])
            self.assertEqual(1, report["refund_due_orders"])
            self.assertNotIn("chat", result.stdout)


if __name__ == "__main__":
    unittest.main()
