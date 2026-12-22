# MediLink - guide de presentation et de lecture du projet

## 1. Présentation en quelques mots

MediLink est un prototype académique de plateforme de santé connectée. Il illustre
comment plusieurs services spécialisés peuvent collaborer autour d'un scénario de
surveillance médicale à domicile :

1. un simulateur produit des mesures de santé ;
2. un service gRPC analyse les mesures et signale les valeurs critiques ;
3. un orchestrateur vérifie les droits CNAM, crée si possible une intervention
   d'urgence et publie le résultat ;
4. un tableau de bord médecin reçoit la mise à jour en temps réel.

Le projet permet aussi de montrer quatre styles d'échange : **SOAP**, **REST**,
**GraphQL** et **gRPC**. Une API Gateway centralise le routage et l'authentification
JWT. Les données sont fictives et conservées en mémoire : ce projet est une
démonstration, pas un système destiné à prendre en charge de vrais patients.

## 2. Architecture générale

```text
Navigateur
   |
   | HTTP + JWT
   v
web-client (Nginx)
   |
   v
gateway (routage, authentification, rôles)
   |-- /soap/**       -> soap-service       (SOAP / CNAM)
   |-- /rest/**       -> rest-service       (REST / portail)
   |-- /graphql       -> graphql-service    (GraphQL / données médicales)
   |-- /api/**        -> orchestrator       (workflow et SSE)
   `-- /simulator/**  -> simulator          (déclenchement de mesures)

simulator -- gRPC client-streaming --> telemetry-service
orchestrator <-- gRPC server-streaming -- telemetry-service
orchestrator -- SOAP --> soap-service
orchestrator -- REST --> rest-service
orchestrator -- GraphQL --> graphql-service
orchestrator -- SSE --> gateway --> tableau de bord médecin

Prometheus -- scrape /actuator/prometheus --> applications Spring
Grafana ---- requêtes de métriques -----> Prometheus
```

Le simulateur envoie des mesures à intervalle d'une seconde. Le service de
télémétrie vérifie les seuils et diffuse les alertes prioritaires. L'orchestrateur
traite chaque alerte, puis envoie les événements au navigateur via **SSE**
(Server-Sent Events), un flux HTTP unidirectionnel du serveur vers le client.

### Ports exposés par Docker Compose

| Composant | Port sur la machine | Port dans le conteneur | Utilité |
|---|---:|---:|---|
| Client web | 3000 | 80 | Interface servie par Nginx |
| Gateway | 8088 | 8080 | Point d'entrée HTTP du navigateur |
| SOAP | 8081 | 8081 | Service dossier/CNAM |
| REST | 8082 | 8082 | Portail patient |
| GraphQL | 8083 | 8083 | Données et dashboard médical |
| Télémétrie | 8084 | 8084 | Endpoint HTTP de debug |
| Télémétrie | 9090 | 9090 | Serveur gRPC |
| Orchestrateur | 8085 | 8085 | API workflow et SSE |
| Simulateur | 8086 | 8086 | API de simulation |
| Prometheus | 9091 | 9090 | Interface de requête et consultation des métriques |
| Grafana | 3001 | 3000 | Tableaux de bord |

Les ports de management des applications (`9080` pour la Gateway, `9081` à
`9086` pour les autres services Spring) ne sont pas publiés vers la machine hôte.
Prometheus les rejoint via le réseau Docker pour interroger
`/actuator/prometheus`.

Dans le navigateur, le client utilise `http://<nom-de-la-machine>:8088` comme
adresse de Gateway.

## 3. Parcours principal à expliquer

Exemple d'une crise cardiaque simulée pour le patient `P001` :

1. Le médecin clique sur **Simuler une crise** dans le tableau de bord.
2. Le navigateur appelle la Gateway, qui transmet la demande au simulateur.
3. Pendant six mesures, le simulateur génère une fréquence cardiaque élevée et
   l'envoie au service de télémétrie en gRPC.
4. La télémétrie détecte une fréquence supérieure à 140 bpm et crée une alerte
   `CARDIAQUE` de sévérité `CRITICAL`. Un délai anti-répétition limite les alertes
   identiques pour le même patient et le même type.
5. L'orchestrateur reçoit l'alerte sur son abonnement gRPC et vérifie les droits
   CNAM via SOAP.
6. Si les droits sont ouverts, il demande un rendez-vous d'urgence au service
   REST. Pour une alerte critique, REST marque l'ambulance comme dépêchée.
7. L'orchestrateur publie la fiche et l'alerte dans GraphQL.
8. Il diffuse l'avancement puis le résultat au tableau de bord par SSE.

Si la vérification SOAP échoue techniquement, l'orchestrateur tente tout de même
l'intervention en mode dégradé, car la sécurité du patient est prioritaire. Si
SOAP répond que les droits sont expirés, l'intervention automatique est ignorée
et le dossier est signalé comme nécessitant une prise en charge manuelle. Le
tableau de bord peut aussi consulter les interventions déjà enregistrées.

Les autres seuils implémentés sont une fréquence cardiaque inférieure à 40 bpm,
une saturation SpO₂ inférieure à 90 % et la détection d'une chute.

## 4. Description des dossiers et fichiers

Les chemins ci-dessous sont relatifs à la racine du projet.

### Racine du projet

- [`pom.xml`](pom.xml) : POM parent Maven. Il définit Java 17, Spring Boot 3.2.5,
  les versions gRPC/Protobuf et la liste des modules compilés ensemble.
- [`docker-compose.yml`](docker-compose.yml) : décrit les huit conteneurs,
  leurs ports, variables d'environnement, dépendances et vérifications de santé.
  Les services dépendants attendent notamment que les composants nécessaires
  soient déclarés sains.
- [`README.md`](README.md) : résumé initial de l'application, architecture,
  lancement et scénario de démonstration.
- [`.dockerignore`](.dockerignore) : retire du contexte Docker les fichiers
  `target`, le dépôt Git, le client web et le dossier `docs`. Les fichiers
  nécessaires à chaque image sont ainsi copiés depuis un contexte réduit.
- [`.gitignore`](.gitignore) : exclut les artefacts compilés `target/`, les
  fichiers `.class` et les dossiers de configuration d'IDE.
- [`PRESENTATION.md`](PRESENTATION.md) : le présent guide détaillé de lecture et
  de présentation.

### `proto-contract/` - contrat partagé gRPC

- `pom.xml` : dépendances gRPC/Protobuf et configuration Maven qui génère les
  classes Java à partir du fichier `.proto`.
- `src/main/proto/telemetry.proto` : contrat partagé entre le simulateur, la
  télémétrie et l'orchestrateur. Il définit `VitalSign`, `Alert`, `Ack`, `Filter`
  et les deux opérations `StreamVitals` et `SubscribeAlerts`.

Les classes gRPC générées par Maven sont des artefacts de compilation : elles ne
sont pas les sources à modifier à la main.

### `soap-service/` - dossier médical et droits CNAM

- `pom.xml` : dépendances Spring Web Services et WSDL.
- `Dockerfile` : image multi-étape. La première étape compile le module avec
  Maven et la seconde lance le JAR sous Java 17.
- `src/main/resources/application.properties` : nom du service et port HTTP 8081.
- `src/main/resources/xsd/dossier.xsd` : schéma XML des requêtes et réponses
  SOAP, notamment les droits, feuilles de soins, historiques et garanties.
- `SoapServiceApplication.java` : point de démarrage Spring Boot.
- `WsConfig.java` : expose le endpoint SOAP sous `/ws` et génère le WSDL à partir
  du XSD (`/ws/dossier.wsdl`).
- `DossierData.java` : données CNAM de démonstration en mémoire, catalogue des
  actes, historique et calcul du montant remboursé.
- `DossierEndpoint.java` : implémente les opérations SOAP :
  `VerifierDroitsCNAM`, `EmettreFeuilleDeSoins`, `ConsulterHistorique` et
  `ComparerGaranties`.
- `Xml.java` : petits utilitaires DOM pour lire les éléments d'une requête et
  construire les réponses XML sans générer de classes JAXB.

### `rest-service/` - portail patient et rendez-vous

- `pom.xml` : dépendances Spring MVC et Springdoc OpenAPI pour documenter l'API.
- `Dockerfile` : compile le service et lance son JAR dans une image Java 17.
- `src/main/resources/application.properties` : nom, port 8082 et chemin de
  Swagger UI.
- `RestServiceApplication.java` : point de démarrage Spring Boot.
- `Models.java` : modèles REST pour les patients, créneaux, rendez-vous,
  demandes d'urgence, modifications et ordonnances.
- `Store.java` : données fictives chargées au démarrage : profils, créneaux,
  ordonnances et stockage temporaire des rendez-vous.
- `PortailController.java` : endpoints de consultation des créneaux, opérations
  CRUD sur les rendez-vous, création d'un rendez-vous urgent, profil patient et
  ordonnances. Les opérations sensibles sur les créneaux sont synchronisées pour
  éviter de réserver simultanément le même créneau dans le processus.

Les routes de ce service sont exposées par la Gateway sous `/rest/**`, qui retire
le préfixe `/rest` avant de transmettre la requête.

### `graphql-service/` - dossiers médicaux pour le dashboard

- `pom.xml` : dépendances Spring Web et Spring for GraphQL.
- `Dockerfile` : construit et lance le JAR du service dans une image Java 17.
- `src/main/resources/application.properties` : port 8083, chemin GraphQL et
  activation de l'interface GraphiQL.
- `src/main/resources/graphql/schema.graphqls` : contrat GraphQL : types
  `Patient`, `Constante`, `Alerte`, `FicheIntervention`, les requêtes de lecture
  et la mutation `publierFiche`.
- `GraphqlServiceApplication.java` : point de démarrage Spring Boot.
- `Models.java` : types Java représentant les données retournées par GraphQL.
- `DataStore.java` : patients et constantes de démonstration ainsi que les
  alertes et fiches ajoutées pendant l'exécution.
- `MedicalController.java` : résolveurs GraphQL. Ils filtrent les patients,
  exposent leurs constantes/alertes, consultent les fiches et enregistrent les
  fiches publiées par l'orchestrateur.

GraphiQL est disponible sur `http://localhost:8083/graphiql` lorsque le service
est lancé.

### `telemetry-service/` - réception et détection des alertes

- `pom.xml` : dépendances Spring Web et contrat gRPC partagé.
- `Dockerfile` : construit et lance le service avec Java 17.
- `src/main/resources/application.properties` : port HTTP 8084 et port gRPC 9090.
- `TelemetryApplication.java` : point de démarrage Spring Boot.
- `GrpcServerRunner.java` : démarre et arrête le serveur gRPC avec le cycle de vie
  de l'application.
- `TelemetryGrpcService.java` : reçoit le flux client de mesures, renvoie un
  accusé de réception et gère les abonnements au flux d'alertes.
- `AlertBroker.java` : évalue les seuils, applique une fenêtre de refroidissement
  de 15 secondes par patient/type, garde les alertes récentes et les transmet aux
  abonnés. Il publie aussi les compteurs Prometheus des mesures reçues et des
  alertes générées, ventilées par type et sévérité.
- `DebugController.java` : expose `GET /alerts` sur le port HTTP pour examiner
  les dernières alertes.

### `simulator/` - capteurs virtuels

- `pom.xml` : dépendances Spring Web et contrat gRPC.
- `Dockerfile` : construit et lance le simulateur sous Java 17.
- `src/main/resources/application.properties` : port HTTP 8086, adresse gRPC et
  liste des patients simulés.
- `SimulatorApplication.java` : démarrage Spring Boot et activation des tâches
  planifiées.
- `SensorSimulator.java` : envoie une mesure par patient chaque seconde, utilise
  des valeurs normales aléatoires et ouvre temporairement une crise sur six
  mesures. Il envoie les mesures à la télémétrie en gRPC client-streaming.
- `SimulatorController.java` : API HTTP permettant de déclencher une crise ou de
  lire l'état courant du simulateur.

Les crises disponibles sont `CARDIAQUE`, `RESPIRATOIRE`, `CHUTE` et `NORMAL`.
Dans le parcours navigateur, la Gateway retire le préfixe `/simulator`.

### `orchestrator/` - coordination du processus métier

- `pom.xml` : dépendances Spring Web et contrat gRPC.
- `Dockerfile` : construit le module et le lance en Java 17.
- `src/main/resources/application.properties` : port 8085 et adresses des
  services dépendants, configurables par variables d'environnement.
- `OrchestratorApplication.java` : démarrage Spring, `RestTemplate` avec délais
  de connexion/lecture et activation des tâches planifiées.
- `AlertSubscriber.java` : s'abonne au flux gRPC des alertes ; tente une
  reconnexion après une interruption.
- `WorkflowService.java` : exécute les étapes CNAM (SOAP), rendez-vous d'urgence
  (REST) et publication de fiche (GraphQL), puis enregistre l'historique et
  diffuse les mises à jour. La demande REST est réessayée jusqu'à trois fois ;
  les workflows terminés sont comptés par statut pour Prometheus.
- `Clients.java` : adaptateurs HTTP pour SOAP, REST et GraphQL. Le contrat gRPC
  est consommé par `AlertSubscriber`.
- `Intervention.java` : structure de la fiche en cours et liste d'étapes affichée
  au médecin.
- `SseBroker.java` : conserve les connexions SSE, envoie les événements et un
  heartbeat périodique.
- `OrchestratorController.java` : endpoints de lecture de l'historique, flux
  `/api/alerts/stream` et route `/api/workflow/test` pour lancer un workflow de
  démonstration sans passer par le simulateur.

### `gateway/` - point d'entrée, routage et authentification

- `pom.xml` : Spring Cloud Gateway et bibliothèque JWT.
- `Dockerfile` : construit le JAR puis l'exécute sous Java 17.
- `src/main/resources/application.yml` : port interne 8080, routes des services,
  réécritures de chemin et secret JWT configurable par `JWT_SECRET`.
- `GatewayApplication.java` : point de démarrage et configuration CORS pour le
  client web.
- `AuthController.java` : endpoint `POST /auth/login` et trois comptes fictifs :
  `patient`, `medecin` et `admin`. Pour la démo, le mot de passe est le même que
  le nom de compte.
- `JwtService.java` : création et validation de JWT, avec rôle, identifiant
  utilisateur et identifiant patient lorsqu'il existe. Les jetons expirent après
  huit heures.
- `JwtAuthFilter.java` : exige un jeton Bearer, ou un paramètre `token` pour
  EventSource/SSE. Il limite les routes SOAP, GraphQL, API et simulateur aux
  rôles médecin/admin. Les routes REST sont accessibles à tout utilisateur
  authentifié. Les requêtes OPTIONS et les WSDL sont laissés passer.

La Gateway est publiée par Compose sur le port `8088` de la machine, redirigé
vers le port `8080` du conteneur.

### `web-client/` - interface du navigateur

- `Dockerfile` : image Nginx légère qui copie la page HTML dans son répertoire
  web.
- `index.html` : application web monopage, sans framework front-end distinct.
  Le HTML et le CSS construisent l'interface ; le JavaScript gère la connexion,
  les appels REST/GraphQL/SOAP, l'affichage des dossiers, la réservation et
  l'annulation de rendez-vous, les crises simulées et la réception SSE.

Les vues sont adaptées aux rôles : portail patient, dashboard médecin et vues
additionnelles administrateur. Les données affichées viennent des services
backend et restent des données de démonstration.

### `docs/` - contrats et documentation technique

- `sequence.md` : diagramme Mermaid du parcours d'une alerte et des échanges
  entre services.
- `dossier.xsd` : copie documentaire du schéma SOAP maintenu dans
  `soap-service/src/main/resources/xsd/dossier.xsd`.
- `schema.graphqls` : copie documentaire du schéma maintenu dans
  `graphql-service/src/main/resources/graphql/schema.graphqls`.
- `telemetry.proto` : copie documentaire du contrat maintenu dans
  `proto-contract/src/main/proto/telemetry.proto`.
- `export-docs.sh` : récupère le WSDL SOAP et le document OpenAPI REST lorsque
  les services sont démarrés, puis les écrit dans `docs/generated/`. Ce dossier
  est créé par le script et n'est pas nécessaire au lancement.

### `scripts/` - démonstration en ligne de commande

- `demo.sh` : enchaîne une connexion médecin, une requête REST, une vérification
  SOAP, une requête GraphQL, le déclenchement d'une crise et la lecture des
  interventions.

**Attention au port dans ce script :** il utilise `http://localhost:8080`, alors
que `docker-compose.yml` publie la Gateway sur `http://localhost:8088`. Depuis
la machine hôte, il faut remplacer la variable `GW` par `http://localhost:8088`
avant de lancer le script, ou utiliser un environnement où le port 8080 pointe
effectivement vers le conteneur.

### `postman/` - vérification manuelle/collection des contrats

- `MediLink-REST.postman_collection.json` : collection importable dans Postman.
  Elle contient les connexions et les requêtes REST à envoyer manuellement une
  par une. Les descriptions précisent les variables à remplir et les statuts HTTP
  et champs JSON attendus ; elle ne contient pas de scripts d'assertion.

### `monitoring/` - métriques et tableaux de bord

- `prometheus/prometheus.yml` : collecte toutes les 15 secondes les métriques
  `/actuator/prometheus` de la Gateway et des six services Spring.
- `grafana/provisioning/datasources/prometheus.yml` : configure automatiquement
  Prometheus comme source de données par défaut de Grafana.
- `grafana/provisioning/dashboards/provider.yml` : indique à Grafana où charger
  les dashboards provisionnés.
- `grafana/dashboards/medilink-overview.json` : tableau de bord couvrant
  disponibilité des services, trafic HTTP, mesures reçues, alertes générées,
  interventions terminées et mémoire JVM.

Pour générer les métriques applicatives, les modules Spring utilisent
Spring Boot Actuator et le registre Micrometer Prometheus. Les métriques
standards couvrent notamment JVM et requêtes HTTP ; les compteurs MediLink
suivent les mesures, alertes et workflows.

### Répertoires `target/`

Chaque module peut contenir un répertoire `target/` créé par Maven, contenant
notamment les classes compilées, les ressources copiées et les JARs. Ce sont des
résultats générés, pas les sources de référence. Ils sont ignorés par Git via
`.gitignore` et les Dockerfiles reconstruisent les JARs depuis les sources.

## 5. Principales routes à connaître

Les routes ci-dessous sont les routes externes passant par la Gateway, sauf
mention contraire.

| Route | Rôle |
|---|---|
| `POST /auth/login` | Authentification et émission d'un JWT |
| `/soap/**` | Service SOAP ; le préfixe devient `/ws/**` en interne |
| `/rest/creneaux` | Lister/filtrer les créneaux |
| `/rest/rendez-vous` | Consulter ou créer des rendez-vous |
| `/rest/rendez-vous/{id}` | Lire, modifier ou supprimer un rendez-vous |
| `/rest/rendez-vous/urgence` | Créer une intervention urgente |
| `/rest/patients/{id}` | Lire ou mettre à jour partiellement le profil |
| `/rest/patients/{id}/ordonnances` | Consulter les ordonnances |
| `/graphql` | Requêtes et mutations GraphQL |
| `/api/interventions` | Historique des interventions |
| `/api/alerts/stream` | Flux SSE pour le tableau de bord |
| `/api/workflow/test` | Démarrer un workflow de test sans gRPC |
| `/simulator/simulate/crise` | Déclencher une crise du simulateur |
| `/simulator/simulate/status` | Lire l'état du simulateur |

En accès direct au service, le endpoint de debug télémétrie est
`http://localhost:8084/alerts`. La Gateway ne définit pas de route dédiée à ce
endpoint.

## 6. Lancer et présenter le projet

### Lancement avec Docker Compose

Depuis la racine du projet, avec Docker Desktop en fonctionnement :

```bash
docker compose up --build
```

Puis ouvrir `http://localhost:3000`. Comptes de démonstration :

| Nom d'utilisateur | Mot de passe | Rôle |
|---|---|---|
| `patient` | `patient` | Patient `P001` |
| `medecin` | `medecin` | Médecin |
| `admin` | `admin` | Administrateur |

Pour la supervision, ouvrir `http://localhost:9091` (Prometheus) ou
`http://localhost:3001` (Grafana). Le compte Grafana initial est `admin` avec
mot de passe `admin` ; définir `GRAFANA_ADMIN_PASSWORD` pour le modifier.

La première compilation peut prendre quelques minutes car Maven construit les
images. Pour arrêter les services, utiliser `Ctrl+C`, puis
`docker compose down`.

### Déroulé oral conseillé

1. Présenter l'objectif et les limites : prototype de santé connectée à données
   fictives.
2. Montrer l'architecture modulaire et expliquer pourquoi les protocoles sont
   différents selon le service.
3. Se connecter comme médecin et présenter la liste filtrable et le détail des
   patients.
4. Déclencher une crise cardiaque pour `P001`.
5. Suivre sur le dashboard les étapes gRPC, SOAP, REST et GraphQL reçues en SSE.
6. Recommencer éventuellement avec `P003` pour montrer le cas des droits CNAM
   expirés et le statut de prise en charge manuelle.
7. Montrer le portail patient ou les opérations SOAP de l'administrateur.

Le script `scripts/demo.sh` couvre des appels de chaque protocole, mais son port
Gateway doit être adapté à la publication Docker Compose (voir la remarque plus
haut).

## 7. Technologies et responsabilités

- **Java 17** : langage des services backend.
- **Spring Boot 3.2.5** : démarrage et configuration des applications Java.
- **Maven** : gestion des dépendances et compilation multi-modules.
- **Spring Cloud Gateway** : routage HTTP vers les services.
- **JWT** : authentification de démonstration et transport du rôle.
- **SOAP/XML + XSD/WSDL** : contrat structuré pour le dossier CNAM.
- **REST/JSON + OpenAPI** : API du portail patient.
- **GraphQL** : lecture ciblée de données liées et publication des fiches.
- **gRPC + Protocol Buffers** : flux de mesures et diffusion des alertes.
- **SSE** : mises à jour d'interventions du serveur vers le navigateur.
- **Docker Compose** : lancement coordonné de l'ensemble.
- **HTML, CSS et JavaScript + Nginx** : client web monopage.

## 8. Limites importantes à mentionner

- Les données de chaque service sont stockées en mémoire et réinitialisées au
  redémarrage.
- Les comptes et mots de passe sont codés en dur ; le secret JWT par défaut est
  uniquement adapté à la démonstration.
- Les échanges ne sont pas configurés en TLS dans ce prototype.
- La configuration CORS de la Gateway autorise les origines avec `*`.
- L'authentification et les rôles sont simplifiés ; ils ne remplacent pas une
  politique de sécurité médicale réelle.
- Plusieurs services maintiennent leurs propres jeux de données fictifs ; ce
  projet ne met pas en place de base de données partagée.
- Les images Docker Maven utilisent `-DskipTests` pour la construction ; cela
  signifie que le build Compose ne valide pas une suite de tests.
- Le script `scripts/demo.sh` cible actuellement le port 8080 alors que Compose
  expose la Gateway sur 8088 depuis la machine hôte.

## 9. Réponse courte pour conclure une présentation

> MediLink montre comment décomposer une application de santé connectée en
> services spécialisés. Un capteur simulé transmet des constantes en gRPC ; les
> alertes sont coordonnées par un orchestrateur qui combine SOAP pour les droits,
> REST pour l'urgence, GraphQL pour le dossier médical et SSE pour informer le
> médecin en direct. L'ensemble est lancé avec Docker Compose. C'est un prototype
> pédagogique, avec des données en mémoire et des mécanismes de sécurité non
> adaptés à la production.
