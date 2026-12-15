package shelfwise.log;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.List;

public class ActivityLogger {

    private final EventLog<LogEntry> events = new EventLog<>();
    private final Path file;

    public ActivityLogger(Path file) {
        this.file = file;
    }

    public synchronized void log(LogLevel level, String message) {

        LogEntry entry = new LogEntry(
                LocalDateTime.now(), level, message);

        events.add(entry);

        try (BufferedWriter writer = Files.newBufferedWriter(
                file,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND)) {

            writer.write(entry.toString());
            writer.newLine();

        } catch (IOException e) {
            System.err.println(
                    "Could not write activity log: " + e.getMessage());
        }
    }

    public List<LogEntry> last(int n) {
        return events.last(n);
    }
}
