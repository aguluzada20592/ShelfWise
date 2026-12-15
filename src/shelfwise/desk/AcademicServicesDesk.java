package shelfwise.desk;

import shelfwise.model.LibraryRequest;
import shelfwise.model.RequestType;
import shelfwise.service.InventoryManager;
import shelfwise.exception.InsufficientCopiesException;

public class AcademicServicesDesk implements IDesk {

    @Override
    public String getName() {
        return "Academic Services Desk";
    }

    @Override
    public boolean canHandle(LibraryRequest request) {
        return request.getType() == RequestType.READING_PACK;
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
