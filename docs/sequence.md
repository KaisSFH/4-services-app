# Diagramme de séquence – prise en charge automatisée d'une alerte

```mermaid
sequenceDiagram
    autonumber
    participant S as Capteur IoT (simulator)
    participant T as telemetry-service (gRPC)
    participant O as orchestrator
    participant D as soap-service (CNAM)
    participant R as rest-service (RDV)
    participant G as graphql-service
    participant W as Dashboard médecin
    participant GW as api-gateway

    S->>T: StreamVitals(stream VitalSign)  FC=180
    T->>T: seuil dépassé -> Alert(CRITICAL)
    T-->>O: SubscribeAlerts (server streaming) Alert
    O->>D: SOAP verifierDroitsCNAM(P001, URG)
    D-->>O: droitsOuverts=true, taux=80
    alt droits OK (ou SOAP indisponible)
        O->>R: POST /rendez-vous/urgence (retry x3)
        R-->>O: RDV + ambulance
    else droits refusés
        O->>O: statut = MANUEL
    end
    O->>G: mutation publierFiche(...)
    O-->>GW: SSE event "intervention"
    GW-->>W: SSE /api/alerts/stream
    W->>GW: POST /graphql { patient / ficheIntervention }
    GW->>G: requête GraphQL
```
