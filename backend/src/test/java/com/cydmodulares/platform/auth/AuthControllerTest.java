package com.cydmodulares.platform.auth;

import com.cydmodulares.platform.auth.dto.LoginRequest;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        usuarioRepository.deleteAll();
        usuarioRepository.save(usuario("admin", "Admin", Perfil.ADMINISTRADOR, "Admin123*"));
        usuarioRepository.save(usuario("vendedor", "Vendedor", Perfil.VENDEDOR, "Vendedor123*"));
        usuarioRepository.save(usuario("inactivo", "Inactivo", Perfil.VENDEDOR, "Inactivo123*", 0));
    }

    @Test
    void loginValidoDevuelveToken() throws Exception {
        var request = new LoginRequest("admin", "Admin123*");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.perfil").value("ADMINISTRADOR"));
    }

    @Test
    void loginConJsonMalformadoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cuerpo de la solicitud inválido"));
    }

    @Test
    void loginCredencialesInvalidasDevuelve401() throws Exception {
        var request = new LoginRequest("admin", "wrong");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginUsuarioInactivoDevuelve401() throws Exception {
        var request = new LoginRequest("inactivo", "Inactivo123*");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rutaProtegidaSinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    private Usuario usuario(String username, String nombre, Perfil perfil, String password) {
        return usuario(username, nombre, perfil, password, 1);
    }

    private Usuario usuario(String username, String nombre, Perfil perfil, String password, int estado) {
        Usuario usuario = new Usuario();
        usuario.setUsuario(username);
        usuario.setNombre(nombre);
        usuario.setPerfil(perfil);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setEstado(estado);
        return usuario;
    }
}
