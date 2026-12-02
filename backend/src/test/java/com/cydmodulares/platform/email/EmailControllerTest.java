package com.cydmodulares.platform.email;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.email.model.EmailLog;
import com.cydmodulares.platform.email.repository.EmailLogRepository;
import com.cydmodulares.platform.email.service.EmailSender;
import com.cydmodulares.platform.shared.error.EmailProviderException;
import com.cydmodulares.platform.users.model.Perfil;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired EmailLogRepository emailLogRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @MockBean EmailSender emailSender;

    @BeforeEach
    void setUp() {
        emailLogRepository.deleteAll();
        usuarioRepository.deleteAll();

        usuarioRepository.save(usuario("admin", Perfil.ADMINISTRADOR));
        usuarioRepository.save(usuario("especial", Perfil.ESPECIAL));
        usuarioRepository.save(usuario("vendedor", Perfil.VENDEDOR));
    }

    @Test
    void especialPuedeEnviarYSeRegistraAuditoria() throws Exception {
        when(emailSender.enviar(any())).thenReturn("msg-123");

        mockMvc.perform(post("/api/emails")
                        .header("Authorization", bearer("especial"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson("destino@example.com", "<p>Hola <strong>mundo</strong></p>")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        List<EmailLog> logs = emailLogRepository.findAll();
        assertThat(logs).hasSize(1);
        EmailLog log = logs.get(0);
        assertThat(log.getEstado().name()).isEqualTo("ENVIADO");
        assertThat(log.getProveedorId()).isEqualTo("msg-123");
        assertThat(log.getCreadoPor()).isEqualTo("especial");
        assertThat(log.getDestinatario()).isEqualTo("destino@example.com");
    }

    @Test
    void correoInvalidoDevuelve400SinPersistir() throws Exception {
        mockMvc.perform(post("/api/emails")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson("no-es-correo", "<p>Hola</p>")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        assertThat(emailLogRepository.count()).isZero();
    }

    @Test
    void falloDelProveedorDevuelve502YPersisteFallo() throws Exception {
        when(emailSender.enviar(any()))
                .thenThrow(new EmailProviderException("SendGrid rechazó el envío (HTTP 401)"));

        mockMvc.perform(post("/api/emails")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson("destino@example.com", "Hola")))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("SendGrid rechazó el envío (HTTP 401)"));

        List<EmailLog> logs = emailLogRepository.findAll();
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getEstado().name()).isEqualTo("FALLIDO");
        assertThat(logs.get(0).getError()).contains("HTTP 401");
    }

    @Test
    void vendedorNoPuedeEnviarCorreo() throws Exception {
        mockMvc.perform(post("/api/emails")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson("destino@example.com", "Hola")))
                .andExpect(status().isForbidden());
    }

    @Test
    void historialListaLosEnviosDelUsuario() throws Exception {
        when(emailSender.enviar(any())).thenReturn("msg-456");

        mockMvc.perform(post("/api/emails")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emailJson("destino@example.com", "Hola")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/emails/logs")
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].to").value("destino@example.com"))
                .andExpect(jsonPath("$[0].status").value("ENVIADO"))
                .andExpect(jsonPath("$[0].createdBy").value("admin"));
    }

    @Test
    void vendedorNoPuedeVerHistorial() throws Exception {
        mockMvc.perform(get("/api/emails/logs")
                        .header("Authorization", bearer("vendedor")))
                .andExpect(status().isForbidden());
    }

    @Test
    void healthEsPublicoYRespondeOk() throws Exception {
        mockMvc.perform(get("/api/emails/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    private String emailJson(String to, String message) {
        return """
                {
                  "to": "%s",
                  "toName": "Destino",
                  "subject": "Asunto de prueba",
                  "message": "%s"
                }
                """.formatted(to, message.replace("\"", "\\\""));
    }

    private Usuario usuario(String username, Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setUsuario(username);
        usuario.setNombre(username);
        usuario.setPerfil(perfil);
        usuario.setPassword(passwordEncoder.encode("Password123*"));
        usuario.setEstado(1);
        return usuario;
    }

    private String bearer(String username) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(username, "Password123*"))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return "Bearer " + json.get("token").asText();
    }
}
