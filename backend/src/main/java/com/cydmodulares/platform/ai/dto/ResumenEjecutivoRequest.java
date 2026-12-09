package com.cydmodulares.platform.ai.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record ResumenEjecutivoRequest(
        @NotNull LocalDate desde,
        @NotNull LocalDate hasta
) {
}
