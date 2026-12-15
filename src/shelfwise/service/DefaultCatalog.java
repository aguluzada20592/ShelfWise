package shelfwise.service;

import shelfwise.model.Book;
import shelfwise.model.Genre;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DefaultCatalog {

    private DefaultCatalog() {
    }

    public static InventoryManager createInventory() {

        Map<Book, Integer> books = new LinkedHashMap<>();

        books.put(new Book(
                "978-0134685991",
                "Effective Java",
                "Joshua Bloch",
                Genre.PROGRAMMING,
                new BigDecimal("45.00")), 5);

        books.put(new Book(
                "978-0132350884",
                "Clean Code",
                "Robert C. Martin",
                Genre.PROGRAMMING,
                new BigDecimal("38.00")), 4);

        books.put(new Book(
                "978-0262046305",
                "Introduction to Algorithms",
                "Thomas H. Cormen et al.",
                Genre.PROGRAMMING,
                new BigDecimal("65.00")), 3);

        books.put(new Book(
                "978-0131103627",
                "The C Programming Language",
                "Brian W. Kernighan and Dennis M. Ritchie",
                Genre.PROGRAMMING,
                new BigDecimal("35.00")), 2);

        books.put(new Book(
                "978-0141439518",
                "Pride and Prejudice",
                "Jane Austen",
                Genre.FICTION,
                new BigDecimal("15.00")), 6);

        books.put(new Book(
                "978-0553380163",
                "A Brief History of Time",
                "Stephen Hawking",
                Genre.SCIENCE,
                new BigDecimal("22.00")), 3);

        return new InventoryManager(
                books, new BigDecimal("500.00"));
    }
}
