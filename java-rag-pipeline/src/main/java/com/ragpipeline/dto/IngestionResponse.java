package com.ragpipeline.dto;

import com.ragpipeline.service.DocumentIngestionService;

public record IngestionResponse(
        String source,
        int chunksCreated,
        long durationMs,
        String status
) {
    public static IngestionResponse from(DocumentIngestionService.IngestionResult r) {
        return new IngestionResponse(r.source(), r.chunksCreated(), r.durationMs(), "ingested");
    }
}
