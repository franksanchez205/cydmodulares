package com.cydmodulares.platform.pos.cliente;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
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

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClienteControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired ClienteRepository clienteRepository;
    @Autowired VentaRepository ventaRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        ventaRepository.deleteAll();
        clienteRepository.deleteAll();
        usuarioRepository.deleteAll();
        usuarioRepository.save(usuario("admin", Perfil.ADMINISTRADOR));
        usuarioRepository.save(usuario("especial", Perfil.ESPECIAL));
        usuarioRepository.save(usuario("vendedor", Perfil.VENDEDOR));
    }

    @Test
    void vendedorCreaCliente() throws Exception {
        mockMvc.perform(post("/api/clientes")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clienteJson("1090", "cliente@example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Cliente de prueba"))
                .andExpect(jsonPath("$.compras").value(0));
    }

    @Test
    void documentoDuplicadoDevuelve409() throws Exception {
        clienteRepository.save(cliente("1090"));

        mockMvc.perform(post("/api/clientes")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clienteJson("1090", "otro@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void emailInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/clientes")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clienteJson("2001", "no-es-email")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fechaNacimientoFuturaDevuelve400() throws Exception {
        String body = """
                {
                  "nombre": "Futuro",
                  "documento": "3001",
                  "email": "futuro@example.com",
                  "telefono": "3000000000",
                  "direccion": "Calle 1",
                  "fechaNacimiento": "%s"
                }
                """.formatted(LocalDate.now().plusDays(1));

        mockMvc.perform(post("/api/clientes")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void especialNoPuedeListarClientes() throws Exception {
        mockMvc.perform(get("/api/clientes").header("Authorization", bearer("especial")))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorNoPuedeEliminarCliente() throws Exception {
        Cliente cliente = clienteRepository.save(cliente("4001"));

        mockMvc.perform(delete("/api/clientes/{id}", cliente.getId())
                        .header("Authorization", bearer("vendedor")))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorEliminaClienteSinVentas() throws Exception {
        Cliente cliente = clienteRepository.save(cliente("5001"));

        mockMvc.perform(delete("/api/clientes/{id}", cliente.getId())
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isNoContent());
    }

    @Test
    void listarFiltraPorNombre() throws Exception {
        clienteRepository.save(cliente("6001"));

        mockMvc.perform(get("/api/clientes").param("filtro", "prueba")
                        .header("Authorization", bearer("vendedor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String clienteJson(String documento, String email) {
        return """
                {
                  "nombre": "Cliente de prueba",
                  "documento": "%s",
                  "email": "%s",
                  "telefono": "3000000000",
                  "direccion": "Calle 1 # 2-3",
                  "fechaNacimiento": "1990-05-10"
                }
                """.formatted(documento, email);
    }

    private Cliente cliente(String documento) {
        Cliente cliente = new Cliente();
        cliente.setNombre("Cliente de prueba");
        cliente.setDocumento(documento);
        cliente.setEmail("cliente" + documento + "@example.com");
        cliente.setTelefono("3000000000");
        cliente.setDireccion("Calle 1 # 2-3");
        cliente.setFechaNacimiento(LocalDate.of(1990, 5, 10));
        return cliente;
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
