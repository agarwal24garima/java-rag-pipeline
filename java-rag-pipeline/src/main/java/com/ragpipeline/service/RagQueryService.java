package com.ragpipeline.service;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RagQueryService {

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final ChatLanguageModel chatModel;

    @Value("${rag.retrieval.max-results:5}")
    private int defaultMaxResults;

    @Value("${rag.retrieval.min-score:0.7}")
    private double minRelevanceScore;

    private static final String SYSTEM_PROMPT = """
            You are a helpful assistant that answers questions based on provided context.
            
            RULES:
            1. Answer ONLY using information from the provided context.
            2. If the context lacks sufficient information, respond: "I don't have enough information in the provided documents to answer this question."
            3. Never fabricate facts not present in the context.
            4. Be concise and direct.
            5. If relevant, cite which part of the context you're drawing from.
            """;

    private static final String USER_PROMPT_TEMPLATE = """
            Context:
            %s
            
            ---
            
            Question: %s
            
            Answer:
            """;

    /**
     * Main RAG query entry point.
     * Embeds the question, retrieves relevant chunks, then generates a grounded answer.
     */
    public RagResponse query(String userQuestion, int maxResults) {
        log.info("Processing RAG query: '{}'", userQuestion);
        long start = System.currentTimeMillis();

        // Step 1: Embed the user's question
        Embedding questionEmbedding = embedQuestion(userQuestion);

        // Step 2: Retrieve the most relevant document chunks
        EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                .queryEmbedding(questionEmbedding)
                .maxResults(maxResults > 0 ? maxResults : defaultMaxResults)
                .minScore(minRelevanceScore)
                .build();

        EmbeddingSearchResult<TextSegment> searchResult = embeddingStore.search(searchRequest);
        List<EmbeddingMatch<TextSegment>> matches = searchResult.matches();

        log.debug("Retrieved {} relevant chunks (min score: {})", matches.size(), minRelevanceScore);

        // Step 3: Handle no-context case
        if (matches.isEmpty()) {
            log.warn("No relevant context found for question: '{}'", userQuestion);
            return RagResponse.noContext(userQuestion);
        }

        // Step 4: Assemble context string
        String context = buildContext(matches);

        // Step 5: Build prompt and generate answer
        String fullPrompt = SYSTEM_PROMPT + "\n\n" + USER_PROMPT_TEMPLATE.formatted(context, userQuestion);
        String answer = chatModel.generate(fullPrompt);

        // Step 6: Build and return response with metadata
        long durationMs = System.currentTimeMillis() - start;

        List<RetrievedChunk> chunks = matches.stream()
                .map(m -> new RetrievedChunk(
                        m.embedded().text(),
                        m.embedded().metadata().getString("source"),
                        m.score()))
                .toList();

        List<String> sources = chunks.stream()
                .map(RetrievedChunk::source)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        log.info("RAG query completed in {}ms, sources: {}", durationMs, sources);

        return RagResponse.builder()
                .question(userQuestion)
                .answer(answer)
                .sources(sources)
                .retrievedChunks(chunks)
                .hasContext(true)
                .durationMs(durationMs)
                .build();
    }

    public RagResponse query(String userQuestion) {
        return query(userQuestion, defaultMaxResults);
    }

    /**
     * Cached embedding — same text always produces the same vector,
     * so we never pay for the same embedding twice.
     */
    @Cacheable(value = "embeddings", key = "#text.hashCode()")
    public Embedding embedQuestion(String text) {
        return embeddingModel.embed(text).content();
    }

    private String buildContext(List<EmbeddingMatch<TextSegment>> matches) {
        return matches.stream()
                .map(match -> {
                    String source = match.embedded().metadata().getString("source");
                    String text = match.embedded().text();
                    return source != null
                            ? String.format("[Source: %s]\n%s", source, text)
                            : text;
                })
                .collect(Collectors.joining("\n\n---\n\n"));
    }

    // ── Response DTOs ──────────────────────────────────────────────────────────

    public record RetrievedChunk(String text, String source, double relevanceScore) {}

    @lombok.Builder
    public record RagResponse(
            String question,
            String answer,
            List<String> sources,
            List<RetrievedChunk> retrievedChunks,
            boolean hasContext,
            long durationMs
    ) {
        public static RagResponse noContext(String question) {
            return RagResponse.builder()
                    .question(question)
                    .answer("I don't have enough information in the provided documents to answer this question.")
                    .sources(List.of())
                    .retrievedChunks(List.of())
                    .hasContext(false)
                    .durationMs(0)
                    .build();
        }
    }
}
