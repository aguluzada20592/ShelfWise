package shelfwise.service;

import shelfwise.model.Book;
import shelfwise.model.LibraryRequest;
import shelfwise.exception.InsufficientCopiesException;
import shelfwise.exception.InsufficientBudgetException;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Comparator;
import java.util.Set;

public class InventoryManager {

    private final HashMap<Book, Integer> inventory;
    private BigDecimal budget;

    public InventoryManager(Map<Book, Integer> initialInventory,
                            BigDecimal initialBudget) {

        if (initialInventory == null || initialBudget == null
                || initialBudget.signum() < 0) {
            throw new IllegalArgumentException("Invalid initial inventory");
        }

        inventory = new HashMap<>();
        Set<String> isbns = new HashSet<>();

        for (Map.Entry<Book, Integer> entry : initialInventory.entrySet()) {
            if (entry.getKey() == null
                    || entry.getValue() == null
                    || entry.getValue() < 0
                    || !isbns.add(entry.getKey().isbn())) {
                throw new IllegalArgumentException("Invalid book inventory");
            }

            inventory.put(entry.getKey(), entry.getValue());
        }

        budget = initialBudget;
    }

    public synchronized BigDecimal getBudget() {
        return budget;
    }

    public synchronized List<Book> getBooks() {
        return inventory.keySet().stream()
                .sorted(Comparator.comparing(Book::title)
                        .thenComparing(Book::isbn))
                .toList();
    }

    public synchronized Book findBook(String isbn) {
        return inventory.keySet().stream()
                .filter(book -> book.isbn().equals(isbn))
                .findFirst()
                .orElse(null);
    }

    public synchronized int getCopies(Book book) {
        requireBook(book);
        return inventory.get(book);
    }

    private void requireBook(Book book) {
        if (!inventory.containsKey(book)) {
            throw new IllegalArgumentException("Unknown book");
        }
    }

    public synchronized boolean hasCopies(Map<Book, Integer> needed) {
        for (Map.Entry<Book, Integer> entry : needed.entrySet()) {
            if (!inventory.containsKey(entry.getKey())
                    || entry.getValue() < 0
                    || inventory.get(entry.getKey()) < entry.getValue()) {
                return false;
            }
        }

        return true;
    }

    public synchronized void applyRequest(LibraryRequest request)
            throws InsufficientCopiesException {

        if (!hasCopies(request.getRequiredCopies())) {
            throw new InsufficientCopiesException(
                    "Not enough copies for " + request.getId());
        }

        Map<Book, Integer> updated = new HashMap<>(inventory);

        for (Map.Entry<Book, Integer> entry :
                request.getCopyChanges().entrySet()) {

            Book book = entry.getKey();
            requireBook(book);

            long result = (long) updated.get(book) + entry.getValue();

            if (result < 0) {
                throw new InsufficientCopiesException(
                        "Not enough copies of " + book.title());
            }

            if (result > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Copy limit exceeded");
            }

            updated.put(book, (int) result);
        }

        BigDecimal fee = request.getFee();

        if (fee == null || fee.signum() < 0) {
            throw new IllegalArgumentException("Invalid request fee");
        }

        inventory.putAll(updated);
        budget = budget.add(fee);
    }

    public synchronized void orderCopies(Book book, int quantity)
            throws InsufficientBudgetException {

        requireBook(book);

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be positive");
        }

        BigDecimal cost = book.price()
                .multiply(BigDecimal.valueOf(quantity));

        if (budget.compareTo(cost) < 0) {
            throw new InsufficientBudgetException(
                    "Not enough budget to order copies");
        }

        long result = (long) inventory.get(book) + quantity;

        if (result > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Copy limit exceeded");
        }

        inventory.put(book, (int) result);
        budget = budget.subtract(cost);
    }
}
