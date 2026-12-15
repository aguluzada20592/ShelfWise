import shelfwise.model.*;
import shelfwise.service.*;
import shelfwise.exception.*;
import shelfwise.log.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class EngineTests {

    private static int passed = 0;

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("FAILED: " + name);
        }

        passed++;
        System.out.println("PASS: " + name);
    }

    public static void main(String[] args) throws Exception {

        Book b1 = new Book("001", "Effective Java",
                "Joshua Bloch", Genre.PROGRAMMING,
                new BigDecimal("20.00"));

        Book b2 = new Book("002", "Clean Code",
                "Robert Martin", Genre.PROGRAMMING,
                new BigDecimal("10.00"));

        LocalDateTime now = LocalDateTime.now();

        LibraryRequest r1 =
                new BorrowRequest("R1", "Ali", now, b1);

        LibraryRequest r2 =
                new CourseReadingPackRequest(
                        "R2", "Nigar", now, List.of(b1, b2));

        LibraryRequest r3 =
                new ReturnRequest("R3", "Murad", now, b2, 3);

        LibraryRequest r4 =
                new ReservationRequest("R4", "Leyla", now, b2);

        InventoryManager defaults =
                DefaultCatalog.createInventory();

        check(defaults.getBooks().size() >= 6,
                "Default catalog contains six books");

        check(defaults.getBudget()
                        .compareTo(new BigDecimal("500.00")) == 0,
                "Default starting budget");

        RequestQueue queue = new RequestQueue();

        check(queue.isEmpty(), "New queue is empty");
        check(queue.poll() == null, "Empty queue poll");
        check(queue.peek() == null, "Empty queue peek");

        queue.offer(r1);
        queue.offer(r2);
        queue.offer(r3);

        check(queue.size() == 3, "Queue size");
        check(queue.peek() == r1, "Queue front");
        check(queue.size() == 3, "Peek preserves queue");

        check(queue.poll() == r1, "FIFO first request");
        check(queue.poll() == r2, "FIFO second request");
        check(queue.poll() == r3, "FIFO third request");

        check(queue.isEmpty(), "Queue empty after processing");

        queue.replaceAll(List.of(r3, r1, r2));

        check(queue.snapshot().equals(List.of(r3, r1, r2)),
                "Queue replacement preserves order");

        queue.clear();

        check(queue.isEmpty(), "Queue clear");

        EventLog<String> genericLog = new EventLog<>();

        genericLog.add("First");
        genericLog.add("Second");
        genericLog.add("Third");

        check(genericLog.size() == 3, "Generic log size");

        check(genericLog.last(2)
                        .equals(List.of("Second", "Third")),
                "Generic log recent entries");

        check(genericLog.last(10).size() == 3,
                "Generic log handles large entry count");

        check(genericLog.last(0).isEmpty(),
                "Generic log zero entries");

        Path logFile = Files.createTempFile(
                "shelfwise-engine-", ".log");

        LibraryEngine engine = new LibraryEngine(
                new InventoryManager(
                        Map.of(b1, 2, b2, 0),
                        new BigDecimal("100.00")),
                logFile
        );

        try {
            check(engine.getPendingCount() == 0,
                    "Engine starts with empty queue");

            check(engine.processNext() == null,
                    "Process empty queue");

            engine.enqueue(r1);
            engine.enqueue(r2);
            engine.enqueue(r3);
            engine.enqueue(r4);

            check(engine.getPendingCount() == 4,
                    "Engine enqueues requests");

            check(engine.getPendingRequests()
                            .equals(List.of(r1, r2, r3, r4)),
                    "Engine preserves FIFO order");

            ProcessingResult first = engine.processNext();

            check(first.success(), "Borrow succeeds");

            check(first.request().getId().equals("R1"),
                    "First request selected");

            check(first.deskName().equals("Borrow Desk"),
                    "Correct borrow desk");

            check(engine.getCopies(b1) == 1,
                    "Borrow decreases inventory");

            check(engine.getBudget()
                            .compareTo(new BigDecimal("102.00")) == 0,
                    "Borrow increases budget");

            BigDecimal previousBudget = engine.getBudget();

            try {
                engine.processNext();
                throw new AssertionError(
                        "Expected insufficient copies");
            } catch (InsufficientCopiesException e) {
                check(true, "Reading pack failure");
            }

            check(engine.getCopies(b1) == 1,
                    "Failed pack preserves first book");

            check(engine.getCopies(b2) == 0,
                    "Failed pack preserves second book");

            check(engine.getBudget().equals(previousBudget),
                    "Failed pack preserves budget");

            check(engine.getFailedCount() == 1,
                    "Failed request counted");

            check(engine.getPendingCount() == 2,
                    "Failed request removed from queue");

            ProcessingResult third = engine.processNext();

            check(third.success(), "Return succeeds");

            check(third.deskName().equals("Return Desk"),
                    "Correct return desk");

            check(engine.getCopies(b2) == 1,
                    "Return increases inventory");

            check(engine.getBudget()
                            .compareTo(new BigDecimal("103.50")) == 0,
                    "Late fine increases budget");

            ProcessingResult fourth = engine.processNext();

            check(fourth.success(), "Reservation succeeds");

            check(fourth.deskName().equals("Reservation Desk"),
                    "Correct reservation desk");

            check(engine.getCopies(b2) == 0,
                    "Reservation decreases inventory");

            check(engine.getProcessedCount() == 3,
                    "Successful requests counted");

            check(engine.getHistory().size() == 4,
                    "Complete processing history");

            check(engine.getPendingCount() == 0,
                    "All requests processed");

            engine.orderCopies(b2, 2);

            check(engine.getCopies(b2) == 2,
                    "Restock increases inventory");

            check(engine.getBudget()
                            .compareTo(new BigDecimal("86.50")) == 0,
                    "Restock deducts correct cost");

            previousBudget = engine.getBudget();

            try {
                engine.orderCopies(b1, 100);
                throw new AssertionError(
                        "Expected insufficient budget");
            } catch (InsufficientBudgetException e) {
                check(true, "Insufficient budget rejected");
            }

            check(engine.getBudget().equals(previousBudget),
                    "Failed restock preserves budget");

            check(engine.getCopies(b1) == 1,
                    "Failed restock preserves inventory");

            try {
                engine.orderCopies(b1, -2);
                throw new AssertionError(
                        "Expected invalid quantity");
            } catch (IllegalArgumentException e) {
                check(true, "Negative restock rejected");
            }

            engine.enqueue(r1);
            engine.enqueue(r3);

            LibraryEngine.State saved = engine.snapshot();

            engine.processNext();

            engine.restore(saved);

            check(engine.getPendingRequests()
                            .equals(List.of(r1, r3)),
                    "State restore preserves queue order");

            check(engine.getBudget().equals(saved.budget()),
                    "State restore preserves budget");

            check(engine.getCopies(b1) == 1,
                    "State restore preserves inventory");

            check(engine.getHistory().size() == 4,
                    "State restore preserves history");

            check(!engine.getRecentLog(10).isEmpty(),
                    "Activity log contains entries");

            check(Files.size(logFile) > 0,
                    "Activity log written to file");

            check(Files.readString(logFile).contains("[ERROR]"),
                    "Activity log records errors");

            RequestGenerator generator = new RequestGenerator(
                    new Object(),
                    engine::getBooks,
                    engine::enqueue
            );

            check(generator.createRandomRequest(List.of()) == null,
                    "Generator handles empty catalog");

            boolean validRequests = true;

            for (int i = 0; i < 100; i++) {
                LibraryRequest request =
                        generator.createRandomRequest(engine.getBooks());

                if (request == null
                        || request.getId().isBlank()
                        || request.getMemberName().isBlank()) {
                    validRequests = false;
                    break;
                }
            }

            check(validRequests,
                    "Generator creates valid random requests");

            int initialPending = engine.getPendingCount();

            engine.startGenerator();

            check(engine.isGeneratorRunning(),
                    "Background thread starts");

            long deadline = System.nanoTime()
                    + 12_000_000_000L;

            while (engine.getPendingCount() == initialPending
                    && System.nanoTime() < deadline) {
                Thread.sleep(100);
            }

            check(engine.getPendingCount() > initialPending,
                    "Background thread generates requests");

            engine.stopGenerator();

            check(!engine.isGeneratorRunning(),
                    "Background thread stops cleanly");

        } finally {
            engine.stopGenerator();
            Files.deleteIfExists(logFile);
        }

        System.out.println();
        System.out.println("ALL " + passed + " ENGINE TESTS PASSED");
    }
}
