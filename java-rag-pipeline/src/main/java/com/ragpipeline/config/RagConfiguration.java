package com.ragpipeline.config;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

@Slf4j
@Configuration
public class RagConfiguration {

    @Value("${anthropic.api-key}")
    private String anthropicApiKey;

    @Value("${openai.api-key}")
    private String openAiApiKey;

    @Value("${rag.embedding.model:text-embedding-3-small}")
    private String embeddingModelName;

    @Value("${rag.embedding.dimensions:1536}")
    private int embeddingDimensions;

    @Value("${rag.chat.model:claude-sonnet-4-6}")
    private String chatModelName;

    @Value("${rag.chat.max-tokens:2048}")
    private int maxTokens;

    @Value("${rag.chat.temperature:0.3}")
    private double temperature;

    @Value("${rag.vector-store.table:document_embeddings}")
    private String embeddingTable;

    /**
     * OpenAI embedding model — best-in-class quality for semantic search.
     * Swap for a local model via Ollama if you need air-gapped deployment.
     */
    @Bean
    public EmbeddingModel embeddingModel() {
        log.info("Initializing embedding model: {}", embeddingModelName);
        return OpenAiEmbeddingModel.builder()
                .apiKey(openAiApiKey)
                .modelName(embeddingModelName)
                .dimensions(embeddingDimensions)
                .logRequests(false)
                .logResponses(false)
                .build();
    }

    /**
     * pgvector-backed embedding store.
     * createTable=true auto-provisions the table on first run.
     */
    @Bean
    public EmbeddingStore<TextSegment> embeddingStore(DataSource dataSource) {
        log.info("Initializing pgvector embedding store, table: {}", embeddingTable);
        return PgVectorEmbeddingStore.datasourceBuilder()
                .datasource(dataSource)
                .table(embeddingTable)
                .dimension(embeddingDimensions)
                .createTable(true)
                .build();
    }

    /**
     * Anthropic Claude as the generation model.
     * Low temperature keeps answers factual and grounded in retrieved context.
     */
    @Bean
    public ChatLanguageModel chatModel() {
        log.info("Initializing chat model: {}", chatModelName);
        return AnthropicChatModel.builder()
                .apiKey(anthropicApiKey)
                .modelName(chatModelName)
                .maxTokens(maxTokens)
                .temperature(temperature)
                .logRequests(false)
                .logResponses(false)
                .build();
    }
}
