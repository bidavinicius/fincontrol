# Hospedar o FinControl de graça (Oracle Cloud Always Free + Tailscale)

Resultado: o FinControl roda 24h numa máquina na nuvem, você acessa pelo celular de qualquer lugar,
sem o computador ligado e sem expor nada na internet (só os seus aparelhos no Tailscale enxergam).

Tempo total: ~1h na primeira vez. Cada passo termina com um **✅ Confira** — só avance se ele bater.

---

## Passo 0 — Antes de começar (no seu computador)

1. Tenha o projeto atualizado no GitHub (repositório **privado**):
   ```bash
   cd ~/Documents/Code/fincontrol
   git status            # deve dizer "nothing to commit"
   git push origin main
   ```
2. Faça um backup dos seus dados atuais (vai ser levado para a nuvem no passo 7):
   ```bash
   docker compose exec -T postgres pg_dump -U fincontrol -d fincontrol -Fc > ~/fincontrol-migracao.dump
   ls -lh ~/fincontrol-migracao.dump
   ```
   **✅ Confira:** o arquivo existe e tem mais de 50 KB.

## Passo 1 — Criar a conta na Oracle Cloud

1. Acesse https://www.oracle.com/cloud/free/ → **Start for free**.
2. Região inicial (*Home Region*): escolha **Brazil East (São Paulo)**. Ela não pode ser trocada depois.
3. O cartão é só verificação. Não ative "Upgrade to Pay As You Go": assim **nada é cobrado**.

**✅ Confira:** você entra no painel e no topo aparece "Free Tier".

## Passo 2 — Criar a máquina virtual

1. Menu ☰ → **Compute → Instances → Create instance**.
2. Nome: `fincontrol`.
3. **Image**: *Change image* → **Canonical Ubuntu 24.04**.
4. **Shape**: *Change shape* → **Ampere** → `VM.Standard.A1.Flex` → **2 OCPU / 12 GB** (marcado "Always Free-eligible").
5. **Networking**: deixe criar a rede padrão, com IP público (necessário só para o SSH inicial).
6. **SSH keys**: *Generate a key pair* → baixe a **chave privada** (`ssh-key-....key`). Guarde-a, não há como baixar de novo.
7. **Create**. Se aparecer "Out of capacity", tente de novo mais tarde ou mude o *Availability Domain* (é comum; insista).

**✅ Confira:** a instância fica **Running** e mostra um *Public IP address*.

## Passo 3 — Entrar na máquina (SSH)

No computador:
```bash
mv ~/Downloads/ssh-key-*.key ~/.ssh/oracle-fincontrol.key
chmod 600 ~/.ssh/oracle-fincontrol.key
ssh -i ~/.ssh/oracle-fincontrol.key ubuntu@IP_PUBLICO
```
Responda `yes` na primeira vez.

**✅ Confira:** o terminal mostra `ubuntu@fincontrol:~$`. Todos os comandos dos passos 4–8 são **nesse terminal**.

## Passo 4 — Baixar o projeto na máquina

O repositório é privado, então crie uma chave só de leitura para a VM:

```bash
ssh-keygen -t ed25519 -N "" -f ~/.ssh/github_fincontrol
cat ~/.ssh/github_fincontrol.pub
```
No GitHub: repositório **fincontrol → Settings → Deploy keys → Add deploy key**, cole o conteúdo exibido,
título `oracle`, **sem** marcar "Allow write access".

```bash
printf 'Host github.com\n  IdentityFile ~/.ssh/github_fincontrol\n' >> ~/.ssh/config
git clone git@github.com:bidavinicius/fincontrol.git ~/fincontrol
```

**✅ Confira:** `ls ~/fincontrol` mostra `Dockerfile`, `compose.yaml`, `scripts`…

## Passo 5 — Instalar Docker, Tailscale, firewall e backup diário

```bash
bash ~/fincontrol/scripts/server_setup.sh
exit
```
Entre de novo (`ssh -i ~/.ssh/oracle-fincontrol.key ubuntu@IP_PUBLICO`) e conecte ao Tailscale:
```bash
sudo tailscale up
```
Abra o link exibido e autorize com **a mesma conta Tailscale do seu celular**.

**✅ Confira:**
- `docker ps` funciona sem `sudo`;
- `tailscale status` lista a máquina `fincontrol` e o seu celular;
- `crontab -l` mostra a linha do `backup.sh` (todo dia às 03:30).

> Daqui em diante, prefira entrar pelo Tailscale: `ssh ubuntu@fincontrol` (sem IP público).

## Passo 6 — Criar o `.env` na máquina (senhas e Pluggy)

O `.env` **nunca** vai para o Git. Copie o do seu computador **pelo Tailscale** (no computador, outro terminal):
```bash
scp -i ~/.ssh/oracle-fincontrol.key ~/Documents/Code/fincontrol/.env ubuntu@IP_PUBLICO:~/fincontrol/.env
```
Na máquina, ative o cookie seguro (o acesso será por HTTPS) e proteja o arquivo:
```bash
cd ~/fincontrol
sed -i 's/^FINCONTROL_SECURE_COOKIE=.*/FINCONTROL_SECURE_COOKIE=true/' .env
grep -q '^FINCONTROL_SECURE_COOKIE=' .env || echo 'FINCONTROL_SECURE_COOKIE=true' >> .env
chmod 600 .env
grep -c '^PLUGGY_\|^FINCONTROL_' .env
```
**✅ Confira:** o último comando mostra `6` (as 6 variáveis existem). Não imprima o arquivo inteiro na tela.

## Passo 7 — Subir o FinControl e trazer seus dados

```bash
cd ~/fincontrol
docker compose up -d --wait postgres
```
No computador, envie o backup do Passo 0:
```bash
scp -i ~/.ssh/oracle-fincontrol.key ~/fincontrol-migracao.dump ubuntu@IP_PUBLICO:~/
```
Na máquina, restaure e suba a aplicação (o primeiro build leva ~5–10 min):
```bash
docker compose exec -T postgres pg_restore -U fincontrol -d fincontrol --clean --if-exists --no-owner < ~/fincontrol-migracao.dump
docker compose --profile app up -d --build --wait
curl -s http://127.0.0.1:8080/api/auth/status
rm ~/fincontrol-migracao.dump
```
**✅ Confira:** o `curl` responde `{"configured":true,...}`. Se aparecer `"configured":false`, o `.env` não foi lido (refaça o passo 6).

## Passo 8 — Publicar só para os seus aparelhos (HTTPS do Tailscale)

```bash
sudo tailscale serve --bg http://127.0.0.1:8080
tailscale serve status
```
**✅ Confira:** aparece um endereço `https://fincontrol.SEU-TAILNET.ts.net`.

> Nunca use `tailscale funnel` — isso publicaria na internet.

## Passo 9 — Usar no celular

1. Com o Tailscale **ligado** no celular, abra no Chrome `https://fincontrol.SEU-TAILNET.ts.net`.
2. Entre com o seu usuário e senha de sempre e confira se os dados estão lá.
3. Menu ⋮ → **Instalar aplicativo**. (Se já tinha o app antigo do computador, remova-o.)
4. Em **Mais opções → Meu Pluggy**, clique em **Sincronizar agora**.

**✅ Confira:** desligue o computador e abra o app no celular (até no 4G, com o Tailscale ligado). Deve funcionar.

## Passo 10 — Desligar a versão do computador

Para não ter duas cópias divergentes dos dados, no computador:
```bash
cd ~/Documents/Code/fincontrol
docker compose --profile app stop
```
O computador agora só serve para programar.

---

## Atualizar o FinControl (toda vez que mudar o código)

1. No computador: teste, faça commit e `git push origin main`.
2. Atualize o servidor com um comando:
   ```bash
   ssh ubuntu@fincontrol 'bash ~/fincontrol/scripts/deploy.sh'
   ```
   O script: faz backup → baixa a versão nova → reconstrói → espera ficar saudável.
   Migrações do banco (Flyway) rodam sozinhas; seus dados são mantidos.

**✅ Confira:** a última linha é `FinControl atualizado e respondendo.`

## Backups

- Automático: todo dia às 03:30 em `~/fincontrol-backups` na máquina (mantém os últimos 14), e a cada deploy.
- Tenha também uma cópia **fora** da máquina, de vez em quando (no computador):
  ```bash
  scp "ubuntu@fincontrol:~/fincontrol-backups/$(ssh ubuntu@fincontrol 'ls -1t ~/fincontrol-backups | head -1')" ~/
  ```
- Restaurar um backup (na máquina):
  ```bash
  cd ~/fincontrol
  docker compose exec -T postgres pg_restore -U fincontrol -d fincontrol --clean --if-exists --no-owner < ~/fincontrol-backups/ARQUIVO.dump
  docker compose --profile app restart app
  ```

## Problemas comuns

| Sintoma | O que fazer |
|---|---|
| "Out of capacity" ao criar a VM | Tente outro Availability Domain ou outro horário. |
| Celular não abre o endereço | Tailscale ligado no celular? Mesma conta? `tailscale serve status` na VM. |
| Tela de login pede configuração | `.env` faltando ou incompleto (passo 6) → `docker compose --profile app up -d`. |
| Login não "segura" a sessão | `FINCONTROL_SECURE_COOKIE=true` só funciona via `https://…ts.net` (não pelo IP). |
| Deploy falha no `git pull` | Alguém alterou arquivos na VM: `cd ~/fincontrol && git status` e `git checkout -- .` |
| Ver erros da aplicação | `cd ~/fincontrol && docker compose logs --tail=100 app` |

## Segurança, resumida

- Nenhuma porta da aplicação fica aberta na internet: só SSH (chave, sem senha) e o Tailscale.
- Depois que o `ssh ubuntu@fincontrol` pelo Tailscale funcionar, você pode remover a regra de SSH público na
  Oracle (*Networking → Virtual Cloud Networks → Security List → Ingress rule porta 22*).
- O `.env` (senha e Pluggy) existe só no seu computador e na VM, com permissão `600`.
- A Oracle pode recuperar VMs Always Free **ociosas**; com uso diário isso não ocorre. Mesmo assim, mantenha
  uma cópia de backup fora da VM.
