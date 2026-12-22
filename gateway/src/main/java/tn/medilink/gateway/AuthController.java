package tn.medilink.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Utilisateurs de démonstration (codés en dur) avec 3 rôles : PATIENT, MEDECIN, ADMIN. */
@RestController
public class AuthController {

    public record LoginRequest(String username, String password) {}

    private record User(String password, String role, String patientId) {}

    private static final Map<String, User> USERS = Map.of(
            "patient", new User("patient", "PATIENT", "P001"),
            "medecin", new User("medecin", "MEDECIN", null),
            "admin", new User("admin", "ADMIN", null));

    private final JwtService jwt;

    public AuthController(JwtService jwt) {
        this.jwt = jwt;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest req) {
        User u = USERS.get(req.username());
        if (u == null || !u.password().equals(req.password())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Identifiants invalides"));
        }
        String token = jwt.create(req.username(), u.role(), u.patientId());
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("token", token);
        body.put("role", u.role());
        body.put("username", req.username());
        body.put("patientId", u.patientId());
        return ResponseEntity.ok(body);
    }
}
