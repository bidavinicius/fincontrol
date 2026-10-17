"""Configure personal Meu Pluggy credentials locally without printing secrets."""
import getpass
import os
from pathlib import Path
import re
import uuid


def main():
    print("FinControl · Meu Pluggy gratuito (conector 200)")
    print("Antes: autorize seus bancos em https://meu.pluggy.ai e crie a aplicação de desenvolvimento.")
    print("No Dashboard, use o Demo para autorizar o conector MeuPluggy uma vez por banco.")
    print("Informe abaixo somente credenciais de desenvolvimento e Item IDs já autorizados.")
    client_id = getpass.getpass("Client ID (oculto): ").strip()
    secret = getpass.getpass("Client secret (oculto): ").strip()
    items = input("Item IDs, separados por vírgula: ").strip()
    if not re.fullmatch(r"[A-Za-z0-9_-]+", client_id) or not re.fullmatch(r"[A-Za-z0-9_-]+", secret):
        raise SystemExit("Credenciais vazias ou com formato inesperado. Nenhum arquivo foi alterado.")
    try:
        normalized = ",".join(dict.fromkeys(str(uuid.UUID(value.strip())) for value in items.split(",")))
    except ValueError:
        raise SystemExit("Cada Item ID deve ser um UUID. Nenhum arquivo foi alterado.")
    path = Path(__file__).resolve().parents[1] / ".env"
    keys = {"PLUGGY_CLIENT_ID": client_id, "PLUGGY_CLIENT_SECRET": secret, "PLUGGY_ITEM_IDS": normalized}
    previous = path.read_text() if path.exists() else ""
    # Preserve unrelated settings. Values accepted above contain no dotenv interpolation characters.
    lines = [line for line in previous.splitlines() if line.split("=", 1)[0].strip() not in keys]
    lines.extend(key + "=" + value for key, value in keys.items())
    descriptor = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    os.fchmod(descriptor, 0o600)
    with os.fdopen(descriptor, "w") as target:
        target.write("\n".join(lines) + "\n")
    print("Configuração salva em .env com acesso restrito ao seu usuário.")
    print("Agora execute bash start.sh e abra Meu Pluggy → Sincronizar no FinControl.")


if __name__ == "__main__":
    main()
