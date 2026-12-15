package shelfwise.desk;

import shelfwise.model.LibraryRequest;
import shelfwise.model.RequestType;
import shelfwise.service.InventoryManager;
import shelfwise.exception.InsufficientCopiesException;

public class ReservationDesk implements IDesk {

    @Override
    public String getName() {
        return "Reservation Desk";
    }

    @Override
    public boolean canHandle(LibraryRequest request) {
        return request.getType() == RequestType.RESERVATION;
    }

    @Override
    public void handle(LibraryRequest request,
                       InventoryManager inventory)
            throws InsufficientCopiesException {

        if (!canHandle(request)) {
            throw new IllegalArgumentException("Unsupported request");
        }

        inventory.applyRequest(request);
    }
}
