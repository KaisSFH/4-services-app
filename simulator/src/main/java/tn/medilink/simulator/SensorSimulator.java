package tn.medilink.simulator;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.medilink.telemetry.grpc.Ack;
import tn.medilink.telemetry.grpc.TelemetryServiceGrpc;
import tn.medilink.telemetry.grpc.VitalSign;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Capteurs IoT virtuels : un flux gRPC client-streaming, une mesure/seconde/patient.
 * Valeurs normales aléatoires ; une "crise" peut être déclenchée via HTTP (voir SimulatorController).
 */
@Component
public class SensorSimulator {
    private static final Logger log = LoggerFactory.getLogger(SensorSimulator.class);

    private final String host;
    private final int port;
    private final List<String> patients;
    private final Random rnd = new Random();
    private final Map<String, Crise> crises = new ConcurrentHashMap<>();

    private ManagedChannel channel;
    private StreamObserver<VitalSign> out;

    record Crise(String type, int ticksRestants) {}

    public SensorSimulator(@Value("${telemetry.host}") String host,
                           @Value("${telemetry.port}") int port,
                           @Value("${simulator.patients}") List<String> patients) {
        this.host = host;
        this.port = port;
        this.patients = patients;
    }

    public List<String> patients() { return patients; }

    public Map<String, String> status() {
        Map<String, String> m = new ConcurrentHashMap<>();
        for (String p : patients) m.put(p, crises.containsKey(p) ? crises.get(p).type() : "NORMAL");
        return m;
    }

    public void declencher(String patientId, String type) {
        if ("NORMAL".equalsIgnoreCase(type)) crises.remove(patientId);
        else crises.put(patientId, new Crise(type.toUpperCase(), 6));
        log.warn("Crise {} déclenchée pour {}", type, patientId);
    }

    @Scheduled(fixedRate = 1000)
    public synchronized void tick() {
        ensureStream();
        if (out == null) return;
        try {
            for (String p : patients) {
                out.onNext(mesure(p));
            }
        } catch (Exception e) {
            log.warn("Flux gRPC rompu, reconnexion... ({})", e.getMessage());
            reset();
        }
    }

    private VitalSign mesure(String patientId) {
        int hr = 70 + rnd.nextInt(16);      // 70-85
        int spo2 = 96 + rnd.nextInt(4);     // 96-99
        boolean fall = false;
        Crise c = crises.get(patientId);
        if (c != null) {
            switch (c.type()) {
                case "CARDIAQUE" -> hr = 175 + rnd.nextInt(15);
                case "RESPIRATOIRE" -> spo2 = 80 + rnd.nextInt(7);
                case "CHUTE" -> fall = true;
                default -> { }
            }
            if (c.ticksRestants() <= 1) crises.remove(patientId);
            else crises.put(patientId, new Crise(c.type(), c.ticksRestants() - 1));
        }
        return VitalSign.newBuilder().setPatientId(patientId).setHeartRate(hr).setSpo2(spo2)
                .setFallDetected(fall).setTimestamp(System.currentTimeMillis()).build();
    }

    private void ensureStream() {
        if (out != null) return;
        try {
            if (channel == null) channel = ManagedChannelBuilder.forAddress(host, port).usePlaintext().build();
            out = TelemetryServiceGrpc.newStub(channel).streamVitals(new StreamObserver<Ack>() {
                @Override public void onNext(Ack a) { log.info("Ack: {} mesures, {} alertes", a.getReceived(), a.getAlertsRaised()); }
                @Override public void onError(Throwable t) { log.warn("Erreur flux: {}", t.getMessage()); reset(); }
                @Override public void onCompleted() { reset(); }
            });
            log.info("Flux capteurs ouvert vers {}:{}", host, port);
        } catch (Exception e) {
            log.warn("Connexion telemetry impossible: {}", e.getMessage());
            reset();
        }
    }

    private synchronized void reset() {
        out = null;
        if (channel != null) { channel.shutdownNow(); channel = null; }
    }
}
