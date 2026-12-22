package tn.medilink.rest;

public final class Models {
    private Models() {}

    public record Creneau(String id, String medecin, String specialite, String debut, boolean disponible) {}

    public record RendezVous(String id, String patientId, String creneauId, String medecin, String date,
                             String motif, String statut, String type, boolean ambulanceDispatchee) {}

    public record RdvRequest(String patientId, String creneauId, String motif) {}

    public record RdvUpdate(String creneauId, String motif) {}

    public record UrgenceRequest(String patientId, String motif, String severite) {}

    public record Ordonnance(String id, String patientId, String date, String medecin, String medicament, String posologie) {}

    public static class Patient {
        private String id, nom, prenom, email, telephone, adresse;

        public Patient() {}

        public Patient(String id, String nom, String prenom, String email, String telephone, String adresse) {
            this.id = id; this.nom = nom; this.prenom = prenom;
            this.email = email; this.telephone = telephone; this.adresse = adresse;
        }

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getNom() { return nom; }
        public void setNom(String nom) { this.nom = nom; }
        public String getPrenom() { return prenom; }
        public void setPrenom(String prenom) { this.prenom = prenom; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getTelephone() { return telephone; }
        public void setTelephone(String telephone) { this.telephone = telephone; }
        public String getAdresse() { return adresse; }
        public void setAdresse(String adresse) { this.adresse = adresse; }
    }
}
