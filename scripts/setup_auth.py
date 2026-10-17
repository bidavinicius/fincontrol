"""Set the personal owner's credentials locally; preserve Pluggy configuration."""
import getpass
import os
from pathlib import Path
import re
import subprocess
import tempfile
import sys
import warnings


def main():
    if not sys.stdin.isatty():
        raise SystemExit("Abra um terminal interativo para configurar sua senha com entrada oculta.")
    warnings.simplefilter("error", getpass.GetPassWarning)
    root = Path(__file__).resolve().parents[1]
    jar = root / "target/fincontrol-0.0.1-SNAPSHOT.jar"
    if not jar.exists():
        raise SystemExit("Execute mvn --batch-mode package antes de configurar o acesso.")
    print("FinControl · Configurar acesso pessoal")
    print("Este assistente define ou substitui o login do proprietário. Seus dados financeiros não mudam.")
    username = input("Usuário (3 a 80 letras, números, ponto, hífen, @ ou _): ").strip()
    if not re.fullmatch(r"[A-Za-z0-9._@-]{3,80}", username):
        raise SystemExit("Nome de usuário inválido. Nenhum arquivo foi alterado.")
    password = getpass.getpass("Nova senha (mínimo 12 caracteres, oculta): ")
    confirmation = getpass.getpass("Repita a senha: ")
    if password != confirmation or len(password) < 12 or len(password.encode("utf-8")) > 72 or "\n" in password or "\r" in password:
        raise SystemExit("As senhas devem coincidir e ter 12 caracteres ou mais, até 72 bytes UTF-8.")
    result = subprocess.run(["java", "-jar", str(jar), "--hash-password"], input=password + "\n",
                            text=True, capture_output=True, timeout=30)
    password_hash = result.stdout.strip()
    if result.returncode or not re.fullmatch(r"\$2[aby]\$12\$[./A-Za-z0-9]{53}", password_hash):
        raise SystemExit("Não foi possível gerar o hash. Atualize o JAR com mvn package e tente novamente.")
    path = root / ".env"
    if path.is_symlink():
        raise SystemExit("Por segurança, .env não pode ser um link simbólico.")
    keys = {"FINCONTROL_USERNAME": username, "FINCONTROL_PASSWORD_HASH": "'" + password_hash + "'"}
    previous = path.read_text() if path.exists() else ""
    lines = [line for line in previous.splitlines() if line.split("=", 1)[0].strip() not in keys]
    lines.extend(key + "=" + value for key, value in keys.items())
    descriptor, temporary = tempfile.mkstemp(prefix=".auth-", dir=root)
    try:
        with os.fdopen(descriptor, "w") as output:
            output.write("\n".join(lines) + "\n")
        os.replace(temporary, path)
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)
    print("Acesso configurado em .env (permissão 0600). Senha em texto não foi salva.")
    print("Execute bash start.sh e entre no FinControl com seu usuário e senha.")


if __name__ == "__main__":
    main()
