package io.emontis.jrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments.ArgumentSet;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class LiteralsTest {

    /** HTML characters stay readable and everything else follows encoding/json of Go. */
    @ParameterizedTest
    @MethodSource
    void strings(final String in, final String want) {
        assertEquals(want, JsonReallyPretty.format(in));
    }

    static Stream<ArgumentSet> strings() {
        return Stream.of(
                argumentSet("plain", "\"hello\"", """
                        "hello"
                        """),
                argumentSet("empty", "\"\"", """
                        ""
                        """),
                argumentSet("escaped quote", "\"say \\\"hi\\\"\"", """
                        "say \\"hi\\""
                        """),
                argumentSet("backslash", "\"a\\\\b\"", """
                        "a\\\\b"
                        """),
                argumentSet("solidus loses its needless escape", "\"a\\/b\"", """
                        "a/b"
                        """),
                argumentSet("html is left alone", "\"<a>&</a>\"", """
                        "<a>&</a>"
                        """),
                argumentSet("whitespace escapes", "\"\\b\\f\\n\\r\\t\"", """
                        "\\b\\f\\n\\r\\t"
                        """),
                argumentSet("nul", "\"a\\u0000b\"", """
                        "a\\u0000b"
                        """),
                argumentSet("other control characters", "\"\\u0001\\u001f\"", """
                        "\\u0001\\u001f"
                        """),
                argumentSet("line and paragraph separators stay escaped", "\"\\u2028\\u2029\"", """
                        "\\u2028\\u2029"
                        """),
                argumentSet("a plain escape becomes its character", "\"\\u0041\"", """
                        "A"
                        """),
                argumentSet("non ascii is written literally", "\"grüß\"", """
                        "grüß"
                        """),
                argumentSet("a surrogate pair becomes one character", "\"\\ud83d\\ude00\"", """
                        "😀"
                        """),
                argumentSet("a lone surrogate stays escaped", "\"\\ud800\"", """
                        "\\ud800"
                        """),
                argumentSet("only the lone surrogate does", "\"\\uD800\\u0041\\ud83d\\ude00\"", """
                        "\\uD800A😀"
                        """),
                argumentSet("a surrogate pair in the wrong order", "\"\\ude00\\ud83d\"", """
                        "\\ude00\\ud83d"
                        """),
                argumentSet("unescaped line and paragraph separators get escaped", "\"\u2028\u2029\"", """
                        "\\u2028\\u2029"
                        """),
                argumentSet("the same next to a lone surrogate", "\"\u2028\\ud800\u2029\"", """
                        "\\u2028\\ud800\\u2029"
                        """),
                argumentSet("an escaped quote or backslash by number", "\"\\u0022\\u005C\"", """
                        "\\"\\\\"
                        """));
    }

    /** Guards the second place strings are written. */
    @Test
    void keysAreEscapedLikeValues() {
        assertEquals("""
                { "a\\"b": 1, "c\\nd": 2, "<e>": 3, "": 4 }
                """, JsonReallyPretty.format("{\"a\\\"b\":1,\"c\\nd\":2,\"<e>\":3,\"\":4}"));
    }

    /** Why the library works on the text instead of parsing it: writing the parsed value would change every one of these. */
    @ParameterizedTest
    @ValueSource(strings = {
        "0", "-0", "1.0", "-0.0", "1.500", "1E+2", "1e-7", "2e3", "0e0", "123456789012345678901234567890", "1e-300", "1e308",
        "0.1234567890123456789", "9007199254740993", "-1.5e-10"
    })
    void numbersArePreserved(final String number) {
        assertEquals(number + "\n", JsonReallyPretty.format(number));
    }

}
