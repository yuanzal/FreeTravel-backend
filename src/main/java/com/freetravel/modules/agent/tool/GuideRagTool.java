package com.freetravel.modules.agent.tool;

import com.freetravel.modules.knowledge.dto.KnowledgeDtos.AskResponse;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.Citation;
import com.freetravel.modules.knowledge.service.CragKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Agent Research 阶段可调用的攻略检索 Tool（不写入 suggest/optimize 主链路）。
 */
@Component
@RequiredArgsConstructor
public class GuideRagTool {

    private final CragKnowledgeService cragKnowledgeService;

    public AskResponse ask(String destinationId, String question) {
        return cragKnowledgeService.ask(destinationId, question);
    }

    public String summarizeForPrompt(String destinationId, String question) {
        AskResponse resp = ask(destinationId, question);
        String cites = resp.getCitations() == null ? ""
                : resp.getCitations().stream()
                .map(Citation::getExcerpt)
                .limit(3)
                .collect(Collectors.joining(" | "));
        return resp.getAnswer() + (cites.isBlank() ? "" : "\n引用：" + cites);
    }
}
