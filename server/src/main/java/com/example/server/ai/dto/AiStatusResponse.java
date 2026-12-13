package com.example.server.ai.dto;

/**
 * Whether AI features can be used on a document.
 *
 * @param configured the server has an API key for the AI service
 * @param enabled the document's administrators have not turned AI features off
 */
public record AiStatusResponse(boolean configured, boolean enabled) {
}
