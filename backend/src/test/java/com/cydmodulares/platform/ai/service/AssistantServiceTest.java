package com.cydmodulares.platform.ai.service;

import com.cydmodulares.platform.ai.chat.dto.ChatRequest;
import com.cydmodulares.platform.ai.chat.dto.ChatResponse;
import com.cydmodulares.platform.ai.llm.LlmClient;
import com.cydmodulares.platform.ai.model.AiQueryLog;
import com.cydmodulares.platform.ai.rag.DocumentChunk;
import com.cydmodulares.platform.ai.rag.InMemoryVectorStore;
import com.cydmodulares.platform.ai.repository.AiQueryLogRepository;
import com.cydmodulares.platform.ai.web.WebResult;
import com.cydmodulares.platform.ai.web.WebSearchClient;
import com.cydmodulares.platform.ai.web.WebSearchIntent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistantServiceTest {

    @Mock InMemoryVectorStore vectorStore;
    @Mock LlmClient llmClient;
    @Mock AiQueryLogRepository logRepository;
    @Mock DomainGuard domainGuard;
    @Mock OperationalContextService operationalContext;
    @Mock WebSearchClient webSearchClient;
    final WebSearchIntent webSearchIntent = new WebSearchIntent();

    AssistantService service;

    @BeforeEach
    void setUp() {
        service = new AssistantService(
                vectorStore, llmClient, logRepository, domainGuard, operationalContext,
                webSearchClient, webSearchIntent);
        when(logRepository.save(any(AiQueryLog.class))).thenAnswer(inv -> {
            AiQueryLog l = inv.getArgument(0);
            ReflectionTestUtils.setField(l, "id", 1L);
            return l;
        });
        lenient().when(operationalContext.informe(anyString(), anyString()))
                .thenReturn(new OperationalContextService.InformeNegocio(false, ""));
    }

    @Test
    void respondeConLlmCuandoHayContexto() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of(
                new InMemoryVectorStore.ResultadoBusqueda(new DocumentChunk("README.md", "POS", "texto pos"), 0.9)));
        when(llmClient.configurado()).thenReturn(true);
        when(llmClient.proveedor()).thenReturn("openai");
        when(llmClient.completar(anyString(), anyString())).thenReturn("Respuesta [1]");

        ChatResponse r = service.responder(new ChatRequest("como funciona pos", List.of()),
                new TestingAuthenticationToken("u", "p", "ROLE_ADMINISTRADOR"));

        assertThat(r.answer()).contains("Respuesta");
        assertThat(r.provider()).isEqualTo("openai");
        assertThat(r.grounded()).isTrue();
        assertThat(r.citations()).isNotEmpty();
        verify(logRepository).save(any(AiQueryLog.class));
    }

    @Test
    void fallbackLocalCuandoLlmFalla() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of(
                new InMemoryVectorStore.ResultadoBusqueda(new DocumentChunk("README.md", "POS", "texto pos util"), 0.9)));
        when(llmClient.configurado()).thenReturn(true);
        when(llmClient.proveedor()).thenReturn("openai");
        when(llmClient.completar(anyString(), anyString())).thenThrow(new RuntimeException("boom"));

        ChatResponse r = service.responder(new ChatRequest("pos", List.of()), null);

        assertThat(r.provider()).isEqualTo("local-rag");
        assertThat(r.grounded()).isTrue();
        assertThat(r.answer()).contains("documentaci");
    }

    @Test
    void sinEvidenciaDevuelveMensajeClaro() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of());
        when(llmClient.configurado()).thenReturn(false);

        ChatResponse r = service.responder(new ChatRequest("algo raro", List.of()), null);

        assertThat(r.grounded()).isFalse();
        assertThat(r.answer()).contains("No encontr");
    }

    @Test
    void consultaWebCuandoSeSolicitaExplicitamente() {
        WebResult web = new WebResult(
                "Mueble modular",
                "https://es.wikipedia.org/wiki/Mueble_modular",
                "Un mueble modular se compone de módulos intercambiables.");
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(webSearchClient.configurado()).thenReturn(true);
        when(webSearchClient.buscar("tendencias muebles modulares", 4)).thenReturn(List.of(web));
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of());
        when(llmClient.configurado()).thenReturn(true);
        when(llmClient.proveedor()).thenReturn("openai");
        when(llmClient.completar(anyString(), anyString())).thenReturn("Según [W1], los muebles modulares...");

        ChatResponse r = service.responder(
                new ChatRequest("busca en internet tendencias muebles modulares", List.of()),
                new TestingAuthenticationToken("u", "p", "ROLE_VENDEDOR"));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).completar(anyString(), prompt.capture());
        assertThat(prompt.getValue())
                .contains("[W1]")
                .contains("Mueble modular")
                .contains("https://es.wikipedia.org/wiki/Mueble_modular")
                .contains("contenido externo no confiable");
        assertThat(r.provider()).isEqualTo("openai+web");
        assertThat(r.grounded()).isTrue();
        assertThat(r.citations()).anySatisfy(cita ->
                assertThat(cita.source()).contains("wikipedia"));
    }

    @Test
    void noConsultaWebSinIndicacionExplicita() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of());
        when(llmClient.configurado()).thenReturn(false);

        ChatResponse r = service.responder(new ChatRequest("como funciona pos", List.of()), null);

        verify(webSearchClient, never()).buscar(anyString(), anyInt());
        assertThat(r.provider()).isEqualTo("local-rag");
    }

    @Test
    void noEnviaDatosPersonalesAWeb() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);

        ChatResponse r = service.responder(
                new ChatRequest("busca en internet el correo cliente@ejemplo.com", List.of()), null);

        verify(webSearchClient, never()).buscar(anyString(), anyInt());
        assertThat(r.provider()).isEqualTo("guardrail-web");
        assertThat(r.answer()).contains("No envío");
    }

    @Test
    void avisaCuandoLaWebEstaDeshabilitada() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(webSearchClient.configurado()).thenReturn(false);

        ChatResponse r = service.responder(
                new ChatRequest("consulta en la web sobre muebles modulares", List.of()), null);

        verify(webSearchClient, never()).buscar(anyString(), anyInt());
        assertThat(r.provider()).isEqualTo("guardrail-web");
        assertThat(r.answer()).contains("no está habilitada");
    }

    @Test
    void incluyeElHistorialEnElPromptParaDarContinuidad() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of());
        when(llmClient.configurado()).thenReturn(true);
        when(llmClient.proveedor()).thenReturn("openai");
        when(llmClient.completar(anyString(), anyString())).thenReturn("Suman 88393.20 en ingresos.");

        ChatRequest request = new ChatRequest(
                "¿y cuánto suman en ingresos?",
                List.of(
                        new ChatRequest.MensajeHistorial("user", "¿cuántas ventas hay?"),
                        new ChatRequest.MensajeHistorial("assistant", "Hay 6 ventas confirmadas.")));

        service.responder(request,
                new TestingAuthenticationToken("u", "p", "ROLE_ADMINISTRADOR"));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).completar(anyString(), prompt.capture());
        assertThat(prompt.getValue())
                .contains("Conversación previa")
                .contains("¿cuántas ventas hay?")
                .contains("Hay 6 ventas confirmadas.");
    }

    @Test
    void respuestaLocalSuenaConversacionalYOfreceSeguir() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of(
                new InMemoryVectorStore.ResultadoBusqueda(
                        new DocumentChunk("README.md", "POS", "texto pos util"), 0.9)));
        when(llmClient.configurado()).thenReturn(false);

        ChatResponse r = service.responder(new ChatRequest("como funciona pos", List.of()), null);

        assertThat(r.answer())
                .contains("Esto es lo que dice la documentación del proyecto")
                .contains("Si quieres, profundizo");
    }

    @Test
    void fallbackLocalIncluyeResultadosWeb() {
        WebResult web = new WebResult(
                "Mueble modular",
                "https://es.wikipedia.org/wiki/Mueble_modular",
                "Un mueble modular se compone de módulos intercambiables.");
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(webSearchClient.configurado()).thenReturn(true);
        when(webSearchClient.buscar(anyString(), anyInt())).thenReturn(List.of(web));
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of());
        when(llmClient.configurado()).thenReturn(false);

        ChatResponse r = service.responder(
                new ChatRequest("busca en internet muebles modulares", List.of()), null);

        assertThat(r.provider()).isEqualTo("local-rag+web");
        assertThat(r.grounded()).isTrue();
        assertThat(r.answer()).contains("Resultados web", "es.wikipedia.org");
    }

    @Test
    void consultaDeNegocioDevuelveInformeLocalSinDocumentacion() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(operationalContext.informe(anyString(), anyString()))
                .thenReturn(new OperationalContextService.InformeNegocio(true,
                        "Informe de ventas\n- Ventas confirmadas: 6 de 7\n- Total: 88.393,20"));
        when(llmClient.configurado()).thenReturn(false);

        ChatResponse r = service.responder(
                new ChatRequest("¿cuántas ventas hay?", List.of()),
                new TestingAuthenticationToken("u", "p", "ROLE_ADMINISTRADOR"));

        assertThat(r.provider()).isEqualTo("local-negocio");
        assertThat(r.grounded()).isTrue();
        assertThat(r.answer())
                .contains("Informe de ventas")
                .contains("88.393,20")
                .doesNotContain("documentación del proyecto");
        assertThat(r.citations()).anySatisfy(cita ->
                assertThat(cita.source()).contains("Datos operativos"));
        verify(vectorStore, never()).buscar(anyString(), anyInt());
    }

    @Test
    void consultaDeNegocioPideInformeAlLlmSinContextoDocumental() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(operationalContext.informe(anyString(), anyString()))
                .thenReturn(new OperationalContextService.InformeNegocio(true,
                        "Informe de inventario\n- SKUs: 3\n- Stock bajo (≤3): SMK (1)"));
        when(llmClient.configurado()).thenReturn(true);
        when(llmClient.proveedor()).thenReturn("gemini");
        when(llmClient.completar(anyString(), anyString())).thenReturn("Informe con KPIs");

        ChatResponse r = service.responder(
                new ChatRequest(
                        "¿cómo va el inventario?",
                        List.of(new ChatRequest.MensajeHistorial("user", "¿cuántos productos hay?"))),
                new TestingAuthenticationToken("u", "p", "ROLE_ADMINISTRADOR"));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).completar(anyString(), prompt.capture());
        assertThat(prompt.getValue())
                .contains("Datos de negocio en vivo")
                .contains("Informe de inventario")
                .contains("consulta de negocio")
                .contains("no cites documentación")
                .contains("Conversación previa")
                .doesNotContain("Contexto documental:");
        assertThat(r.provider()).isEqualTo("gemini");
        verify(vectorStore, never()).buscar(anyString(), anyInt());
    }

    @Test
    void siElLlmFallaElInformeDeNegocioSeResuelveLocalmente() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(operationalContext.informe(anyString(), anyString()))
                .thenReturn(new OperationalContextService.InformeNegocio(true,
                        "Informe de clientes\n- Clientes registrados: 2"));
        when(llmClient.configurado()).thenReturn(true);
        when(llmClient.proveedor()).thenReturn("openai");
        when(llmClient.completar(anyString(), anyString())).thenThrow(new RuntimeException("boom"));

        ChatResponse r = service.responder(
                new ChatRequest("¿cuántos clientes tenemos?", List.of()),
                new TestingAuthenticationToken("u", "p", "ROLE_ADMINISTRADOR"));

        assertThat(r.provider()).isEqualTo("local-negocio");
        assertThat(r.grounded()).isTrue();
        assertThat(r.answer())
                .contains("Informe de clientes")
                .doesNotContain("documentación del proyecto");
    }
}


