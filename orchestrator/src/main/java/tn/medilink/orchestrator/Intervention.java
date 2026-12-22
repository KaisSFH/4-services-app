package tn.medilink.orchestrator;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Fiche d'intervention construite au fil du workflow (sérialisée en JSON vers le dashboard). */
public class Intervention {
    public String alerteId;
    public String patientId;
    public String type;
    public String severite;
    public String valeur;
    public String horodatage;
    public Boolean droitsOk;
    public Integer taux;
    public String rdvId;
    public boolean ambulance;
    public String statut = "EN_COURS";
    public List<Step> steps = new CopyOnWriteArrayList<>();

    public static class Step {
        public String name;
        public String status;
        public String detail;
        public String at = Instant.now().toString();

        public Step(String name, String status, String detail) {
            this.name = name; this.status = status; this.detail = detail;
        }
    }

    public void step(String name, String status, String detail) {
        steps.add(new Step(name, status, detail));
    }
}
