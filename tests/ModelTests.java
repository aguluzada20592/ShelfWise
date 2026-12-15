import shelfwise.model.*;
import shelfwise.desk.*;
import shelfwise.service.InventoryManager;
import shelfwise.exception.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class ModelTests {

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
                new BigDecimal("45.00"));

        Book b2 = new Book("002", "Clean Code",
                "Robert Martin", Genre.PROGRAMMING,
                new BigDecimal("38.00"));

        Book b3 = new Book("003", "Algorithms",
                "Robert Sedgewick", Genre.MATHEMATICS,
                new BigDecimal("50.00"));

        LocalDateTime now = LocalDateTime.now();

        BorrowRequest borrow =
                new BorrowRequest("R1", "Ali", now, b1);

        ReturnRequest returned =
                new ReturnRequest("R2", "Murad", now, b1, 4);

        ReservationRequest reservation =
                new ReservationRequest("R3", "Nigar", now, b2);

        CourseReadingPackRequest pack =
                new CourseReadingPackRequest(
                        "R4", "Leyla", now, List.of(b1, b2, b3));

        check(b1.isbn().equals("001"), "Book ISBN");
        check(b1.title().equals("Effective Java"), "Book title");
        check(b1.genre() == Genre.PROGRAMMING, "Book genre");

        check(borrow.getId().equals("R1"), "Request ID");
        check(borrow.getMemberName().equals("Ali"), "Member name");
        check(borrow.getCreatedAt().equals(now), "Creation time");

        check(borrow.getType() == RequestType.BORROW, "Borrow type");
        check(borrow.getRequiredCopies().get(b1) == 1, "Borrow resources");
        check(borrow.getCopyChanges().get(b1) == -1, "Borrow copy change");
        check(borrow.getFee().compareTo(new BigDecimal("2.00")) == 0,
                "Borrow fee");

        check(returned.getType() == RequestType.RETURN, "Return type");
        check(returned.getRequiredCopies().isEmpty(), "Return resources");
        check(returned.getCopyChanges().get(b1) == 1, "Return copy change");
        check(returned.getLateDays() == 4, "Return late days");
        check(returned.getFee().compareTo(new BigDecimal("2.00")) == 0,
                "Return fine");

        check(reservation.getType() == RequestType.RESERVATION,
                "Reservation type");
        check(reservation.getRequiredCopies().get(b2) == 1,
                "Reservation resources");
        check(reservation.getCopyChanges().get(b2) == -1,
                "Reservation copy change");
        check(reservation.getFee().compareTo(new BigDecimal("3.00")) == 0,
                "Reservation fee");

        check(pack.getType() == RequestType.READING_PACK, "Reading pack type");
        check(pack.getBooks().size() == 3, "Reading pack books");
        check(pack.getRequiredCopies().size() == 3, "Reading pack resources");
        check(pack.getCopyChanges().values().stream().allMatch(n -> n == -1),
                "Reading pack copy changes");
        check(pack.getFee().compareTo(new BigDecimal("4.50")) == 0,
                "Reading pack fee");

        List<IDesk> desks = List.of(
                new BorrowDesk(),
                new ReturnDesk(),
                new ReservationDesk(),
                new AcademicServicesDesk()
        );

        List<LibraryRequest> requests =
                List.of(borrow, returned, reservation, pack);

        for (int i = 0; i < requests.size(); i++) {
            LibraryRequest request = requests.get(i);

            check(desks.get(i).canHandle(request),
                    "Correct desk for " + request.getType());

            check(desks.stream()
                            .filter(desk -> desk.canHandle(request))
                            .count() == 1,
                    "Unique desk for " + request.getType());
        }

        InventoryManager inventory = new InventoryManager(
                Map.of(b1, 3, b2, 2, b3, 1),
                new BigDecimal("100.00")
        );

        desks.get(0).handle(borrow, inventory);
        check(inventory.getCopies(b1) == 2, "Borrow processing");

        desks.get(1).handle(returned, inventory);
        check(inventory.getCopies(b1) == 3, "Return processing");

        desks.get(2).handle(reservation, inventory);
        check(inventory.getCopies(b2) == 1, "Reservation processing");

        desks.get(3).handle(pack, inventory);
        check(inventory.getCopies(b1) == 2, "Pack first book");
        check(inventory.getCopies(b2) == 0, "Pack second book");
        check(inventory.getCopies(b3) == 0, "Pack third book");

        check(inventory.getBudget()
                        .compareTo(new BigDecimal("111.50")) == 0,
                "Total request income");

        BigDecimal previousBudget = inventory.getBudget();

        try {
            desks.get(3).handle(pack, inventory);
            throw new AssertionError("Expected insufficient copies");
        } catch (InsufficientCopiesException e) {
            check(true, "Insufficient copies exception");
        }

        check(inventory.getCopies(b1) == 2, "Failed pack preserves copies");
        check(inventory.getBudget().equals(previousBudget),
                "Failed pack preserves budget");

        try {
            inventory.orderCopies(b1, 100);
            throw new AssertionError("Expected insufficient budget");
        } catch (InsufficientBudgetException e) {
            check(true, "Insufficient budget exception");
        }

        check(inventory.getBudget().equals(previousBudget),
                "Failed restock preserves budget");

        try {
            new ReturnRequest("R5", "Ali", now, b1, -1);
            throw new AssertionError("Expected invalid late days");
        } catch (IllegalArgumentException e) {
            check(true, "Negative late days rejected");
        }

        try {
            new CourseReadingPackRequest(
                    "R6", "Ali", now, List.of(b1, b1));
            throw new AssertionError("Expected duplicate book rejection");
        } catch (IllegalArgumentException e) {
            check(true, "Duplicate reading pack books rejected");
        }

        System.out.println();
        System.out.println("ALL " + passed + " MODEL TESTS PASSED");
    }
}
