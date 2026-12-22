package tn.medilink.rest;

import org.springframework.stereotype.Component;
import tn.medilink.rest.Models.*;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Stockage en mémoire + données de seed (démo reproductible). */
@Component
public class Store {
    public final Map<String, Creneau> creneaux = new ConcurrentHashMap<>();
    public final Map<String, RendezVous> rendezVous = new ConcurrentHashMap<>();
    public final Map<String, Patient> patients = new ConcurrentHashMap<>();
    public final List<Ordonnance> ordonnances = new ArrayList<>();
    private final AtomicInteger rdvSeq = new AtomicInteger(100);

    public Store() {
        patients.put("P001", new Patient("P001", "Ben Ali", "Ahmed", "ahmed.benali@mail.tn", "+216 20 111 222", "12 Rue de Carthage, Tunis"));
        patients.put("P002", new Patient("P002", "Trabelsi", "Salma", "salma.trabelsi@mail.tn", "+216 22 333 444", "5 Avenue Habib Bourguiba, Sousse"));
        patients.put("P003", new Patient("P003", "Gharbi", "Mohamed", "m.gharbi@mail.tn", "+216 24 555 666", "8 Rue Ibn Khaldoun, Sfax"));

        String[][] docs = {{"Dr. Ben Salah", "Cardiologie"}, {"Dr. Trabelsi", "Médecine générale"}};
        int n = 1;
        for (int day = 1; day <= 3; day++) {
            for (String[] d : docs) {
                for (int h : new int[]{9, 10, 11}) {
                    String id = "C" + String.format("%03d", n++);
                    String debut = LocalDateTime.of(LocalDateTime.now().toLocalDate().plusDays(day), LocalTime.of(h, 0)).toString();
                    creneaux.put(id, new Creneau(id, d[0], d[1], debut, true));
                }
            }
        }

        ordonnances.add(new Ordonnance("O001", "P001", "2026-10-03", "Dr. Ben Salah", "Bisoprolol 5mg", "1 comprimé le matin"));
        ordonnances.add(new Ordonnance("O002", "P001", "2026-09-12", "Dr. Ben Salah", "Aspirine 100mg", "1 comprimé par jour"));
        ordonnances.add(new Ordonnance("O003", "P002", "2026-08-20", "Dr. Trabelsi", "Paracétamol 1g", "3 fois par jour si douleur"));
        ordonnances.add(new Ordonnance("O004", "P003", "2026-07-02", "Dr. Trabelsi", "Salbutamol", "2 bouffées si crise"));
    }

    public String nextRdvId() { return "R" + rdvSeq.incrementAndGet(); }
}
