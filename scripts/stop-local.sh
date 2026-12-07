#!/usr/bin/env bash
# Arrete les micro-services du projet lances depuis leurs jars (identifies par jps).
for s in gateway-service chat-bot-service transfer-service beneficiary-service config-service discovery-service; do
  pid=$(jps -l | awk -v s="$s" '$2 ~ s"/target" {print $1}')
  [ -n "$pid" ] && taskkill //PID "$pid" //F >/dev/null 2>&1 && echo "$s arrete"
done
