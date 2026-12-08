package com.infosys.procurement_system.chatbot;

import java.util.List;

/** The chatbot's answer: text for the user, the intent it recognised, and follow-up questions to offer. */
public record ChatResponse(String reply, String intent, List<String> suggestions) {
}
