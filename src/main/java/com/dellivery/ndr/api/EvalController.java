package com.dellivery.ndr.api;

import com.dellivery.ndr.conversation.ConversationService;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/eval/conversations")
@ConditionalOnProperty(name = "eval.enabled", havingValue = "true")
public class EvalController {
    private final ConversationService service;

    public EvalController(ConversationService service) { this.service = service; }

    @PostMapping
    public Map<String, Object> start(@RequestBody Map<String, String> in) throws Exception {
        return service.start(in);
    }

    @PostMapping("/{id}/messages")
    public Map<String, Object> message(@PathVariable UUID id, @RequestBody Map<String, String> in) throws Exception {
        return service.message(id, in);
    }
}
