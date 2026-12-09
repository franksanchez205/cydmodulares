package com.cydmodulares.platform.auth;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.auth.reset.model.PasswordResetToken;
import com.cydmodulares.platform.auth.reset.repository.PasswordResetTokenRepository;
import com.cydmodulares.platform.users.model.Perfil;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordResetControllerTest {

    private static final String MENSAJE = "Si el correo está registrado, recibirás un enlace en unos minutos.";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired PasswordResetTokenRepository tokenRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        tokenRepository.deleteAll();
        usuarioRepository.deleteAll();
        usuario = usuarioRepository.save(usuario("recuperable", "recuperable@example.com", "Clave123*"));
    }

    @Test
    void solicitudConCorreoExistenteDevuelve202Generico() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"recuperable@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(MENSAJE));
    }

    @Test
    void solicitudConCorreoInexistenteDevuelveMismo202() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"desconocido@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(MENSAJE));
    }

    @Test
    void solicitudConCorreoInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"no-es-correo\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void confirmarActualizaPasswordYPermiteLogin() throws Exception {
        String token = "token-de-prueba-unico";
        sembrarToken(token, LocalDateTime.now().plusMinutes(30));

        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"password\":\"NuevaClave2026*\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("recuperable", "NuevaClave2026*"))))
                .andExpect(status().isOk());
    }

    @Test
    void tokenUsadoNoSePuedeReutilizar() throws Exception {
        String token = "token-ya-usado";
        PasswordResetToken registro = sembrarToken(token, LocalDateTime.now().plusMinutes(30));
        registro.setUsadoEn(LocalDateTime.now());
        tokenRepository.save(registro);

        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"password\":\"NuevaClave2026*\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "El enlace venció o ya fue usado. Solicita uno nuevo."));
    }

    @Test
    void tokenVencidoDevuelve400() throws Exception {
        String token = "token-vencido";
        sembrarToken(token, LocalDateTime.now().minusMinutes(1));

        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"password\":\"NuevaClave2026*\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passwordFueraDePoliticaDevuelve400() throws Exception {
        String token = "token-password-corta";
        sembrarToken(token, LocalDateTime.now().plusMinutes(30));

        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void limitePorCuentaNoEmiteNuevoToken() throws Exception {
        LocalDateTime ahora = LocalDateTime.now();
        for (int i = 0; i < 3; i++) {
            PasswordResetToken previo = new PasswordResetToken();
            previo.setUsuarioId(usuario.getId());
            previo.setTokenHash(hash("previo-" + i));
            previo.setCreadoEn(ahora.minusMinutes(i));
            previo.setExpiraEn(ahora.plusMinutes(30));
            tokenRepository.save(previo);
        }

        mockMvc.perform(post("/api/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"recuperable@example.com\"}"))
                .andExpect(status().isAccepted());

        org.junit.jupiter.api.Assertions.assertEquals(
                3, tokenRepository.countByUsuarioIdAndCreadoEnAfter(usuario.getId(), ahora.minusMinutes(15)));
    }

    private PasswordResetToken sembrarToken(String token, LocalDateTime expira) {
        PasswordResetToken registro = new PasswordResetToken();
        registro.setUsuarioId(usuario.getId());
        registro.setTokenHash(hash(token));
        registro.setCreadoEn(LocalDateTime.now());
        registro.setExpiraEn(expira);
        return tokenRepository.save(registro);
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private Usuario usuario(String username, String email, String password) {
        Usuario u = new Usuario();
        u.setUsuario(username);
        u.setNombre("Recuperable");
        u.setEmail(email);
        u.setPerfil(Perfil.VENDEDOR);
        u.setPassword(passwordEncoder.encode(password));
        u.setEstado(1);
        return u;
    }
}
