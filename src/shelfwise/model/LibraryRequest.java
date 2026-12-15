package shelfwise.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

public abstract class LibraryRequest {

    private final String id;
    private final String memberName;
    private final LocalDateTime createdAt;

    protected LibraryRequest(
            String id,
            String memberName,
            LocalDateTime createdAt
    ) {
        if (id == null || id.isBlank()
                || memberName == null || memberName.isBlank()
                || createdAt == null) {
            throw new IllegalArgumentException("Invalid request data");
        }

        this.id = id;
        this.memberName = memberName;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getMemberName() {
        return memberName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public abstract RequestType getType();

    public abstract Map<Book, Integer> getRequiredCopies();

    public abstract Map<Book, Integer> getCopyChanges();

    public abstract BigDecimal getFee();

    @Override
    public String toString() {
        return id + " | " + getType() + " | " + memberName;
    }
}
