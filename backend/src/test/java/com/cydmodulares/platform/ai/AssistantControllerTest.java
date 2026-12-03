package com.cydmodulares.platform.ai;

import com.cydmodulares.platform.ai.chat.dto.ChatRequest;
import com.cydmodulares.platform.auth.dto.LoginRequest;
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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssistantControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        usuarioRepository.deleteAll();
        usuarioRepository.save(usuario("admin", Perfil.ADMINISTRADOR));
        usuarioRepository.save(usuario("vendedor", Perfil.VENDEDOR));
    }

    @Test
    void respondeSobreElProyectoConCitas() throws Exception {
        String respuesta = mockMvc.perform(post("/api/agente/chat")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ChatRequest("¿Cómo funciona el punto de venta?", List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("venta")))
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.citations.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andReturn().getResponse().getContentAsString();

        JsonNode json = objectMapper.readTree(respuesta);
        org.assertj.core.api.Assertions.assertThat(json.get("provider").asText()).isEqualTo("local-rag");
    }

    @Test
    void guardrailBloqueaTemasMigratorios() throws Exception {
        mockMvc.perform(post("/api/agente/chat")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ChatRequest("¿Cómo hago un trámite migratorio?", List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("guardrail"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("No respondo sobre trámites migratorios")))
                .andExpect(jsonPath("$.citations.length()").value(0));
    }

    @Test
    void sinEvidenciaNoInventaRespuesta() throws Exception {
        mockMvc.perform(post("/api/agente/chat")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ChatRequest("¿Cuál es el clima en Marte?", List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("No encontré evidencia suficiente")))
                .andExpect(jsonPath("$.grounded").value(false));
    }

    @Test
    void requestInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/agente/chat")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void historialSoloParaAdministrador() throws Exception {
        mockMvc.perform(get("/api/agente/logs")
                        .header("Authorization", bearer("vendedor")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/agente/logs")
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isOk());
    }

    @Test
    void healthEsPublico() throws Exception {
        mockMvc.perform(get("/api/agente/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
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
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(response).get("token").asText();
    }
}
