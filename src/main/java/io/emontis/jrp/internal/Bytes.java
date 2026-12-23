package io.emontis.jrp.internal;

import java.util.Arrays;

// a ByteArrayOutputStream without its synchronization, that allows access to its content
final class Bytes {

    // some virtual machines cannot create larger arrays
    private static final int MAX_SIZE = Integer.MAX_VALUE - 8;

    private byte[] data;

    private int size;

    Bytes(final long capacity) {
        this.data = new byte[(int) Math.min(capacity, MAX_SIZE)];
    }

    // valid up to size(), and until something is added
    byte[] data() {
        return this.data;
    }

    int size() {
        return this.size;
    }

    void clear() {
        this.size = 0;
    }

    void add(final int value) {
        reserve(1);
        this.data[this.size++] = (byte) value;
    }

    void add(final byte[] source, final int from, final int to) {
        reserve(to - from);
        System.arraycopy(source, from, this.data, this.size, to - from);
        this.size += to - from;
    }

    // adds a character in UTF-8
    void addCharacter(final int character) {
        if (character < 0x80) {
            add(character);
            return;
        }
        final int size = Text.size(character);
        add((0xF00 >> size) | (character >> (6 * (size - 1)))); // as many leading ones as there are bytes
        for (int shift = 6 * (size - 2); shift >= 0; shift -= 6) {
            add(0x80 | ((character >> shift) & 0x3F));
        }
    }

    byte[] toByteArray() {
        return Arrays.copyOf(this.data, this.size);
    }

    private void reserve(final int count) {
        if (count <= (this.data.length - this.size)) {
            return;
        }
        final long needed = (long) this.size + count;
        if (needed > MAX_SIZE) {
            throw new OutOfMemoryError("the formatted document exceeds 2 GB");
        }
        this.data = Arrays.copyOf(this.data, (int) Math.min(Math.max(needed, (this.data.length * 3L) / 2), MAX_SIZE));
    }

}
