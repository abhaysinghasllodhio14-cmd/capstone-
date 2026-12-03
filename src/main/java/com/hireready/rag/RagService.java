package com.hireready.rag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;

import com.hireready.ai.AiProvider;
import com.hireready.ai.AiProviderFactory;

/**
 * Minimal Retrieval-Augmented Generation layer for a single resume.
 * The resume is small, so: chunk it, embed each chunk once, and retrieve the
 * most relevant chunks with plain cosine similarity at query time.
 */
@Service
public class RagService {
    private static final Pattern BLANK_LINE = Pattern.compile("\\n\\s*\\n");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final AiProviderFactory providers;

    public RagService(AiProviderFactory providers) {
        this.providers = providers;
    }

    /** Splits resume text into coherent chunks (by blank-line blocks, then by length). */
    public List<String> chunkResume(String text, int maxChars) {
        List<String> chunks = new ArrayList<>();

        for (String rawBlock : BLANK_LINE.split(text)) {
            String block = rawBlock.strip();
            if (block.isEmpty()) continue;

            if (block.length() <= maxChars) {
                chunks.add(block);
                continue;
            }
            // Further split long blocks (e.g. a dense "Experience" section)
            List<String> current = new ArrayList<>();
            int currentLen = 0;
            for (String word : WHITESPACE.split(block)) {
                current.add(word);
                currentLen += word.length() + 1;
                if (currentLen >= maxChars) {
                    chunks.add(String.join(" ", current));
                    current.clear();
                    currentLen = 0;
                }
            }
            if (!current.isEmpty()) chunks.add(String.join(" ", current));
        }

        return chunks.stream().filter(c -> c.length() > 20).toList();
    }

    public List<String> chunkResume(String text) {
        return chunkResume(text, 600);
    }

    public float[][] embedChunks(List<String> chunks) {
        AiProvider provider = providers.get();
        float[][] vectors = new float[chunks.size()][];
        for (int i = 0; i < chunks.size(); i++) vectors[i] = provider.embed(chunks.get(i));
        return vectors;
    }

    /** Returns the topK resume chunks most relevant to the query. */
    public List<String> retrieveRelevantChunks(String query, List<String> chunks, float[][] embeddings, int topK) {
        if (chunks.isEmpty()) return List.of();

        float[] queryVec = providers.get().embed(query);
        double[] scores = new double[chunks.size()];
        for (int i = 0; i < scores.length; i++) scores[i] = cosine(queryVec, embeddings[i]);

        return IntStream.range(0, scores.length)
                .boxed()
                .sorted(Comparator.comparingDouble((Integer i) -> scores[i]).reversed())
                .limit(topK)
                .map(chunks::get)
                .toList();
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0, normA = 0, normB = 0;
        int n = Math.min(a.length, b.length);
        for (int i = 0; i < n; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        return dot / ((Math.sqrt(normA) + 1e-10) * (Math.sqrt(normB) + 1e-10));
    }
}
