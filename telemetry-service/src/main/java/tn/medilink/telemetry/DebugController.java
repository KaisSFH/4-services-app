package tn.medilink.telemetry;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Endpoint HTTP de debug (le vrai contrat est telemetry.proto). */
@RestController
public class DebugController {
    private final AlertBroker broker;

    public DebugController(AlertBroker broker) {
        this.broker = broker;
    }

    @GetMapping("/alerts")
    public List<Map<String, Object>> alerts() {
        return broker.recent().stream().map(a -> Map.<String, Object>of(
                "alertId", a.getAlertId(), "patientId", a.getPatientId(), "type", a.getType(),
                "severity", a.getSeverity(), "value", a.getValue(), "timestamp", a.getTimestamp())).toList();
    }
}
