package shelfwise.ui;

import shelfwise.model.Book;
import shelfwise.model.LibraryRequest;
import shelfwise.service.LibraryEngine;
import shelfwise.service.ProcessingResult;
import shelfwise.service.StatisticsService;
import shelfwise.io.StateManager;
import shelfwise.exception.InsufficientCopiesException;
import shelfwise.exception.InsufficientBudgetException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class ConsoleMenu {

    private final LibraryEngine engine;
    private final Scanner scanner;
    private final StateManager stateManager = new StateManager();
    private final StatisticsService statistics = new StatisticsService();

    public ConsoleMenu(LibraryEngine engine, Scanner scanner) {
        this.engine = engine;
        this.scanner = scanner;
    }

    public void run() {

        while (true) {

            printMenu();

            try {
                int option = readInt("Choose an option: ");

                switch (option) {

                    case 1 -> viewPendingRequests();

                    case 2 -> processNextRequest();

                    case 3 -> viewInventory();

                    case 4 -> orderCopies();

                    case 5 -> viewActivityLog();

                    case 6 -> System.out.println(
                            statistics.generateReport(engine));

                    case 7 -> saveState();

                    case 8 -> loadState();

                    case 0 -> {
                        System.out.println(
                                "Closing ShelfWise. Goodbye!");
                        return;
                    }

                    default -> throw new IllegalArgumentException(
                            "Please choose a valid menu option");
                }

            } catch (NoSuchElementException e) {
                System.out.println("\nClosing ShelfWise. Goodbye!");
                return;

            } catch (IllegalArgumentException | IOException e) {
                System.out.println("[ERROR] " + e.getMessage());
                engine.logError(e.getMessage());
            }
        }
    }

    private void printMenu() {

        LibraryEngine.State state = engine.snapshot();

        long processed = state.history().stream()
                .filter(ProcessingResult::success)
                .count();

        long failed = state.history().stream()
                .filter(result -> !result.success())
                .count();

        System.out.println();
        System.out.println(
                "============================================================");
        System.out.println(
                "                  SHELFWISE CITY LIBRARY");

        System.out.printf(
                Locale.US,
                " Pending: %d | Budget: $%.2f | Processed: %d | Failed: %d%n",
                state.pending().size(),
                state.budget(),
                processed,
                failed);

        System.out.println(
                "============================================================");

        System.out.println(" 1. View Pending Requests");
        System.out.println(" 2. Process Next Request");
        System.out.println(" 3. View Inventory & Budget");
        System.out.println(" 4. Order New Copies");
        System.out.println(" 5. View Activity Log");
        System.out.println(" 6. Library Statistics");
        System.out.println(" 7. Save State");
        System.out.println(" 8. Load State");
        System.out.println(" 0. Exit");

        System.out.println(
                "============================================================");
    }

    private int readInt(String prompt) {

        System.out.print(prompt);

        String input = scanner.nextLine().trim();

        try {
            return Integer.parseInt(input);

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Please enter a valid integer");
        }
    }

    private void viewPendingRequests() {

        List<LibraryRequest> requests =
                engine.getPendingRequests();

        System.out.println("\n========== PENDING REQUESTS ==========");

        if (requests.isEmpty()) {
            System.out.println("No pending requests.");
            return;
        }

        for (int i = 0; i < requests.size(); i++) {
            System.out.println(
                    (i + 1) + ". " + requests.get(i));
        }

        System.out.println("Total pending: " + requests.size());
    }

    private void processNextRequest() {

        try {
            ProcessingResult result = engine.processNext();

            if (result == null) {
                System.out.println("[INFO] No pending requests.");
                return;
            }

            System.out.println("[OK] " + result.message());

            result.request().getCopyChanges()
                    .forEach((book, change) ->
                            System.out.printf(
                                    "     %+d copy/copies of \"%s\"%n",
                                    change, book.title()));

            System.out.printf(
                    Locale.US,
                    "     Budget: $%.2f%n",
                    engine.getBudget());

        } catch (InsufficientCopiesException
                 | IllegalArgumentException e) {

            System.out.println("[ERROR] " + e.getMessage());
        }
    }

    private void viewInventory() {

        LibraryEngine.State state = engine.snapshot();

        System.out.println("\n================ INVENTORY ================");

        System.out.printf(
                Locale.US,
                "Library budget: $%.2f%n%n",
                state.budget());

        state.copies().keySet().stream()
                .sorted(java.util.Comparator.comparing(Book::title)
                        .thenComparing(Book::isbn))
                .forEach(book -> {

                    System.out.println(book.title());

                    System.out.println(
                            "  Author: " + book.author());

                    System.out.println(
                            "  ISBN: " + book.isbn());

                    System.out.println(
                            "  Genre: " + book.genre());

                    System.out.println(
                            "  Available copies: "
                                    + state.copies().get(book));

                    System.out.printf(
                            Locale.US,
                            "  Price per copy: $%.2f%n%n",
                            book.price());
                });
    }

    private void orderCopies() {

        List<Book> books = engine.getBooks();

        System.out.println("\n========== ORDER NEW COPIES ==========");

        if (books.isEmpty()) {
            System.out.println("The catalog is empty.");
            return;
        }

        System.out.printf(
                Locale.US,
                "Available budget: $%.2f%n%n",
                engine.getBudget());

        for (int i = 0; i < books.size(); i++) {

            Book book = books.get(i);

            System.out.printf(
                    Locale.US,
                    "%d. %s | $%.2f per copy | Stock: %d%n",
                    i + 1,
                    book.title(),
                    book.price(),
                    engine.getCopies(book));
        }

        System.out.println("0. Cancel");

        int choice = readInt("Choose a book: ");

        if (choice == 0) {
            return;
        }

        if (choice < 1 || choice > books.size()) {
            throw new IllegalArgumentException(
                    "Invalid book selection");
        }

        int quantity = readInt("Enter quantity: ");

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be positive");
        }

        Book book = books.get(choice - 1);

        try {
            engine.orderCopies(book, quantity);

            System.out.printf(
                    Locale.US,
                    "[OK] Ordered %d copies of \"%s\" for $%.2f%n",
                    quantity,
                    book.title(),
                    book.price().multiply(
                            java.math.BigDecimal.valueOf(quantity)));

            System.out.printf(
                    Locale.US,
                    "Remaining budget: $%.2f%n",
                    engine.getBudget());

        } catch (InsufficientBudgetException
                 | IllegalArgumentException e) {

            System.out.println("[ERROR] " + e.getMessage());
        }
    }

    private void viewActivityLog() {

        System.out.println("\n========== ACTIVITY LOG ==========");

        var entries = engine.getRecentLog(10);

        if (entries.isEmpty()) {
            System.out.println("No activity recorded.");
            return;
        }

        entries.forEach(System.out::println);
    }

    private Path readFilePath() {

        System.out.print(
                "File name [library_save.txt]: ");

        String input = scanner.nextLine().trim();

        if (input.isEmpty()) {
            input = "library_save.txt";
        }

        return Path.of(input);
    }

    private void saveState() throws IOException {

        Path file = readFilePath();

        stateManager.save(engine, file);

        engine.logInfo("State saved to " + file);

        System.out.println("[OK] State saved to " + file);
    }

    private void loadState() throws IOException {

        Path file = readFilePath();

        stateManager.load(engine, file);

        engine.logInfo("State loaded from " + file);

        System.out.println("[OK] State loaded from " + file);
    }
}
