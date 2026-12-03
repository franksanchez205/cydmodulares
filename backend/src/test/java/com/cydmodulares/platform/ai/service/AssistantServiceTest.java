package com.cydmodulares.platform.ai.service;

import com.cydmodulares.platform.ai.chat.dto.ChatRequest;
import com.cydmodulares.platform.ai.chat.dto.ChatResponse;
import com.cydmodulares.platform.ai.llm.LlmClient;
import com.cydmodulares.platform.ai.model.AiQueryLog;
import com.cydmodulares.platform.ai.rag.DocumentChunk;
import com.cydmodulares.platform.ai.rag.InMemoryVectorStore;
import com.cydmodulares.platform.ai.repository.AiQueryLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistantServiceTest {

    @Mock InMemoryVectorStore vectorStore;
    @Mock LlmClient llmClient;
    @Mock AiQueryLogRepository logRepository;
    @Mock DomainGuard domainGuard;
    @Mock OperationalContextService operationalContext;

    AssistantService service;

    @BeforeEach
    void setUp() {
        service = new AssistantService(vectorStore, llmClient, logRepository, domainGuard, operationalContext);
        when(logRepository.save(any(AiQueryLog.class))).thenAnswer(inv -> {
            AiQueryLog l = inv.getArgument(0);
            ReflectionTestUtils.setField(l, "id", 1L);
            return l;
        });
    }

    @Test
    void respondeConLlmCuandoHayContexto() {
        when(domainGuard.bloqueado(anyString())).thenReturn(false);
        when(vectorStore.buscar(anyString(), anyInt())).thenReturn(List.of(
                new InMemoryVectorStore.ResultadoBusqueda(new DocumentChunk("README.md", "POS", "texto pos"), 0.9)));
        when(operationalContext.contexto(anyString(), anyString())).thenReturn("");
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
        when(operationalContext.contexto(anyString(), anyString())).thenReturn("");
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
        when(operationalContext.contexto(anyString(), anyString())).thenReturn("");
        when(llmClient.configurado()).thenReturn(false);

        ChatResponse r = service.responder(new ChatRequest("algo raro", List.of()), null);

        assertThat(r.grounded()).isFalse();
        assertThat(r.answer()).contains("No encontr");
    }
}


