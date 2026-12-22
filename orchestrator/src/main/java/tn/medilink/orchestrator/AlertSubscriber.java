package tn.medilink.orchestrator;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.medilink.telemetry.grpc.Alert;
import tn.medilink.telemetry.grpc.Filter;
import tn.medilink.telemetry.grpc.TelemetryServiceGrpc;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** S'abonne au flux gRPC d'alertes (server streaming) avec reconnexion automatique. */
@Component
public class AlertSubscriber {
    private static final Logger log = LoggerFactory.getLogger(AlertSubscriber.class);

    private final WorkflowService workflow;
    private final String host;
    private final int port;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);

    public AlertSubscriber(WorkflowService workflow,
                           @Value("${telemetry.host}") String host,
                           @Value("${telemetry.port}") int port) {
        this.workflow = workflow;
        this.host = host;
        this.port = port;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        Thread t = new Thread(this::loop, "alert-subscriber");
        t.setDaemon(true);
        t.start();
    }

    private void loop() {
        while (true) {
            ManagedChannel ch = null;
            try {
                ch = ManagedChannelBuilder.forAddress(host, port).usePlaintext().build();
                CountDownLatch done = new CountDownLatch(1);
                TelemetryServiceGrpc.newStub(ch).subscribeAlerts(
                        Filter.newBuilder().setMinSeverity("HIGH").build(),
                        new StreamObserver<Alert>() {
                            @Override public void onNext(Alert a) { pool.submit(() -> workflow.handle(a)); }
                            @Override public void onError(Throwable t) { log.warn("Flux alertes interrompu: {}", t.getMessage()); done.countDown(); }
                            @Override public void onCompleted() { done.countDown(); }
                        });
                log.info("Abonné aux alertes gRPC sur {}:{}", host, port);
                done.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Abonnement impossible: {}", e.getMessage());
            } finally {
                if (ch != null) ch.shutdownNow();
            }
            try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
        }
    }
}
