package shelfwise.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

public class ReservationRequest extends LibraryRequest {

    private final Book book;

    public ReservationRequest(String id, String memberName,
                              LocalDateTime createdAt, Book book) {
        super(id, memberName, createdAt);
        this.book = Objects.requireNonNull(book);
    }

    public Book getBook() {
        return book;
    }

    @Override
    public RequestType getType() {
        return RequestType.RESERVATION;
    }

    @Override
    public Map<Book, Integer> getRequiredCopies() {
        return Map.of(book, 1);
    }

    @Override
    public Map<Book, Integer> getCopyChanges() {
        return Map.of(book, -1);
    }

    @Override
    public BigDecimal getFee() {
        return new BigDecimal("3.00");
    }

    @Override
    public String toString() {
        return super.toString() + " | " + book.title();
    }
}
