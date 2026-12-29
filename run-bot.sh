#!/usr/bin/env bash
#
# Expose le backend local via un tunnel Cloudflare et enregistre le webhook Telegram.
#
# Usage :   ./run-bot.sh
# Options : PORT=8080 PROPS=src/main/resources/application.properties ./run-bot.sh
#
# Prerequis : docker, curl, Spring Boot demarre sur le port local.
# Aucun secret n'est affiche : token et secret sont lus dans application.properties.

set -euo pipefail

PORT="${PORT:-8080}"
PROPS="${PROPS:-src/main/resources/application.properties}"
CONTAINER="${CONTAINER:-cf-tunnel}"
IMAGE="cloudflare/cloudflared:latest"

die() { echo "✗ $*" >&2; exit 1; }

[ -f "$PROPS" ] || die "fichier introuvable : $PROPS"

POLLING=$(grep '^telegram.polling.enabled=' "$PROPS" | cut -d= -f2- || true)
if [ "$POLLING" = "true" ]; then
  echo "✓ Mode long polling Telegram actif : aucun tunnel ni webhook n'est necessaire."
  echo "  Le backend recupere directement les messages via getUpdates."
  exit 0
fi

command -v docker >/dev/null || die "docker est requis"
command -v curl >/dev/null || die "curl est requis"

# 1. Backend joignable ?
HTTP_CODE=$(curl -s -o /dev/null -w '%{http_code}' --max-time 5 "http://localhost:${PORT}" || true)
[ "$HTTP_CODE" != "000" ] || die "Spring Boot ne repond pas sur le port ${PORT} (demarre-le d'abord)"
echo "✓ Backend joignable sur http://localhost:${PORT} (HTTP ${HTTP_CODE})"

# 2. Tunnel Cloudflare
if docker ps --format '{{.Names}}' | grep -qx "$CONTAINER"; then
  echo "✓ Tunnel deja actif (${CONTAINER})"
else
  docker rm -f "$CONTAINER" >/dev/null 2>&1 || true
  docker run --rm -d --name "$CONTAINER" --network host "$IMAGE" \
    tunnel --url "http://localhost:${PORT}" >/dev/null
  echo "… Tunnel demarre (${CONTAINER})"
fi

# 3. Recuperer l'URL publique
URL=""
for _ in $(seq 1 30); do
  URL=$(docker logs "$CONTAINER" 2>&1 | grep -o 'https://[a-z0-9-]*\.trycloudflare\.com' | tail -1 || true)
  [ -n "$URL" ] && break
  sleep 2
done
[ -n "$URL" ] || die "URL du tunnel introuvable (voir: docker logs ${CONTAINER})"
HOST="${URL#https://}"
echo "✓ Tunnel : ${URL}"

# 4. Attendre la propagation DNS (les quick tunnels prennent ~1 min)
DNS_OK=0
for _ in $(seq 1 30); do
  if getent hosts "$HOST" >/dev/null 2>&1; then DNS_OK=1; break; fi
  sleep 5
done
[ "$DNS_OK" = "1" ] && echo "✓ DNS propage" || echo "⚠ DNS pas encore propage, on tente quand meme"

# 5. Mettre a jour application.properties (l'URL change a chaque redemarrage du tunnel)
WEBHOOK_URL="${URL}/api/telegram/webhook"
sed -i "s|^telegram.webhook.url=.*|telegram.webhook.url=${WEBHOOK_URL}|" "$PROPS"
echo "✓ ${PROPS} mis a jour"

# 6. Enregistrer le webhook cote Telegram
TOKEN=$(grep '^telegram.bot.token=' "$PROPS" | cut -d= -f2-)
SECRET=$(grep '^telegram.webhook.secret=' "$PROPS" | cut -d= -f2-)
[ -n "$TOKEN" ] || die "telegram.bot.token absent de ${PROPS}"
[ -n "$SECRET" ] || die "telegram.webhook.secret absent de ${PROPS}"

RESPONSE=$(curl -s --max-time 20 "https://api.telegram.org/bot${TOKEN}/setWebhook" \
  --data-urlencode "url=${WEBHOOK_URL}" \
  --data-urlencode "secret_token=${SECRET}")

case "$RESPONSE" in
  *'"ok":true'*)
    echo "✓ Webhook Telegram enregistre"
    echo "  ${WEBHOOK_URL}"
    echo
    echo "→ Ecris maintenant a ton bot sur Telegram pour tester."
    ;;
  *)
    echo "✗ setWebhook a echoue : ${RESPONSE}" >&2
    exit 1
    ;;
esac
