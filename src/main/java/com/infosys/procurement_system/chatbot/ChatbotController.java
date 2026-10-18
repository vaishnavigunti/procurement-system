package com.infosys.procurement_system.chatbot;

import com.infosys.procurement_system.common.CurrentUserProvider;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Procurement assistant. Any logged-in user may ask; answers are limited to what that user may see. */
@RestController
@RequestMapping("/api/v1/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final ChatbotService chatbotService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/ask")
    public ChatResponse ask(@Valid @RequestBody ChatRequest request) {
        return chatbotService.ask(request);
    }

    /** Starter questions for the chat window, chosen by the caller's role. */
    @GetMapping("/suggestions")
    public List<String> suggestions() {
        return chatbotService.suggestionsFor(currentUserProvider.requireCurrentUser());
    }
}
