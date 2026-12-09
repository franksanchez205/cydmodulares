package com.cydmodulares.platform.pos.producto;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.pos.categoria.model.Categoria;
import com.cydmodulares.platform.pos.categoria.repository.CategoriaRepository;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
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
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductoControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired ProductoRepository productoRepository;
    @Autowired VentaRepository ventaRepository;
    @Autowired ClienteRepository clienteRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private Categoria categoria;

    @BeforeEach
    void setUp() {
        ventaRepository.deleteAll();
        productoRepository.deleteAll();
        clienteRepository.deleteAll();
        categoriaRepository.deleteAll();
        usuarioRepository.deleteAll();
        usuarioRepository.save(usuario("admin", Perfil.ADMINISTRADOR));
        usuarioRepository.save(usuario("especial", Perfil.ESPECIAL));
        usuarioRepository.save(usuario("vendedor", Perfil.VENDEDOR));
        categoria = categoriaRepository.save(new Categoria("Salas"));
    }

    @Test
    void autogeneraCodigoSecuencialPorCategoria() throws Exception {
        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson(null, "Sofá modular", "100000", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(categoria.getId() + "01"));

        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson(null, "Mesa de centro", "50000", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(categoria.getId() + "02"));
    }

    @Test
    void aplicaMargenDefaultDelCuarentaPorCiento() throws Exception {
        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson(null, "Silla", "100000", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioVenta").value(140000.00))
                .andExpect(jsonPath("$.margen").value(40.00));
    }

    @Test
    void respetaPrecioVentaExplicito() throws Exception {
        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson(null, "Silla premium", "100000", "180000")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioVenta").value(180000.00));
    }

    @Test
    void codigoManualDuplicadoDevuelve409() throws Exception {
        productoRepository.save(producto("XYZ01"));

        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("XYZ01", "Duplicado", "10000", null)))
                .andExpect(status().isConflict());
    }

    @Test
    void normalizaCodigoYDetectaDuplicadoSinDistinguirMayusculas() throws Exception {
        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("abc-01", "Normalizado", "10000", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value("ABC-01"));

        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("Abc-01", "Duplicado", "10000", null)))
                .andExpect(status().isConflict());
    }

    @Test
    void vendedorNoPuedeCrearProducto() throws Exception {
        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson(null, "Sin permiso", "10000", null)))
                .andExpect(status().isForbidden());
    }

    @Test
    void stockNegativoDevuelve400() throws Exception {
        String body = """
                {"categoriaId":%d,"descripcion":"Inválido","stock":-1,"precioCompra":1000}
                """.formatted(categoria.getId());

        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void categoriaInexistenteDevuelve404() throws Exception {
        String body = """
                {"categoriaId":999999,"descripcion":"Huérfano","stock":1,"precioCompra":1000}
                """;

        mockMvc.perform(post("/api/productos")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void noSePuedeEliminarProductoConVentas() throws Exception {
        Producto producto = producto("VENDIDO01");
        producto.setVentas(5);
        productoRepository.save(producto);

        mockMvc.perform(delete("/api/productos/{id}", producto.getId())
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isConflict());
    }

    @Test
    void noSePuedeEliminarProductoConDetalleAunqueVentasSeaCero() throws Exception {
        Producto producto = productoRepository.save(producto("ANULADO01"));
        Cliente cliente = clienteRepository.save(cliente());
        Usuario vendedor = usuarioRepository.findByUsuario("admin").orElseThrow();

        Venta venta = new Venta();
        venta.setCodigo(90001L);
        venta.setCliente(cliente);
        venta.setVendedor(vendedor);
        venta.setMetodoPago("Efectivo");
        venta.setEstado(EstadoVenta.ANULADA);
        venta.agregarDetalle(new DetalleVenta(producto, 1, new BigDecimal("14000.00")));
        venta.calcularTotales(new BigDecimal("19"));
        ventaRepository.save(venta);

        mockMvc.perform(delete("/api/productos/{id}", producto.getId())
                        .header("Authorization", bearer("admin")))
                .andExpect(status().isConflict());
    }

    private String productoJson(String codigo, String descripcion, String precioCompra, String precioVenta) {
        return """
                {
                  "categoriaId": %d,
                  "codigo": %s,
                  "descripcion": "%s",
                  "stock": 10,
                  "precioCompra": %s,
                  "precioVenta": %s
                }
                """.formatted(
                categoria.getId(),
                codigo == null ? "null" : "\"" + codigo + "\"",
                descripcion,
                precioCompra,
                precioVenta == null ? "null" : precioVenta
        );
    }

    private Producto producto(String codigo) {
        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setCodigo(codigo);
        producto.setDescripcion("Producto de prueba");
        producto.setStock(10);
        producto.setPrecioCompra(new BigDecimal("10000.00"));
        producto.setPrecioVenta(new BigDecimal("14000.00"));
        return producto;
    }

    private Cliente cliente() {
        Cliente cliente = new Cliente();
        cliente.setNombre("Cliente Prueba");
        cliente.setDocumento("900000001");
        cliente.setEmail("cliente@example.com");
        cliente.setTelefono("3001234567");
        cliente.setDireccion("Calle 1");
        cliente.setFechaNacimiento(LocalDate.of(1990, 1, 1));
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
