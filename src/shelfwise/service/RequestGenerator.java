package shelfwise.service;

import shelfwise.model.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class RequestGenerator implements Runnable {

    private final Object stateLock;
    private final Supplier<List<Book>> catalog;
    private final Consumer<LibraryRequest> onArrival;
    private final Random random = new Random();

    private volatile boolean running = true;

    private final List<String> members = List.of(
            "Aysel M.",
            "Murad K.",
            "Nigar A.",
            "Leyla H.",
            "Ali R.",
            "Kamran S.",
            "Elvin T.",
            "Amina V.",
            "Orkhan B.",
            "Sabina N."
    );

    public RequestGenerator(
            Object stateLock,
            Supplier<List<Book>> catalog,
            Consumer<LibraryRequest> onArrival) {

        this.stateLock = Objects.requireNonNull(stateLock);
        this.catalog = Objects.requireNonNull(catalog);
        this.onArrival = Objects.requireNonNull(onArrival);
    }

    public LibraryRequest createRandomRequest(List<Book> books) {

        if (books.isEmpty()) {
            return null;
        }

        String id = "R-" + UUID.randomUUID();
        String member = members.get(random.nextInt(members.size()));
        LocalDateTime now = LocalDateTime.now();

        Book book = books.get(random.nextInt(books.size()));

        int type = random.nextInt(books.size() >= 2 ? 4 : 3);

        return switch (type) {
            case 0 -> new BorrowRequest(
                    id, member, now, book);

            case 1 -> new ReturnRequest(
                    id, member, now, book, random.nextInt(8));

            case 2 -> new ReservationRequest(
                    id, member, now, book);

            case 3 -> new CourseReadingPackRequest(
                    id, member, now, createReadingPack(books));

            default -> throw new IllegalStateException(
                    "Invalid request type");
        };
    }

    private List<Book> createReadingPack(List<Book> books) {

        List<Book> shuffled = new ArrayList<>(books);

        Collections.shuffle(shuffled, random);

        int quantity = books.size() >= 3
                ? 2 + random.nextInt(2)
                : 2;

        return List.copyOf(shuffled.subList(0, quantity));
    }

    @Override
    public void run() {

        while (running) {

            try {
                Thread.sleep(4000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }

            synchronized (stateLock) {

                if (!running) {
                    break;
                }

                LibraryRequest request =
                        createRandomRequest(catalog.get());

                if (request != null) {
                    onArrival.accept(request);
                }
            }
        }

        running = false;
    }

    public void stop() {
        running = false;
    }

    public boolean isRunning() {
        return running;
    }
}
