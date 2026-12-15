package shelfwise.exception;

public class InsufficientCopiesException extends Exception {
    private static final long serialVersionUID = 1L;

    public InsufficientCopiesException(String message) {
        super(message);
    }
}
