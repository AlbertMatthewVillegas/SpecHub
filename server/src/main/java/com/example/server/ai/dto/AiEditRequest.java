package com.example.server.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Text selected in the editor, and what to do with it. Nothing else from the document is sent. */
public record AiEditRequest(
		@NotBlank(message = "Select the text to edit")
		@Size(max = 10000, message = "Select no more than 10000 characters") String text,
		@NotBlank(message = "Say how the text should be changed")
		@Size(max = 500, message = "The instruction must be no more than 500 characters") String instruction) {
}
