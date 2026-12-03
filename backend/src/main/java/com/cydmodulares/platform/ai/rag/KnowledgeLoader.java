package com.cydmodulares.platform.ai.rag;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class KnowledgeLoader {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeLoader.class);
    private static final int MAX_CARACTERES_CHUNK = 1200;

    private final InMemoryVectorStore vectorStore;

    @Value("${app.ai.docs-paths:../README.md,../docs,../spec,../constitucion.md,../agente.md}")
    private String rutasConfiguradas;

    public KnowledgeLoader(InMemoryVectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @PostConstruct
    public void cargar() {
        List<DocumentChunk> chunks = new ArrayList<>();
        for (String ruta : rutasConfiguradas.split(",")) {
            Path path = Path.of(ruta.trim());
            if (!Files.exists(path)) {
                continue;
            }
            try {
                if (Files.isDirectory(path)) {
                    try (var archivos = Files.walk(path, 4)) {
                        archivos.filter(Files::isRegularFile)
                                .filter(archivo -> archivo.toString().endsWith(".md"))
                                .forEach(archivo -> chunks.addAll(leerArchivo(archivo)));
                    }
                } else if (path.toString().endsWith(".md") || path.toString().endsWith(".txt")) {
                    chunks.addAll(leerArchivo(path));
                }
            } catch (IOException ex) {
                log.warn("No se pudo leer la fuente de conocimiento {}: {}", ruta, ex.getMessage());
            }
        }

        if (chunks.isEmpty()) {
            chunks.addAll(BuiltInKnowledge.chunks());
            log.info("RAG inicializado con conocimiento integrado ({} fragmentos)", chunks.size());
        } else {
            log.info("RAG inicializado con {} fragmentos desde archivos del proyecto", chunks.size());
        }
        vectorStore.indexar(chunks);
    }

    private List<DocumentChunk> leerArchivo(Path archivo) {
        try {
            String contenido = Files.readString(archivo, StandardCharsets.UTF_8);
            return fragmentar(archivo.getFileName().toString(), contenido);
        } catch (IOException ex) {
            log.warn("No se pudo leer {}: {}", archivo, ex.getMessage());
            return List.of();
        }
    }

    private List<DocumentChunk> fragmentar(String fuente, String contenido) {
        List<DocumentChunk> chunks = new ArrayList<>();
        String seccion = "General";
        StringBuilder bloque = new StringBuilder();

        for (String linea : contenido.split("\\R")) {
            String limpia = linea.trim();
            if (limpia.startsWith("#")) {
                emitir(chunks, fuente, seccion, bloque);
                seccion = limpia.replaceAll("^#+\\s*", "");
                continue;
            }
            if (limpia.isEmpty()) {
                if (bloque.length() >= MAX_CARACTERES_CHUNK / 2) {
                    emitir(chunks, fuente, seccion, bloque);
                } else {
                    bloque.append('\n');
                }
                continue;
            }
            bloque.append(limpia).append('\n');
        }
        emitir(chunks, fuente, seccion, bloque);
        return chunks;
    }

    private void emitir(List<DocumentChunk> chunks, String fuente, String seccion, StringBuilder bloque) {
        String texto = bloque.toString().trim();
        bloque.setLength(0);
        if (texto.length() < 80) {
            return;
        }
        int inicio = 0;
        while (inicio < texto.length()) {
            int fin = Math.min(texto.length(), inicio + MAX_CARACTERES_CHUNK);
            if (fin < texto.length()) {
                int corte = texto.lastIndexOf(' ', fin);
                if (corte > inicio + MAX_CARACTERES_CHUNK / 2) {
                    fin = corte;
                }
            }
            chunks.add(new DocumentChunk(fuente, seccion, texto.substring(inicio, fin).trim()));
            inicio = fin;
        }
    }
}
