package io.emontis.jrp.internal;

import java.nio.charset.StandardCharsets;

// what there is to know about strings and characters in UTF-8
final class Text {

    // JSON allows these two in a string, but JavaScript long treated them as line breaks, and some editors still do; like the Go library, this one
    // escapes them
    private static final int LINE_SEPARATOR = 0x2028;

    private static final int PARAGRAPH_SEPARATOR = 0x2029;

    private Text() {
    }

    // the display width of valid UTF-8: one column per character
    static int width(final byte[] text, final int from, final int to) {
        int width = 0;
        for (int idx = from; idx < to; idx++) {
            if ((text[idx] & 0xC0) != 0x80) {
                width++;
            }
        }
        return width;
    }

    // the character that starts at pos, -1 if there is no valid UTF-8
    static int characterAt(final byte[] text, final int pos) {
        final int lead = text[pos] & 0xFF;
        if (lead < 0x80) {
            return lead;
        }
        final int size = (lead < 0xE0) ? 2 : ((lead < 0xF0) ? 3 : 4);
        if ((lead < 0xC0) || (lead > 0xF7) || ((pos + size) > text.length)) {
            return -1;
        }
        int character = lead & (0x7F >> size);
        for (int idx = pos + 1; idx < (pos + size); idx++) {
            if ((text[idx] & 0xC0) != 0x80) {
                return -1;
            }
            character = (character << 6) | (text[idx] & 0x3F);
        }
        final boolean valid = (character <= Character.MAX_CODE_POINT) && (size(character) == size) && !isSurrogate(character);
        return valid ? character : -1;
    }

    // the number of bytes of a character
    static int size(final int character) {
        if (character < 0x80) {
            return 1;
        }
        return (character < 0x800) ? 2 : ((character < 0x10000) ? 3 : 4);
    }

    static boolean isSeparator(final int character) {
        return (character == LINE_SEPARATOR) || (character == PARAGRAPH_SEPARATOR);
    }

    private static boolean isSurrogate(final int character) {
        return (character >= Character.MIN_SURROGATE) && (character <= Character.MAX_SURROGATE);
    }

    // appends the literal in the form it has in the output: in a string, everything that can stand for itself does, since the output is meant to be
    // read and a literal & or ü or / should stay legible, and the rest is escaped in one way only; the escape for half of a surrogate pair is kept
    // as it is, because there is no character to write in its place; other literals come out unchanged
    static void appendNormalized(final Bytes out, final byte[] text, final int from, final int to) {
        int copied = from;
        int pos = from;
        while (pos < to) {
            final int character;
            final int size;
            if (text[pos] == '\\') {
                character = unescape(text, pos, to);
                size = escapeSize(text, pos, character);
            } else if (text[pos] == (byte) 0xE2) { // starts the two separators, among others
                character = characterAt(text, pos);
                size = 3;
            } else {
                pos++;
                continue;
            }
            out.add(text, copied, pos);
            if ((character == '"') || (character == '\\')) {
                out.add('\\');
                out.add(character);
            } else if ((character < ' ') || isSeparator(character)) {
                final byte[] escape = escape(character).getBytes(StandardCharsets.US_ASCII);
                out.add(escape, 0, escape.length);
            } else if (isSurrogate(character)) {
                out.add(text, pos, pos + size);
            } else {
                out.addCharacter(character);
            }
            pos += size;
            copied = pos;
        }
        out.add(text, copied, to);
    }

    private static String escape(final int character) {
        return switch (character) {
            case '\b' -> "\\b";
            case '\f' -> "\\f";
            case '\n' -> "\\n";
            case '\r' -> "\\r";
            case '\t' -> "\\t";
            default -> String.format("\\u%04x", character);
        };
    }

    // the text that a string literal stands for, so sorting compares the actual keys rather than their escaped form
    static byte[] decode(final byte[] text, final int from, final int to) {
        final Bytes decoded = new Bytes(to - from);
        int pos = from + 1;
        while (pos < (to - 1)) {
            if (text[pos] == '\\') {
                final int character = unescape(text, pos, to);
                decoded.addCharacter(isSurrogate(character) ? 0xFFFD : character);
                pos += escapeSize(text, pos, character);
            } else {
                decoded.add(text[pos++]);
            }
        }
        return decoded.toByteArray();
    }

    // decodes the escape sequence at pos; half of a surrogate pair is returned as such if the other half is missing
    private static int unescape(final byte[] text, final int pos, final int to) {
        return switch (text[pos + 1]) {
            case 'b' -> '\b';
            case 'f' -> '\f';
            case 'n' -> '\n';
            case 'r' -> '\r';
            case 't' -> '\t';
            case 'u' -> {
                final char unit = codeUnit(text, pos);
                if (((pos + 12) <= to) && (text[pos + 6] == '\\') && (text[pos + 7] == 'u')) {
                    final char next = codeUnit(text, pos + 6);
                    if (Character.isSurrogatePair(unit, next)) {
                        yield Character.toCodePoint(unit, next);
                    }
                }
                yield unit;
            }
            default -> text[pos + 1]; // a quote, backslash or slash
        };
    }

    // the length of the escape sequence at pos, which stands for the character
    private static int escapeSize(final byte[] text, final int pos, final int character) {
        if (text[pos + 1] != 'u') {
            return 2;
        }
        return Character.isSupplementaryCodePoint(character) ? 12 : 6;
    }

    // the number in the \\uXXXX at pos
    private static char codeUnit(final byte[] text, final int pos) {
        int unit = 0;
        for (int idx = pos + 2; idx < (pos + 6); idx++) {
            unit = (unit << 4) | Character.digit(text[idx], 16);
        }
        return (char) unit;
    }

    // the character in quotes, for an error message; if there is nothing to see of it, it gets an escape sequence of Go instead, as the messages are
    // the same as those of the Go library
    static String quote(final int character) {
        final String text;
        if ((character == '\'') || (character == '\\')) {
            text = "\\" + (char) character;
        } else if (isPrintable(character)) {
            text = Character.toString(character);
        } else if ((character >= 0x07) && (character <= 0x0D)) {
            text = "\\" + "abtnvfr".charAt(character - 0x07);
        } else {
            text = String.format((character < 0x80) ? "\\x%02x" : ((character < 0x10000) ? "\\u%04x" : "\\U%08x"), character);
        }
        return "'" + text + "'";
    }

    private static boolean isPrintable(final int character) {
        return switch (Character.getType(character)) {
            case Character.CONTROL, Character.FORMAT, Character.PRIVATE_USE, Character.SURROGATE, Character.UNASSIGNED, Character.LINE_SEPARATOR,
                    Character.PARAGRAPH_SEPARATOR ->
                false;
            case Character.SPACE_SEPARATOR -> character == ' ';
            default -> true;
        };
    }

}
