package com.cydmodulares.platform.ai;

import com.cydmodulares.platform.ai.llm.LlmClient;
import com.cydmodulares.platform.ai.repository.AiQueryLogRepository;
import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.pos.categoria.model.Categoria;
import com.cydmodulares.platform.pos.categoria.repository.CategoriaRepository;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import com.cydmodulares.platform.users.model.Perfil;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResumenEjecutivoControllerTest {

    private static final String RESUMEN =
            "Resumen ejecutivo del período: total facturado 1.487.500 COP. "
                    + "Informe de solo lectura: no se modificaron ventas, inventario ni correos.";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired ProductoRepository productoRepository;
    @Autowired ClienteRepository clienteRepository;
    @Autowired VentaRepository ventaRepository;
    @Autowired AiQueryLogRepository aiQueryLogRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @MockBean LlmClient llmClient;

    @BeforeEach
    void setUp() {
        limpiar();

        Usuario admin = usuarioRepository.save(usuario("admin", Perfil.ADMINISTRADOR));
        usuarioRepository.save(usuario("vendedor", Perfil.VENDEDOR));
        sembrarVenta(admin);
    }

    @AfterEach
    void tearDown() {
        limpiar();
    }

    private void limpiar() {
        aiQueryLogRepository.deleteAll();
        ventaRepository.deleteAll();
        productoRepository.deleteAll();
        categoriaRepository.deleteAll();
        clienteRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void administradorGeneraResumenConDatosReales() throws Exception {
        when(llmClient.configurado()).thenReturn(true);
        when(llmClient.proveedor()).thenReturn("openai");
        when(llmClient.completar(anyString(), anyString()))
                .thenReturn("KPIs consolidados", "Análisis financiero", RESUMEN);

        mockMvc.perform(post("/api/agente/resumen-ejecutivo")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"desde\":\"2026-11-01\",\"hasta\":\"2026-11-30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value("2026-11-01 a 2026-11-30"))
                .andExpect(jsonPath("$.resumen").value(RESUMEN))
                .andExpect(jsonPath("$.proveedor").value("openai"));

        assertThat(aiQueryLogRepository.count()).isEqualTo(1);
    }

    @Test
    void vendedorNoPuedeGenerarResumen() throws Exception {
        mockMvc.perform(post("/api/agente/resumen-ejecutivo")
                        .header("Authorization", bearer("vendedor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"desde\":\"2026-11-01\",\"hasta\":\"2026-11-30\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rangoInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/agente/resumen-ejecutivo")
                        .header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"desde\":\"2026-11-30\",\"hasta\":\"2026-11-01\"}"))
                .andExpect(status().isBadRequest());
    }

    private void sembrarVenta(Usuario admin) {
        Categoria categoria = new Categoria("Cocinas");
        categoriaRepository.save(categoria);

        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setCodigo("201");
        producto.setDescripcion("Cocina modular");
        producto.setStock(8);
        producto.setPrecioCompra(new BigDecimal("300000"));
        producto.setPrecioVenta(new BigDecimal("425000"));
        producto.setVentas(2);
        productoRepository.save(producto);

        Cliente cliente = new Cliente();
        cliente.setNombre("Cliente de prueba");
        cliente.setDocumento("DOC-1");
        cliente.setEmail("cliente@ejemplo.com");
        cliente.setTelefono("3000000000");
        cliente.setDireccion("Dirección de prueba");
        cliente.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        clienteRepository.save(cliente);

        Venta venta = new Venta();
        venta.setCodigo(10021L);
        venta.setCliente(cliente);
        venta.setVendedor(admin);
        venta.setMetodoPago("Efectivo");
        venta.setFecha(LocalDateTime.of(2026, 11, 10, 12, 0));
        venta.agregarDetalle(new DetalleVenta(producto, 2, new BigDecimal("425000")));
        venta.calcularTotales(new BigDecimal("19"));
        ventaRepository.save(venta);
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
