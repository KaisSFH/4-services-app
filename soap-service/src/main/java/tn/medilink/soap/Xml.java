package tn.medilink.soap;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

/** Petits utilitaires DOM pour construire/lire les messages SOAP sans génération de classes JAXB. */
final class Xml {
    private Xml() {}

    static Element root(String name) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            Document d = f.newDocumentBuilder().newDocument();
            Element e = d.createElementNS(WsConfig.NS, "d:" + name);
            d.appendChild(e);
            return e;
        } catch (ParserConfigurationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static Element add(Element parent, String name, Object value) {
        Element c = parent.getOwnerDocument().createElementNS(WsConfig.NS, "d:" + name);
        if (value != null) c.setTextContent(String.valueOf(value));
        parent.appendChild(c);
        return c;
    }

    static String get(Element req, String name) {
        NodeList l = req.getElementsByTagNameNS(WsConfig.NS, name);
        return l.getLength() == 0 ? null : l.item(0).getTextContent().trim();
    }
}
