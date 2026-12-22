package tn.medilink.telemetry;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class GrpcServerRunner {
    private static final Logger log = LoggerFactory.getLogger(GrpcServerRunner.class);
    private final AlertBroker broker;
    private final int port;
    private Server server;

    public GrpcServerRunner(AlertBroker broker, @Value("${grpc.port:9090}") int port) {
        this.broker = broker;
        this.port = port;
    }

    @PostConstruct
    public void start() throws IOException {
        server = ServerBuilder.forPort(port).addService(new TelemetryGrpcService(broker)).build().start();
        log.info("Serveur gRPC démarré sur le port {}", port);
    }

    @PreDestroy
    public void stop() {
        if (server != null) server.shutdownNow();
    }
}
