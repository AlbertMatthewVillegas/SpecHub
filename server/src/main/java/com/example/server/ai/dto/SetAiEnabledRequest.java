package com.example.server.ai.dto;

import jakarta.validation.constraints.NotNull;

public record SetAiEnabledRequest(@NotNull(message = "An enabled value is required") Boolean enabled) {
}
