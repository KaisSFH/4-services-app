#!/usr/bin/env bash
# Exporte la documentation générée automatiquement (services démarrés via docker compose up)
set -e
mkdir -p "$(dirname "$0")/generated"; cd "$(dirname "$0")/generated"
curl -s http://localhost:8081/ws/dossier.wsdl -o dossier.wsdl        # WSDL (SOAP)
curl -s http://localhost:8082/v3/api-docs -o openapi.json            # OpenAPI (REST)
echo "Exporté: dossier.wsdl, openapi.json  (SDL: ../schema.graphqls, proto: ../telemetry.proto)"
