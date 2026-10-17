"""Exercise the real API. Only temporary records created here are deleted."""
import datetime
import calendar
import json
import sys
import urllib.error
import urllib.request
import uuid
import os
import getpass
import http.cookiejar
import urllib.parse
from decimal import Decimal

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
created = {"category-rules": [], "investments": [], "transactions": [], "categories": [], "accounts": []}
cookies = http.cookiejar.CookieJar()
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookies))
csrf = None


def login():
    global csrf
    status = json.load(opener.open(BASE + "/api/auth/status"))
    if not status["configured"]:
        raise SystemExit("Configure o proprietário com scripts/setup_auth.py ou use scripts/integration_test.py para um teste isolado.")
    username = os.environ.get("FINCONTROL_TEST_USERNAME") or input("Usuário para o teste: ").strip()
    password = os.environ.get("FINCONTROL_TEST_PASSWORD")
    if not password:
        if not sys.stdin.isatty():
            raise SystemExit("Informe credenciais de teste no ambiente ou execute em um terminal interativo.")
        password = getpass.getpass("Senha (oculta): ")
    csrf = json.load(opener.open(BASE + "/api/auth/csrf"))
    body = urllib.parse.urlencode(dict(username=username, password=password)).encode()
    req = urllib.request.Request(BASE + "/api/auth/login", data=body,
                                 headers={"Content-Type": "application/x-www-form-urlencoded", csrf["headerName"]: csrf["token"]})
    with opener.open(req) as result:
        assert result.status == 200
    csrf = json.load(opener.open(BASE + "/api/auth/csrf"))


def request(method, path, body=None, expected=200):
    data = json.dumps(body).encode() if body is not None else None
    headers = {"Content-Type": "application/json"}
    if csrf is not None:
        headers[csrf["headerName"]] = csrf["token"]
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        response = opener.open(req, timeout=15)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        raw = response.read()
        assert response.status == expected, (method, path, response.status, raw.decode())
        return json.loads(raw) if raw else None


def create(resource, body):
    result = request("POST", "/api/" + resource, body, 201)
    created[resource].append(result["id"])
    return result


def balance(account_id):
    account = next(a for a in request("GET", "/api/accounts") if a["id"] == account_id)
    return Decimal(str(account["currentBalance"]))


suffix = uuid.uuid4().hex[:10]
today = datetime.date.today().isoformat()
today_date = datetime.date.today()
recurrence_end = (today_date + datetime.timedelta(days=365)).isoformat()
next_month_date = (today_date.replace(day=28) + datetime.timedelta(days=4)).replace(day=min(today_date.day, 28))
next_month = next_month_date.strftime("%Y-%m")
next_month_end = calendar.monthrange(next_month_date.year, next_month_date.month)[1]
login()
try:
    with urllib.request.urlopen(BASE + "/", timeout=15) as page:
        assert b"Seu dinheiro" in page.read()
    with urllib.request.urlopen(BASE + "/manifest.webmanifest", timeout=15) as response:
        manifest = json.load(response)
        assert manifest["display"] == "standalone"
        assert {icon["sizes"] for icon in manifest["icons"]} >= {"192x192", "512x512"}
        for icon in manifest["icons"]:
            with urllib.request.urlopen(BASE + "/" + icon["src"].lstrip("/"), timeout=15) as image:
                assert image.read(8) == b"\x89PNG\r\n\x1a\n"
    with urllib.request.urlopen(BASE + "/sw.js", timeout=15) as response:
        assert b"fincontrol-shell" in response.read()
    with opener.open(BASE + "/api/integrations/pluggy/status", timeout=15) as response:
        assert "no-store" in response.headers["Cache-Control"]
        status = json.load(response)
        assert "clientSecret" not in status and "clientId" not in status
    if not status["configured"]:
        request("POST", "/api/integrations/pluggy/sync", expected=400)
    investment_body = dict(name="CDB teste " + suffix, code="", institution="Smoke test",
                           type="FIXED_INCOME", quantity=None, investedAmount=1000,
                           currentValue=1100, referenceDate=today)
    investment = create("investments", investment_body)
    assert investment["gain"] == 100 and investment["returnPercentage"] == 10
    assert investment["source"] == "MANUAL"
    assert investment["id"] in [item["id"] for item in request("GET", "/api/investments")]
    updated = request("PUT", "/api/investments/" + investment["id"], dict(investment_body, currentValue=950))
    assert updated["gain"] == -50 and updated["returnPercentage"] == -5
    unknown = request("PUT", "/api/investments/" + investment["id"], dict(investment_body, investedAmount=None))
    assert unknown["gain"] is None and unknown["returnPercentage"] is None
    request("POST", "/api/investments", dict(investment_body, currentValue=-1), 400)
    request("POST", "/api/investments", dict(investment_body, currentValue=0.001), 400)
    account_body = dict(name="Teste " + suffix, institution="Smoke test", type="CHECKING", currentBalance=1000)
    account = create("accounts", account_body)
    request("POST", "/api/accounts", dict(account_body, name="Poupança ignorada " + suffix,
                                            type="SAVINGS", currentBalance=2000), 400)
    assert all(item["type"] == "CHECKING" for item in request("GET", "/api/accounts"))
    month = today[:7]
    listed_cards = request("GET", "/api/credit-cards?month=" + month)
    assert all(item["billStatus"] in ("CLOSED", "OPEN", "PENDING") for item in listed_cards)
    assert all("closingDay" not in item and "linkedImportedCardId" not in item for item in listed_cards)
    expense_category = create("categories", dict(name="Despesa " + suffix, type="EXPENSE", color="#446655"))
    income_category = create("categories", dict(name="Receita " + suffix, type="INCOME", color="#228866"))
    defaults = request("GET", "/api/categories")
    assert any(c["name"] == "Alimentação" and c["type"] == "EXPENSE" for c in defaults)
    rule_body = dict(pattern="LOJA TESTE " + suffix, categoryId=expense_category["id"])
    rule = create("category-rules", rule_body)
    assert rule["pattern"] == "loja teste " + suffix
    assert rule["id"] in [r["id"] for r in request("GET", "/api/category-rules")]
    request("POST", "/api/category-rules", dict(rule_body, pattern=rule_body["pattern"].lower()), 409)
    request("POST", "/api/category-rules", dict(rule_body, pattern="***"), 400)
    request("DELETE", "/api/categories/" + expense_category["id"], expected=400)
    request("PUT", "/api/categories/" + expense_category["id"], dict(name="Despesa " + suffix, type="INCOME", color="#228866"), 400)
    automatic = create("transactions", dict(accountId=account["id"], categoryId=None,
                      description=rule_body["pattern"] + " 123", amount=5, type="EXPENSE", occurredOn=today))
    assert automatic["categoryId"] == expense_category["id"]
    request("PUT", "/api/category-rules/" + rule["id"], dict(rule_body, pattern="NOVO TESTE " + suffix))
    request("DELETE", "/api/transactions/" + automatic["id"], expected=204)
    created["transactions"].remove(automatic["id"])
    # Never apply all historical rules against personal data during smoke tests.
    # Historical application is covered by isolated unit tests.
    summary_before = request("GET", "/api/planning/summary?month=" + month)
    planned_income = create("transactions", dict(accountId=account["id"], categoryId=income_category["id"],
                            description="Entrada mensal", amount=1000, type="INCOME", occurredOn=today,
                            scheduled=True, recurrence="MONTHLY", recurrenceEndOn=recurrence_end,
                            paymentMethod="NONE", creditCardId=None))
    planned_expense = create("transactions", dict(accountId=account["id"], categoryId=expense_category["id"],
                             description="Assinatura programada", amount=100, type="EXPENSE", occurredOn=today,
                             scheduled=True, recurrence="MONTHLY", recurrenceEndOn=recurrence_end,
                             paymentMethod="CREDIT", creditCardId=None))
    credit_expense = create("transactions", dict(accountId=account["id"], categoryId=expense_category["id"],
                            description="Compra no crédito", amount=180, type="EXPENSE", occurredOn=today,
                            scheduled=False, recurrence="NONE", paymentMethod="CREDIT", creditCardId=None))
    debit_expense = create("transactions", dict(accountId=account["id"], categoryId=expense_category["id"],
                           description="Compra no débito", amount=50, type="EXPENSE", occurredOn=today,
                           scheduled=False, recurrence="NONE", paymentMethod="DEBIT", creditCardId=None))
    assert balance(account["id"]) == Decimal("950"), "Only the debit expense must change current balance"
    summary = request("GET", "/api/planning/summary?month=" + month + "&accountType=SAVINGS&accountId=" + str(uuid.uuid4()))
    assert Decimal(str(summary["currentAccountBalance"])) - Decimal(str(summary_before["currentAccountBalance"])) == Decimal("-50"), "Overview must always use all checking accounts"
    assert Decimal(str(summary["plannedIncome"])) - Decimal(str(summary_before["plannedIncome"])) == Decimal("1000")
    assert Decimal(str(summary["plannedExpenses"])) - Decimal(str(summary_before["plannedExpenses"])) == Decimal("100")
    assert Decimal(str(summary["generalExpenses"])) - Decimal(str(summary_before["generalExpenses"])) == Decimal("180"), "General expenses must include only unplanned credit"
    assert Decimal(str(summary["projectedCreditExpenses"])) - Decimal(str(summary_before["projectedCreditExpenses"])) == Decimal("180")
    assert Decimal(str(summary["projectedFinalBalance"])) - Decimal(str(summary_before["projectedFinalBalance"])) == Decimal("670"), "Debit must not be subtracted twice"
    recurring = request("GET", f"/api/transactions?start={next_month}-01&end={next_month}-{next_month_end}")
    assert planned_income["id"] in [item["id"] for item in recurring]
    future_credit = create("transactions", dict(accountId=account["id"], categoryId=expense_category["id"],
                           description="Crédito do próximo mês", amount=75, type="EXPENSE",
                           occurredOn=next_month_date.isoformat(), scheduled=False, recurrence="NONE",
                           paymentMethod="CREDIT", creditCardId=None))
    assert future_credit["id"] in [item["id"] for item in request(
        "GET", f"/api/transactions?start={next_month}-01&end={next_month}-{next_month_end}")]
    for temporary in [planned_income, planned_expense, credit_expense, debit_expense, future_credit]:
        request("DELETE", "/api/transactions/" + temporary["id"], expected=204)
        created["transactions"].remove(temporary["id"])
    assert balance(account["id"]) == Decimal("1000")
    expense_body = dict(accountId=account["id"], categoryId=expense_category["id"], description="Teste despesa",
                        amount=149.90, type="EXPENSE", occurredOn=today)
    expense = create("transactions", expense_body)
    income = create("transactions", dict(expense_body, categoryId=income_category["id"], type="INCOME", amount=200))
    assert balance(account["id"]) == Decimal("1050.10")
    updated = request("PUT", "/api/accounts/" + account["id"], dict(account_body, name="Atualizada " + suffix))
    assert Decimal(str(updated["openingBalance"])) == Decimal("1000")
    assert balance(account["id"]) == Decimal("1050.10"), "Editing must not double-count transactions"
    request("PUT", "/api/transactions/" + expense["id"], dict(expense_body, amount=50, description="Atualizada"))
    assert balance(account["id"]) == Decimal("1150")
    listed = request("GET", f"/api/transactions?start={today}&end={today}")
    assert expense["id"] in [item["id"] for item in listed]
    request("DELETE", "/api/accounts/" + account["id"], expected=400)
    request("DELETE", "/api/categories/" + expense_category["id"], expected=400)
    category_update = dict(name="Renomeada " + suffix, type="EXPENSE", color="#112233")
    request("PUT", "/api/categories/" + expense_category["id"], category_update)
    request("PUT", "/api/categories/" + expense_category["id"], dict(category_update, type="INCOME"), 400)
    request("POST", "/api/categories", category_update, 409)
    request("POST", "/api/transactions", dict(expense_body, type="INCOME"), 400)
    request("POST", "/api/transactions", dict(expense_body, amount=0), 400)
    request("POST", "/api/transactions", dict(expense_body, amount=0.001), 400)
    request("GET", "/api/transactions?start=2026-12-31&end=2026-01-01", expected=400)
    request("GET", "/api/transactions?start=invalid&end=2026-01-01", expected=400)
    request("DELETE", "/api/transactions/" + income["id"], expected=204)
    created["transactions"].remove(income["id"])
    assert balance(account["id"]) == Decimal("950")
    request("DELETE", "/api/transactions/" + expense["id"], expected=204)
    created["transactions"].remove(expense["id"])
    assert balance(account["id"]) == Decimal("1000")
    request("DELETE", "/api/investments/" + investment["id"], expected=204)
    created["investments"].remove(investment["id"])
    request("DELETE", "/api/investments/" + investment["id"], expected=404)
    print("PASS: HTTP UI, unified manual entries, recurrence, future credit, debit projection, CRUD, balances, investments, categories, Pluggy configuration and PWA assets")
finally:
    for resource, ids in created.items():
        for resource_id in ids:
            request("DELETE", f"/api/{resource}/{resource_id}", expected=204)
    print("Temporary test records removed; existing data preserved.")
    request("POST", "/api/auth/logout")
