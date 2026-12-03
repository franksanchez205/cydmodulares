package com.cydmodulares.platform.ai.service;

import com.cydmodulares.platform.ai.chat.dto.ChatRequest;
import com.cydmodulares.platform.ai.chat.dto.ChatResponse;
import com.cydmodulares.platform.ai.chat.dto.SourceCitation;
import com.cydmodulares.platform.ai.llm.LlmClient;
import com.cydmodulares.platform.ai.model.AiQueryLog;
import com.cydmodulares.platform.ai.rag.DocumentChunk;
import com.cydmodulares.platform.ai.rag.InMemoryVectorStore;
import com.cydmodulares.platform.ai.repository.AiQueryLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private static final String SISTEMA = """
            Eres el asistente interno de CYD Modulares, un taller de muebles modulares.
            Solo respondes sobre este proyecto: POS, inventario, ventas, factura, panel de correos,
            RBAC, arquitectura, documentación y datos operativos autorizados.
            Nunca respondes sobre trámites migratorios, visados, pasaportes, extranjería ni temas
            ajenos al proyecto. Usa exclusivamente el contexto entregado. Si falta evidencia, dilo
            con claridad y no inventes fuentes. Cita las fuentes como [1], [2], etc. Responde en
            español, de forma breve y concreta. No ejecutas acciones: eres de solo lectura.
            """;

    private static final String SIN_EVIDENCIA = """
            No encontré evidencia suficiente en la documentación del proyecto para responder eso.
            Puedo ayudarte con el POS, inventario, ventas, factura, panel de correos, permisos o
            arquitectura de CYD Modulares.
            """;

    private final InMemoryVectorStore vectorStore;
    private final LlmClient llmClient;
    private final AiQueryLogRepository logRepository;
    private final DomainGuard domainGuard;
    private final OperationalContextService operationalContext;

    public AssistantService(
            InMemoryVectorStore vectorStore,
            LlmClient llmClient,
            AiQueryLogRepository logRepository,
            DomainGuard domainGuard,
            OperationalContextService operationalContext
    ) {
        this.vectorStore = vectorStore;
        this.llmClient = llmClient;
        this.logRepository = logRepository;
        this.domainGuard = domainGuard;
        this.operationalContext = operationalContext;
    }

    public ChatResponse responder(ChatRequest request, Authentication authentication) {
        String pregunta = request.message().trim();
        String usuario = authentication == null ? "anonimo" : authentication.getName();
        String perfil = perfil(authentication);

        if (domainGuard.bloqueado(pregunta)) {
            String respuesta = domainGuard.respuestaDeLimite();
            AiQueryLog registro = logRepository.save(new AiQueryLog(
                    pregunta, respuesta, "guardrail", false, 0, perfil, usuario));
            return new ChatResponse(registro.getId(), respuesta, List.of(), "guardrail", false);
        }

        List<InMemoryVectorStore.ResultadoBusqueda> resultados = vectorStore.buscar(pregunta, 4).stream()
                .filter(resultado -> resultado.score() >= 0.08)
                .toList();
        String contextoOperativo = operationalContext.contexto(perfil, pregunta);

        List<SourceCitation> citas = citas(resultados, contextoOperativo);
        String respuesta;
        String proveedor;
        boolean grounded = !citas.isEmpty();

        if (!llmClient.configurado()) {
            respuesta = respuestaExtractiva(resultados, contextoOperativo);
            proveedor = "local-rag";
            grounded = !resultados.isEmpty() || !contextoOperativo.isBlank();
        } else {
            try {
                respuesta = llmClient.completar(
                        SISTEMA,
                        promptUsuario(pregunta, request.historial(), resultados, contextoOperativo)
                );
                proveedor = llmClient.proveedor();
            } catch (RuntimeException ex) {
                log.warn("Fallo del proveedor LLM {}: {}", llmClient.proveedor(), ex.getMessage());
                respuesta = respuestaExtractiva(resultados, contextoOperativo);
                proveedor = "local-rag";
                grounded = !resultados.isEmpty() || !contextoOperativo.isBlank();
            }
        }

        if (respuesta == null || respuesta.isBlank()) {
            respuesta = SIN_EVIDENCIA;
            grounded = false;
        }

        AiQueryLog registro = logRepository.save(new AiQueryLog(
                pregunta, respuesta, proveedor, !citas.isEmpty(), citas.size(), perfil, usuario));

        return new ChatResponse(registro.getId(), respuesta, citas, proveedor, grounded);
    }

    private String promptUsuario(
            String pregunta,
            List<ChatRequest.MensajeHistorial> historial,
            List<InMemoryVectorStore.ResultadoBusqueda> resultados,
            String contextoOperativo
    ) {
        StringBuilder prompt = new StringBuilder();
        if (historial != null && !historial.isEmpty()) {
            prompt.append("Conversación previa:\n");
            for (ChatRequest.MensajeHistorial mensaje : historial) {
                prompt.append(mensaje.role()).append(": ").append(mensaje.content()).append('\n');
            }
            prompt.append('\n');
        }

        prompt.append("Contexto documental:\n");
        int indice = 1;
        for (InMemoryVectorStore.ResultadoBusqueda resultado : resultados) {
            prompt.append('[').append(indice++).append("] ")
                    .append(resultado.chunk().source()).append(" · ")
                    .append(resultado.chunk().section()).append('\n')
                    .append(resultado.chunk().text()).append("\n\n");
        }
        if (contextoOperativo != null && !contextoOperativo.isBlank()) {
            prompt.append("Datos operativos autorizados:\n").append(contextoOperativo).append('\n');
        }
        prompt.append("Pregunta del usuario: ").append(pregunta);
        return prompt.toString();
    }

    private String respuestaExtractiva(
            List<InMemoryVectorStore.ResultadoBusqueda> resultados,
            String contextoOperativo
    ) {
        if (resultados.isEmpty() && (contextoOperativo == null || contextoOperativo.isBlank())) {
            return SIN_EVIDENCIA;
        }

        StringBuilder respuesta = new StringBuilder();
        if (contextoOperativo != null && !contextoOperativo.isBlank()) {
            respuesta.append(contextoOperativo).append('\n');
        }
        if (!resultados.isEmpty()) {
            respuesta.append("Según la documentación del proyecto:\n\n");
            int indice = 1;
            for (InMemoryVectorStore.ResultadoBusqueda resultado : resultados.stream().limit(2).toList()) {
                respuesta.append('[').append(indice++).append("] ")
                        .append(recortar(resultado.chunk().text(), 700)).append("\n\n");
            }
        }
        return respuesta.toString().trim();
    }

    private List<SourceCitation> citas(
            List<InMemoryVectorStore.ResultadoBusqueda> resultados,
            String contextoOperativo
    ) {
        List<SourceCitation> citas = new ArrayList<>();
        Set<String> vistos = new LinkedHashSet<>();
        for (InMemoryVectorStore.ResultadoBusqueda resultado : resultados) {
            DocumentChunk chunk = resultado.chunk();
            String clave = chunk.source() + "|" + chunk.section();
            if (vistos.add(clave)) {
                citas.add(new SourceCitation(
                        chunk.source(), chunk.section(), recortar(chunk.text(), 220)));
            }
            if (citas.size() == 4) {
                break;
            }
        }
        if (contextoOperativo != null && !contextoOperativo.isBlank()) {
            citas.add(new SourceCitation(
                    "Datos operativos (en vivo)",
                    "Consulta autorizada según tu perfil",
                    recortar(contextoOperativo, 220)
            ));
        }
        return citas;
    }

    private String perfil(Authentication authentication) {
        if (authentication == null) {
            return "VENDEDOR";
        }
        for (var autoridad : authentication.getAuthorities()) {
            String nombre = autoridad.getAuthority();
            if (nombre.startsWith("ROLE_")) {
                return nombre.substring("ROLE_".length());
            }
        }
        return "VENDEDOR";
    }

    private String recortar(String texto, int maximo) {
        String limpio = texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
        return limpio.length() <= maximo ? limpio : limpio.substring(0, maximo) + "…";
    }
}
