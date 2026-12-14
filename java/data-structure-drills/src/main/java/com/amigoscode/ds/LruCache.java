package com.amigoscode.ds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Task 3. LRU cache with HashMap plus own doubly linked list, synchronized for thread safety. */
public final class LruCache<K, V> {
    private final int capacity;
    private final Map<K, Node> map = new HashMap<>();
    private final Node head;
    private final Node tail;
    private final class Node {
        K key; V value; Node prev; Node next;
        Node(K k, V v) { key=k; value=v; }
    }
    public LruCache(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        head = new Node(null, null);
        tail = new Node(null, null);
        head.next = tail; tail.prev = head;
    }
    public synchronized Optional<V> get(K key) {
        Objects.requireNonNull(key);
        Node n = map.get(key);
        if (n == null) return Optional.empty();
        moveToFront(n);
        return Optional.of(n.value);
    }
    public synchronized void put(K key, V value) {
        Objects.requireNonNull(key); Objects.requireNonNull(value);
        Node existing = map.get(key);
        if (existing != null) { existing.value = value; moveToFront(existing); return; }
        Node n = new Node(key, value);
        map.put(key, n);
        addToFront(n);
        if (map.size() > capacity) {
            Node lru = tail.prev;
            removeNode(lru);
            map.remove(lru.key);
        }
    }
    public synchronized int size() { return map.size(); }
    public int capacity() { return capacity; }
    public synchronized List<K> keysByRecency() {
        List<K> keys = new ArrayList<>();
        for (Node n = head.next; n != tail; n = n.next) keys.add(n.key);
        return keys;
    }
    private void addToFront(Node n) { n.next = head.next; n.prev = head; head.next.prev = n; head.next = n; }
    private void removeNode(Node n) { n.prev.next = n.next; n.next.prev = n.prev; }
    private void moveToFront(Node n) { removeNode(n); addToFront(n); }
}
