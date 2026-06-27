package com.ragpipeline.service;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RagQueryService Tests")
class RagQueryServiceTest {

    @Mock private EmbeddingModel embeddingModel;
    @Mock private EmbeddingStore<TextSegment> embeddingStore;
    @Mock private ChatLanguageModel chatModel;

    @InjectMocks
    private RagQueryService ragQueryService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(ragQueryService, "defaultMaxResults", 5);
        ReflectionTestUtils.setField(ragQueryService, "minRelevanceScore", 0.7);
    }

    @Test
    @DisplayName("Should return grounded answer when relevant context exists")
    void query_withRelevantContext_returnsAnswer() {
        // Arrange
        float[] vector = new float[1536];
        Embedding mockEmbedding = Embedding.from(vector);
        when(embeddingModel.embed(anyString())).thenReturn(Response.from(mockEmbedding));

        TextSegment segment = TextSegment.from("Refunds are allowed within 30 days.");
        EmbeddingMatch<TextSegment> match = new EmbeddingMatch<>(0.92, "id-1", mockEmbedding, segment);
        EmbeddingSearchResult<TextSegment> searchResult = new EmbeddingSearchResult<>(List.of(match));

        when(embeddingStore.search(any(EmbeddingSearchRequest.class))).thenReturn(searchResult);
        when(chatModel.generate(anyString())).thenReturn("Yes, you can get a refund within 30 days.");

        // Act
        RagQueryService.RagResponse response = ragQueryService.query("Can I get a refund?", 5);

        // Assert
        assertThat(response.hasContext()).isTrue();
        assertThat(response.answer()).isEqualTo("Yes, you can get a refund within 30 days.");
        assertThat(response.retrievedChunks()).hasSize(1);
        assertThat(response.retrievedChunks().get(0).relevanceScore()).isEqualTo(0.92);

        verify(embeddingModel).embed("Can I get a refund?");
        verify(chatModel).generate(anyString());
    }

    @Test
    @DisplayName("Should return no-context response when no relevant chunks found")
    void query_withNoRelevantContext_returnsNoContextResponse() {
        // Arrange
        float[] vector = new float[1536];
        Embedding mockEmbedding = Embedding.from(vector);
        when(embeddingModel.embed(anyString())).thenReturn(Response.from(mockEmbedding));

        EmbeddingSearchResult<TextSegment> emptyResult = new EmbeddingSearchResult<>(List.of());
        when(embeddingStore.search(any(EmbeddingSearchRequest.class))).thenReturn(emptyResult);

        // Act
        RagQueryService.RagResponse response = ragQueryService.query("Random unrelated question", 5);

        // Assert
        assertThat(response.hasContext()).isFalse();
        assertThat(response.sources()).isEmpty();
        assertThat(response.retrievedChunks()).isEmpty();
        assertThat(response.answer()).contains("don't have enough information");

        verify(chatModel, never()).generate(anyString());
    }

    @Test
    @DisplayName("Should use default max results when maxResults is zero")
    void query_withZeroMaxResults_usesDefault() {
        // Arrange
        float[] vector = new float[1536];
        Embedding mockEmbedding = Embedding.from(vector);
        when(embeddingModel.embed(anyString())).thenReturn(Response.from(mockEmbedding));
        EmbeddingSearchResult<TextSegment> emptyResult = new EmbeddingSearchResult<>(List.of());
        when(embeddingStore.search(any(EmbeddingSearchRequest.class))).thenReturn(emptyResult);

        // Act — passing 0 should fall back to defaultMaxResults = 5
        ragQueryService.query("test question", 0);

        // Assert — verify that the search request used maxResults = 5
        verify(embeddingStore).search(argThat(req -> req.maxResults() == 5));
    }
}
