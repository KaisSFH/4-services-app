package tn.medilink.graphql;

import java.util.List;

public final class Models {
    private Models() {}

    public record Patient(String id, String nom, String prenom, int age, String service, String pathologie,
                          String risque, String telephone, List<String> traitement) {}

    public record Constante(String horodatage, int frequenceCardiaque, int spo2, Double temperature) {}

    public record Alerte(String id, String patientId, String type, String severite, String valeur, String horodatage) {}

    public record Fiche(String alerteId, String patientId, boolean droitsOk, Integer tauxRemboursement,
                        String rdvId, boolean ambulance, String statut, String creeLe) {}
}
