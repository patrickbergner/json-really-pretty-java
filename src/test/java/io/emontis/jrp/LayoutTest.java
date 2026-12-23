package io.emontis.jrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments.ArgumentSet;
import org.junit.jupiter.params.provider.MethodSource;

class LayoutTest {

    @Test
    void defaults() {
        final Options options = Options.defaults();
        assertEquals("    ", options.indent());
        assertEquals(0, options.maxWidth());
        assertEquals(0, options.maxItems());
        assertTrue(options.spaceInBraces());
        assertFalse(options.spaceInBrackets());
        assertFalse(options.sortKeys());
        assertTrue(options.trailingNewline());
    }

    @Test
    void optionsAreImmutable() {
        Options.defaults().withIndent("\t").withMaxWidth(1).withMaxItems(1).withSpaceInBraces(false).withSpaceInBrackets(true).withSortKeys(true)
                .withTrailingNewline(false);
        defaults();
        assertThrows(NullPointerException.class, () -> Options.defaults().withIndent(null));
    }

    /** The layout rule that is always in force: a container expands if and only if an object sits somewhere below it. */
    @ParameterizedTest
    @MethodSource
    void structuralRule(final String in, final String want) {
        assertEquals(want, JsonReallyPretty.format(in));
    }

    static Stream<ArgumentSet> structuralRule() {
        return Stream.of(
                argumentSet("flat object stays on one line", "{\"a\":1,\"b\":\"two\",\"c\":true,\"d\":null}", """
                        { "a": 1, "b": "two", "c": true, "d": null }
                        """),
                argumentSet("flat array stays on one line", "[1,\"two\",true,null]", """
                        [1, "two", true, null]
                        """),
                argumentSet("nested arrays never expand", "[1,[2,[3,[4]]]]", "[1, [2, [3, [4]]]]\n"),
                argumentSet("an object inside an array expands both", "[1,{\"a\":2}]", """
                        [
                            1,
                            { "a": 2 }
                        ]
                        """),
                argumentSet("an empty object still counts as an object", "[1,{}]", """
                        [
                            1,
                            {}
                        ]
                        """),
                argumentSet("an empty array does not force an expansion", "[1,[]]", "[1, []]\n"),
                argumentSet("an object deep in an array chain expands every ancestor", "{\"a\":[[{\"b\":1}]]}", """
                        {
                            "a": [
                                [
                                    { "b": 1 }
                                ]
                            ]
                        }
                        """),
                argumentSet("an expansion does not spread sideways", "{\"o\":{},\"a\":[1,2],\"b\":[[3]]}", """
                        {
                            "o": {},
                            "a": [1, 2],
                            "b": [[3]]
                        }
                        """),
                argumentSet("an object of scalars nested in an object", "{\"o\":{\"a\":1,\"b\":2}}", """
                        {
                            "o": { "a": 1, "b": 2 }
                        }
                        """),
                argumentSet("top level empty object", "{}", "{}\n"),
                argumentSet("top level empty array", "[]", "[]\n"),
                argumentSet("top level string", "\"hi\"", """
                        "hi"
                        """),
                argumentSet("top level true", "true", "true\n"),
                argumentSet("top level null", "null", "null\n"),
                argumentSet("surrounding whitespace is dropped", "\n\t {\"a\": 1}  \n", """
                        { "a": 1 }
                        """));
    }

    @ParameterizedTest
    @MethodSource
    void options(final String in, final String want, final Options options) {
        assertEquals(want, JsonReallyPretty.format(in, options));
    }

    static Stream<ArgumentSet> options() {
        return Stream.of(
                argumentSet("default padding", "{\"a\":[1],\"b\":2}", """
                        { "a": [1], "b": 2 }
                        """, Options.defaults()),
                argumentSet("tight braces", "{\"a\":[1],\"b\":2}", """
                        {"a": [1], "b": 2}
                        """, Options.defaults().withSpaceInBraces(false)),
                argumentSet("padded brackets", "{\"a\":[1],\"b\":2}", """
                        { "a": [ 1 ], "b": 2 }
                        """, Options.defaults().withSpaceInBrackets(true)),
                argumentSet("sorted keys", "{\"b\":2,\"a\":1}", """
                        { "a": 1, "b": 2 }
                        """, Options.defaults().withSortKeys(true)),
                argumentSet("tab indent", "{\"o\":{\"a\":1}}", """
                        {
                        \t"o": { "a": 1 }
                        }
                        """, Options.defaults().withIndent("\t")),
                argumentSet("no trailing newline", "{\"a\":1}", "{ \"a\": 1 }", Options.defaults().withTrailingNewline(false)),
                argumentSet("duplicate keys are kept", "{\"a\":1,\"b\":2,\"a\":3}", """
                        { "a": 1, "b": 2, "a": 3 }
                        """, Options.defaults()),
                argumentSet("empty containers", "{\"a\":{},\"b\":[]}", """
                        {
                            "a": {},
                            "b": []
                        }
                        """, Options.defaults()),
                argumentSet("scalar document", "  42  ", "42\n", Options.defaults()));
    }

    /**
     * The empty object forces the root open, so the cap is exercised one member at a time: the line with <code>"a": [1, 2]</code>
     * is exactly 15 columns wide.
     */
    @ParameterizedTest
    @MethodSource
    void maxWidth(final String in, final String want, final Options options) {
        assertEquals(want, JsonReallyPretty.format(in, options));
    }

    static Stream<ArgumentSet> maxWidth() {
        return Stream.of(
                argumentSet("zero disables the cap", "{\"o\":{},\"a\":[1,2]}", """
                        {
                            "o": {},
                            "a": [1, 2]
                        }
                        """, Options.defaults().withMaxWidth(0)),
                argumentSet("exactly at the cap", "{\"o\":{},\"a\":[1,2]}", """
                        {
                            "o": {},
                            "a": [1, 2]
                        }
                        """, Options.defaults().withMaxWidth(15)),
                argumentSet("one column over the cap", "{\"o\":{},\"a\":[1,2]}", """
                        {
                            "o": {},
                            "a": [
                                1,
                                2
                            ]
                        }
                        """, Options.defaults().withMaxWidth(14)),
                argumentSet("a cap of one expands everything it can", "{\"o\":{},\"a\":[1,2]}", """
                        {
                            "o": {},
                            "a": [
                                1,
                                2
                            ]
                        }
                        """, Options.defaults().withMaxWidth(1)),
                argumentSet("bracket padding counts towards the width", "{\"o\":{},\"a\":[1,2]}", """
                        {
                            "o": {},
                            "a": [ 1, 2 ]
                        }
                        """, Options.defaults().withMaxWidth(17).withSpaceInBrackets(true)),
                argumentSet("bracket padding can push a line over the cap", "{\"o\":{},\"a\":[1,2]}", """
                        {
                            "o": {},
                            "a": [
                                1,
                                2
                            ]
                        }
                        """, Options.defaults().withMaxWidth(16).withSpaceInBrackets(true)),
                argumentSet("a narrower indent leaves more room", "{\"o\":{},\"a\":[1,2]}", """
                        {
                          "o": {},
                          "a": [1, 2]
                        }
                        """, Options.defaults().withIndent("  ").withMaxWidth(13)),
                argumentSet("a tab counts as four columns", "{\"o\":{},\"a\":[1,2]}", """
                        {
                        \t"o": {},
                        \t"a": [1, 2]
                        }
                        """, Options.defaults().withIndent("\t").withMaxWidth(15)),
                argumentSet("so it breaks where four spaces do", "{\"o\":{},\"a\":[1,2]}", """
                        {
                        \t"o": {},
                        \t"a": [
                        \t\t1,
                        \t\t2
                        \t]
                        }
                        """, Options.defaults().withIndent("\t").withMaxWidth(14)),
                argumentSet("escapes count as they are written", "{\"o\":{},\"a\":[\"\\u00e4\\/\\n\"]}", """
                        {
                            "o": {},
                            "a": ["ä/\\n"]
                        }
                        """, Options.defaults().withMaxWidth(17)),
                argumentSet("one column less than an escape needs", "{\"o\":{},\"a\":[\"\\u00e4\\/\\n\"]}", """
                        {
                            "o": {},
                            "a": [
                                "ä/\\n"
                            ]
                        }
                        """, Options.defaults().withMaxWidth(16)),
                argumentSet("multi byte characters count as one column each", "{\"o\":{},\"ü\":[\"äö\"]}", """
                        {
                            "o": {},
                            "ü": ["äö"]
                        }
                        """, Options.defaults().withMaxWidth(15)),
                argumentSet("one column less and the same line expands", "{\"o\":{},\"ü\":[\"äö\"]}", """
                        {
                            "o": {},
                            "ü": [
                                "äö"
                            ]
                        }
                        """, Options.defaults().withMaxWidth(14)),
                argumentSet("only the container that overflows expands", "{\"o\":{},\"a\":[[1,2,3],[4,5,6]]}", """
                        {
                            "o": {},
                            "a": [
                                [1, 2, 3],
                                [4, 5, 6]
                            ]
                        }
                        """, Options.defaults().withMaxWidth(25)),
                argumentSet("a long scalar cannot be wrapped and overflows", "{\"o\":{},\"a\":\"0123456789\"}", """
                        {
                            "o": {},
                            "a": "0123456789"
                        }
                        """, Options.defaults().withMaxWidth(5)),
                argumentSet("empty containers are never expanded", "{\"o\":{},\"a\":[],\"b\":{}}", """
                        {
                            "o": {},
                            "a": [],
                            "b": {}
                        }
                        """, Options.defaults().withMaxWidth(1)),
                argumentSet("a scalar document is never expanded", "42", "42\n", Options.defaults().withMaxWidth(1)),
                // The comma that follows a value belongs to the line, so a capped line never spills over: this one is exactly 18 columns
                // wide with it, 17 without.
                argumentSet("the trailing comma fits", "{\"o\":{},\"arr\":[1,2],\"z\":1}", """
                        {
                            "o": {},
                            "arr": [1, 2],
                            "z": 1
                        }
                        """, Options.defaults().withMaxWidth(18)),
                argumentSet("the trailing comma does not fit", "{\"o\":{},\"arr\":[1,2],\"z\":1}", """
                        {
                            "o": {},
                            "arr": [
                                1,
                                2
                            ],
                            "z": 1
                        }
                        """, Options.defaults().withMaxWidth(17)));
    }

    @ParameterizedTest
    @MethodSource
    void maxItems(final String in, final String want, final int maxItems) {
        assertEquals(want, JsonReallyPretty.format(in, Options.defaults().withMaxItems(maxItems)));
    }

    static Stream<ArgumentSet> maxItems() {
        return Stream.of(
                argumentSet("zero disables the cap", "{\"o\":{},\"a\":[1,2,3]}", """
                        {
                            "o": {},
                            "a": [1, 2, 3]
                        }
                        """, 0),
                argumentSet("exactly at the cap", "{\"o\":{},\"a\":[1,2,3]}", """
                        {
                            "o": {},
                            "a": [1, 2, 3]
                        }
                        """, 3),
                argumentSet("one element over the cap", "{\"o\":{},\"a\":[1,2,3]}", """
                        {
                            "o": {},
                            "a": [
                                1,
                                2,
                                3
                            ]
                        }
                        """, 2),
                argumentSet("members count as well as elements", "{\"o\":{},\"a\":{\"x\":1,\"y\":2}}", """
                        {
                            "o": {},
                            "a": {
                                "x": 1,
                                "y": 2
                            }
                        }
                        """, 1),
                argumentSet("a small container inherits its subtree's count", "{\"o\":{},\"a\":[[1,2,3]]}", """
                        {
                            "o": {},
                            "a": [
                                [
                                    1,
                                    2,
                                    3
                                ]
                            ]
                        }
                        """, 1),
                argumentSet("the same subtree stays inline under a wider cap", "{\"o\":{},\"a\":[[1,2,3]]}", """
                        {
                            "o": {},
                            "a": [[1, 2, 3]]
                        }
                        """, 3),
                argumentSet("single element chains survive a cap of one", "[[[[1]]]]", "[[[[1]]]]\n", 1),
                argumentSet("empty containers are never expanded", "{\"o\":{},\"a\":[],\"b\":{}}", """
                        {
                            "o": {},
                            "a": [],
                            "b": {}
                        }
                        """, 1),
                argumentSet("a scalar document is never expanded", "42", "42\n", 1));
    }

    @Test
    void inputOrderIsKeptByDefault() {
        assertEquals("{ \"b\": 1, \"a\": 2 }\n", JsonReallyPretty.format("{\"b\":1,\"a\":2}"));
    }

    @ParameterizedTest
    @MethodSource
    void sortKeys(final String in, final String want) {
        assertEquals(want, JsonReallyPretty.format(in, Options.defaults().withSortKeys(true)));
    }

    static Stream<ArgumentSet> sortKeys() {
        return Stream.of(
                argumentSet("simple case", "{\"b\":1,\"a\":2}", """
                        { "a": 2, "b": 1 }
                        """),
                argumentSet("already sorted", "{\"a\":1,\"b\":2}", """
                        { "a": 1, "b": 2 }
                        """),
                argumentSet("comparison is by byte, so upper case sorts first", "{\"b\":1,\"A\":2,\"a\":3,\"B\":4}", """
                        { "A": 2, "B": 4, "a": 3, "b": 1 }
                        """),
                argumentSet("digits and punctuation sort by byte too", "{\"_x\":1,\"10\":2,\"2\":3,\"a\":4}", """
                        { "10": 2, "2": 3, "_x": 1, "a": 4 }
                        """),
                argumentSet("non ascii keys sort after ascii", "{\"ä\":1,\"z\":2}", """
                        { "z": 2, "ä": 1 }
                        """),
                argumentSet("the empty key sorts first", "{\"a\":1,\"\":2}", """
                        { "": 2, "a": 1 }
                        """),
                argumentSet("sorting reaches nested objects", "{\"b\":{\"d\":1,\"c\":2},\"a\":[{\"z\":1,\"y\":2}]}", """
                        {
                            "a": [
                                { "y": 2, "z": 1 }
                            ],
                            "b": { "c": 2, "d": 1 }
                        }
                        """),
                argumentSet("array order is never touched", "[3,1,2]", "[3, 1, 2]\n"),
                argumentSet("duplicate keys stay in their order", "{\"b\":1,\"a\":2,\"b\":3}", """
                        { "a": 2, "b": 1, "b": 3 }
                        """),
                argumentSet("keys are compared unescaped", "{\"\\u0062\":1,\"a\\/\":2,\"a\\t\":3}", """
                        { "a\\t": 3, "a/": 2, "b": 1 }
                        """),
                argumentSet("values of every kind move with their keys", "{\"d\":\"x\",\"c\":[{\"z\":1},[2]],\"b\":{\"y\":[3]},\"a\":-1.5e3}", """
                        {
                            "a": -1.5e3,
                            "b": { "y": [3] },
                            "c": [
                                { "z": 1 },
                                [2]
                            ],
                            "d": "x"
                        }
                        """));
    }

    @Test
    void theLastMemberAfterSortingHasNoCommaToFitIn() {
        assertEquals("""
                {
                    "a": {},
                    "b": [1, 2]
                }
                """, JsonReallyPretty.format("{\"b\":[1,2],\"a\":{}}", Options.defaults().withMaxWidth(15).withSortKeys(true)));
    }

    /** Only the order of characters beyond U+FFFF tells UTF-8 from the UTF-16 that Java compares strings by. */
    @Test
    void keysSortByTheirUtf8() {
        assertEquals("{ \"\uffee\": 1, \"\ud83d\ude00\": 2 }\n",
                JsonReallyPretty.format("{\"\ud83d\ude00\":2,\"\uffee\":1}", Options.defaults().withSortKeys(true)));
    }

    @ParameterizedTest
    @MethodSource
    void indents(final String in, final String indent, final String want) {
        assertEquals(want, JsonReallyPretty.format(in, Options.defaults().withIndent(indent)));
    }

    static Stream<ArgumentSet> indents() {
        return Stream.of(
                argumentSet("two spaces", "{\"o\":{\"a\":1}}", "  ", """
                        {
                          "o": { "a": 1 }
                        }
                        """),
                argumentSet("eight spaces", "{\"o\":{\"a\":1}}", "        ", """
                        {
                                "o": { "a": 1 }
                        }
                        """),
                argumentSet("tab", "{\"o\":{\"a\":1}}", "\t", """
                        {
                        \t"o": { "a": 1 }
                        }
                        """),
                argumentSet("empty", "{\"o\":{\"a\":1}}", "", """
                        {
                        "o": { "a": 1 }
                        }
                        """),
                argumentSet("an arbitrary string is repeated per level", "{\"o\":{\"p\":{\"a\":1}}}", "..", """
                        {
                        .."o": {
                        ...."p": { "a": 1 }
                        ..}
                        }
                        """),
                argumentSet("levels accumulate", "{\"o\":{\"p\":{\"a\":1}}}", "  ", """
                        {
                          "o": {
                            "p": { "a": 1 }
                          }
                        }
                        """));
    }

    @ParameterizedTest
    @MethodSource
    void padding(final String in, final boolean braces, final boolean brackets, final String want) {
        assertEquals(want, JsonReallyPretty.format(in, Options.defaults().withSpaceInBraces(braces).withSpaceInBrackets(brackets)));
    }

    static Stream<ArgumentSet> padding() {
        return Stream.of(
                argumentSet("neither", "{\"a\":[1]}", false, false, """
                        {"a": [1]}
                        """),
                argumentSet("braces only", "{\"a\":[1]}", true, false, """
                        { "a": [1] }
                        """),
                argumentSet("brackets only", "{\"a\":[1]}", false, true, """
                        {"a": [ 1 ]}
                        """),
                argumentSet("both", "{\"a\":[1]}", true, true, """
                        { "a": [ 1 ] }
                        """),
                argumentSet("padding applies at every inline level", "[[1],[2]]", false, true, "[ [ 1 ], [ 2 ] ]\n"),
                argumentSet("an empty object is never padded", "{}", true, true, "{}\n"),
                argumentSet("an empty array is never padded", "[]", true, true, "[]\n"),
                argumentSet("empty containers inside a padded one", "[[],{}]", true, true, """
                        [
                            [],
                            {}
                        ]
                        """),
                argumentSet("padding does not apply to expanded containers", "{\"o\":{},\"a\":[1]}", true, true, """
                        {
                            "o": {},
                            "a": [ 1 ]
                        }
                        """));
    }

    @ParameterizedTest
    @MethodSource
    void trailingNewline(final String in, final String want) {
        assertEquals(want, JsonReallyPretty.format(in, Options.defaults().withTrailingNewline(false)));
        assertEquals(want + "\n", JsonReallyPretty.format(in));
    }

    static Stream<ArgumentSet> trailingNewline() {
        return Stream.of(
                argumentSet("inline object", "{\"a\":1}", "{ \"a\": 1 }"),
                argumentSet("expanded object", "{\"o\":{}}", "{\n    \"o\": {}\n}"),
                argumentSet("array", "[1]", "[1]"),
                argumentSet("scalar", "42", "42"));
    }

    /** No member gets lost, whatever a parser would make of it, and each of them counts for the layout. */
    @ParameterizedTest
    @MethodSource
    void duplicateKeys(final String in, final String want, final Options options) {
        assertEquals(want, JsonReallyPretty.format(in, options));
    }

    static Stream<ArgumentSet> duplicateKeys() {
        return Stream.of(
                argumentSet("all are kept where they are", "{\"a\":1,\"b\":2,\"a\":3}", """
                        { "a": 1, "b": 2, "a": 3 }
                        """, Options.defaults()),
                argumentSet("three of a kind", "{\"a\":1,\"a\":2,\"a\":3}", """
                        { "a": 1, "a": 2, "a": 3 }
                        """, Options.defaults()),
                argumentSet("each can force an expansion", "{\"a\":{\"x\":1},\"a\":2}", """
                        {
                            "a": { "x": 1 },
                            "a": 2
                        }
                        """, Options.defaults()),
                argumentSet("each counts as an item", "{\"a\":1,\"a\":2,\"a\":3}", """
                        {
                            "a": 1,
                            "a": 2,
                            "a": 3
                        }
                        """, Options.defaults().withMaxItems(2)),
                argumentSet("keys that no text can tell apart", "{\"\\ud800\":1,\"\\ud801\":2}", """
                        { "\\ud800": 1, "\\ud801": 2 }
                        """, Options.defaults()));
    }

}
