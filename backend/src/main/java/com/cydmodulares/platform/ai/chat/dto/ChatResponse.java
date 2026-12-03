package com.cydmodulares.platform.ai.chat.dto;

import java.util.List;

public record ChatResponse(
        Long id,
        String answer,
        List<SourceCitation> citations,
        String provider,
        boolean grounded
) {
}
