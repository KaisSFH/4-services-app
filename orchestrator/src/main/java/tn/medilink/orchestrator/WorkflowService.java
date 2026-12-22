package tn.medilink.orchestrator;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.medilink.telemetry.grpc.Alert;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Processus métier : prise en charge automatisée d'une alerte médicale à domicile.
 *  1. (gRPC)    alerte reçue de telemetry-service
 *  2. (SOAP)    vérification droits CNAM
 *  3. (REST)    rendez-vous d'urgence / ambulance (retry x3, mode dégradé)
 *  4. (GraphQL) publication de la fiche d'intervention -> dashboard médecin (SSE)
 */
@Service
public class WorkflowService {
    private static final Logger log = LoggerFactory.getLogger(WorkflowService.class);

    private final Clients clients;
    private final SseBroker sse;
    private final MeterRegistry meterRegistry;
    private final List<Intervention> history = new CopyOnWriteArrayList<>();

    public WorkflowService(Clients clients, SseBroker sse, MeterRegistry meterRegistry) {
        this.clients = clients;
        this.sse = sse;
        this.meterRegistry = meterRegistry;
    }

    public List<Intervention> history() {
        List<Intervention> l = new java.util.ArrayList<>(history);
        java.util.Collections.reverse(l);
        return l;
    }

    public void handle(Alert a) {
        Intervention i = new Intervention();
        i.alerteId = a.getAlertId();
        i.patientId = a.getPatientId();
        i.type = a.getType();
        i.severite = a.getSeverity();
        i.valeur = a.getValue();
        i.horodatage = Instant.ofEpochMilli(a.getTimestamp()).toString();
        i.step("1. gRPC alerte reçue", "OK", a.getType() + " " + a.getValue());
        sse.publish("alert", i);
        log.info("Workflow démarré pour alerte {} patient {}", i.alerteId, i.patientId);

        // 2. SOAP
        boolean soapError = false;
        try {
            Clients.Droits d = clients.verifierDroits(i.patientId, "URG");
            i.droitsOk = d.ok();
            i.taux = d.taux();
            i.step("2. SOAP verifierDroitsCNAM", d.ok() ? "OK" : "REFUSE", d.motif() + " (taux " + d.taux() + "%)");
        } catch (Exception e) {
            soapError = true;
            i.step("2. SOAP verifierDroitsCNAM", "ERREUR", e.getMessage());
        }

        // 3. REST (on intervient si droits OK, ou si SOAP indisponible : la sécurité du patient prime)
        boolean intervenir = Boolean.TRUE.equals(i.droitsOk) || soapError;
        if (intervenir) {
            Map<String, Object> rdv = null;
            Exception last = null;
            for (int attempt = 1; attempt <= 3 && rdv == null; attempt++) {
                try {
                    rdv = clients.rdvUrgence(i.patientId, "Alerte " + i.type + " - " + i.valeur, i.severite);
                } catch (Exception e) {
                    last = e;
                    try { Thread.sleep(500L * attempt); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
                }
            }
            if (rdv != null) {
                i.rdvId = String.valueOf(rdv.get("id"));
                i.ambulance = Boolean.TRUE.equals(rdv.get("ambulanceDispatchee"));
                i.step("3. REST rendez-vous urgence", "OK",
                        "RDV " + i.rdvId + (i.ambulance ? " - ambulance dépêchée" : ""));
                i.statut = soapError ? "DEGRADE" : "PRISE_EN_CHARGE";
            } else {
                i.step("3. REST rendez-vous urgence", "ERREUR", last == null ? "?" : last.getMessage());
                i.statut = "DEGRADE";
            }
        } else {
            i.step("3. REST rendez-vous urgence", "IGNORE", "Droits refusés -> prise en charge manuelle");
            i.statut = "MANUEL";
        }

        // 4. GraphQL
        try {
            clients.publierFiche(i);
            i.step("4. GraphQL publierFiche", "OK", "Fiche disponible sur le dashboard");
        } catch (Exception e) {
            i.step("4. GraphQL publierFiche", "ERREUR", e.getMessage());
        }

        history.add(i);
        while (history.size() > 100) history.remove(0);
        Counter.builder("medilink.interventions.completed")
                .description("Nombre total de workflows d'intervention terminés")
                .tag("status", i.statut)
                .register(meterRegistry)
                .increment();
        sse.publish("intervention", i);
        log.info("Workflow terminé: alerte {} -> {}", i.alerteId, i.statut);
    }
}
