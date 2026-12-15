package shelfwise.log;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public record LogEntry(
        LocalDateTime time,
        LogLevel level,
        String message
) {
    @Override
    public String toString() {
        return time.format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                + " [" + level + "] " + message;
    }
}
