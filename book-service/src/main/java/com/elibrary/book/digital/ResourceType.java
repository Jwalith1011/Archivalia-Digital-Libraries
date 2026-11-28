package com.elibrary.book.digital;

import java.util.Arrays;
import java.util.Optional;

public enum ResourceType {
    RESEARCH_PAPER,
    EBOOK,
    JOURNAL,
    PDF_DOCUMENT;

    public static Optional<ResourceType> fromString(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        return Arrays.stream(values())
                .filter(t -> t.name().equals(normalized))
                .findFirst();
    }
}
