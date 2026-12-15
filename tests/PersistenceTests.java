import shelfwise.model.*;
import shelfwise.service.*;
import shelfwise.io.StateManager;
import shelfwise.exception.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.List;
import java.util.Map;

public class PersistenceTests {

    private static int passed = 0;

    private static void check(boolean condition, String name) {

        if (!condition) {
            throw new AssertionError("FAILED: " + name);
        }

        passed++;
        System.out.println("PASS: " + name);
    }

    public static void main(String[] args) throws Exception {

        Path logFile = Files.createTempFile(
                "shelfwise-persistence-", ".log");

        Path saveFile = Files.createTempFile(
                "shelfwise-save-", ".txt");

        Path corruptFile = Files.createTempFile(
                "shelfwise-corrupt-", ".txt");

        Book b1 = new Book(
                "001", "Effective Java", "Joshua Bloch",
                Genre.PROGRAMMING, new BigDecimal("20.00"));

        Book b2 = new Book(
                "002", "Clean Code", "Robert C. Martin",
                Genre.PROGRAMMING, new BigDecimal("10.00"));

        Book b3 = new Book(
                "003", "Algorithms", "Robert Sedgewick",
                Genre.MATHEMATICS, new BigDecimal("30.00"));

        LocalDateTime now = LocalDateTime.now();

        LibraryEngine engine = new LibraryEngine(
                new InventoryManager(
                        Map.of(b1, 3, b2, 0, b3, 2),
                        new BigDecimal("100.00")),
                logFile);

        StateManager manager = new StateManager();

        try {

            engine.enqueue(new BorrowRequest(
                    "R1", "Ali", now, b1));

            engine.processNext();

            engine.enqueue(new CourseReadingPackRequest(
                    "R2", "Nigar", now, List.of(b1, b2)));

            try {
                engine.processNext();
                throw new AssertionError(
                        "Expected insufficient copies");

            } catch (InsufficientCopiesException e) {
                check(true, "Failed request recorded");
            }

            engine.enqueue(new BorrowRequest(
                    "R3", "Ali", now, b3));

            engine.enqueue(new ReturnRequest(
                    "R4", "Murad", now, b2, 4));

            engine.enqueue(new ReservationRequest(
                    "R5", "Leyla", now, b1));

            engine.enqueue(new CourseReadingPackRequest(
                    "R6", "Aysel", now, List.of(b1, b2, b3)));

            LibraryEngine.State original = engine.snapshot();

            manager.save(engine, saveFile);

            check(Files.exists(saveFile),
                    "Save file created");

            check(Files.size(saveFile) > 0,
                    "Save file contains data");

            String contents = Files.readString(saveFile);

            check(contents.contains("SHELFWISE"),
                    "Save format header");

            check(contents.contains("BUDGET"),
                    "Budget saved");

            check(contents.contains("BOOK"),
                    "Catalog saved");

            check(contents.contains("REQUEST"),
                    "Pending requests saved");

            check(contents.contains("RESULT"),
                    "Processing history saved");

            check(contents.contains("END"),
                    "Save file end marker");

            engine.processNext();
            engine.orderCopies(b2, 2);

            check(engine.getPendingCount() == 3,
                    "State changed before loading");

            manager.load(engine, saveFile);

            LibraryEngine.State restored = engine.snapshot();

            check(restored.budget().equals(original.budget()),
                    "Budget restored exactly");

            check(restored.copies().equals(original.copies()),
                    "Inventory restored exactly");

            check(restored.copies().size() == 3,
                    "All catalog books restored");

            check(restored.pending().size() == 4,
                    "All pending requests restored");

            check(restored.pending().stream()
                            .map(LibraryRequest::getId)
                            .toList()
                            .equals(List.of("R3", "R4", "R5", "R6")),
                    "FIFO queue order restored");

            check(restored.pending().get(0)
                            instanceof BorrowRequest,
                    "Borrow request restored");

            check(restored.pending().get(1)
                            instanceof ReturnRequest,
                    "Return request restored");

            check(restored.pending().get(2)
                            instanceof ReservationRequest,
                    "Reservation request restored");

            check(restored.pending().get(3)
                            instanceof CourseReadingPackRequest,
                    "Reading pack request restored");

            ReturnRequest returned =
                    (ReturnRequest) restored.pending().get(1);

            check(returned.getLateDays() == 4,
                    "Return late days preserved");

            check(returned.getBook().equals(b2),
                    "Return book preserved");

            check(returned.getMemberName().equals("Murad"),
                    "Member name preserved");

            check(returned.getCreatedAt().equals(now),
                    "Creation time preserved");

            CourseReadingPackRequest pack =
                    (CourseReadingPackRequest)
                            restored.pending().get(3);

            check(pack.getBooks().equals(List.of(b1, b2, b3)),
                    "Reading pack books preserved");

            check(engine.getProcessedCount() == 1,
                    "Successful history restored");

            check(engine.getFailedCount() == 1,
                    "Failed history restored");

            check(engine.getHistory().size() == 2,
                    "Complete history restored");

            check(engine.getHistory().get(0).income()
                            .compareTo(new BigDecimal("2.00")) == 0,
                    "Income history restored");

            StatisticsService statistics =
                    new StatisticsService();

            String report = statistics.generateReport(engine);

            check(report.contains("Successful requests: 1"),
                    "Statistics successful count");

            check(report.contains("Failed requests: 1"),
                    "Statistics failed count");

            check(report.contains("Pending requests: 4"),
                    "Statistics pending count");

            check(report.contains("Total income: $2.00"),
                    "Statistics total income");

            check(report.contains("Current budget: $102.00"),
                    "Statistics current budget");

            check(report.contains("Catalog titles: 3"),
                    "Statistics catalog size");

            check(report.contains("Total available copies: 4"),
                    "Statistics total copies");

            check(report.contains("BORROW: 1"),
                    "Statistics grouping by type");

            check(report.contains(
                            "Most requested book: Effective Java"),
                    "Statistics most requested book");

            check(report.contains("Clean Code: 0 copies"),
                    "Statistics low-stock books");

            Files.writeString(corruptFile, "INVALID DATA");

            try {
                manager.load(engine, corruptFile);
                throw new AssertionError(
                        "Expected corrupted file rejection");

            } catch (IOException e) {
                check(true, "Corrupted file rejected");
            }

            check(engine.snapshot().equals(restored),
                    "Corrupted load preserves current state");

            Files.writeString(
                    corruptFile, contents + "UNEXPECTED\n");

            try {
                manager.load(engine, corruptFile);
                throw new AssertionError(
                        "Expected trailing data rejection");

            } catch (IOException e) {
                check(true, "Unexpected save data rejected");
            }

            check(engine.snapshot().equals(restored),
                    "Invalid save preserves current state");

            Files.delete(corruptFile);

            try {
                manager.load(engine, corruptFile);
                throw new AssertionError(
                        "Expected missing file rejection");

            } catch (IOException e) {
                check(true, "Missing file handled");
            }

            check(engine.snapshot().equals(restored),
                    "Missing file preserves current state");

            ProcessingResult next = engine.processNext();

            check(next.request().getId().equals("R3"),
                    "Processing resumes in correct order");

            check(next.success(),
                    "Restored request processes successfully");

            check(engine.getCopies(b3) == 1,
                    "Restored request updates inventory");

            check(engine.getBudget()
                            .compareTo(new BigDecimal("104.00")) == 0,
                    "Restored request updates budget");

        } finally {

            engine.stopGenerator();

            Files.deleteIfExists(logFile);
            Files.deleteIfExists(saveFile);
            Files.deleteIfExists(corruptFile);
        }

        System.out.println();
        System.out.println(
                "ALL " + passed + " PERSISTENCE TESTS PASSED");
    }
}
