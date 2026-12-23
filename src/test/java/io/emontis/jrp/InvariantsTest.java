package io.emontis.jrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments.ArgumentSet;
import org.junit.jupiter.params.provider.MethodSource;

import tools.jackson.core.JsonParser;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.json.JsonMapper;

/**
 * What has to hold for any document and any options: however the layout comes out, the document still means the same thing, and
 * formatting it again changes nothing. Jackson says what a document means, and whether it is one.
 */
class InvariantsTest {

    private static final List<String> DOCUMENTS = List.of(
            "{}", "[]", "null", "\"x\"", "-1.5e3",
            "{\"a\":1,\"b\":[1,2,{\"c\":{}}],\"\":null}",
            "[[],[[]],[{}],{\"k\":[[1,2],[3]]}]",
            "{\"dup\":1,\"dup\":{\"x\":[1,2,3]},\"z\":\"grüß\"}",
            "[\"\\ud83d\\ude00\",\"\\u2028\",\"\\/\"]");

    // half of a surrogate pair is JSON, but newer versions of Jackson refuse it in some places
    private static final Pattern HALF_PAIR = Pattern.compile("(?i)\\\\ud[89ab]..(?!\\\\ud[c-f])|(?<!\\\\ud[89ab]..)\\\\ud[c-f]");

    // every option, on its own and in combination
    private static final Map<String, Options> OPTION_SETS = new LinkedHashMap<>();

    static {
        final Options defaults = Options.defaults();
        OPTION_SETS.put("default", defaults);
        OPTION_SETS.put("width 1", defaults.withMaxWidth(1));
        OPTION_SETS.put("width 40", defaults.withMaxWidth(40));
        OPTION_SETS.put("width 200", defaults.withMaxWidth(200));
        OPTION_SETS.put("items 1", defaults.withMaxItems(1));
        OPTION_SETS.put("items 3", defaults.withMaxItems(3));
        OPTION_SETS.put("sort keys", defaults.withSortKeys(true));
        OPTION_SETS.put("tight braces", defaults.withSpaceInBraces(false));
        OPTION_SETS.put("padded brackets", defaults.withSpaceInBrackets(true));
        OPTION_SETS.put("tab indent", defaults.withIndent("\t"));
        OPTION_SETS.put("no indent", defaults.withIndent(""));
        OPTION_SETS.put("no trailing nl", defaults.withTrailingNewline(false));
        OPTION_SETS.put("everything on", defaults.withIndent("  ").withMaxWidth(30).withMaxItems(2).withSpaceInBrackets(true).withSortKeys(true));
    }

    @ParameterizedTest
    @MethodSource
    void keepsTheDataAndIsStable(final String json, final Options options) {
        check(json, options);
    }

    static Stream<ArgumentSet> keepsTheDataAndIsStable() {
        return documents().entrySet().stream().flatMap(document -> OPTION_SETS.entrySet().stream()
                .map(options -> argumentSet(document.getKey() + ", " + options.getKey(), document.getValue(), options.getValue())));
    }

    /** Damages documents at random. Whatever is still JSON has to be accepted, and nothing else. */
    @Test
    void randomChanges() {
        final Random random = new Random(1);
        final List<String> documents = List.copyOf(documents().values());
        final List<Options> optionSets = List.copyOf(OPTION_SETS.values());
        final String[] snippets = {
            "", "{", "}", "[", "]", ",", ":", "\"", "\\", "0", "1", "-", ".", "e", "+", "t", "true", "nul", " ", "\n", "\r\n", "\0", "\1",
            "\\u", "\\u00e4", "\\x", "/", "'", "\u00a0", "ü", "😀"
        };
        int valid = 0;
        for (int run = 0; run < 5000; run++) {
            String json = documents.get(random.nextInt(documents.size()));
            for (int changes = 1 + random.nextInt(2); changes > 0; changes--) {
                final int length = json.codePointCount(0, json.length());
                final int from = random.nextInt(length + 1);
                final int to = Math.min(length, from + random.nextInt(3));
                json = json.substring(0, json.offsetByCodePoints(0, from)) + snippets[random.nextInt(snippets.length)]
                        + json.substring(json.offsetByCodePoints(0, to));
            }
            final String damaged = json;
            final Options options = optionSets.get(random.nextInt(optionSets.size()));
            if (HALF_PAIR.matcher(damaged).find()) {
                continue;
            }
            if (null != tokens(damaged)) {
                valid++;
                check(damaged, options);
            } else {
                assertThrows(SyntaxException.class, () -> JsonReallyPretty.format(damaged, options), damaged);
            }
        }
        assertTrue(valid > 500, "only " + valid + " documents were still valid");
    }

    private static void check(final String json, final Options options) {
        final String once = JsonReallyPretty.format(json, options);
        List<String> want = tokens(json);
        List<String> got = tokens(once);
        if (options.sortKeys()) {
            want = want.stream().sorted().toList();
            got = got.stream().sorted().toList();
        }
        assertEquals(want, got);
        assertEquals(once, JsonReallyPretty.format(once, options));
    }

    // lists what a document consists of, null if it is no JSON; unlike a parsed value the list keeps repeated keys, their order and the way
    // numbers are written
    private static List<String> tokens(final String json) {
        final List<String> tokens = new ArrayList<>();
        int values = 0;
        try (JsonParser parser = JsonMapper.shared().createParser(json)) {
            while (null != parser.nextToken()) {
                tokens.add(parser.currentToken() + " " + parser.getString());
                if (parser.streamReadContext().inRoot()) {
                    values++;
                }
            }
        } catch (final StreamReadException ex) {
            return null;
        }
        return (values == 1) ? tokens : null;
    }

    private static Map<String, String> documents() {
        final Map<String, String> documents = new LinkedHashMap<>();
        Testdata.names(".in.json").forEach(name -> documents.put(name, Testdata.read(name)));
        DOCUMENTS.forEach(document -> documents.put(document, document));
        return documents;
    }

}
