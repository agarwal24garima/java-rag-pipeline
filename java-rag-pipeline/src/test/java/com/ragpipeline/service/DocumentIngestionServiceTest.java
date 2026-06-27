package com.ragpipeline.service;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentIngestionService Tests")
class DocumentIngestionServiceTest {

    @Mock private EmbeddingModel embeddingModel;
    @Mock private EmbeddingStore<TextSegment> embeddingStore;

    @InjectMocks
    private DocumentIngestionService ingestionService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(ingestionService, "chunkSize", 500);
        ReflectionTestUtils.setField(ingestionService, "chunkOverlap", 50);
    }

    @Test
    @DisplayName("Should ingest text and store embeddings")
    void ingestText_storesEmbeddings() {
        // Arrange
        float[] vector = new float[1536];
        Embedding mockEmbedding = Embedding.from(vector);
        when(embeddingModel.embedAll(anyList()))
                .thenReturn(Response.from(List.of(mockEmbedding)));

        String text = "Our return policy allows 30-day returns on all physical goods.";

        // Act
        DocumentIngestionService.IngestionResult result =
                ingestionService.ingestText(text, "policy-doc", Map.of("department", "support"));

        // Assert
        assertThat(result.source()).isEqualTo("policy-doc");
        assertThat(result.chunksCreated()).isGreaterThan(0);
        assertThat(result.durationMs()).isGreaterThanOrEqualTo(0);

        verify(embeddingModel).embedAll(anyList());
        verify(embeddingStore).addAll(anyList(), anyList());
    }

    @Test
    @DisplayName("Should create multiple chunks for long text")
    void ingestText_longDocument_createsMultipleChunks() {
        // Arrange
        String longText = "Section 1: " + "word ".repeat(200) + "\n\n" +
                          "Section 2: " + "word ".repeat(200) + "\n\n" +
                          "Section 3: " + "word ".repeat(200);

        float[] vector = new float[1536];
        Embedding mockEmbedding = Embedding.from(vector);
        when(embeddingModel.embedAll(anyList()))
                .thenAnswer(inv -> {
                    List<?> segments = inv.getArgument(0);
                    List<Embedding> embeddings = segments.stream().map(s -> mockEmbedding).toList();
                    return Response.from(embeddings);
                });

        // Act
        DocumentIngestionService.IngestionResult result =
                ingestionService.ingestText(longText, "long-doc", null);

        // Assert — long text should produce more than 1 chunk
        assertThat(result.chunksCreated()).isGreaterThan(1);
    }
}
