package tn.medilink.orchestrator;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.medilink.telemetry.grpc.Alert;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class OrchestratorController {
    private final SseBroker sse;
    private final WorkflowService workflow;

    public OrchestratorController(SseBroker sse, WorkflowService workflow) {
        this.sse = sse;
        this.workflow = workflow;
    }

    /** Flux temps réel pour le dashboard médecin (events: alert, intervention). */
    @GetMapping(value = "/alerts/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return sse.register();
    }

    @GetMapping("/interventions")
    public List<Intervention> interventions() {
        return workflow.history();
    }

    /** Déclenche le workflow sans passer par gRPC (secours pour la démo). */
    @PostMapping("/workflow/test")
    public String test(@RequestParam(defaultValue = "P001") String patientId,
                       @RequestParam(defaultValue = "CARDIAQUE") String type) {
        Alert a = Alert.newBuilder().setAlertId(UUID.randomUUID().toString().substring(0, 8))
                .setPatientId(patientId).setType(type).setSeverity("CRITICAL").setValue("test manuel")
                .setTimestamp(System.currentTimeMillis()).build();
        new Thread(() -> workflow.handle(a)).start();
        return "workflow lancé";
    }
}
