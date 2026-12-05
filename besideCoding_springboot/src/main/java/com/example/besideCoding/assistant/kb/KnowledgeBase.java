package com.example.besideCoding.assistant.kb;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;

/**
 * The help corpus plus its lexical (BM25) index.
 *
 * <p>Markdown pages under {@code assistant/kb/} are split on {@code ##} headings. Each chunk is
 * scored with Okapi BM25; heading terms are counted twice because a help page's headings are
 * its strongest signal. Dense retrieval and fusion live in {@code HybridRetriever}.
 */
@Component
@Slf4j
public class KnowledgeBase {

    static final double K1 = 1.2;
    static final double B = 0.75;
    private static final int HEADING_WEIGHT = 2;

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "is", "are",
            "do", "does", "how", "i", "my", "me", "it", "this", "that", "can", "you",
            "with", "what", "where", "when", "which", "be", "from", "at", "as", "if",
            "not", "have", "has", "was", "were", "will", "would", "should", "there");

    private final List<IndexedChunk> chunks = new ArrayList<>();
    private final Map<String, Integer> documentFrequency = new HashMap<>();
    private double averageLength;

    @PostConstruct
    void load() {
        var resolver = new PathMatchingResourcePatternResolver();
        try {
            Resource[] resources = resolver.getResources("classpath*:assistant/kb/*.md");
            for (Resource resource : resources) {
                String content = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
                for (KbChunk chunk : split(documentName(resource.getFilename()), content)) {
                    index(chunk);
                }
            }
            averageLength = chunks.stream().mapToInt(IndexedChunk::length).average().orElse(1);
            log.info("Assistant knowledge base loaded: {} chunks from {} documents", chunks.size(), resources.length);
        } catch (IOException ex) {
            log.warn("Could not load assistant knowledge base", ex);
        }
    }

    /** Top {@code limit} chunks by BM25 score; chunks that share no term with the query are dropped. */
    public List<KbChunk> search(String query, int limit) {
        Set<String> terms = new LinkedHashSet<>(tokenize(query));
        if (terms.isEmpty() || chunks.isEmpty()) {
            return List.of();
        }
        List<Scored> scored = new ArrayList<>();
        for (IndexedChunk chunk : chunks) {
            double score = bm25(chunk, terms);
            if (score > 0) {
                scored.add(new Scored(chunk.chunk(), score));
            }
        }
        scored.sort((left, right) -> Double.compare(right.score(), left.score()));
        return scored.stream().limit(limit).map(Scored::chunk).toList();
    }

    public List<KbChunk> chunks() {
        return chunks.stream().map(IndexedChunk::chunk).toList();
    }

    public int size() {
        return chunks.size();
    }

    private void index(KbChunk chunk) {
        List<String> tokens = new ArrayList<>();
        List<String> heading = tokenize(chunk.document() + " " + chunk.section());
        for (int i = 0; i < HEADING_WEIGHT; i++) {
            tokens.addAll(heading);
        }
        tokens.addAll(tokenize(chunk.body()));

        Map<String, Integer> frequency = new HashMap<>();
        for (String token : tokens) {
            frequency.merge(token, 1, Integer::sum);
        }
        frequency.keySet().forEach(token -> documentFrequency.merge(token, 1, Integer::sum));
        chunks.add(new IndexedChunk(chunk, frequency, tokens.size()));
    }

    private double bm25(IndexedChunk chunk, Set<String> queryTerms) {
        double n = chunks.size();
        double total = 0;
        for (String term : queryTerms) {
            Integer tf = chunk.frequency().get(term);
            if (tf == null) {
                continue;
            }
            int df = documentFrequency.getOrDefault(term, 0);
            double idf = Math.log(1 + (n - df + 0.5) / (df + 0.5));
            double norm = tf * (K1 + 1) / (tf + K1 * (1 - B + B * chunk.length() / averageLength));
            total += idf * norm;
        }
        return total;
    }

    private static List<KbChunk> split(String document, String markdown) {
        List<KbChunk> result = new ArrayList<>();
        String currentSection = "Overview";
        StringBuilder current = new StringBuilder();

        for (String line : markdown.split("\n", -1)) {
            if (line.startsWith("## ")) {
                addIfUseful(result, document, currentSection, current.toString());
                currentSection = line.substring(3).trim();
                current.setLength(0);
            } else if (!line.startsWith("# ")) { // the page title is already the document name
                current.append(line).append('\n');
            }
        }
        addIfUseful(result, document, currentSection, current.toString());
        return result;
    }

    private static void addIfUseful(List<KbChunk> result, String document, String section, String body) {
        if (!body.isBlank()) {
            result.add(new KbChunk(document, section, body));
        }
    }

    /** Lower-cased word tokens without stop words; duplicates are kept so term frequency counts. */
    public static List<String> tokenize(String text) {
        if (text == null) {
            return Collections.emptyList();
        }
        String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
        if (cleaned.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> terms = new ArrayList<>();
        for (String token : cleaned.split("\\s+")) {
            if (token.length() >= 2 && !STOP_WORDS.contains(token)) {
                terms.add(token);
            }
        }
        return terms;
    }

    private static String documentName(String filename) {
        if (filename == null || filename.isBlank()) {
            return "Help";
        }
        String base = filename.replaceFirst("\\.md$", "").replace('-', ' ');
        return Character.toUpperCase(base.charAt(0)) + base.substring(1);
    }

    private record IndexedChunk(KbChunk chunk, Map<String, Integer> frequency, int length) {
    }

    private record Scored(KbChunk chunk, double score) {
    }
}
