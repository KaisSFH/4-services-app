package tn.medilink.soap;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Données simulées du système "legacy" : patients, droits CNAM, nomenclature d'actes, historique certifié. */
@Component
public class DossierData {

    public record PatientCnam(String id, String nom, String numeroCnam, boolean droitsActifs, String finDroits) {}
    public record ActeRef(String code, String lettreCle, String libelle, BigDecimal tarif, int taux) {}
    public record ActeHistorique(String numeroFeuille, String date, String code, String libelle, BigDecimal montant, int taux) {}

    private final Map<String, PatientCnam> patients = new LinkedHashMap<>();
    private final Map<String, ActeRef> actes = new LinkedHashMap<>();
    private final Map<String, List<ActeHistorique>> historique = new ConcurrentHashMap<>();
    private final AtomicInteger seq = new AtomicInteger(1000);

    public DossierData() {
        patients.put("P001", new PatientCnam("P001", "Ahmed Ben Ali", "12345678", true, "2027-12-31"));
        patients.put("P002", new PatientCnam("P002", "Salma Trabelsi", "23456789", true, "2027-06-30"));
        patients.put("P003", new PatientCnam("P003", "Mohamed Gharbi", "34567890", false, "2025-12-31")); // droits expirés

        // Lettres-clés inspirées de la nomenclature CNAM (taux 80% / 50%)
        actes.put("C",   new ActeRef("C",   "C",   "Consultation médecin généraliste", new BigDecimal("25.000"), 80));
        actes.put("CS",  new ActeRef("CS",  "CS",  "Consultation médecin spécialiste", new BigDecimal("40.000"), 80));
        actes.put("URG", new ActeRef("URG", "URG", "Prise en charge urgence à domicile", new BigDecimal("60.000"), 80));
        actes.put("K",   new ActeRef("K",   "K",   "Acte chirurgical", new BigDecimal("150.000"), 80));
        actes.put("B",   new ActeRef("B",   "B",   "Analyses biologiques", new BigDecimal("30.000"), 50));
        actes.put("Z",   new ActeRef("Z",   "Z",   "Radiologie / imagerie", new BigDecimal("45.000"), 50));

        historique.put("P001", new CopyOnWriteArrayList<>(List.of(
                new ActeHistorique("FS-0900", "2026-09-12", "CS", "Consultation médecin spécialiste", new BigDecimal("40.000"), 80),
                new ActeHistorique("FS-0901", "2026-10-03", "B", "Analyses biologiques", new BigDecimal("30.000"), 50))));
        historique.put("P002", new CopyOnWriteArrayList<>(List.of(
                new ActeHistorique("FS-0902", "2026-08-20", "C", "Consultation médecin généraliste", new BigDecimal("25.000"), 80))));
        historique.put("P003", new CopyOnWriteArrayList<>());
    }

    public Optional<PatientCnam> patient(String id) { return Optional.ofNullable(patients.get(id)); }
    public Optional<ActeRef> acte(String code) { return Optional.ofNullable(code == null ? null : actes.get(code.toUpperCase())); }
    public List<ActeHistorique> historique(String id) { return historique.getOrDefault(id, List.of()); }

    public ActeHistorique emettre(PatientCnam p, ActeRef a) {
        ActeHistorique h = new ActeHistorique("FS-" + seq.incrementAndGet(), LocalDate.now().toString(),
                a.code(), a.libelle(), a.tarif(), a.taux());
        historique.computeIfAbsent(p.id(), k -> new CopyOnWriteArrayList<>()).add(h);
        return h;
    }

    public static BigDecimal rembourse(BigDecimal tarif, int taux) {
        return tarif.multiply(BigDecimal.valueOf(taux)).divide(BigDecimal.valueOf(100), 3, RoundingMode.HALF_UP);
    }
}
