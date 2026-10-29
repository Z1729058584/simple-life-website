"""Offline/local-only legacy -> upgrade -> code rollback drill. Never accepts a production DB path."""
import hashlib
import argparse
import json
import os
from pathlib import Path
import socket
import sqlite3
import subprocess
import tarfile
import time
import urllib.error
import urllib.request
import uuid
from datetime import datetime, timezone, timedelta

REPO = Path(__file__).resolve().parents[2]
LEGACY = "180b1f5964738259d75c57b077a21e24a61dfb60"
JOB = REPO / ".playwright-mcp" / ("review-drill-" + datetime.now().strftime("%Y%m%d-%H%M%S-") + uuid.uuid4().hex[:8])
JOB.mkdir(parents=True, exist_ok=False)
DB = JOB / "synthetic.db"
JAVA = Path(os.environ["JAVA_HOME"]) / "bin" / "java.exe"
MAVEN = Path.home() / "tools/apache-maven-3.9.9/bin/mvn.cmd"
NEW_JAR = REPO / "backend/target/memory-assistant-backend-0.0.1-SNAPSHOT.jar"
ENV = {k: v for k, v in os.environ.items() if not k.upper().startswith((
    "APP_", "ALIPAY_", "DEEPSEEK_", "OPENAI_", "ANTHROPIC_", "JDBC_", "SPRING_", "PET_", "AI_", "OLLAMA_"))
    and k.upper() not in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS")}
OPENER = urllib.request.build_opener(urllib.request.ProxyHandler({}))
CHECKS = {}
PASSWORD = "synthetic-local-drill-only"
JWT_SECRET = "synthetic-local-drill-" + uuid.uuid4().hex


def verify(label, condition):
    if not condition:
        raise AssertionError(label)
    CHECKS[label] = True


def backup(source, target):
    with sqlite3.connect("file:" + source.as_posix() + "?mode=ro", uri=True) as src, sqlite3.connect(target) as dest:
        src.backup(dest)
        verify("backup_integrity_" + target.stem, dest.execute("PRAGMA integrity_check").fetchone()[0] == "ok")


def fingerprints(path):
    with sqlite3.connect("file:" + path.as_posix() + "?mode=ro", uri=True) as db:
        result = {}
        tables = [r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name")]
        for table in tables:
            # Names are obtained from our isolated ORM-created schema, never caller input.
            rows = db.execute('SELECT * FROM "' + table + '"').fetchall()
            material = json.dumps(sorted(rows, key=repr), default=str, ensure_ascii=False).encode()
            result[table] = {"rows": len(rows), "sha256": hashlib.sha256(material).hexdigest()}
        return result


class Server:
    def __init__(self, jar, stage, admin="", moderation=None, static=False):
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", 0))
            self.port = sock.getsockname()[1]
        self.base = "http://127.0.0.1:" + str(self.port)
        self.log = (JOB / (stage + ".log")).open("wb")
        args = [
            str(JAVA), "-jar", str(jar), "--server.address=127.0.0.1", "--server.port=" + str(self.port),
            "--spring.datasource.url=jdbc:sqlite:" + DB.as_posix(), "--spring.jpa.hibernate.ddl-auto=update",
            "--app.jwt-secret=" + JWT_SECRET, "--app.deepseek-api-key=", "--app.commerce.enabled=false",
            "--app.analytics.enabled=false", "--app.admin.user-ids=" + admin, "--app.alipay.merchant-private-key=",
            "--app.alipay.public-key="]
        if moderation is not None:
            args.append("--app.moderation.enabled=" + str(moderation).lower())
        if static:
            args.append("--spring.web.resources.static-locations=" + (REPO / "portal").as_uri() + "/")
        self.process = subprocess.Popen(args, cwd=JOB, env=ENV, stdout=self.log, stderr=subprocess.STDOUT)
        try:
            for _ in range(120):
                if self.process.poll() is not None:
                    raise RuntimeError(stage + " exited; inspect synthetic stage log locally")
                try:
                    if self.call("GET", "/api/health")[0] == 200:
                        return
                except (OSError, urllib.error.URLError):
                    pass
                time.sleep(.5)
            raise TimeoutError(stage + " startup timeout")
        except BaseException:
            self.stop()
            raise

    def stop(self):
        if self.process.poll() is None:
            self.process.terminate()
            self.process.wait(timeout=15)
        self.log.close()

    def call(self, method, path, token=None, data=None):
        verify("loopback_only", path.startswith("/api/") and not path.startswith("//"))
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = "Bearer " + token
        req = urllib.request.Request(self.base + path, method=method, headers=headers,
            data=None if data is None else json.dumps(data).encode())
        try:
            response = OPENER.open(req, timeout=15)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            raw = response.read()
            return response.status, json.loads(raw) if raw else None

    def ok(self, method, path, token=None, data=None):
        code, body = self.call(method, path, token, data)
        verify("HTTP " + method + " " + path.split("?")[0], code == 200)
        return body


def register(server, suffix):
    return server.ok("POST", "/api/auth/register", data={"email": "synthetic-" + suffix + "@example.invalid", "password": PASSWORD})


def home_doc(text, include_new=False):
    entries = [{"id": "one", "title": "synthetic-only", "text": text, "photo": "window", "shared": False}]
    if include_new:
        entries.append({"id": "after-upgrade", "title": "post-upgrade", "text": "synthetic new data must survive code rollback", "photo": "", "shared": False})
    return {"name": "synthetic pet", "personality": "quiet", "likes": "sun", "published": False, "entries": entries}


def main():
    verify("java21_and_jars_available", JAVA.is_file() and NEW_JAR.is_file() and MAVEN.is_file())
    archive = JOB / "legacy-source.tar"
    subprocess.run(["git", "archive", "--format=tar", "--output=" + str(archive), LEGACY,
        "backend/pom.xml", "backend/src"], cwd=REPO, check=True, capture_output=True)
    with tarfile.open(archive) as source:
        source.extractall(JOB / "legacy", filter="data")
    with (JOB / "legacy-build.log").open("wb") as log:
        subprocess.run([str(MAVEN), "-q", "-DskipTests", "package"], cwd=JOB / "legacy/backend", env=ENV,
            stdout=log, stderr=subprocess.STDOUT, check=True)
    old_jar = JOB / "legacy/backend/target/memory-assistant-backend-0.0.1-SNAPSHOT.jar"
    old = Server(old_jar, "legacy-create")
    try:
        owner = register(old, "owner"); other = register(old, "other"); admin = register(old, "admin")
        old.ok("PUT", "/api/pet-home", owner["token"], {"home": home_doc("synthetic private baseline")})
        old.ok("PUT", "/api/pet-home", other["token"], {"home": home_doc("synthetic other owner")})
    finally:
        old.stop()
    with sqlite3.connect(DB) as db:
        db.execute("INSERT INTO commerce_orders (id,user_id,product_id,amount_cents,status,created_at,version) VALUES (?,?,?,?,?,?,?)",
            (str(uuid.uuid4()), owner["user"]["id"], "orange-longhair", 1000, "PAID", "2026-10-29T00:00:00", 0))
        month = datetime.now(timezone(timedelta(hours=8))).strftime("%Y-%m")
        db.execute("INSERT INTO ai_credit_wallets (user_id,free_month,free_used,paid_credits,version) VALUES (?,?,?,?,?)",
            (owner["user"]["id"], month, 1, 37, 0))
    baseline = fingerprints(DB)
    verify("legacy_has_no_review_tables", "memory_reviews" not in baseline and "memory_review_audit" not in baseline)
    backup(DB, JOB / "pre-upgrade-backup.db")
    new = Server(NEW_JAR, "upgrade-default-off", admin["user"]["id"])
    try:
        upgraded = fingerprints(DB)
        verify("upgrade_adds_only_two_tables", set(upgraded) - set(baseline) == {"memory_reviews", "memory_review_audit"})
        verify("all_legacy_rows_unchanged_by_upgrade", all(upgraded[t] == v for t, v in baseline.items()))
        listing = new.ok("GET", "/api/pet-home/reviews", owner["token"])
        verify("default_off_and_public_off", not listing["reviewEnabled"] and not listing["publicSharingEnabled"])
        view = new.ok("GET", "/api/pet-home", owner["token"])
        verify("disabled_submission_refused", new.call("POST", "/api/pet-home/entries/one/review", owner["token"],
            {"homeVersion": view["version"], "consent": True})[0] == 403)
    finally:
        new.stop()
    new = Server(NEW_JAR, "upgrade-explicit-test-enable", admin["user"]["id"], True)
    try:
        view = new.ok("GET", "/api/pet-home", owner["token"])
        review = new.ok("POST", "/api/pet-home/entries/one/review", owner["token"], {"homeVersion": view["version"], "consent": True})
        detail = new.ok("GET", "/api/admin/memory-reviews/" + review["id"], admin["token"])
        categories = new.ok("GET", "/api/admin/memory-reviews", admin["token"])["categories"]
        approved = new.ok("POST", "/api/admin/memory-reviews/" + review["id"] + "/decision", admin["token"],
            {"version": detail["review"]["version"], "approve": True, "checked": categories})
        verify("real_local_approval_is_not_publication", approved["status"] == "APPROVED" and
            new.call("GET", "/api/public/pet-homes/" + view["publicId"])[0] == 403)
        view = new.ok("GET", "/api/pet-home", owner["token"])
        new.ok("PUT", "/api/pet-home", owner["token"], {"version": view["version"], "home": home_doc("synthetic private baseline", True)})
    finally:
        new.stop()
    pre_rollback = fingerprints(DB)
    verify("accounts_orders_wallet_unchanged_during_review", all(pre_rollback[t] == baseline[t]
        for t in ("users", "commerce_orders", "ai_credit_wallets")))
    backup(DB, JOB / "post-upgrade-backup.db")
    old = Server(old_jar, "code-rollback-same-db")
    try:
        view = old.ok("GET", "/api/pet-home", owner["token"])
        verify("post_upgrade_private_write_survives_old_code", any(e["id"] == "after-upgrade" for e in view["home"]["entries"]))
        verify("other_owner_still_isolated", len(old.ok("GET", "/api/pet-home", other["token"])["home"]["entries"]) == 1)
        verify("rollback_public_stays_closed", old.call("GET", "/api/public/pet-homes/" + view["publicId"])[0] == 403)
    finally:
        old.stop()
    verify("code_rollback_does_not_replace_or_drop_data", fingerprints(DB) == pre_rollback)
    backup(JOB / "pre-upgrade-backup.db", JOB / "restore-probe.db")
    verify("separate_restore_probe_equals_old_backup", fingerprints(JOB / "restore-probe.db") == baseline)
    verify("restore_probe_did_not_touch_live_test_data", fingerprints(DB) == pre_rollback)
    report = {"legacy_ref": LEGACY, "new_source_ref": subprocess.check_output(["git","rev-parse","HEAD"], cwd=REPO).decode().strip(),
        "legacy_jar_sha256": hashlib.sha256(old_jar.read_bytes()).hexdigest(),
        "new_jar_sha256": hashlib.sha256(NEW_JAR.read_bytes()).hexdigest(), "checks": CHECKS,
        "table_counts": {k: v["rows"] for k, v in pre_rollback.items()}, "production_connected": False,
        "synthetic_only": True, "processes_stopped": True}
    (JOB / "report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps({"result":"PASS", "checks":len(CHECKS), "report":str(JOB / "report.json"), "production_connected":False}))


def preview(smoke=False, moderation=True):
    """Fresh synthetic preview only. Static resources expose portal/, never the temporary DB directory."""
    verify("preview_java_and_jar_available", JAVA.is_file() and NEW_JAR.is_file())
    boot = Server(NEW_JAR, "preview-seed")
    try:
        owner = register(boot, "owner"); admin = register(boot, "admin")
        boot.ok("PUT", "/api/pet-home", owner["token"], {"home": home_doc("合成回忆：<b>普通文字，不应当成 HTML</b>")})
    finally:
        boot.stop()
    app = Server(NEW_JAR, "preview-serve", admin["user"]["id"], moderation, static=True)
    try:
        for name in ("home.html", "reviews.html", "reviews.js", "home.js", "admin.css"):
            with OPENER.open(app.base + "/" + name, timeout=15) as response:
                verify("static_" + name, response.status == 200 and len(response.read()) > 0)
        state = app.ok("GET", "/api/pet-home/reviews", owner["token"])
        verify("preview_only_gate_matches_request", state["reviewEnabled"] == moderation and state["publicSharingEnabled"] is False)
        if smoke:
            print(json.dumps({"result":"PASS", "mode":"local HTTP static smoke", "checks":len(CHECKS),
                "moderation_enabled_in_synthetic_preview":moderation, "production_connected":False}))
        else:
            print("SYNTHETIC LOCAL PREVIEW ONLY; no production accounts, payment or AI calls.", flush=True)
            print("Home: " + app.base + "/home.html\nReview: " + app.base + "/reviews.html", flush=True)
            print("Owner: synthetic-owner@example.invalid\nAdmin: synthetic-admin@example.invalid", flush=True)
            print("Synthetic fixture password for both: " + PASSWORD, flush=True)
            print("Public sharing stays OFF. Ctrl+C stops the owned process. Temporary fixture: " + str(JOB), flush=True)
            while True:
                time.sleep(1)
    except KeyboardInterrupt:
        pass
    finally:
        app.stop()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--preview", action="store_true", help="Serve a fresh synthetic local preview until Ctrl+C")
    mode.add_argument("--smoke-preview", action="store_true", help="Check local HTTP static pages then stop")
    parser.add_argument("--review-off", action="store_true", help="Keep review disabled in the synthetic preview")
    options = parser.parse_args()
    if options.preview or options.smoke_preview:
        preview(options.smoke_preview, not options.review_off)
    else:
        main()
