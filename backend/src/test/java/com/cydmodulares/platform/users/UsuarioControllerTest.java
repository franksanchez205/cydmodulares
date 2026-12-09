package com.cydmodulares.platform.users;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UsuarioControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired VentaRepository ventaRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private Long vendedorId;

    @BeforeEach
    void setUp() {
        ventaRepository.deleteAll();
        usuarioRepository.deleteAll();
        usuarioRepository.save(usuario("admin", "Admin", Perfil.ADMINISTRADOR, "Admin123*"));
        vendedorId = usuarioRepository.save(usuario("vendedor", "Vendedor", Perfil.VENDEDOR, "Vendedor123*")).getId();
        usuarioRepository.save(usuario("especial", "Especial", Perfil.ESPECIAL, "Especial123*"));
    }

    @Test
    void administradorListaUsuarios() throws Exception {
        mockMvc.perform(get("/api/usuarios").header("Authorization", bearer("admin", "Admin123*")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void vendedorNoPuedeListarUsuarios() throws Exception {
        mockMvc.perform(get("/api/usuarios").header("Authorization", bearer("vendedor", "Vendedor123*")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void sinTokenDevuelve401ConApiError() throws Exception {
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/usuarios"));
    }

    @Test
    void administradorCreaUsuario() throws Exception {
        String body = """
                {"nombre":"Nuevo","usuario":"nuevo","email":"nuevo@example.com","password":"Nuevo123*","perfil":"VENDEDOR"}
                """;

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", bearer("admin", "Admin123*"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario").value("nuevo"))
                .andExpect(jsonPath("$.estado").value(1))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void usuarioDuplicadoDevuelve409() throws Exception {
        String body = """
                {"nombre":"Otro","usuario":"vendedor","email":"otro@example.com","password":"Otro1234*","perfil":"VENDEDOR"}
                """;

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", bearer("admin", "Admin123*"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void passwordCortaDevuelve400() throws Exception {
        String body = """
                {"nombre":"Corto","usuario":"corto","email":"corto@example.com","password":"123","perfil":"VENDEDOR"}
                """;

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", bearer("admin", "Admin123*"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void administradorDesactivaUsuario() throws Exception {
        mockMvc.perform(patch("/api/usuarios/{id}/estado", vendedorId)
                        .header("Authorization", bearer("admin", "Admin123*"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value(0));
    }

    @Test
    void administradorNoPuedeDesactivarSuPropiaCuenta() throws Exception {
        Long adminId = usuarioRepository.findByUsuario("admin").orElseThrow().getId();

        mockMvc.perform(patch("/api/usuarios/{id}/estado", adminId)
                        .header("Authorization", bearer("admin", "Admin123*"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":0}"))
                .andExpect(status().isConflict());
    }

    @Test
    void eliminarAplicaBajaLogica() throws Exception {
        mockMvc.perform(delete("/api/usuarios/{id}", vendedorId)
                        .header("Authorization", bearer("admin", "Admin123*")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/usuarios/{id}", vendedorId)
                        .header("Authorization", bearer("admin", "Admin123*")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value(0));
    }

    private String bearer(String username, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return "Bearer " + json.get("token").asText();
    }

    private Usuario usuario(String username, String nombre, Perfil perfil, String password) {
        Usuario usuario = new Usuario();
        usuario.setUsuario(username);
        usuario.setNombre(nombre);
        usuario.setPerfil(perfil);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setEstado(1);
        return usuario;
    }
}
