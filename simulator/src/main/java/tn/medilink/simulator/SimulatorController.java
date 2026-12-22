package tn.medilink.simulator;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class SimulatorController {
    private final SensorSimulator sim;

    public SimulatorController(SensorSimulator sim) {
        this.sim = sim;
    }

    /** POST /simulate/crise?patientId=P001&type=CARDIAQUE|RESPIRATOIRE|CHUTE|NORMAL */
    @PostMapping("/simulate/crise")
    public Map<String, String> crise(@RequestParam(defaultValue = "P001") String patientId,
                                     @RequestParam(defaultValue = "CARDIAQUE") String type) {
        sim.declencher(patientId, type);
        return Map.of("patientId", patientId, "type", type, "status", "declenchee");
    }

    @GetMapping("/simulate/status")
    public Map<String, String> status() {
        return sim.status();
    }
}
