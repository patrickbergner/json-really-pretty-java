package io.emontis.jrp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments.ArgumentSet;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What is accepted, and what is said about the rest. */
class InputTest {

    @ParameterizedTest
    @ValueSource(strings = { "\ufeff{\"a\":1}", "\ufeff  \n{\"a\":1}\n" })
    void acceptsAByteOrderMark(final String in) {
        assertEquals("{ \"a\": 1 }\n", JsonReallyPretty.format(in));
        assertEquals("{ \"a\": 1 }\n", new String(JsonReallyPretty.format(utf8(in)), StandardCharsets.UTF_8));
    }

    @Test
    void bytesComeOutLikeStrings() {
        final byte[] in = utf8("{\"b\":\"ü\",\"a\":[1,2]}");
        final byte[] copy = in.clone();
        assertEquals("{ \"b\": \"ü\", \"a\": [1, 2] }\n", new String(JsonReallyPretty.format(in), StandardCharsets.UTF_8));
        assertEquals("{ \"a\": [1, 2], \"b\": \"ü\" }\n",
                new String(JsonReallyPretty.format(in, Options.defaults().withSortKeys(true)), StandardCharsets.UTF_8));
        assertArrayEquals(copy, in, "the input must not change");
    }

    @ParameterizedTest
    @MethodSource
    void errors(final String in, final String want) {
        assertMessageContains(want, assertThrows(SyntaxException.class, () -> JsonReallyPretty.format(in)));
        assertMessageContains(want, assertThrows(SyntaxException.class, () -> JsonReallyPretty.format(utf8(in))));
    }

    static Stream<ArgumentSet> errors() {
        return Stream.of(
                argumentSet("empty input", "", "unexpected end of JSON input"),
                argumentSet("whitespace only", "  \n\t", "unexpected end of JSON input"),
                argumentSet("utf-8 bom only", "\ufeff", "unexpected end of JSON input"),
                argumentSet("truncated object", "{\"a\":", "unexpected end of JSON input"),
                argumentSet("truncated array", "[1,2", "unexpected end of JSON input"),
                argumentSet("unterminated string", "\"unterminated", "unexpected end of JSON input"),
                argumentSet("unterminated escape", "\"\\", "unexpected end of JSON input"),
                argumentSet("truncated literal", "tru", "unexpected end of JSON input"),
                argumentSet("lone minus sign", "-", "unexpected end of JSON input"),
                argumentSet("trailing document", "{\"a\":1} {\"b\":2}", "unexpected data after top-level JSON value"),
                argumentSet("two objects", "{}{}", "unexpected data after top-level JSON value"),
                argumentSet("leading zero splits the document", "01", "unexpected data after top-level JSON value"),
                argumentSet("trailing garbage", "{\"a\":1} nope", "unexpected data after top-level JSON value"),
                argumentSet("trailing comma in object", "{\"a\":1,}", "invalid character '}'"),
                argumentSet("trailing comma in array", "[1,2,]", "invalid character ']'"),
                argumentSet("single quoted key", "{'a':1}", "invalid character '\\'' looking for beginning of object key string"),
                argumentSet("unquoted key", "{a:1}", "invalid character 'a'"),
                argumentSet("numeric key", "{1:2}", "invalid character '1' looking for beginning of object key string"),
                argumentSet("nan", "NaN", "invalid character 'N'"),
                argumentSet("infinity", "Infinity", "invalid character 'I'"),
                argumentSet("misspelled literal", "{\"a\": tru}", "invalid character '}' in literal true (expecting 'e')"),
                argumentSet("missing colon", "{\"a\" 1}", "invalid character '1' after object key"),
                argumentSet("missing comma in object", "{\"a\":1 \"b\":2}", "invalid character '\"' after object key:value pair"),
                argumentSet("missing comma in array", "[1 2]", "invalid character '2' after array element"),
                argumentSet("mismatched brackets", "[1}", "invalid character '}' after array element"),
                argumentSet("no digit after the point", "[1.]", "invalid character ']' after decimal point in numeric literal"),
                argumentSet("no digit in the exponent", "[1e+]", "invalid character ']' in exponent of numeric literal"),
                argumentSet("line feed in a string", "\"a\nb\"", "invalid character '\\n' in string literal"),
                argumentSet("unknown escape", "\"\\x\"", "invalid character 'x' in string escape code"),
                argumentSet("bad unicode escape", "\"\\u12g4\"", "invalid character 'g' in \\u hexadecimal character escape"),
                argumentSet("no-break space", "\u00a0[1]", "invalid character '\\u00a0' looking for beginning of value"),
                argumentSet("a printable character", "ü", "invalid character 'ü'"),
                argumentSet("a backslash", "\\", "invalid character '\\\\'"),
                argumentSet("a control character", "\1", "invalid character '\\x01'"),
                argumentSet("a control character with a name", "\13", "invalid character '\\v'"),
                argumentSet("delete", "\177", "invalid character '\\x7f'"),
                argumentSet("a character beyond the first 65536", "\udb40\udc01", "invalid character '\\U000e0001'"));
    }

    @ParameterizedTest
    @MethodSource
    void invalidUtf8(final byte[] in, final String want) {
        assertMessageContains(want, assertThrows(SyntaxException.class, () -> JsonReallyPretty.format(in)));
    }

    static Stream<ArgumentSet> invalidUtf8() {
        return Stream.of(
                argumentSet("latin-1 in a string", latin1("\"M\u00fcller\""), "not valid UTF-8"),
                argumentSet("latin-1 in a key", latin1("{\"\u00e4\":1,\"\u00f6\":2}"), "not valid UTF-8"),
                argumentSet("latin-1 outside of strings", latin1("[\u00fc]"), "not valid UTF-8"),
                argumentSet("truncated utf-8", latin1("\"\u00c3\""), "not valid UTF-8"),
                argumentSet("utf-16 le bom", latin1("\u00ff\u00fe{\0"), "only UTF-8 is supported"),
                argumentSet("utf-16 be bom", latin1("\u00fe\u00ff\0{"), "only UTF-8 is supported"),
                // well formed at first sight
                argumentSet("overlong form", latin1("\"\u00c0\u0080\""), "not valid UTF-8"),
                argumentSet("another overlong form", latin1("\"\u00e0\u0080\u0080\""), "not valid UTF-8"),
                argumentSet("half of a surrogate pair", latin1("\"\u00ed\u00a0\u0080\""), "not valid UTF-8"),
                argumentSet("beyond the last character", latin1("\"\u00f4\u0090\u0080\u0080\""), "not valid UTF-8"));
    }

    @ParameterizedTest
    @MethodSource
    void errorPositions(final byte[] in, final int line, final int column) {
        assertPosition(line, column, assertThrows(SyntaxException.class, () -> JsonReallyPretty.format(in)));
    }

    static Stream<ArgumentSet> errorPositions() {
        return Stream.of(
                argumentSet("first character", utf8("x"), 1, 1),
                argumentSet("missing comma", utf8("{\n    \"a\": 1\n    \"b\": 2\n}"), 3, 5),
                argumentSet("windows line breaks", utf8("[\r\n  1,\r\n  oops\r\n]"), 3, 3),
                argumentSet("columns count characters, not bytes", utf8("[\"äöü\" 1]"), 1, 8),
                argumentSet("inside a literal", utf8("[nulx]"), 1, 5),
                argumentSet("after the document", utf8("{}\n\n{}"), 3, 1),
                argumentSet("end of the document", utf8("{\"a\":"), 1, 6),
                argumentSet("end after a line break", utf8("[1,\n"), 2, 1),
                argumentSet("a byte order mark takes no column", utf8("\ufeffx"), 1, 1),
                argumentSet("inside a string", latin1("[\"a\", \"b\u00fc\"]"), 1, 9),
                argumentSet("utf-16", latin1("\u00ff\u00fe{\0"), 1, 1),
                argumentSet("an error before invalid utf-8 comes first", latin1("[1 2, \"\u00fc\"]"), 1, 4));
    }

    /** A String can hold half of a surrogate pair, which has no representation in UTF-8 and must not become a question mark. */
    @Test
    void halfOfASurrogatePairInAString() {
        for (final String in : new String[] { "[1,\n \"ü\ud800\"]", "[1,\n \"ü\ude00\ud83d\"]" }) {
            final SyntaxException ex = assertThrows(SyntaxException.class, () -> JsonReallyPretty.format(in));
            assertPosition(2, 4, ex);
            assertMessageContains("half of a surrogate pair", ex);
        }
        assertEquals("\"\ud83d\ude00\"\n", JsonReallyPretty.format("\"\ud83d\ude00\""));
    }

    @Test
    void theExceptionIsAnIllegalArgumentException() {
        assertInstanceOf(IllegalArgumentException.class, assertThrows(SyntaxException.class, () -> JsonReallyPretty.format("nope")));
    }

    // documents far deeper than anything a golden file would hold

    @Test
    void deepArraysStayInline() {
        final String json = "[".repeat(2000) + "1" + "]".repeat(2000);
        assertEquals(json + "\n", JsonReallyPretty.format(json));
    }

    @Test
    void deepObjectsExpandOneLevelPerLine() {
        final String out = JsonReallyPretty.format("{\"a\":".repeat(2000) + "1" + "}".repeat(2000));
        assertEquals((2 * 2000) - 1, out.lines().count()); // every level but the innermost object opens up
        assertEquals(out, JsonReallyPretty.format(out));
    }

    /** The limit must not depend on the stack, so this runs with a small one. */
    @Test
    void theNestingLimitIsReported() throws InterruptedException {
        final String json = "[".repeat(10_000) + "]".repeat(10_000);
        final String[] results = new String[2];
        final Thread thread = new Thread(null, () -> {
            results[0] = JsonReallyPretty.format(json);
            try {
                JsonReallyPretty.format("[".repeat(5_000_000));
            } catch (final SyntaxException ex) {
                results[1] = ex.getMessage();
            }
        }, "small stack", 256 * 1024L);
        thread.start();
        thread.join();
        assertEquals(json + "\n", results[0]);
        assertEquals("1:10001: exceeded max depth", results[1]);
    }

    private static void assertMessageContains(final String want, final SyntaxException ex) {
        assertTrue(ex.getMessage().contains(want), ex.getMessage());
    }

    private static void assertPosition(final int line, final int column, final SyntaxException ex) {
        assertEquals(line, ex.getLine());
        assertEquals(column, ex.getColumn());
        assertEquals(line + ":" + column + ": " + ex.getDescription(), ex.getMessage());
    }

    private static byte[] utf8(final String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /** Allows to write any byte as a character. */
    private static byte[] latin1(final String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

}
