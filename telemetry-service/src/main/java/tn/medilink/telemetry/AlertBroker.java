package tn.medilink.telemetry;

import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.medilink.telemetry.grpc.Alert;
import tn.medilink.telemetry.grpc.VitalSign;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;

/** Détection des seuils critiques + diffusion aux abonnés (server streaming). */
@Component
public class AlertBroker {
    private static final Logger log = LoggerFactory.getLogger(AlertBroker.class);
    private static final long COOLDOWN_MS = 15_000;

    private final MeterRegistry meterRegistry;
    private final Counter vitalsReceived;
    private final List<StreamObserver<Alert>> subscribers = new CopyOnWriteArrayList<>();
    private final Map<String, Long> lastRaised = new ConcurrentHashMap<>();
    private final Deque<Alert> recent = new ConcurrentLinkedDeque<>();

    public AlertBroker(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.vitalsReceived = Counter.builder("medilink.vitals.received")
                .description("Nombre total de mesures reçues des capteurs")
                .register(meterRegistry);
    }

    public void subscribe(StreamObserver<Alert> observer) {
        subscribers.add(observer);
        if (observer instanceof ServerCallStreamObserver<?> s) {
            s.setOnCancelHandler(() -> subscribers.remove(observer));
        }
        log.info("Nouvel abonné aux alertes ({} au total)", subscribers.size());
    }

    /** @return nombre d'alertes levées pour cette mesure */
    public int evaluate(VitalSign v) {
        vitalsReceived.increment();
        int n = 0;
        int hr = v.getHeartRate();
        if (hr > 140 || (hr > 0 && hr < 40)) n += raise(v, "CARDIAQUE", "CRITICAL", "FC=" + hr + " bpm");
        if (v.getSpo2() > 0 && v.getSpo2() < 90) n += raise(v, "RESPIRATOIRE", "CRITICAL", "SpO2=" + v.getSpo2() + " %");
        if (v.getFallDetected()) n += raise(v, "CHUTE", "HIGH", "Chute détectée");
        return n;
    }

    private int raise(VitalSign v, String type, String severity, String value) {
        String key = v.getPatientId() + ":" + type;
        long now = System.currentTimeMillis();
        Long last = lastRaised.get(key);
        if (last != null && now - last < COOLDOWN_MS) return 0; // anti-tempête d'alertes
        lastRaised.put(key, now);

        Alert a = Alert.newBuilder()
                .setAlertId(UUID.randomUUID().toString().substring(0, 8))
                .setPatientId(v.getPatientId())
                .setType(type).setSeverity(severity).setValue(value)
                .setTimestamp(now).build();
        recent.addFirst(a);
        while (recent.size() > 50) recent.removeLast();
        Counter.builder("medilink.alerts.raised")
                .description("Nombre total d'alertes générées")
                .tag("type", type)
                .tag("severity", severity)
                .register(meterRegistry)
                .increment();
        log.warn("ALERTE {} {} patient={} {}", severity, type, v.getPatientId(), value);

        for (StreamObserver<Alert> s : subscribers) {
            try {
                s.onNext(a);
            } catch (Exception e) {
                subscribers.remove(s);
            }
        }
        return 1;
    }

    public List<Alert> recent() {
        return new ArrayList<>(recent);
    }
}
