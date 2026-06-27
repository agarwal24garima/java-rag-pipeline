package com.ragpipeline.dto;

import com.ragpipeline.service.RagQueryService;

import java.util.List;

public record QueryResponse(String question,
                            String answer,
                            List<String> sources,
                            List<ChunkInfo> retrievedChunks,
                            boolean hasContext,
                            long durationMs) {
    public static QueryResponse from(RagQueryService.RagResponse r) {
        List<ChunkInfo> chunks = r.retrievedChunks().stream()
                .map(c -> new ChunkInfo(c.text(), c.source(), c.relevanceScore()))
                .toList();
        return new QueryResponse(
                r.question(), r.answer(), r.sources(),
                chunks, r.hasContext(), r.durationMs()
        );
    }
}
