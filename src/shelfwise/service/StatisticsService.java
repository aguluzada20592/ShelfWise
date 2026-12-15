package shelfwise.service;

import shelfwise.model.Book;
import shelfwise.model.RequestType;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class StatisticsService {

    public String generateReport(LibraryEngine engine) {

        LibraryEngine.State state = engine.snapshot();

        List<ProcessingResult> history = state.history();

        long processed = history.stream()
                .filter(ProcessingResult::success)
                .count();

        long failed = history.stream()
                .filter(result -> !result.success())
                .count();

        BigDecimal totalIncome = history.stream()
                .filter(ProcessingResult::success)
                .map(ProcessingResult::income)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<RequestType, Long> perType = history.stream()
                .filter(ProcessingResult::success)
                .collect(Collectors.groupingBy(
                        result -> result.request().getType(),
                        Collectors.counting()));

        Map<Book, Long> requestedBooks = history.stream()
                .flatMap(result -> result.request()
                        .getCopyChanges().keySet().stream())
                .collect(Collectors.groupingBy(
                        book -> book,
                        Collectors.counting()));

        String mostRequested = requestedBooks.entrySet()
                .stream()
                .sorted(Comparator
                        .<Map.Entry<Book, Long>>comparingLong(
                                Map.Entry::getValue)
                        .reversed()
                        .thenComparing(entry -> entry.getKey().title())
                        .thenComparing(entry -> entry.getKey().isbn()))
                .findFirst()
                .map(entry -> entry.getKey().title()
                        + " (" + entry.getValue() + " requests)")
                .orElse("No requests processed yet");

        List<Map.Entry<Book, Integer>> lowStock =
                state.copies().entrySet().stream()
                        .filter(entry -> entry.getValue() < 2)
                        .sorted(Comparator
                                .comparing((Map.Entry<Book, Integer> entry)
                                        -> entry.getKey().title())
                                .thenComparing(entry
                                        -> entry.getKey().isbn()))
                        .toList();

        int totalCopies = state.copies().values().stream()
                .mapToInt(Integer::intValue)
                .sum();

        StringBuilder report = new StringBuilder();

        report.append("\n========== LIBRARY STATISTICS ==========\n");

        report.append("Successful requests: ")
                .append(processed).append("\n");

        report.append("Failed requests: ")
                .append(failed).append("\n");

        report.append("Pending requests: ")
                .append(state.pending().size()).append("\n");

        report.append(String.format(
                "Total income: $%.2f%n", totalIncome));

        report.append(String.format(
                "Current budget: $%.2f%n", state.budget()));

        report.append("Catalog titles: ")
                .append(state.copies().size()).append("\n");

        report.append("Total available copies: ")
                .append(totalCopies).append("\n");

        report.append("\nSuccessful requests by type:\n");

        for (RequestType type : RequestType.values()) {
            report.append("  ")
                    .append(type)
                    .append(": ")
                    .append(perType.getOrDefault(type, 0L))
                    .append("\n");
        }

        report.append("\nMost requested book: ")
                .append(mostRequested).append("\n");

        report.append("\nLow-stock books (fewer than 2 copies):\n");

        if (lowStock.isEmpty()) {
            report.append("  None\n");
        } else {
            lowStock.forEach(entry -> report.append("  ")
                    .append(entry.getKey().title())
                    .append(": ")
                    .append(entry.getValue())
                    .append(" copies\n"));
        }

        report.append("========================================\n");

        return report.toString();
    }
}
