package com.cydmodulares.platform.pos.venta;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.pos.categoria.model.Categoria;
import com.cydmodulares.platform.pos.categoria.repository.CategoriaRepository;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.Venta;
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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VentaControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired ProductoRepository productoRepository;
    @Autowired ClienteRepository clienteRepository;
    @Autowired VentaRepository ventaRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private Producto producto;
    private Cliente cliente;

    @BeforeEach
    void setUp() {
        ventaRepository.deleteAll();
        productoRepository.deleteAll();
        categoriaRepository.deleteAll();
        clienteRepository.deleteAll();
        usuarioRepository.deleteAll();

        usuarioRepository.save(usuario("admin", Perfil.ADMINISTRADOR));
        usuarioRepository.save(usuario("especial", Perfil.ESPECIAL));
        usuarioRepository.save(usuario("vendedor", Perfil.VENDEDOR));

        Categoria categoria = categoriaRepository.save(new Categoria("Salas"));
        producto = new Producto();
        producto.setCategoria(categoria);
        producto.setCodigo(categoria.getId() + "01");
        producto.setDescripcion("Sofá modular");
        producto.setStock(10);
        producto.setPrecioCompra(new BigDecimal("100000.00"));
        producto.setPrecioVenta(new BigDecimal("140000.00"));
        producto = productoRepository.save(producto);

        cliente = new Cliente();
        cliente.setNombre("Cliente de prueba");
        cliente.setDocumento("1090");
        cliente.setEmail("cliente@example.com");
        cliente.setTelefono("3000000000");
        cliente.setDireccion("Calle 1");
        cliente.setFechaNacimiento(LocalDate.of(1990, 5, 10));
        cliente = clienteRepository.save(cliente);
    }

    @Test
    void crearVentaCalculaTotalesYDescuentaStock() throws Exception {
        mockMvc.perform(post("/api/ventas")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ventaJson(2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(10001))
                .andExpect(jsonPath("$.neto").value(280000.00))
                .andExpect(jsonPath("$.impuesto").value(53200.00))
                .andExpect(jsonPath("$.total").value(333200.00))
                .andExpect(jsonPath("$.estado").value("CONFIRMADA"))
                .andExpect(jsonPath("$.vendedor").value("vendedor"));

        Producto actualizado = productoRepository.findById(producto.getId()).orElseThrow();
        assertThat(actualizado.getStock()).isEqualTo(8);
        assertThat(actualizado.getVentas()).isEqualTo(2);

        Cliente actualizadoCliente = clienteRepository.findById(cliente.getId()).orElseThrow();
        assertThat(actualizadoCliente.getCompras()).isEqualTo(2);
        assertThat(actualizadoCliente.getUltimaCompra()).isNotNull();
    }

    @Test
    void segundaVentaUsaCodigoIncremental() throws Exception {
        mockMvc.perform(post("/api/ventas")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ventaJson(1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/ventas")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ventaJson(1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(10002));
    }

    @Test
    void stockInsuficienteDevuelve400() throws Exception {
        mockMvc.perform(post("/api/ventas")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ventaJson(11)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Stock insuficiente")));
    }

    @Test
    void especialNoPuedeListarVentas() throws Exception {
        mockMvc.perform(get("/api/ventas").header("Authorization", bearer("especial")))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorNoPuedeAnularVenta() throws Exception {
        Long id = crearVenta("vendedor", 1);

        mockMvc.perform(post("/api/ventas/{id}/anular", id)
                        .header("Authorization", bearer("vendedor")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anularVentaRevierteStockYCompras() throws Exception {
        Long id = crearVenta("vendedor", 3);

        mockMvc.perform(post("/api/ventas/{id}/anular", id)
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));

        Producto actualizado = productoRepository.findById(producto.getId()).orElseThrow();
        assertThat(actualizado.getStock()).isEqualTo(10);
        assertThat(actualizado.getVentas()).isZero();

        Cliente actualizadoCliente = clienteRepository.findById(cliente.getId()).orElseThrow();
        assertThat(actualizadoCliente.getCompras()).isZero();
    }

    @Test
    void anularDosVecesDevuelve409() throws Exception {
        Long id = crearVenta("vendedor", 1);

        mockMvc.perform(post("/api/ventas/{id}/anular", id)
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/ventas/{id}/anular", id)
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isConflict());
    }

    @Test
    void editarVentaRevierteYAplicaNuevoImpacto() throws Exception {
        Long id = crearVenta("vendedor", 2);

        mockMvc.perform(put("/api/ventas/{id}", id)
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ventaJson(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.neto").value(700000.00))
                .andExpect(jsonPath("$.detalles[0].cantidad").value(5));

        Producto actualizado = productoRepository.findById(producto.getId()).orElseThrow();
        assertThat(actualizado.getStock()).isEqualTo(5);
        assertThat(actualizado.getVentas()).isEqualTo(5);

        Cliente actualizadoCliente = clienteRepository.findById(cliente.getId()).orElseThrow();
        assertThat(actualizadoCliente.getCompras()).isEqualTo(5);
    }

    @Test
    void editarVentaAnuladaDevuelve409() throws Exception {
        Long id = crearVenta("vendedor", 1);

        mockMvc.perform(post("/api/ventas/{id}/anular", id)
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/ventas/{id}", id)
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ventaJson(1)))
                .andExpect(status().isConflict());
    }

    @Test
    void facturaDevuelvePdfConNumeracion() throws Exception {
        Long id = crearVenta("vendedor", 2);

        byte[] pdf = mockMvc.perform(get("/api/ventas/{id}/factura", id)
                        .header("Authorization", bearer("vendedor")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"factura-10001.pdf\""))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertThat(new String(pdf, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        assertThat(pdf.length).isGreaterThan(200);
    }

    @Test
    void especialNoPuedeDescargarFactura() throws Exception {
        Long id = crearVenta("vendedor", 1);

        mockMvc.perform(get("/api/ventas/{id}/factura", id)
                        .header("Authorization", bearer("especial")))
                .andExpect(status().isForbidden());
    }

    @Test
    void facturaInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/ventas/{id}/factura", 9999)
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isNotFound());
    }

    private Long crearVenta(String username, int cantidad) throws Exception {
        String response = mockMvc.perform(post("/api/ventas")
                        .header("Authorization", bearer(username))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ventaJson(cantidad)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Venta venta = ventaRepository.findTopByOrderByCodigoDesc().orElseThrow();
        return venta.getId();
    }

    private String ventaJson(int cantidad) {
        return """
                {
                  "clienteId": %d,
                  "metodoPago": "Efectivo",
                  "items": [ { "productoId": %d, "cantidad": %d } ]
                }
                """.formatted(cliente.getId(), producto.getId(), cantidad);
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
