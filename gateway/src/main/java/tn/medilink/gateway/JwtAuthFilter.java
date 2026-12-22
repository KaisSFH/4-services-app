package tn.medilink.gateway;

import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Set;

/** Valide le JWT (header Bearer ou ?token= pour EventSource) et applique les règles par rôle. */
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private final JwtService jwt;

    public JwtAuthFilter(JwtService jwt) {
        this.jwt = jwt;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (exchange.getRequest().getMethod() == HttpMethod.OPTIONS) return chain.filter(exchange);

        String path = exchange.getRequest().getURI().getPath();
        if (path.endsWith(".wsdl")) return chain.filter(exchange); // documentation publique

        String token = null;
        String h = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (h != null && h.startsWith("Bearer ")) token = h.substring(7);
        if (token == null) token = exchange.getRequest().getQueryParams().getFirst("token");
        if (token == null) return deny(exchange, HttpStatus.UNAUTHORIZED);

        String role;
        try {
            Claims c = jwt.parse(token);
            role = c.get("role", String.class);
        } catch (Exception e) {
            return deny(exchange, HttpStatus.UNAUTHORIZED);
        }
        if (!allowed(path, role)) return deny(exchange, HttpStatus.FORBIDDEN);
        return chain.filter(exchange);
    }

    private boolean allowed(String path, String role) {
        Set<String> staff = Set.of("MEDECIN", "ADMIN");
        if (path.startsWith("/soap") || path.startsWith("/graphql") || path.startsWith("/api")
                || path.startsWith("/simulator")) {
            return staff.contains(role);
        }
        return true; // /rest/** : tout utilisateur authentifié
    }

    private Mono<Void> deny(ServerWebExchange ex, HttpStatus status) {
        ex.getResponse().setStatusCode(status);
        return ex.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
