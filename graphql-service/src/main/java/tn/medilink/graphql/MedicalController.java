package tn.medilink.graphql;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;
import tn.medilink.graphql.Models.*;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Controller
public class MedicalController {

    private final DataStore store;

    public MedicalController(DataStore store) {
        this.store = store;
    }

    // ---------- Queries ----------
    @QueryMapping
    public Patient patient(@Argument String id) {
        return store.patients.get(id);
    }

    @QueryMapping
    public List<Patient> patients(@Argument String service, @Argument String pathologie, @Argument String risque) {
        return store.patients.values().stream()
                .filter(p -> service == null || p.service().equalsIgnoreCase(service))
                .filter(p -> pathologie == null || p.pathologie().toLowerCase().contains(pathologie.toLowerCase()))
                .filter(p -> risque == null || p.risque().equalsIgnoreCase(risque))
                .toList();
    }

    @QueryMapping
    public List<Alerte> alertes(@Argument Integer limit) {
        int n = limit == null ? 20 : limit;
        return store.alertes.stream().sorted(Comparator.comparing(Alerte::horodatage).reversed()).limit(n).toList();
    }

    @QueryMapping
    public Fiche ficheIntervention(@Argument String alerteId) {
        return store.fiches.get(alerteId);
    }

    @QueryMapping
    public List<Fiche> fiches() {
        return store.fiches.values().stream().sorted(Comparator.comparing(Fiche::creeLe).reversed()).toList();
    }

    // ---------- Champs imbriqués (agrégation à la demande) ----------
    @SchemaMapping(typeName = "Patient", field = "constantes")
    public List<Constante> constantesPatient(Patient p, @Argument Integer last) {
        List<Constante> all = store.constantes.getOrDefault(p.id(), List.of());
        int n = last == null ? 5 : last;
        return all.subList(Math.max(0, all.size() - n), all.size());
    }

    @SchemaMapping(typeName = "Patient", field = "alertes")
    public List<Alerte> alertesPatient(Patient p) {
        return store.alertes.stream().filter(a -> a.patientId().equals(p.id())).toList();
    }

    @SchemaMapping(typeName = "FicheIntervention", field = "patient")
    public Patient patientDeFiche(Fiche f) {
        return store.patients.get(f.patientId());
    }

    @SchemaMapping(typeName = "FicheIntervention", field = "alerte")
    public Alerte alerteDeFiche(Fiche f) {
        return store.alertes.stream().filter(a -> a.id().equals(f.alerteId())).findFirst().orElse(null);
    }

    // ---------- Mutation ----------
    @MutationMapping
    public Fiche publierFiche(@Argument String alerteId, @Argument String patientId, @Argument String type,
                              @Argument String severite, @Argument String valeur, @Argument String horodatage,
                              @Argument Boolean droitsOk, @Argument Integer tauxRemboursement, @Argument String rdvId,
                              @Argument Boolean ambulance, @Argument String statut) {
        String ts = horodatage != null ? horodatage : Instant.now().toString();
        store.alertes.add(new Alerte(alerteId, patientId, type, severite, valeur, ts));
        Fiche f = new Fiche(alerteId, patientId, Boolean.TRUE.equals(droitsOk), tauxRemboursement, rdvId,
                Boolean.TRUE.equals(ambulance), statut, Instant.now().toString());
        store.fiches.put(alerteId, f);
        return f;
    }
}
