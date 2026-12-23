package io.emontis.jrp.internal;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

import io.emontis.jrp.Options;

// lays out a document that the scanner has approved and measured, so it never has to expect a syntax error
final class Writer {

    // a key/value pair of an object that is being sorted: where it starts in the document, and the index of the first box from there on
    private record Member(byte[] key, int pos, int box) {
    }

    // a container that has begun and not ended yet
    private static final class Frame {

        final Box box;

        // whether it goes on one line, which settles it for everything inside
        final boolean inline;

        // whether an inline container has a space next to its brackets
        final boolean padded;

        // null if the members stay as they are
        final List<Member> sorted;

        // how many of the members or elements have begun
        int begun;

        Frame(final Box box, final boolean inline, final boolean padded, final List<Member> sorted) {
            this.box = box;
            this.inline = inline;
            this.padded = padded;
            this.sorted = sorted;
        }

    }

    private final byte[] src;

    private final Options options;

    private final boolean normalizeStrings;

    private final List<Box> boxes;

    private final byte[] indent;

    // a line feed and the deepest indentation needed so far
    private final Bytes lineStart = new Bytes(64);

    private final Bytes out;

    private final Deque<Frame> frames = new ArrayDeque<>();

    private int pos;

    // index of the next container in boxes
    private int box;

    Writer(final byte[] src, final Options options, final boolean normalizeStrings, final List<Box> boxes) {
        this.src = src;
        this.options = options;
        this.normalizeStrings = normalizeStrings;
        this.boxes = boxes;
        this.indent = options.indent().getBytes(StandardCharsets.UTF_8);
        this.lineStart.add('\n');
        this.out = new Bytes(src.length + (src.length / 4L) + 16);
    }

    byte[] write() {
        // a tab counts as four columns, so maxWidth breaks the same containers with tabs as with the default indentation
        final long indentWidth = this.options.indent().codePoints().map(c -> (c == '\t') ? 4 : 1).sum();
        long col = 0; // the display column at which the next value starts
        int suffix = 0; // the width of what will follow it on the same line
        while (true) {
            final byte c = next();
            if ((c == '{') || (c == '[')) {
                begin(col, suffix);
            } else {
                scalar();
            }

            Frame frame = this.frames.peek();
            while ((null != frame) && (frame.begun == frame.box.count)) {
                end();
                frame = this.frames.peek();
            }
            if (null == frame) {
                break;
            }

            if (frame.begun > 0) {
                this.out.add(',');
                separate(frame, true, this.frames.size());
            }
            col = indentWidth * this.frames.size();
            if (frame.box.isObject) {
                col += key(frame);
            }
            frame.begun++;
            suffix = (frame.begun == frame.box.count) ? 0 : 1; // the comma
        }
        if (this.options.trailingNewline()) {
            this.out.add('\n');
        }
        return this.out.toByteArray();
    }

    // writes the start of the next container, up to its first item; the suffix makes a container expand that only fits once its trailing comma
    // is ignored
    private void begin(final long col, final int suffix) {
        final Box current = this.boxes.get(this.box++);
        final Frame around = this.frames.peek();

        // the structural rule comes first and is always in force; the width cap is only consulted when enabled
        final boolean fits = (this.options.maxWidth() <= 0) || ((col + current.width + suffix) <= this.options.maxWidth());
        final boolean inline = ((null != around) && around.inline) || (current.count == 0) || (!current.open && fits);
        final boolean padded = (current.count > 0) && (current.isObject ? this.options.spaceInBraces() : this.options.spaceInBrackets());

        this.out.add(this.src[this.pos++]);
        final List<Member> sorted = (current.isObject && this.options.sortKeys()) ? sortedMembers(current.count) : null;
        final Frame frame = new Frame(current, inline, padded, sorted);
        this.frames.push(frame);
        separate(frame, padded, this.frames.size());
    }

    // writes the end of the innermost container
    private void end() {
        final Frame frame = this.frames.pop();
        separate(frame, frame.padded, this.frames.size());
        this.out.add(frame.box.closingBracket());
        this.pos = frame.box.end;
        this.box = frame.box.next;
    }

    // writes what a container has before an item or its closing bracket: a new line if it is expanded, or else a space where there is to be one
    private void separate(final Frame frame, final boolean space, final int depth) {
        if (!frame.inline) {
            final int size = 1 + (depth * this.indent.length);
            while (this.lineStart.size() < size) {
                this.lineStart.add(this.indent, 0, this.indent.length);
            }
            this.out.add(this.lineStart.data(), 0, size);
        } else if (space) {
            this.out.add(' ');
        }
    }

    // writes the key of the next member with the colon after it, and returns their display width
    private int key(final Frame frame) {
        if (null != frame.sorted) {
            final Member member = frame.sorted.get(frame.begun);
            this.pos = member.pos();
            this.box = member.box();
        }
        next();
        final int start = this.out.size();
        scalar();
        this.out.add(':');
        this.out.add(' ');
        return Text.width(this.out.data(), start, this.out.size());
    }

    // returns the members that start at the current position in the order of their keys, the ones with the same key stay in the order they are in
    private List<Member> sortedMembers(final int count) {
        final List<Member> members = new ArrayList<>(count);
        int nextBox = this.box;
        for (int idx = 0; idx < count; idx++) {
            next();
            final int start = this.pos;
            skipScalar();
            members.add(new Member(Text.decode(this.src, start, this.pos), start, nextBox));
            final byte c = next();
            if ((c == '{') || (c == '[')) {
                final Box value = this.boxes.get(nextBox);
                this.pos = value.end;
                nextBox = value.next;
            } else {
                skipScalar();
            }
        }
        members.sort((a, b) -> Arrays.compareUnsigned(a.key(), b.key()));
        return members;
    }

    // moves to the next token and returns its first byte; commas and colons can be skipped along with the whitespace, as the scanner has made sure
    // that they are where they belong
    private byte next() {
        while (true) {
            final byte c = this.src[this.pos];
            if ((c != ' ') && (c != ',') && (c != ':') && (c != '\n') && (c != '\r') && (c != '\t')) {
                return c;
            }
            this.pos++;
        }
    }

    // writes the string, number, true, false or null at the current position and moves past it
    private void scalar() {
        final int start = this.pos;
        skipScalar();
        if (this.normalizeStrings) {
            Text.appendNormalized(this.out, this.src, start, this.pos);
        } else {
            this.out.add(this.src, start, this.pos);
        }
    }

    private void skipScalar() {
        if (this.src[this.pos] == '"') {
            this.pos++;
            while (this.src[this.pos] != '"') {
                this.pos += (this.src[this.pos] == '\\') ? 2 : 1;
            }
            this.pos++;
            return;
        }
        while ((this.pos < this.src.length) && !endsScalar(this.src[this.pos])) {
            this.pos++;
        }
    }

    private static boolean endsScalar(final byte c) {
        return switch (c) {
            case ' ', '\n', '\r', '\t', ',', ']', '}' -> true;
            default -> false;
        };
    }

}
