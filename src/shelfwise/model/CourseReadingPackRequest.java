package shelfwise.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.stream.Collectors;

public class CourseReadingPackRequest extends LibraryRequest {

    private final List<Book> books;

    public CourseReadingPackRequest(String id, String memberName,
                                   LocalDateTime createdAt,
                                   List<Book> books) {
        super(id, memberName, createdAt);

        if (books == null || books.size() < 2
                || books.size() > 3
                || books.stream().anyMatch(b -> b == null)
                || new HashSet<>(books).size() != books.size()) {
            throw new IllegalArgumentException(
                    "Reading pack must contain 2 or 3 different books");
        }

        this.books = List.copyOf(books);
    }

    public List<Book> getBooks() {
        return books;
    }

    @Override
    public RequestType getType() {
        return RequestType.READING_PACK;
    }

    @Override
    public Map<Book, Integer> getRequiredCopies() {
        Map<Book, Integer> required = new LinkedHashMap<>();

        for (Book book : books) {
            required.put(book, 1);
        }

        return required;
    }

    @Override
    public Map<Book, Integer> getCopyChanges() {
        Map<Book, Integer> changes = new LinkedHashMap<>();

        for (Book book : books) {
            changes.put(book, -1);
        }

        return changes;
    }

    @Override
    public BigDecimal getFee() {
        return new BigDecimal("1.50")
                .multiply(BigDecimal.valueOf(books.size()));
    }

    @Override
    public String toString() {
        return super.toString() + " | "
                + books.stream()
                       .map(Book::title)
                       .collect(Collectors.joining(", "));
    }
}
