package com.cydmodulares.platform.shared.config;

import com.cydmodulares.platform.users.model.Perfil;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Configuration
public class AdminBootstrap {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    @Bean
    @ConditionalOnProperty(name = "app.bootstrap.admin.enabled", havingValue = "true")
    CommandLineRunner bootstrapAdmin(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin.usuario:admin}") String username,
            @Value("${app.bootstrap.admin.password:}") String password,
            @Value("${app.bootstrap.admin.nombre:Administrador}") String nombre,
            @Value("${app.bootstrap.admin.email:}") String email
    ) {
        return args -> {
            if (password == null || password.isBlank()) {
                log.warn("Bootstrap admin habilitado pero sin password; se omite creación");
                return;
            }
            if (usuarioRepository.existsByUsuario(username)) {
                return;
            }
            Usuario admin = new Usuario();
            admin.setNombre(nombre);
            admin.setUsuario(username);
            admin.setEmail(email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT));
            admin.setPassword(passwordEncoder.encode(password));
            admin.setPerfil(Perfil.ADMINISTRADOR);
            admin.setEstado(1);
            usuarioRepository.save(admin);
            log.info("Usuario administrador bootstrap creado: {}", username);
        };
    }
}
