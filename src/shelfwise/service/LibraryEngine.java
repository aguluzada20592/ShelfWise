package shelfwise.service;

import shelfwise.model.*;
import shelfwise.desk.*;
import shelfwise.exception.*;
import shelfwise.log.*;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class LibraryEngine {

    private final Object stateLock = new Object();

    private InventoryManager inventory;

    private final RequestQueue queue = new RequestQueue();

    private final List<IDesk> desks = List.of(
            new BorrowDesk(),
            new ReturnDesk(),
            new ReservationDesk(),
            new AcademicServicesDesk()
    );

    private final List<ProcessingResult> history =
            new ArrayList<>();

    private final ActivityLogger logger;

    private RequestGenerator generator;
    private Thread generatorThread;

    public LibraryEngine() {
        this(DefaultCatalog.createInventory(),
                Path.of("activity.log"));
    }

    public LibraryEngine(
            InventoryManager inventory, Path logFile) {

        this.inventory = Objects.requireNonNull(inventory);
        this.logger = new ActivityLogger(logFile);

        logger.log(LogLevel.INFO, "Library initialized");
    }

    public synchronized void startGenerator() {

        if (generatorThread != null
                && generatorThread.isAlive()) {
            return;
        }

        generator = new RequestGenerator(
                stateLock,
                this::getBooks,
                this::enqueue
        );

        generatorThread = new Thread(
                generator, "ShelfWise-RequestGenerator");

        generatorThread.start();

        logger.log(LogLevel.INFO, "Request generator started");
    }

    public synchronized void stopGenerator() {

        if (generator == null || generatorThread == null) {
            return;
        }

        generator.stop();
        generatorThread.interrupt();

        try {
            generatorThread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        logger.log(LogLevel.INFO, "Request generator stopped");
    }

    public synchronized boolean isGeneratorRunning() {
        return generatorThread != null
                && generatorThread.isAlive();
    }

    public void enqueue(LibraryRequest request) {

        synchronized (stateLock) {

            queue.offer(request);

            logger.log(LogLevel.INFO,
                    "New request: " + request);
        }
    }

    public ProcessingResult processNext()
            throws InsufficientCopiesException {

        synchronized (stateLock) {

            LibraryRequest request = queue.poll();

            if (request == null) {
                logger.log(LogLevel.WARNING,
                        "No pending requests");
                return null;
            }

            String deskName = "None";

            try {
                for (IDesk desk : desks) {

                    if (desk.canHandle(request)) {

                        deskName = desk.getName();

                        desk.handle(request, inventory);

                        String message = request.getId()
                                + " handled by " + deskName
                                + ". Income: $"
                                + request.getFee().toPlainString();

                        ProcessingResult result =
                                new ProcessingResult(
                                        request,
                                        deskName,
                                        true,
                                        request.getFee(),
                                        message);

                        history.add(result);

                        logger.log(LogLevel.INFO, message);

                        return result;
                    }
                }

                throw new IllegalArgumentException(
                        "No desk can handle this request");

            } catch (InsufficientCopiesException
                     | IllegalArgumentException e) {

                String message = "Cannot process "
                        + request.getId() + ": " + e.getMessage();

                history.add(new ProcessingResult(
                        request,
                        deskName,
                        false,
                        BigDecimal.ZERO,
                        message));

                logger.log(LogLevel.ERROR, message);

                throw e;
            }
        }
    }

    public void orderCopies(Book book, int quantity)
            throws InsufficientBudgetException {

        synchronized (stateLock) {

            try {
                inventory.orderCopies(book, quantity);

                logger.log(LogLevel.INFO,
                        "Ordered " + quantity
                                + " copies of " + book.title());

            } catch (InsufficientBudgetException
                     | IllegalArgumentException e) {

                logger.log(LogLevel.ERROR, e.getMessage());

                throw e;
            }
        }
    }

    public List<Book> getBooks() {
        synchronized (stateLock) {
            return inventory.getBooks();
        }
    }

    public int getCopies(Book book) {
        synchronized (stateLock) {
            return inventory.getCopies(book);
        }
    }

    public BigDecimal getBudget() {
        synchronized (stateLock) {
            return inventory.getBudget();
        }
    }

    public int getPendingCount() {
        synchronized (stateLock) {
            return queue.size();
        }
    }

    public List<LibraryRequest> getPendingRequests() {
        synchronized (stateLock) {
            return queue.snapshot();
        }
    }

    public List<ProcessingResult> getHistory() {
        synchronized (stateLock) {
            return List.copyOf(history);
        }
    }

    public long getProcessedCount() {
        synchronized (stateLock) {
            return history.stream()
                    .filter(ProcessingResult::success)
                    .count();
        }
    }

    public long getFailedCount() {
        synchronized (stateLock) {
            return history.stream()
                    .filter(result -> !result.success())
                    .count();
        }
    }

    public List<LogEntry> getRecentLog(int n) {
        return logger.last(n);
    }

    public void logInfo(String message) {
        logger.log(LogLevel.INFO, message);
    }

    public void logError(String message) {
        logger.log(LogLevel.ERROR, message);
    }

    public record State(
            Map<Book, Integer> copies,
            BigDecimal budget,
            List<LibraryRequest> pending,
            List<ProcessingResult> history
    ) {
        public State {
            copies = Map.copyOf(copies);
            pending = List.copyOf(pending);
            history = List.copyOf(history);
        }
    }

    public State snapshot() {

        synchronized (stateLock) {

            Map<Book, Integer> copies =
                    new LinkedHashMap<>();

            for (Book book : inventory.getBooks()) {
                copies.put(book, inventory.getCopies(book));
            }

            return new State(
                    copies,
                    inventory.getBudget(),
                    queue.snapshot(),
                    history);
        }
    }

    public void restore(State state) {

        InventoryManager replacement =
                new InventoryManager(
                        state.copies(), state.budget());

        synchronized (stateLock) {

            queue.replaceAll(state.pending());

            inventory = replacement;

            history.clear();
            history.addAll(state.history());

            logger.log(LogLevel.INFO,
                    "Library state restored");
        }
    }
}
