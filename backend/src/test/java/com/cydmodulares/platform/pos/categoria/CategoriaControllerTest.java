package com.cydmodulares.platform.pos.categoria;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.pos.categoria.model.Categoria;
import com.cydmodulares.platform.pos.categoria.repository.CategoriaRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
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

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoriaControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired ProductoRepository productoRepository;
    @Autowired VentaRepository ventaRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        ventaRepository.deleteAll();
        productoRepository.deleteAll();
        categoriaRepository.deleteAll();
        usuarioRepository.deleteAll();
        usuarioRepository.save(usuario("admin", Perfil.ADMINISTRADOR));
        usuarioRepository.save(usuario("especial", Perfil.ESPECIAL));
        usuarioRepository.save(usuario("vendedor", Perfil.VENDEDOR));
    }

    @Test
    void administradorCreaCategoria() throws Exception {
        mockMvc.perform(post("/api/categorias")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Muebles de sala\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Muebles de sala"))
                .andExpect(jsonPath("$.productos").value(0));
    }

    @Test
    void nombreDuplicadoDevuelve409() throws Exception {
        categoriaRepository.save(new Categoria("Closets"));

        mockMvc.perform(post("/api/categorias")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"closets\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void vendedorNoPuedeCrearCategoria() throws Exception {
        mockMvc.perform(post("/api/categorias")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Cocinas\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void especialPuedeCrearCategoria() throws Exception {
        mockMvc.perform(post("/api/categorias")
                        .header("Authorization", bearer("especial"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Cocinas\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void listarCategoriasEsVisibleParaVendedor() throws Exception {
        categoriaRepository.save(new Categoria("Oficina"));

        mockMvc.perform(get("/api/categorias").header("Authorization", bearer("vendedor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Oficina"));
    }

    @Test
    void noSePuedeEliminarCategoriaConProductos() throws Exception {
        Categoria categoria = categoriaRepository.save(new Categoria("Comedores"));
        productoRepository.save(producto(categoria));

        mockMvc.perform(delete("/api/categorias/{id}", categoria.getId())
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("No se puede eliminar una categoría con productos"));
    }

    @Test
    void eliminarCategoriaVaciaDevuelve204() throws Exception {
        Categoria categoria = categoriaRepository.save(new Categoria("Temporal"));

        mockMvc.perform(delete("/api/categorias/{id}", categoria.getId())
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isNoContent());
    }

    @Test
    void especialNoPuedeEliminarCategoria() throws Exception {
        Categoria categoria = categoriaRepository.save(new Categoria("Protegida"));

        mockMvc.perform(delete("/api/categorias/{id}", categoria.getId())
                        .header("Authorization", bearer("especial")))
                .andExpect(status().isForbidden());
    }

    private Producto producto(Categoria categoria) {
        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setCodigo(categoria.getId() + "01");
        producto.setDescripcion("Mesa de prueba");
        producto.setStock(10);
        producto.setPrecioCompra(new BigDecimal("100000.00"));
        producto.setPrecioVenta(new BigDecimal("140000.00"));
        return producto;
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
