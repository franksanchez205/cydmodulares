package com.cydmodulares.platform.ai.rag;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgeLoaderTest {

    @TempDir
    Path tempDir;

    @Test
    void cargaArchivosMdYFragmenta() throws Exception {
        Path doc = tempDir.resolve("doc.md");
        Files.writeString(doc, "# Intro\n\n" + "Contenido de prueba ".repeat(80) + "\n\n## Otra\n\n" + "Mas contenido util para el RAG ".repeat(20));
        InMemoryVectorStore store = new InMemoryVectorStore();
        KnowledgeLoader loader = new KnowledgeLoader(store);
        ReflectionTestUtils.setField(loader, "rutasConfiguradas", doc.toString());

        loader.cargar();

        assertThat(store.totalChunks()).isGreaterThan(0);
        List<InMemoryVectorStore.ResultadoBusqueda> res = store.buscar("contenido prueba RAG", 3);
        assertThat(res).isNotEmpty();
    }

    @Test
    void cuandoNoHayArchivosUsaConocimientoIntegrado() {
        InMemoryVectorStore store = new InMemoryVectorStore();
        KnowledgeLoader loader = new KnowledgeLoader(store);
        ReflectionTestUtils.setField(loader, "rutasConfiguradas", tempDir.resolve("no-existe.md").toString());

        loader.cargar();

        assertThat(store.totalChunks()).isGreaterThan(0);
    }

    @Test
    void cargaDirectorioConMd() throws Exception {
        Files.writeString(tempDir.resolve("a.md"), "# A\n\n" + "Informacion del proyecto CYD Modulares ".repeat(20));
        Files.writeString(tempDir.resolve("b.txt"), "ignorar");
        InMemoryVectorStore store = new InMemoryVectorStore();
        KnowledgeLoader loader = new KnowledgeLoader(store);
        ReflectionTestUtils.setField(loader, "rutasConfiguradas", tempDir.toString());

        loader.cargar();

        assertThat(store.totalChunks()).isGreaterThan(0);
    }
}
