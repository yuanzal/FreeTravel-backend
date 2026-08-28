package com.freetravel.api;

import com.freetravel.common.api.Result;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.AskRequest;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.AskResponse;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.GuideBrief;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestDocumentRequest;
import com.freetravel.modules.knowledge.service.KnowledgeQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "knowledge")
@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeQueryService knowledgeQueryService;

    @Operation(summary = "CRAG 攻略问答")
    @PostMapping("/ask")
    public Result<AskResponse> ask(@Valid @RequestBody AskRequest request) {
        return Result.ok(knowledgeQueryService.ask(request));
    }

    @Operation(summary = "目的地攻略文档列表")
    @GetMapping("/guides")
    public Result<List<GuideBrief>> guides(@RequestParam String destination) {
        return Result.ok(knowledgeQueryService.listGuides(destination));
    }

    @Operation(summary = "人工/脚本入库（生产由 RabbitMQ 消费）")
    @PostMapping("/ingest")
    public Result<Void> ingest(@Valid @RequestBody IngestDocumentRequest request) {
        knowledgeQueryService.upsertGuide(request);
        return Result.ok();
    }

    @Operation(summary = "删除攻略文档")
    @DeleteMapping("/guides/{destinationId}/{documentId}")
    public Result<Void> delete(
            @PathVariable String destinationId,
            @PathVariable String documentId) {
        knowledgeQueryService.deleteGuide(destinationId, documentId);
        return Result.ok();
    }
}
