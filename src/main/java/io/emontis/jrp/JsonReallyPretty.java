package io.emontis.jrp;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import io.emontis.jrp.internal.Formatter;

/**
 * Rewrites JSON documents with a layout that follows the shape of the data instead of putting every value on its own line.
 *
 * <p>A container collapses onto a single line unless it holds an object somewhere inside it, so a flat record stays readable
 * as one line while anything with real structure below it opens up. {@link Options#maxItems()} and {@link Options#maxWidth()}
 * add optional hard caps that fall back to conventional one-member-per-line output.
 *
 * <p>The rewrite is textual rather than a round trip through Java objects: key order, repeated keys and number formatting are
 * preserved exactly as written, which writing a parsed value again would not do. Strings lose the escapes they do not need
 * and nothing else.
 *
 * <p>For what Jackson 3 writes, see {@link io.emontis.jrp.jackson.JsonReallyPrettyModule}.
 */
public final class JsonReallyPretty {

    private JsonReallyPretty() {
    }

    /**
     * Reformats a JSON document with the default options.
     *
     * @param json the document
     * @return the document in its new layout
     * @throws SyntaxException if the document cannot be read
     */
    public static String format(final String json) {
        return format(json, Options.defaults());
    }

    /**
     * Reformats a JSON document.
     *
     * @param json    the document
     * @param options how to lay it out
     * @return the document in its new layout
     * @throws SyntaxException if the document cannot be read
     */
    public static String format(final String json, final Options options) {
        return new String(format(encode(json), options), StandardCharsets.UTF_8);
    }

    /**
     * Reformats a JSON document in UTF-8 with the default options.
     *
     * @param json the document, with or without a byte order mark. It is not changed.
     * @return the document in its new layout, in UTF-8 and without a byte order mark
     * @throws SyntaxException if the document cannot be read
     */
    public static byte[] format(final byte[] json) {
        return format(json, Options.defaults());
    }

    /**
     * Reformats a JSON document in UTF-8.
     *
     * @param json    the document, with or without a byte order mark. It is not changed.
     * @param options how to lay it out
     * @return the document in its new layout, in UTF-8 and without a byte order mark
     * @throws SyntaxException if the document cannot be read
     */
    public static byte[] format(final byte[] json, final Options options) {
        // clearer than an error about the first NUL byte
        if (startsWith(json, 0xFE, 0xFF) || startsWith(json, 0xFF, 0xFE)) {
            throw new SyntaxException(1, 1, "input looks UTF-16 encoded; only UTF-8 is supported");
        }
        // the byte order mark that editors on Windows like to add, which JSON does not allow
        final boolean marked = startsWith(json, 0xEF, 0xBB, 0xBF);
        return Formatter.format(marked ? Arrays.copyOfRange(json, 3, json.length) : json, options, true);
    }

    // String.getBytes would silently replace half of a surrogate pair with a question mark
    private static byte[] encode(final String json) {
        for (int idx = 0; idx < json.length(); idx++) {
            if (Character.isSurrogate(json.charAt(idx))) {
                if (((idx + 1) == json.length()) || !Character.isSurrogatePair(json.charAt(idx), json.charAt(idx + 1))) {
                    final String before = json.substring(0, idx);
                    final int lineStart = before.lastIndexOf('\n') + 1;
                    throw new SyntaxException((int) before.chars().filter(c -> c == '\n').count() + 1, before.codePointCount(lineStart, idx) + 1,
                            String.format("invalid character '\\u%04x': half of a surrogate pair", (int) json.charAt(idx)));
                }
                idx++;
            }
        }
        return json.getBytes(StandardCharsets.UTF_8);
    }

    private static boolean startsWith(final byte[] json, final int... prefix) {
        if (json.length < prefix.length) {
            return false;
        }
        for (int idx = 0; idx < prefix.length; idx++) {
            if (json[idx] != (byte) prefix[idx]) {
                return false;
            }
        }
        return true;
    }

}
