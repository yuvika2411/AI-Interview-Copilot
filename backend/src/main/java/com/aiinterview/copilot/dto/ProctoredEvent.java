package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record ProctoredEvent(@NotNull @jakarta.validation.constraints.Pattern(regexp = "[0-9a-fA-F-]{36}") String id, @NotNull @Size(min = 1, max = 4) List<@NotNull Signal> signals) {
    public enum Signal { TAB_HIDDEN, FULLSCREEN_EXIT, CAMERA_STOPPED, MICROPHONE_STOPPED }
    public record Recorded(String id, List<Signal> signals, Instant recordedAt) {}
}
