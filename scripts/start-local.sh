#!/usr/bin/env bash
# Demarre les micro-services localement (hors Docker), dans l'ordre des dependances.
# Prerequis : Axon Server sur localhost:8124 et `mvn -DskipTests package` deja execute.
# Usage : bash scripts/start-local.sh [service...]
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p work
[ -f .env ] && set -a && . ./.env && set +a
JAVA_OPTS="${JAVA_OPTS:--Xmx200m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1}"
SERVICES=("$@")
[ ${#SERVICES[@]} -eq 0 ] && SERVICES=(discovery-service config-service beneficiary-service transfer-service chat-bot-service gateway-service)
for s in "${SERVICES[@]}"; do
  jar=$(ls "$s"/target/"$s"-*.jar | grep -v original | head -1)
  echo "Demarrage de $s ($jar)"
  nohup java $JAVA_OPTS -jar "$jar" > "work/$s.log" 2>&1 &
  :
  # Discovery et config doivent etre prets avant les autres services
  if [[ "$s" == discovery-service || "$s" == config-service ]]; then sleep 20; fi
done
