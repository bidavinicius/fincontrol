#!/usr/bin/env bash
# One-time setup of an Ubuntu server (e.g. Oracle Cloud Always Free). Run as the default user with sudo.
# Installs Docker and Tailscale, enables the firewall (SSH only), and schedules the daily backup.
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
sudo apt-get update
sudo apt-get install -y ca-certificates curl git ufw
if ! command -v docker >/dev/null; then
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker "$USER"
fi
if ! command -v tailscale >/dev/null; then
  curl -fsSL https://tailscale.com/install.sh | sh
fi
# Nothing is published to the internet: the app listens on 127.0.0.1 and is reached through Tailscale.
sudo ufw allow OpenSSH
sudo ufw allow in on tailscale0
sudo ufw --force enable
sudo systemctl enable --now docker
CRON="30 3 * * * bash $PWD/scripts/backup.sh >> $HOME/fincontrol-backup.log 2>&1"
( crontab -l 2>/dev/null | grep -v 'scripts/backup.sh' ; echo "$CRON" ) | crontab -
echo
echo "Pronto. Agora: saia e entre de novo no SSH (para usar o docker sem sudo) e rode: sudo tailscale up"
