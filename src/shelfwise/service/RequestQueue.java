package shelfwise.service;

import shelfwise.model.LibraryRequest;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.List;
import java.util.Objects;

public class RequestQueue {

    private final Queue<LibraryRequest> queue =
            new ArrayDeque<>();

    public synchronized boolean offer(LibraryRequest request) {
        return queue.offer(Objects.requireNonNull(request));
    }

    public synchronized LibraryRequest poll() {
        return queue.poll();
    }

    public synchronized LibraryRequest peek() {
        return queue.peek();
    }

    public synchronized int size() {
        return queue.size();
    }

    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }

    public synchronized List<LibraryRequest> snapshot() {
        return List.copyOf(queue);
    }

    public synchronized void replaceAll(
            List<LibraryRequest> requests) {

        Queue<LibraryRequest> replacement =
                new ArrayDeque<>(requests);

        queue.clear();
        queue.addAll(replacement);
    }

    public synchronized void clear() {
        queue.clear();
    }
}
