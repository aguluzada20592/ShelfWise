package shelfwise.desk;

import shelfwise.model.LibraryRequest;
import shelfwise.service.InventoryManager;
import shelfwise.exception.InsufficientCopiesException;

public interface IDesk {

    String getName();

    boolean canHandle(LibraryRequest request);

    void handle(LibraryRequest request, InventoryManager inventory)
            throws InsufficientCopiesException;
}
