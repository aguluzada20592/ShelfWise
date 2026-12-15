package shelfwise.desk;

import shelfwise.model.LibraryRequest;
import shelfwise.model.RequestType;
import shelfwise.service.InventoryManager;
import shelfwise.exception.InsufficientCopiesException;

public class BorrowDesk implements IDesk {

    @Override
    public String getName() {
        return "Borrow Desk";
    }

    @Override
    public boolean canHandle(LibraryRequest request) {
        return request.getType() == RequestType.BORROW;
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
