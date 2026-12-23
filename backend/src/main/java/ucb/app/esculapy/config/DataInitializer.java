package ucb.app.esculapy.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ucb.app.esculapy.model.Usuario;
import ucb.app.esculapy.repository.RoleRepository;
import ucb.app.esculapy.repository.UsuarioRepository;

import java.nio.charset.StandardCharsets;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    private final RoleRepository roles;
    private final UsuarioRepository users;
    private final PasswordEncoder encoder;

    @Value("${ADMIN_EMAIL:}")
    private String email;
    @Value("${ADMIN_PASSWORD:}")
    private String password;
    @Value("${jwt.secret}")
    private String key;
    @Value("${pagamento.webhook.secret}")
    private String webhook;

    @Override
    @Transactional
    public void run(String... args) {
        if (key.isBlank() || key.length() < 32 || webhook.isBlank() || webhook.length() < 32 || key.equals(webhook)) {
            throw new IllegalStateException("Set independent JWT_SECRET and WEBHOOK_SECRET (32+ characters)");
        }
        if (users.count() != 0) {
            return;
        }
        if (!email.contains("@") || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("First start requires ADMIN_EMAIL and ADMIN_PASSWORD (12+ characters, up to 72 bytes)");
        }
        Usuario admin = new Usuario(email, encoder.encode(password));
        admin.setRoles(Set.of(roles.findByNome("ROLE_ADMIN").orElseThrow()));
        users.save(admin);
    }
}
