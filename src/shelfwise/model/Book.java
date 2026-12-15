package shelfwise.model;

import java.math.BigDecimal;

public record Book(
        String isbn,
        String title,
        String author,
        Genre genre,
        BigDecimal price
) {
    public Book {
        if (isbn == null || isbn.isBlank()
                || title == null || title.isBlank()
                || author == null || author.isBlank()
                || genre == null
                || price == null
                || price.signum() <= 0) {
            throw new IllegalArgumentException("Invalid book data");
        }
    }
}
