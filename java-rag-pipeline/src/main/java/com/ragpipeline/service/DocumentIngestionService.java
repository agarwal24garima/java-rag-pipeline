package com.ragpipeline.service;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.parser.apache.tika.ApacheTikaDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static dev.langchain4j.data.document.loader.FileSystemDocumentLoader.loadDocument;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIngestionService {

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    @Value("${rag.chunking.size:500}")
    private int chunkSize;

    @Value("${rag.chunking.overlap:50}")
    private int chunkOverlap;

    /**
     * Synchronously ingest a document from the filesystem.
     * Supports PDF, DOCX, TXT, HTML, and more via Apache Tika.
     */
    @CacheEvict(value = "queries", allEntries = true)
    public IngestionResult ingestDocument(Path filePath) {
        log.info("Starting ingestion of file: {}", filePath.getFileName());
        long start = System.currentTimeMillis();

        Document document = loadDocument(filePath, new ApacheTikaDocumentParser());

        // Enrich metadata
        document.metadata().put("source", filePath.getFileName().toString());
        document.metadata().put("ingested_at", Instant.now().toString());
        document.metadata().put("file_size", String.valueOf(Files.exists(filePath) ? getFileSize(filePath) : 0));

        return ingestDocument(document);
    }

    /**
     * Ingest raw text with custom metadata.
     */
    @CacheEvict(value = "queries", allEntries = true)
    public IngestionResult ingestText(String text, String sourceId, Map<String, String> extraMetadata) {
        log.info("Ingesting text content, sourceId: {}", sourceId);

        Metadata metadata = new Metadata();
        metadata.put("source", sourceId);
        metadata.put("ingested_at", Instant.now().toString());
        if (extraMetadata != null) {
            extraMetadata.forEach(metadata::put);
        }

        Document document = Document.from(text, metadata);
        return ingestDocument(document);
    }

    /**
     * Async ingestion for large documents — won't block the request thread.
     * Uses Java 21 virtual threads when spring.threads.virtual.enabled=true.
     */
    @Async
    public CompletableFuture<IngestionResult> ingestDocumentAsync(Path filePath) {
        try {
            IngestionResult result = ingestDocument(filePath);
            return CompletableFuture.completedFuture(result);
        } catch (Exception e) {
            log.error("Async ingestion failed for: {}", filePath.getFileName(), e);
            return CompletableFuture.failedFuture(e);
        }
    }

    private IngestionResult ingestDocument(Document document) {
        long start = System.currentTimeMillis();

        // Split into chunks
        DocumentSplitter splitter = DocumentSplitters.recursive(chunkSize, chunkOverlap);
        List<TextSegment> segments = splitter.split(document);
        log.debug("Split document into {} chunks", segments.size());

        // Embed all chunks in one batch call (more efficient than one-by-one)
        Response<List<Embedding>> embeddingResponse = embeddingModel.embedAll(segments);
        List<Embedding> embeddings = embeddingResponse.content();

        // Store in pgvector
        embeddingStore.addAll(embeddings, segments);

        long durationMs = System.currentTimeMillis() - start;
        String source = document.metadata().getString("source");

        log.info("Ingested {} chunks from '{}' in {}ms", segments.size(), source, durationMs);
        return new IngestionResult(source, segments.size(), durationMs);
    }

    private long getFileSize(Path path) {
        try {
            return Files.size(path);
        } catch (IOException e) {
            return -1;
        }
    }

    public record IngestionResult(String source, int chunksCreated, long durationMs) {}
}
