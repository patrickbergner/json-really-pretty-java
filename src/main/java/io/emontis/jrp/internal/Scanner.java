package io.emontis.jrp.internal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import io.emontis.jrp.Options;
import io.emontis.jrp.SyntaxException;

// checks a document and measures its containers
final class Scanner {

    // how deep objects and arrays can nest; nothing here depends on it, but the Go library, which is recursive, needs a limit, and both are
    // meant to accept the same documents
    private static final int MAX_DEPTH = 10_000;

    private static final String NOT_UTF8 = "input is not valid UTF-8; only UTF-8 is supported";

    private final byte[] src;

    private final Options options;

    private final boolean normalizeStrings;

    // in the order in which the containers start
    private final List<Box> boxes = new ArrayList<>();

    private final Bytes normalized = new Bytes(64);

    private int pos;

    Scanner(final byte[] src, final Options options, final boolean normalizeStrings) {
        this.src = src;
        this.options = options;
        this.normalizeStrings = normalizeStrings;
    }

    // returns the boxes of all containers in the document
    List<Box> scan() {
        value();
        // without this, a document like {"a":1} garbage would be silently truncated on write
        peek();
        if (this.pos < this.src.length) {
            throw fail("unexpected data after top-level JSON value");
        }
        return this.boxes;
    }

    // scans the value that the document consists of, without recursion, as that would overflow the stack long before the maximum depth
    private void value() {
        final Deque<Box> around = new ArrayDeque<>(); // the containers that have begun and not ended yet, the innermost first
        while (true) {
            final byte c = peek();
            Box box;
            if ((c == '{') || (c == '[')) {
                if (around.size() == MAX_DEPTH) {
                    throw fail("exceeded max depth");
                }
                box = new Box(c == '{');
                this.boxes.add(box);
                around.push(box);
                this.pos++;
                if (peek() != box.closingBracket()) {
                    item(box);
                    continue;
                }
            } else {
                final int width = scalar(c);
                box = around.peek();
                if (null == box) {
                    return;
                }
                box.count++;
                box.width += width;
            }

            // the container has got another item, or has none at all; if it ends here, it is an item of the one around it, which may end here too,
            // and so on
            while (peek() == box.closingBracket()) {
                this.pos++;
                finish(box);
                around.pop();
                final Box outer = around.peek();
                if (null == outer) {
                    return;
                }
                outer.count++;
                outer.width += box.width;
                outer.open |= box.open || box.isObject;
                box = outer;
            }
            if (at() != ',') {
                throw unexpected(box.isObject ? "after object key:value pair" : "after array element");
            }
            this.pos++;
            box.width += 2; // the comma and a space
            item(box);
        }
    }

    // scans what an item has in front of its value, which is the key in an object
    private void item(final Box box) {
        if (!box.isObject) {
            return;
        }
        if (peek() != '"') {
            throw unexpected("looking for beginning of object key string");
        }
        box.width += text() + 2; // the colon and a space
        if (peek() != ':') {
            throw unexpected("after object key");
        }
        this.pos++;
    }

    private void finish(final Box box) {
        if ((box.count > 0) && (box.isObject ? this.options.spaceInBraces() : this.options.spaceInBrackets())) {
            box.width += 2;
        }
        if ((this.options.maxItems() > 0) && (box.count > this.options.maxItems())) {
            box.open = true;
        }
        box.end = this.pos;
        box.next = this.boxes.size();
    }

    // scans a value that starts with c and is no container, and returns its display width in the output
    private int scalar(final byte c) {
        if (c == '"') {
            return text();
        }
        if ((c == '-') || isDigit(c)) {
            return number();
        }
        return switch (c) {
            case 't' -> literal("true");
            case 'f' -> literal("false");
            case 'n' -> literal("null");
            default -> throw unexpected("looking for beginning of value");
        };
    }

    // scans a string and returns its display width in the output
    private int text() {
        final int start = this.pos;
        int width = 2; // the quotes
        boolean verbatim = true;
        this.pos++;
        for (byte c = at(); c != '"'; c = at()) {
            if (c == '\\') {
                verbatim = false;
                escape();
            } else if ((c >= 0) && (c < ' ')) { // also the end of the document
                throw unexpected("in string literal");
            } else if (c >= 0) {
                this.pos++;
            } else { // more than one byte
                final int character = Text.characterAt(this.src, this.pos);
                if (character < 0) {
                    throw fail(NOT_UTF8);
                }
                verbatim &= !Text.isSeparator(character);
                this.pos += Text.size(character);
            }
            width++;
        }
        this.pos++;
        if (verbatim) {
            return width;
        }
        if (!this.normalizeStrings) {
            return Text.width(this.src, start, this.pos);
        }
        this.normalized.clear();
        Text.appendNormalized(this.normalized, this.src, start, this.pos);
        return Text.width(this.normalized.data(), 0, this.normalized.size());
    }

    private void escape() {
        this.pos++;
        switch (at()) {
            case '"', '\\', '/', 'b', 'f', 'n', 'r', 't' -> this.pos++;
            case 'u' -> {
                this.pos++;
                for (int idx = 0; idx < 4; idx++) {
                    if (Character.digit(at(), 16) < 0) {
                        throw unexpected("in \\u hexadecimal character escape");
                    }
                    this.pos++;
                }
            }
            default -> throw unexpected("in string escape code");
        }
    }

    private int number() {
        final int start = this.pos;
        if (at() == '-') {
            this.pos++;
        }
        if (at() == '0') {
            this.pos++; // no digits can follow a leading zero
        } else {
            digits("in numeric literal");
        }
        if (at() == '.') {
            this.pos++;
            digits("after decimal point in numeric literal");
        }
        if ((at() == 'e') || (at() == 'E')) {
            this.pos++;
            if ((at() == '+') || (at() == '-')) {
                this.pos++;
            }
            digits("in exponent of numeric literal");
        }
        return this.pos - start;
    }

    // moves past the digits at the current position, there has to be one at least
    private void digits(final String context) {
        if (!isDigit(at())) {
            throw unexpected(context);
        }
        while (isDigit(at())) {
            this.pos++;
        }
    }

    private int literal(final String want) {
        for (int idx = 0; idx < want.length(); idx++) {
            if (at() != want.charAt(idx)) {
                throw unexpected("in literal " + want + " (expecting '" + want.charAt(idx) + "')");
            }
            this.pos++;
        }
        return want.length();
    }

    // returns the byte at the current position, or 0 at the end of the document
    private byte at() {
        return (this.pos < this.src.length) ? this.src[this.pos] : 0;
    }

    // moves past whitespace and returns the byte after it like at()
    private byte peek() {
        while (true) {
            final byte c = at();
            if ((c != ' ') && (c != '\n') && (c != '\r') && (c != '\t')) {
                return c;
            }
            this.pos++;
        }
    }

    // reports the character at the current position, or that there is none anymore
    private SyntaxException unexpected(final String context) {
        if (this.pos >= this.src.length) {
            return fail("unexpected end of JSON input");
        }
        final int character = Text.characterAt(this.src, this.pos);
        return fail((character < 0) ? NOT_UTF8 : ("invalid character " + Text.quote(character) + " " + context));
    }

    private SyntaxException fail(final String description) {
        int line = 1;
        int lineStart = 0;
        for (int idx = 0; idx < this.pos; idx++) {
            if (this.src[idx] == '\n') {
                line++;
                lineStart = idx + 1;
            }
        }
        return new SyntaxException(line, Text.width(this.src, lineStart, this.pos) + 1, description);
    }

    private static boolean isDigit(final byte c) {
        return (c >= '0') && (c <= '9');
    }

}
