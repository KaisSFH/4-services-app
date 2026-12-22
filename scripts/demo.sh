#!/usr/bin/env bash
# Démo en ligne de commande (sans navigateur). Prérequis: docker compose up --build
GW=http://localhost:8080
TOKEN=$(curl -s -X POST $GW/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"medecin","password":"medecin"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
echo "== 1. Créneaux (REST) =="; curl -s $GW/rest/creneaux?disponible=true -H "Authorization: Bearer $TOKEN" | head -c 300; echo
echo "== 2. SOAP verifierDroitsCNAM P001/URG =="
curl -s $GW/soap -H "Authorization: Bearer $TOKEN" -H 'Content-Type: text/xml' -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:d="http://medilink.tn/dossier"><soapenv:Body><d:VerifierDroitsCNAMRequest><d:idPatient>P001</d:idPatient><d:codeActe>URG</d:codeActe></d:VerifierDroitsCNAMRequest></soapenv:Body></soapenv:Envelope>'; echo
echo "== 3. GraphQL patients à risque ELEVE =="
curl -s $GW/graphql -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"query":"{ patients(risque:\"ELEVE\"){ id nom service constantes(last:2){frequenceCardiaque spo2} } }"}'; echo
echo "== 4. Simulation crise cardiaque (gRPC -> workflow) =="
curl -s -X POST "$GW/simulator/simulate/crise?patientId=P001&type=CARDIAQUE" -H "Authorization: Bearer $TOKEN"; echo
sleep 4
echo "== 5. Interventions produites par l'orchestrateur =="
curl -s $GW/api/interventions -H "Authorization: Bearer $TOKEN"; echo
