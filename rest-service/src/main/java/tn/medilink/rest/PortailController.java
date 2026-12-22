package tn.medilink.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.medilink.rest.Models.*;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Portail patient", description = "Rendez-vous, ordonnances, profil")
public class PortailController {

    private final Store store;

    public PortailController(Store store) {
        this.store = store;
    }

    // ---------- Créneaux ----------
    @Operation(summary = "Lister les créneaux (filtres: disponible, specialite)")
    @GetMapping("/creneaux")
    public List<Creneau> creneaux(@RequestParam(required = false) Boolean disponible,
                                  @RequestParam(required = false) String specialite) {
        return store.creneaux.values().stream()
                .filter(c -> disponible == null || c.disponible() == disponible)
                .filter(c -> specialite == null || c.specialite().equalsIgnoreCase(specialite))
                .sorted(Comparator.comparing(Creneau::debut))
                .toList();
    }

    // ---------- Rendez-vous (CRUD) ----------
    @GetMapping("/rendez-vous")
    public List<RendezVous> rendezVous(@RequestParam(required = false) String patientId) {
        return store.rendezVous.values().stream()
                .filter(r -> patientId == null || r.patientId().equals(patientId))
                .sorted(Comparator.comparing(RendezVous::date))
                .toList();
    }

    @GetMapping("/rendez-vous/{id}")
    public RendezVous rdv(@PathVariable String id) {
        RendezVous r = store.rendezVous.get(id);
        if (r == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rendez-vous introuvable");
        return r;
    }

    @Operation(summary = "Prendre un rendez-vous sur un créneau disponible")
    @PostMapping("/rendez-vous")
    @ResponseStatus(HttpStatus.CREATED)
    public synchronized RendezVous creer(@RequestBody RdvRequest req) {
        if (!store.patients.containsKey(req.patientId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable");
        Creneau c = store.creneaux.get(req.creneauId());
        if (c == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Créneau introuvable");
        if (!c.disponible()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Créneau déjà pris");
        store.creneaux.put(c.id(), new Creneau(c.id(), c.medecin(), c.specialite(), c.debut(), false));
        RendezVous r = new RendezVous(store.nextRdvId(), req.patientId(), c.id(), c.medecin(), c.debut(),
                req.motif(), "CONFIRME", "STANDARD", false);
        store.rendezVous.put(r.id(), r);
        return r;
    }

    @Operation(summary = "Modifier un rendez-vous (changer de créneau et/ou de motif)")
    @PutMapping("/rendez-vous/{id}")
    public synchronized RendezVous modifier(@PathVariable String id, @RequestBody RdvUpdate upd) {
        RendezVous r = rdv(id);
        String creneauId = r.creneauId();
        String medecin = r.medecin();
        String date = r.date();
        if (upd.creneauId() != null && !upd.creneauId().equals(r.creneauId())) {
            Creneau n = store.creneaux.get(upd.creneauId());
            if (n == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Créneau introuvable");
            if (!n.disponible()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Créneau déjà pris");
            liberer(r.creneauId());
            store.creneaux.put(n.id(), new Creneau(n.id(), n.medecin(), n.specialite(), n.debut(), false));
            creneauId = n.id(); medecin = n.medecin(); date = n.debut();
        }
        RendezVous m = new RendezVous(r.id(), r.patientId(), creneauId, medecin, date,
                upd.motif() != null ? upd.motif() : r.motif(), r.statut(), r.type(), r.ambulanceDispatchee());
        store.rendezVous.put(id, m);
        return m;
    }

    @Operation(summary = "Annuler un rendez-vous (libère le créneau)")
    @DeleteMapping("/rendez-vous/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public synchronized void annuler(@PathVariable String id) {
        RendezVous r = rdv(id);
        liberer(r.creneauId());
        store.rendezVous.remove(id);
    }

    @Operation(summary = "Rendez-vous d'urgence (appelé par l'orchestrateur sur alerte médicale)")
    @PostMapping("/rendez-vous/urgence")
    @ResponseStatus(HttpStatus.CREATED)
    public RendezVous urgence(@RequestBody UrgenceRequest req) {
        if (!store.patients.containsKey(req.patientId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable");
        boolean ambulance = "CRITICAL".equalsIgnoreCase(req.severite());
        RendezVous r = new RendezVous(store.nextRdvId(), req.patientId(), null, "Équipe d'urgence SAMU",
                LocalDateTime.now().plusMinutes(15).toString(), req.motif(),
                ambulance ? "AMBULANCE_EN_ROUTE" : "CONFIRME", "URGENCE", ambulance);
        store.rendezVous.put(r.id(), r);
        return r;
    }

    private void liberer(String creneauId) {
        Creneau c = store.creneaux.get(creneauId);
        if (c != null) store.creneaux.put(c.id(), new Creneau(c.id(), c.medecin(), c.specialite(), c.debut(), true));
    }

    // ---------- Profil & ordonnances ----------
    @GetMapping("/patients/{id}")
    public Patient patient(@PathVariable String id) {
        Patient p = store.patients.get(id);
        if (p == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable");
        return p;
    }

    @Operation(summary = "Mise à jour partielle du profil (email, telephone, adresse)")
    @PatchMapping("/patients/{id}")
    public Patient maj(@PathVariable String id, @RequestBody Map<String, String> patch) {
        Patient p = patient(id);
        if (patch.containsKey("email")) p.setEmail(patch.get("email"));
        if (patch.containsKey("telephone")) p.setTelephone(patch.get("telephone"));
        if (patch.containsKey("adresse")) p.setAdresse(patch.get("adresse"));
        return p;
    }

    @GetMapping("/patients/{id}/ordonnances")
    public List<Ordonnance> ordonnances(@PathVariable String id) {
        patient(id);
        return store.ordonnances.stream().filter(o -> o.patientId().equals(id)).toList();
    }
}
