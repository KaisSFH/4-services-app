package tn.medilink.orchestrator;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.List;
import java.util.Map;

/** Clients des 3 services HTTP (SOAP, REST, GraphQL). Le 4e (gRPC) est consommé par AlertSubscriber. */
@Component
public class Clients {
    private static final String DOSSIER_NS = "http://medilink.tn/dossier";

    private final RestTemplate http;
    private final String soapUrl;
    private final String restUrl;
    private final String graphqlUrl;

    public Clients(RestTemplate http,
                   @Value("${soap.url}") String soapUrl,
                   @Value("${rest.url}") String restUrl,
                   @Value("${graphql.url}") String graphqlUrl) {
        this.http = http;
        this.soapUrl = soapUrl;
        this.restUrl = restUrl;
        this.graphqlUrl = graphqlUrl;
    }

    public record Droits(boolean ok, int taux, String motif) {}

    // ---------- SOAP : verifierDroitsCNAM ----------
    public Droits verifierDroits(String patientId, String codeActe) throws Exception {
        String envelope = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:d=\"" + DOSSIER_NS + "\">"
                + "<soapenv:Body><d:VerifierDroitsCNAMRequest>"
                + "<d:idPatient>" + patientId + "</d:idPatient><d:codeActe>" + codeActe + "</d:codeActe>"
                + "</d:VerifierDroitsCNAMRequest></soapenv:Body></soapenv:Envelope>";
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.TEXT_XML);
        String xml = http.postForObject(soapUrl, new HttpEntity<>(envelope, h), String.class);

        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        Document doc = f.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        boolean ok = Boolean.parseBoolean(text(doc, "droitsOuverts"));
        int taux = Integer.parseInt(text(doc, "tauxRemboursement"));
        return new Droits(ok, taux, text(doc, "motif"));
    }

    private static String text(Document d, String tag) {
        NodeList l = d.getElementsByTagNameNS(DOSSIER_NS, tag);
        if (l.getLength() == 0) throw new IllegalStateException("Réponse SOAP invalide (" + tag + " manquant)");
        return l.item(0).getTextContent().trim();
    }

    // ---------- REST : rendez-vous d'urgence ----------
    @SuppressWarnings("unchecked")
    public Map<String, Object> rdvUrgence(String patientId, String motif, String severite) {
        return http.postForObject(restUrl + "/rendez-vous/urgence",
                Map.of("patientId", patientId, "motif", motif, "severite", severite), Map.class);
    }

    // ---------- GraphQL : publication de la fiche d'intervention ----------
    @SuppressWarnings("unchecked")
    public void publierFiche(Intervention i) {
        String query = "mutation($alerteId:ID!,$patientId:ID!,$type:String!,$severite:String!,$valeur:String,"
                + "$horodatage:String,$droitsOk:Boolean!,$taux:Int,$rdvId:String,$ambulance:Boolean,$statut:String!){"
                + "publierFiche(alerteId:$alerteId,patientId:$patientId,type:$type,severite:$severite,valeur:$valeur,"
                + "horodatage:$horodatage,droitsOk:$droitsOk,tauxRemboursement:$taux,rdvId:$rdvId,ambulance:$ambulance,"
                + "statut:$statut){alerteId statut}}";
        Map<String, Object> vars = new java.util.HashMap<>();
        vars.put("alerteId", i.alerteId);
        vars.put("patientId", i.patientId);
        vars.put("type", i.type);
        vars.put("severite", i.severite);
        vars.put("valeur", i.valeur);
        vars.put("horodatage", i.horodatage);
        vars.put("droitsOk", Boolean.TRUE.equals(i.droitsOk));
        vars.put("taux", i.taux);
        vars.put("rdvId", i.rdvId);
        vars.put("ambulance", i.ambulance);
        vars.put("statut", i.statut);
        Map<String, Object> resp = http.postForObject(graphqlUrl, Map.of("query", query, "variables", vars), Map.class);
        if (resp != null && resp.get("errors") != null) {
            throw new IllegalStateException("GraphQL: " + ((List<Object>) resp.get("errors")));
        }
    }
}
