package shelfwise.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

public class ReturnRequest extends LibraryRequest {

    private final Book book;
    private final int lateDays;

    public ReturnRequest(String id, String memberName,
                         LocalDateTime createdAt, Book book,
                         int lateDays) {
        super(id, memberName, createdAt);

        if (lateDays < 0) {
            throw new IllegalArgumentException(
                    "Late days cannot be negative");
        }

        this.book = Objects.requireNonNull(book);
        this.lateDays = lateDays;
    }

    public Book getBook() {
        return book;
    }

    public int getLateDays() {
        return lateDays;
    }

    @Override
    public RequestType getType() {
        return RequestType.RETURN;
    }

    @Override
    public Map<Book, Integer> getRequiredCopies() {
        return Map.of();
    }

    @Override
    public Map<Book, Integer> getCopyChanges() {
        return Map.of(book, 1);
    }

    @Override
    public BigDecimal getFee() {
        return new BigDecimal("0.50")
                .multiply(BigDecimal.valueOf(lateDays));
    }

    @Override
    public String toString() {
        return super.toString() + " | " + book.title()
                + " | Late days: " + lateDays;
    }
}
