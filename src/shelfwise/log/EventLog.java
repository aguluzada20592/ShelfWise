package shelfwise.log;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class EventLog<T> {

    private final List<T> entries = new ArrayList<>();

    public synchronized void add(T item) {
        entries.add(Objects.requireNonNull(item));
    }

    public synchronized List<T> last(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("Invalid entry count");
        }

        int start = Math.max(0, entries.size() - n);

        return List.copyOf(
                entries.subList(start, entries.size()));
    }

    public synchronized List<T> snapshot() {
        return List.copyOf(entries);
    }

    public synchronized int size() {
        return entries.size();
    }
}
