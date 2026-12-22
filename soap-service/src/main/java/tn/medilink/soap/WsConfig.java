package tn.medilink.soap;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

/** Expose le WSDL généré automatiquement depuis dossier.xsd : GET /ws/dossier.wsdl */
@EnableWs
@Configuration
public class WsConfig {

    public static final String NS = "http://medilink.tn/dossier";

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext ctx) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(ctx);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    @Bean
    public XsdSchema dossierSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/dossier.xsd"));
    }

    @Bean(name = "dossier")
    public DefaultWsdl11Definition dossierWsdl(XsdSchema dossierSchema) {
        DefaultWsdl11Definition def = new DefaultWsdl11Definition();
        def.setPortTypeName("DossierPatientPort");
        def.setLocationUri("/ws");
        def.setTargetNamespace(NS);
        def.setSchema(dossierSchema);
        return def;
    }
}
