package shelfwise.io;

import shelfwise.model.*;
import shelfwise.service.LibraryEngine;
import shelfwise.service.ProcessingResult;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class StateManager {

    public void save(LibraryEngine engine, Path file)
            throws IOException {

        LibraryEngine.State state = engine.snapshot();

        try (BufferedWriter writer =
                     Files.newBufferedWriter(file)) {

            writeRow(writer, "SHELFWISE", "1");

            writeRow(writer, "BUDGET",
                    state.budget().toPlainString());

            for (Book book : state.copies().keySet()
                    .stream()
                    .sorted(java.util.Comparator.comparing(Book::isbn))
                    .toList()) {

                writeRow(writer,
                        "BOOK",
                        book.isbn(),
                        book.title(),
                        book.author(),
                        book.genre().name(),
                        book.price().toPlainString(),
                        String.valueOf(state.copies().get(book)));
            }

            for (LibraryRequest request : state.pending()) {

                List<String> fields = new ArrayList<>();

                fields.add("REQUEST");
                fields.addAll(requestFields(request));

                writeRow(writer, fields.toArray(String[]::new));
            }

            for (ProcessingResult result : state.history()) {

                List<String> fields = new ArrayList<>();

                fields.add("RESULT");
                fields.add(String.valueOf(result.success()));
                fields.add(result.deskName());
                fields.add(result.income().toPlainString());
                fields.add(result.message());
                fields.addAll(requestFields(result.request()));

                writeRow(writer, fields.toArray(String[]::new));
            }

            writeRow(writer, "END");
        }
    }

    public void load(LibraryEngine engine, Path file)
            throws IOException {

        LibraryEngine.State state = read(file);

        engine.restore(state);
    }

    public LibraryEngine.State read(Path file)
            throws IOException {

        Map<Book, Integer> copies = new LinkedHashMap<>();
        Map<String, Book> books = new LinkedHashMap<>();

        List<LibraryRequest> pending = new ArrayList<>();
        List<ProcessingResult> history = new ArrayList<>();

        BigDecimal budget;

        try (BufferedReader reader =
                     Files.newBufferedReader(file)) {

            String[] header = readRow(reader.readLine());

            require(header.length == 2
                            && header[0].equals("SHELFWISE")
                            && header[1].equals("1"),
                    "Invalid save file header");

            String[] budgetRow = readRow(reader.readLine());

            require(budgetRow.length == 2
                            && budgetRow[0].equals("BUDGET"),
                    "Missing budget");

            budget = new BigDecimal(budgetRow[1]);

            require(budget.signum() >= 0,
                    "Budget cannot be negative");

            boolean ended = false;
            boolean requestsStarted = false;

            String line;

            while ((line = reader.readLine()) != null) {

                String[] fields = readRow(line);

                switch (fields[0]) {

                    case "BOOK" -> {

                        require(!requestsStarted,
                                "Books must appear before requests");

                        require(fields.length == 7,
                                "Invalid book entry");

                        Book book = new Book(
                                fields[1],
                                fields[2],
                                fields[3],
                                Genre.valueOf(fields[4]),
                                new BigDecimal(fields[5]));

                        int quantity =
                                Integer.parseInt(fields[6]);

                        require(quantity >= 0,
                                "Negative book quantity");

                        require(!books.containsKey(book.isbn()),
                                "Duplicate ISBN");

                        books.put(book.isbn(), book);
                        copies.put(book, quantity);
                    }

                    case "REQUEST" -> {

                        requestsStarted = true;

                        LibraryRequest request = parseRequest(
                                Arrays.copyOfRange(
                                        fields, 1, fields.length),
                                books);

                        pending.add(request);
                    }

                    case "RESULT" -> {

                        requestsStarted = true;

                        require(fields.length >= 10,
                                "Invalid history entry");

                        require(fields[1].equals("true")
                                        || fields[1].equals("false"),
                                "Invalid result status");

                        boolean success =
                                Boolean.parseBoolean(fields[1]);

                        BigDecimal income =
                                new BigDecimal(fields[3]);

                        require(income.signum() >= 0,
                                "Invalid income");

                        LibraryRequest request = parseRequest(
                                Arrays.copyOfRange(
                                        fields, 5, fields.length),
                                books);

                        BigDecimal expectedIncome = success
                                ? request.getFee()
                                : BigDecimal.ZERO;

                        require(income.compareTo(expectedIncome) == 0,
                                "Inconsistent request income");

                        history.add(new ProcessingResult(
                                request,
                                fields[2],
                                success,
                                income,
                                fields[4]));
                    }

                    case "END" -> {

                        require(fields.length == 1,
                                "Invalid end marker");

                        ended = true;
                    }

                    default -> throw new IOException(
                            "Unknown entry: " + fields[0]);
                }

                if (ended) {
                    break;
                }
            }

            require(ended, "Incomplete save file");

            require(reader.readLine() == null,
                    "Unexpected data after end marker");

            return new LibraryEngine.State(
                    copies, budget, pending, history);

        } catch (IllegalArgumentException | DateTimeException e) {

            throw new IOException(
                    "Invalid save file: " + e.getMessage(), e);
        }
    }

    private List<String> requestFields(LibraryRequest request) {

        List<String> fields = new ArrayList<>();

        fields.add(request.getType().name());
        fields.add(request.getId());
        fields.add(request.getMemberName());
        fields.add(request.getCreatedAt().toString());

        switch (request.getType()) {

            case BORROW -> fields.add(
                    ((BorrowRequest) request).getBook().isbn());

            case RETURN -> {

                ReturnRequest returned = (ReturnRequest) request;

                fields.add(returned.getBook().isbn());
                fields.add(String.valueOf(returned.getLateDays()));
            }

            case RESERVATION -> fields.add(
                    ((ReservationRequest) request).getBook().isbn());

            case READING_PACK -> {

                CourseReadingPackRequest pack =
                        (CourseReadingPackRequest) request;

                for (Book book : pack.getBooks()) {
                    fields.add(book.isbn());
                }
            }
        }

        return fields;
    }

    private LibraryRequest parseRequest(
            String[] fields, Map<String, Book> books)
            throws IOException {

        require(fields.length >= 5,
                "Incomplete request entry");

        RequestType type = RequestType.valueOf(fields[0]);

        String id = fields[1];
        String member = fields[2];

        LocalDateTime createdAt =
                LocalDateTime.parse(fields[3]);

        return switch (type) {

            case BORROW -> {

                require(fields.length == 5,
                        "Invalid borrow request");

                yield new BorrowRequest(
                        id, member, createdAt,
                        findBook(books, fields[4]));
            }

            case RETURN -> {

                require(fields.length == 6,
                        "Invalid return request");

                yield new ReturnRequest(
                        id, member, createdAt,
                        findBook(books, fields[4]),
                        Integer.parseInt(fields[5]));
            }

            case RESERVATION -> {

                require(fields.length == 5,
                        "Invalid reservation request");

                yield new ReservationRequest(
                        id, member, createdAt,
                        findBook(books, fields[4]));
            }

            case READING_PACK -> {

                require(fields.length == 6
                                || fields.length == 7,
                        "Invalid reading pack request");

                List<Book> pack = new ArrayList<>();

                for (int i = 4; i < fields.length; i++) {
                    pack.add(findBook(books, fields[i]));
                }

                yield new CourseReadingPackRequest(
                        id, member, createdAt, pack);
            }
        };
    }

    private Book findBook(Map<String, Book> books, String isbn)
            throws IOException {

        Book book = books.get(isbn);

        require(book != null, "Unknown book ISBN: " + isbn);

        return book;
    }

    private void require(boolean condition, String message)
            throws IOException {

        if (!condition) {
            throw new IOException(message);
        }
    }

    private void writeRow(
            BufferedWriter writer, String... fields)
            throws IOException {

        for (int i = 0; i < fields.length; i++) {

            if (i > 0) {
                writer.write('\t');
            }

            writer.write(escape(fields[i]));
        }

        writer.newLine();
    }

    private String[] readRow(String line)
            throws IOException {

        require(line != null && !line.isBlank(),
                "Missing or empty save entry");

        String[] fields = line.split("\t", -1);

        for (int i = 0; i < fields.length; i++) {
            fields[i] = unescape(fields[i]);
        }

        return fields;
    }

    private String escape(String value) {

        return value.replace("\\", "\\\\")
                .replace("\t", "\\t")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private String unescape(String value)
            throws IOException {

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char ch = value.charAt(i);

            if (ch != '\\') {
                result.append(ch);
                continue;
            }

            require(i + 1 < value.length(),
                    "Invalid escaped field");

            char next = value.charAt(++i);

            switch (next) {

                case '\\' -> result.append('\\');

                case 't' -> result.append('\t');

                case 'n' -> result.append('\n');

                case 'r' -> result.append('\r');

                default -> throw new IOException(
                        "Invalid escape sequence");
            }
        }

        return result.toString();
    }
}
