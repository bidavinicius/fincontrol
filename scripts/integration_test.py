"""Run a temporary authenticated app against PostgreSQL without changing .env.

Uses the configured DB_URL (local port 5433 by default). The smoke test creates
and removes its own records. Pluggy credentials are explicitly disabled.
"""
import http.cookiejar
import json
import os
from pathlib import Path
import secrets
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

root = Path(__file__).resolve().parents[1]
jar = root / "target/fincontrol-0.0.1-SNAPSHOT.jar"
password = secrets.token_urlsafe(24)
hashed = subprocess.run(["java", "-jar", str(jar), "--hash-password"], input=password + "\n",
                        capture_output=True, text=True, check=True).stdout.strip()
env = dict(os.environ, FINCONTROL_USERNAME="integration-owner", FINCONTROL_PASSWORD_HASH=hashed,
           FINCONTROL_SECURE_COOKIE="false", FINCONTROL_TEST_USERNAME="integration-owner",
           FINCONTROL_TEST_PASSWORD=password, PLUGGY_CLIENT_ID="", PLUGGY_CLIENT_SECRET="", PLUGGY_ITEM_IDS="")
base = "http://127.0.0.1:18080"
cookies = http.cookiejar.CookieJar()
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookies))


def request(path, method="GET", body=None, headers=None, expected=200, client=opener):
    req = urllib.request.Request(base + path, data=body, method=method, headers=headers or {})
    try:
        response = client.open(req, timeout=10)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        assert response.status == expected, (path, expected, response.status)
        data = response.read()
        return json.loads(data) if data else None, response.headers


with tempfile.TemporaryFile() as log:
    app = subprocess.Popen(["java", "-jar", str(jar), "--server.port=18080", "--server.address=127.0.0.1"],
                           cwd=root, env=env, stdout=log, stderr=subprocess.STDOUT)
    try:
        for attempt in range(45):
            if app.poll() is not None:
                raise RuntimeError("Aplicação temporária encerrou antes de ficar pronta. Verifique banco e porta 18080.")
            try:
                status, _ = request("/api/auth/status")
                if status["configured"]:
                    break
            except (OSError, ValueError):
                time.sleep(1)
        else:
            raise RuntimeError("A aplicação temporária não iniciou em 45 segundos.")
        assert not status["authenticated"]
        request("/api/accounts", expected=401)
        request("/api/integrations/pluggy/sync", method="POST", expected=403)
        token, headers = request("/api/auth/csrf")
        assert "no-store" in headers["Cache-Control"]
        session_cookie = next(cookie for cookie in cookies if cookie.name == "JSESSIONID")
        assert session_cookie.has_nonstandard_attr("HttpOnly")
        assert session_cookie.get_nonstandard_attr("SameSite") == "Lax"
        form = urllib.parse.urlencode({"username":"integration-owner", "password":password}).encode()
        request("/api/auth/login", "POST", form, {"Content-Type":"application/x-www-form-urlencoded"}, 403)
        request("/api/auth/login", "POST", form, {"Content-Type":"application/x-www-form-urlencoded", token["headerName"]:token["token"]})
        request("/api/accounts")
        request("/api/accounts", "POST", body=b"{}",
                headers={"Content-Type":"application/json", token["headerName"]:token["token"]}, expected=403)
        fresh, _ = request("/api/auth/csrf")
        saved_cookie = "; ".join(f"{cookie.name}={cookie.value}" for cookie in cookies)
        request("/api/auth/logout", "POST", headers={fresh["headerName"]:fresh["token"]})
        request("/api/accounts", headers={"Cookie":saved_cookie}, expected=401,
                client=urllib.request.build_opener())
        print("PASS: authenticated HTTP, CSRF rotation, HttpOnly/SameSite cookie, logout and revoked session")
        subprocess.run([sys.executable, str(root / "scripts/smoke_test.py"), base], env=env, check=True)
    finally:
        app.terminate()
        try:
            app.wait(timeout=10)
        except subprocess.TimeoutExpired:
            app.kill()
            app.wait()
