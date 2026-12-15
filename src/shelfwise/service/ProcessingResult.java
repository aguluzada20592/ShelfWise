package shelfwise.service;

import shelfwise.model.LibraryRequest;

import java.math.BigDecimal;

public record ProcessingResult(
        LibraryRequest request,
        String deskName,
        boolean success,
        BigDecimal income,
        String message
) {
}
