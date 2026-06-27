package com.ragpipeline.controller;

import com.ragpipeline.dto.*;
import com.ragpipeline.service.DocumentIngestionService;
import com.ragpipeline.service.DocumentIngestionService.IngestionResult;
import com.ragpipeline.service.RagQueryService;
import com.ragpipeline.service.RagQueryService.RagResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Slf4j
@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagController {

    private final RagQueryService ragQueryService;
    private final DocumentIngestionService ingestionService;

    // ── Query Endpoints ────────────────────────────────────────────────────────

    /**
     * POST /api/rag/query
     * Ask a question against the ingested document corpus.
     */
    @PostMapping("/query")
    public ResponseEntity<QueryResponse> query(@RequestBody @Valid QueryRequest request) {
        RagResponse ragResponse = ragQueryService.query(
                request.question(),
                request.maxResults() != null ? request.maxResults() : 5
        );
        return ResponseEntity.ok(QueryResponse.from(ragResponse));
    }

    // ── Ingestion Endpoints ────────────────────────────────────────────────────

    /**
     * POST /api/rag/ingest/text
     * Ingest plain text with a source identifier.
     */
    @PostMapping("/ingest/text")
    public ResponseEntity<IngestionResponse> ingestText(
            @RequestBody @Valid IngestTextRequest request) {

        IngestionResult result = ingestionService.ingestText(
                request.text(),
                request.sourceId(),
                request.metadata()
        );
        return ResponseEntity.accepted().body(IngestionResponse.from(result));
    }

    /**
     * POST /api/rag/ingest/file
     * Upload and ingest a file (PDF, DOCX, TXT, HTML, etc.)
     * Processing is synchronous — for large files prefer /ingest/file/async.
     */
    @PostMapping(value = "/ingest/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IngestionResponse> ingestFile(
            @RequestParam("file") MultipartFile file) throws IOException {

        validateFile(file);
        Path tempFile = writeToTemp(file);

        try {
            IngestionResult result = ingestionService.ingestDocument(tempFile);
            return ResponseEntity.accepted().body(IngestionResponse.from(result));
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

    /**
     * POST /api/rag/ingest/file/async
     * Fire-and-forget file ingestion. Returns 202 immediately.
     */
    @PostMapping(value = "/ingest/file/async", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> ingestFileAsync(
            @RequestParam("file") MultipartFile file) throws IOException {

        validateFile(file);
        Path tempFile = writeToTemp(file);

        CompletableFuture<IngestionResult> future = ingestionService.ingestDocumentAsync(tempFile);
        future.whenComplete((result, error) -> {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException e) {
                log.warn("Failed to delete temp file: {}", tempFile, e);
            }
            if (error != null) {
                log.error("Async ingestion failed", error);
            }
        });

        return ResponseEntity.accepted().body(Map.of(
                "status", "accepted",
                "message", "File ingestion started asynchronously",
                "filename", file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown"
        ));
    }

    // ── Health / Info ──────────────────────────────────────────────────────────

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "rag-pipeline"));
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File must not be empty");
        }
        long maxSizeBytes = 50 * 1024 * 1024; // 50MB
        if (file.getSize() > maxSizeBytes) {
            throw new IllegalArgumentException("File size exceeds 50MB limit");
        }
    }

    private Path writeToTemp(MultipartFile file) throws IOException {
        String suffix = file.getOriginalFilename() != null
                ? "-" + file.getOriginalFilename()
                : ".tmp";
        Path tempFile = Files.createTempFile("rag-upload-", suffix);
        file.transferTo(tempFile);
        return tempFile;
    }
}
