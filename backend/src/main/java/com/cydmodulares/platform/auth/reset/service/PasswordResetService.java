package com.cydmodulares.platform.auth.reset.service;

import com.cydmodulares.platform.auth.reset.model.PasswordResetToken;
import com.cydmodulares.platform.auth.reset.repository.PasswordResetTokenRepository;
import com.cydmodulares.platform.email.dto.EmailRequest;
import com.cydmodulares.platform.email.service.EmailService;
import com.cydmodulares.platform.shared.error.BadRequestException;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;
    private static final String MENSAJE_INVALIDO = "El enlace venció o ya fue usado. Solicita uno nuevo.";

    private final UsuarioRepository usuarioRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final int ttlMinutos;
    private final String linkBaseUrl;
    private final int maxPorCuenta;
    private final int ventanaMinutos;

    public PasswordResetService(
            UsuarioRepository usuarioRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            @Value("${app.reset.token-ttl-minutes:30}") int ttlMinutos,
            @Value("${app.reset.link-base-url:http://localhost:4200}") String linkBaseUrl,
            @Value("${app.reset.rate-max-por-cuenta:3}") int maxPorCuenta,
            @Value("${app.reset.rate-ventana-minutos:15}") int ventanaMinutos
    ) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.ttlMinutos = Math.max(1, ttlMinutos);
        this.linkBaseUrl = linkBaseUrl.replaceAll("/+$", "");
        this.maxPorCuenta = Math.max(1, maxPorCuenta);
        this.ventanaMinutos = Math.max(1, ventanaMinutos);
    }

    @Transactional
    public void solicitar(String email, String ip) {
        String normalizado = email.trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarioRepository
                .findFirstByEmailIgnoreCaseAndEstado(normalizado, 1)
                .orElse(null);
        if (usuario == null) {
            return;
        }

        LocalDateTime ahora = LocalDateTime.now();
        long recientes = tokenRepository.countByUsuarioIdAndCreadoEnAfter(
                usuario.getId(), ahora.minusMinutes(ventanaMinutos));
        if (recientes >= maxPorCuenta) {
            return;
        }

        tokenRepository.marcarUsados(usuario.getId(), ahora);
        String token = generarToken();
        PasswordResetToken registro = new PasswordResetToken();
        registro.setUsuarioId(usuario.getId());
        registro.setTokenHash(hash(token));
        registro.setCreadoEn(ahora);
        registro.setExpiraEn(ahora.plusMinutes(ttlMinutos));
        registro.setSolicitadoIp(ip == null || ip.isBlank() ? null : recortar(ip, 45));
        tokenRepository.save(registro);

        String enlace = linkBaseUrl + "/restablecer?token=" + token;
        CompletableFuture.runAsync(() -> enviarEnlace(usuario, enlace));
    }

    @Transactional
    public void confirmar(String token, String password) {
        PasswordResetToken registro = tokenRepository.findByTokenHash(hash(token))
                .orElseThrow(() -> new BadRequestException(MENSAJE_INVALIDO));

        LocalDateTime ahora = LocalDateTime.now();
        if (registro.getUsadoEn() != null || registro.getExpiraEn().isBefore(ahora)) {
            throw new BadRequestException(MENSAJE_INVALIDO);
        }

        Usuario usuario = usuarioRepository.findById(registro.getUsuarioId())
                .orElseThrow(() -> new BadRequestException(MENSAJE_INVALIDO));
        if (usuario.getEstado() == null || usuario.getEstado() != 1) {
            throw new BadRequestException(MENSAJE_INVALIDO);
        }

        usuario.setPassword(passwordEncoder.encode(password));
        usuarioRepository.save(usuario);
        tokenRepository.marcarUsados(usuario.getId(), ahora);
    }

    private void enviarEnlace(Usuario usuario, String enlace) {
        String html = """
                <p>Recibimos una solicitud para restablecer tu contraseña.</p>
                <p>Abre este enlace dentro de los próximos %d minutos:</p>
                <p><a href="%s">Restablecer contraseña</a></p>
                <p>Si no solicitaste este cambio, ignora este mensaje.</p>
                """.formatted(ttlMinutos, enlace);
        try {
            emailService.enviar(
                    new EmailRequest(
                            usuario.getEmail(),
                            usuario.getNombre(),
                            "Restablece tu contraseña de CYD Modulares",
                            html),
                    "recuperacion");
        } catch (RuntimeException ex) {
            log.warn("No se pudo enviar el correo de recuperación: {}", ex.getMessage());
        }
    }

    private String generarToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }

    private String recortar(String valor, int maximo) {
        return valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }
}
