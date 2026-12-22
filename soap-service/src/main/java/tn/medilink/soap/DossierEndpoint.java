package tn.medilink.soap;

import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.w3c.dom.Element;
import tn.medilink.soap.DossierData.ActeHistorique;
import tn.medilink.soap.DossierData.ActeRef;
import tn.medilink.soap.DossierData.PatientCnam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@Endpoint
public class DossierEndpoint {

    private static final String NS = WsConfig.NS;
    private final DossierData data;

    public DossierEndpoint(DossierData data) {
        this.data = data;
    }

    @PayloadRoot(namespace = NS, localPart = "VerifierDroitsCNAMRequest")
    @ResponsePayload
    public Element verifierDroits(@RequestPayload Element req) {
        String id = Xml.get(req, "idPatient");
        String code = Xml.get(req, "codeActe");
        Optional<PatientCnam> p = data.patient(id);
        Optional<ActeRef> a = data.acte(code);

        boolean ok = false;
        int taux = 0;
        String motif;
        if (p.isEmpty()) motif = "Patient inconnu";
        else if (a.isEmpty()) motif = "Code acte inconnu";
        else if (!p.get().droitsActifs()) motif = "Droits CNAM expirés le " + p.get().finDroits();
        else { ok = true; taux = a.get().taux(); motif = "Droits ouverts jusqu'au " + p.get().finDroits(); }

        Element r = Xml.root("VerifierDroitsCNAMResponse");
        Xml.add(r, "idPatient", id);
        Xml.add(r, "droitsOuverts", ok);
        Xml.add(r, "tauxRemboursement", taux);
        Xml.add(r, "lettreCle", a.map(ActeRef::lettreCle).orElse(""));
        Xml.add(r, "libelleActe", a.map(ActeRef::libelle).orElse(""));
        Xml.add(r, "motif", motif);
        return r;
    }

    @PayloadRoot(namespace = NS, localPart = "EmettreFeuilleDeSoinsRequest")
    @ResponsePayload
    public Element emettreFeuille(@RequestPayload Element req) {
        String id = Xml.get(req, "idPatient");
        String code = Xml.get(req, "codeActe");
        Optional<PatientCnam> p = data.patient(id);
        Optional<ActeRef> a = data.acte(code);

        Element r = Xml.root("EmettreFeuilleDeSoinsResponse");
        if (p.isEmpty() || a.isEmpty() || !p.get().droitsActifs()) {
            Xml.add(r, "numeroFeuille", "REFUSEE");
            Xml.add(r, "idPatient", id);
            Xml.add(r, "codeActe", code);
            Xml.add(r, "montantTotal", BigDecimal.ZERO);
            Xml.add(r, "montantRembourse", BigDecimal.ZERO);
            Xml.add(r, "resteACharge", BigDecimal.ZERO);
            Xml.add(r, "dateEmission", LocalDate.now());
            Xml.add(r, "certification", "REFUSEE");
            return r;
        }
        ActeHistorique h = data.emettre(p.get(), a.get());
        BigDecimal rembourse = DossierData.rembourse(h.montant(), h.taux());
        Xml.add(r, "numeroFeuille", h.numeroFeuille());
        Xml.add(r, "idPatient", id);
        Xml.add(r, "codeActe", h.code());
        Xml.add(r, "montantTotal", h.montant());
        Xml.add(r, "montantRembourse", rembourse);
        Xml.add(r, "resteACharge", h.montant().subtract(rembourse));
        Xml.add(r, "dateEmission", h.date());
        Xml.add(r, "certification", "CERTIFIEE-CNAM");
        return r;
    }

    @PayloadRoot(namespace = NS, localPart = "ConsulterHistoriqueRequest")
    @ResponsePayload
    public Element consulterHistorique(@RequestPayload Element req) {
        String id = Xml.get(req, "idPatient");
        Element r = Xml.root("ConsulterHistoriqueResponse");
        Xml.add(r, "idPatient", id);
        for (ActeHistorique h : data.historique(id)) {
            Element e = Xml.add(r, "acte", null);
            Xml.add(e, "numeroFeuille", h.numeroFeuille());
            Xml.add(e, "dateActe", h.date());
            Xml.add(e, "codeActe", h.code());
            Xml.add(e, "libelle", h.libelle());
            Xml.add(e, "montantTotal", h.montant());
            Xml.add(e, "tauxRemboursement", h.taux());
        }
        return r;
    }

    @PayloadRoot(namespace = NS, localPart = "ComparerGarantiesRequest")
    @ResponsePayload
    public Element comparerGaranties(@RequestPayload Element req) {
        ActeRef a1 = data.acte(Xml.get(req, "codeActe1")).orElse(null);
        ActeRef a2 = data.acte(Xml.get(req, "codeActe2")).orElse(null);
        Element r = Xml.root("ComparerGarantiesResponse");
        garantie(r, "garantie1", a1);
        garantie(r, "garantie2", a2);
        String best = "EGALITE";
        if (a1 != null && a2 != null) {
            int c = DossierData.rembourse(a1.tarif(), a1.taux()).compareTo(DossierData.rembourse(a2.tarif(), a2.taux()));
            best = c > 0 ? a1.code() : c < 0 ? a2.code() : "EGALITE";
        }
        Xml.add(r, "meilleureCouverture", best);
        return r;
    }

    private void garantie(Element parent, String name, ActeRef a) {
        Element g = Xml.add(parent, name, null);
        Xml.add(g, "codeActe", a == null ? "?" : a.code());
        Xml.add(g, "libelle", a == null ? "inconnu" : a.libelle());
        Xml.add(g, "tauxRemboursement", a == null ? 0 : a.taux());
        Xml.add(g, "tarifReference", a == null ? BigDecimal.ZERO : a.tarif());
        Xml.add(g, "montantRembourse", a == null ? BigDecimal.ZERO : DossierData.rembourse(a.tarif(), a.taux()));
    }
}
