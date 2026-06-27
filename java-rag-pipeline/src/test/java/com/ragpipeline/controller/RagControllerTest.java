package com.ragpipeline.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ragpipeline.dto.QueryRequest;
import com.ragpipeline.service.DocumentIngestionService;
import com.ragpipeline.service.DocumentIngestionService.IngestionResult;
import com.ragpipeline.service.RagQueryService;
import com.ragpipeline.service.RagQueryService.RagResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RagController.class)
@DisplayName("RagController Tests")
class RagControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean RagQueryService ragQueryService;
    @MockBean DocumentIngestionService ingestionService;

    @Test
    @DisplayName("POST /api/rag/query returns 200 with answer")
    void query_validRequest_returns200() throws Exception {
        RagResponse mockResponse = RagResponse.builder()
                .question("What is the return policy?")
                .answer("Returns are accepted within 30 days.")
                .sources(List.of("policy-v1"))
                .retrievedChunks(List.of())
                .hasContext(true)
                .durationMs(120)
                .build();

        when(ragQueryService.query(anyString(), anyInt())).thenReturn(mockResponse);

        QueryRequest request = new QueryRequest("What is the return policy?", 5);

        mockMvc.perform(post("/api/rag/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Returns are accepted within 30 days."))
                .andExpect(jsonPath("$.hasContext").value(true))
                .andExpect(jsonPath("$.sources[0]").value("policy-v1"));
    }

    @Test
    @DisplayName("POST /api/rag/query with blank question returns 400")
    void query_blankQuestion_returns400() throws Exception {
        QueryRequest request = new QueryRequest("", null);

        mockMvc.perform(post("/api/rag/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("GET /api/rag/health returns UP")
    void health_returns200() throws Exception {
        mockMvc.perform(get("/api/rag/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
