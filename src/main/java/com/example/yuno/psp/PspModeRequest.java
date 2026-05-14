package com.example.yuno.psp;

import jakarta.validation.constraints.NotNull;

public record PspModeRequest(@NotNull PspMode mode) {
}
