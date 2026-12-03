package com.cydmodulares.platform.ai.rag;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class InMemoryVectorStore {

    private static final Set<String> STOPWORDS = Set.of(
            "para", "como", "donde", "cuando", "desde", "hasta", "entre", "sobre", "este", "esta",
            "estos", "estas", "esos", "esas", "aquel", "aquella", "que", "con", "por", "sin", "los",
            "las", "del", "una", "uno", "unos", "unas", "sus", "mas", "pero", "porque", "tambien",
            "puede", "puedo", "debo", "debe", "hace", "hacer", "todo", "toda", "todos", "todas",
            "cual", "cuales", "quien", "quienes", "cada", "otro", "otra", "solo", "muy", "hay"
    );

    private final AtomicReference<List<Entrada>> entradas = new AtomicReference<>(List.of());

    public void indexar(List<DocumentChunk> chunks) {
        List<Entrada> nuevas = new ArrayList<>();
        Set<String> vistos = new HashSet<>();
        for (DocumentChunk chunk : chunks) {
            String clave = chunk.source() + "|" + chunk.text().hashCode();
            if (!chunk.text().isBlank() && vistos.add(clave)) {
                nuevas.add(new Entrada(chunk, vectorizar(chunk.text())));
            }
        }
        entradas.set(List.copyOf(nuevas));
    }

    public List<ResultadoBusqueda> buscar(String consulta, int limite) {
        Map<String, Integer> consultaVector = vectorizar(consulta);
        if (consultaVector.isEmpty() || entradas.get().isEmpty()) {
            return List.of();
        }

        double normaConsulta = norma(consultaVector);
        return entradas.get().stream()
                .map(entrada -> new ResultadoBusqueda(
                        entrada.chunk,
                        similitud(consultaVector, normaConsulta, entrada.vector, norma(entrada.vector))
                ))
                .filter(resultado -> resultado.score() > 0.0)
                .sorted(Comparator.comparingDouble(ResultadoBusqueda::score).reversed())
                .limit(limite)
                .toList();
    }

    public int totalChunks() {
        return entradas.get().size();
    }

    private Map<String, Integer> vectorizar(String texto) {
        Map<String, Integer> vector = new HashMap<>();
        for (String token : tokenizar(texto)) {
            vector.merge(token, 1, Integer::sum);
        }
        return vector;
    }

    private List<String> tokenizar(String texto) {
        if (texto == null) {
            return List.of();
        }
        String normalizado = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        String[] partes = normalizado.split("[^a-z0-9]+");
        List<String> tokens = new ArrayList<>();
        for (String parte : partes) {
            if (parte.length() >= 3 && !STOPWORDS.contains(parte)) {
                tokens.add(parte);
            }
        }
        return tokens;
    }

    private double norma(Map<String, Integer> vector) {
        double suma = 0.0;
        for (Integer valor : vector.values()) {
            suma += valor * valor;
        }
        return Math.sqrt(suma);
    }

    private double similitud(Map<String, Integer> a, double normaA, Map<String, Integer> b, double normaB) {
        if (normaA == 0.0 || normaB == 0.0) {
            return 0.0;
        }
        Map<String, Integer> menor = a.size() <= b.size() ? a : b;
        Map<String, Integer> mayor = menor == a ? b : a;
        double producto = 0.0;
        for (Map.Entry<String, Integer> entrada : menor.entrySet()) {
            Integer otro = mayor.get(entrada.getKey());
            if (otro != null) {
                producto += entrada.getValue() * otro;
            }
        }
        return producto / (normaA * normaB);
    }

    private record Entrada(DocumentChunk chunk, Map<String, Integer> vector) {
    }

    public record ResultadoBusqueda(DocumentChunk chunk, double score) {
    }
}
