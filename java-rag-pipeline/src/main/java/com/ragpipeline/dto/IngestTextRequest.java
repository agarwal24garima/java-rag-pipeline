package com.ragpipeline.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record IngestTextRequest(
        @NotBlank(message = "Text content must not be blank") String text,
        @NotBlank(message = "Source ID must not be blank") String sourceId,
        Map<String, String> metadata
) {
}
