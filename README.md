# MediLink – Plateforme Smart Healthcare (Service Oriented Computing)

Hôpital connecté & suivi de santé à domicile : **4 services, 4 protocoles** (SOAP, REST, GraphQL, gRPC),
un **orchestrateur** (processus métier), une **API Gateway** (JWT + rôles) et un **client web**. Stack : Java 17, Spring Boot 3.2, Docker.

## Architecture

```
 Navigateur ──► web-client (nginx :3000)
     │ HTTP + JWT
     ▼
 api-gateway (Spring Cloud Gateway :8088 hôte / :8080 conteneur) ── /auth/login  (JWT PATIENT | MEDECIN | ADMIN)
     ├─ /soap/**       ► soap-service       :8081  SOAP    Dossier patient & CNAM
     ├─ /rest/**       ► rest-service       :8082  REST    Portail patient / RDV (OpenAPI)
     ├─ /graphql       ► graphql-service    :8083  GraphQL Dashboard médecin
     ├─ /api/**        ► orchestrator       :8085  Workflow + flux SSE temps réel
     └─ /simulator/**  ► simulator          :8086  Capteurs IoT virtuels

 simulator ──gRPC stream──► telemetry-service (:9090, gRPC) ──gRPC stream──► orchestrator ──► SOAP ► REST ► GraphQL ──SSE──► dashboard
```

| Module | Rôle |
|---|---|
| `proto-contract` | `telemetry.proto` + stubs gRPC générés (partagés) |
| `soap-service` | `verifierDroitsCNAM`, `emettreFeuilleDeSoins`, `consulterHistorique`, `comparerGaranties` (WSDL auto depuis `dossier.xsd`) |
| `rest-service` | créneaux, CRUD rendez-vous, `POST /rendez-vous/urgence`, ordonnances, profil (OpenAPI auto) |
| `graphql-service` | patient en 1 requête, filtres service/pathologie/risque, mutation `publierFiche` |
| `telemetry-service` | gRPC : `StreamVitals` (client streaming), `SubscribeAlerts` (server streaming), seuils critiques |
| `simulator` | script capteur virtuel : 1 mesure/s/patient + déclenchement de crise via HTTP |
| `orchestrator` | workflow gRPC → SOAP → REST → GraphQL, retry, mode dégradé, SSE |
| `gateway` | routage, CORS, JWT, contrôle d'accès par rôle |
| `web-client` | page unique (Patient / Médecin / Admin) |

## Lancer

```bash
docker compose up --build        # 1er build : quelques minutes (Maven)
```
- Client web : http://localhost:3000 (comptes : `patient`, `medecin`, `admin` – mot de passe = identifiant)
- Swagger REST : http://localhost:8082/swagger-ui.html · WSDL : http://localhost:8081/ws/dossier.wsdl · GraphiQL : http://localhost:8083/graphiql
- Démo CLI : `./scripts/demo.sh`

## Scénario de démo (2 min)
1. Connexion **medecin** → dashboard. 2. Bouton **« Simuler une crise »** (P001, CARDIAQUE).
3. Le capteur envoie FC≈180 → `telemetry` lève l'alerte → l'orchestrateur appelle SOAP (droits CNAM), REST (RDV urgence + ambulance), GraphQL (fiche) → la carte d'intervention s'affiche en direct avec les 4 étapes.
4. **P003** (droits CNAM expirés) → statut `MANUEL` : le workflow ne réserve pas et signale la prise en charge manuelle.
5. Connexion **patient** : prise/annulation de RDV, ordonnances, profil. Connexion **admin** : appels SOAP.

Seuils (telemetry) : FC > 140 ou < 40 → CARDIAQUE/CRITICAL ; SpO₂ < 90 → RESPIRATOIRE/CRITICAL ; chute → CHUTE/HIGH.

## Documentation technique
- `docs/dossier.xsd` (+ WSDL généré), `docs/telemetry.proto`, `docs/schema.graphqls` (SDL), OpenAPI généré (`/v3/api-docs`)
- `docs/export-docs.sh` exporte `dossier.wsdl` et `openapi.json` services démarrés
- `docs/sequence.md` : diagramme de séquence Mermaid du workflow

## Développement local (sans Docker)
Prérequis JDK 17 + Maven : `mvn -DskipTests package`, puis lancer chaque jar (`java -jar <module>/target/<module>-1.0.0.jar`) ; les URLs par défaut pointent sur `localhost`.

## Limites assumées (projet académique)
Données en mémoire (seed au démarrage), utilisateurs JWT codés en dur, pas de persistance ni de TLS.
