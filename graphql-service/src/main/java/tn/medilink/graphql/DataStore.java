package tn.medilink.graphql;

import org.springframework.stereotype.Component;
import tn.medilink.graphql.Models.*;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class DataStore {
    public final Map<String, Patient> patients = new LinkedHashMap<>();
    public final Map<String, List<Constante>> constantes = new HashMap<>();
    public final List<Alerte> alertes = new CopyOnWriteArrayList<>();
    public final Map<String, Fiche> fiches = new ConcurrentHashMap<>();

    public DataStore() {
        patients.put("P001", new Patient("P001", "Ben Ali", "Ahmed", 67, "Cardiologie", "Insuffisance cardiaque", "ELEVE",
                "+216 20 111 222", List.of("Bisoprolol 5mg", "Aspirine 100mg")));
        patients.put("P002", new Patient("P002", "Trabelsi", "Salma", 45, "Médecine générale", "Hypertension", "MOYEN",
                "+216 22 333 444", List.of("Amlodipine 5mg")));
        patients.put("P003", new Patient("P003", "Gharbi", "Mohamed", 72, "Pneumologie", "BPCO", "ELEVE",
                "+216 24 555 666", List.of("Salbutamol", "Tiotropium")));

        long now = System.currentTimeMillis();
        seed("P001", now, new int[]{78, 80, 76, 82, 79, 77}, new int[]{97, 96, 97, 98, 97, 96}, 36.8);
        seed("P002", now, new int[]{72, 74, 71, 73, 75, 72}, new int[]{98, 99, 98, 98, 99, 98}, 36.6);
        seed("P003", now, new int[]{85, 88, 90, 87, 86, 89}, new int[]{92, 91, 93, 92, 91, 92}, 37.0);
    }

    private void seed(String id, long now, int[] hr, int[] spo2, double temp) {
        List<Constante> l = new CopyOnWriteArrayList<>();
        for (int i = 0; i < hr.length; i++) {
            l.add(new Constante(Instant.ofEpochMilli(now - (hr.length - i) * 600_000L).toString(), hr[i], spo2[i], temp));
        }
        constantes.put(id, l);
    }
}
