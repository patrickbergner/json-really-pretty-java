package io.emontis.jrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments.ArgumentSet;
import org.junit.jupiter.params.provider.MethodSource;

class GoldenTest {

    @ParameterizedTest
    @MethodSource
    void documents(final String in, final String want, final Options options) {
        assertEquals(Testdata.read(want), JsonReallyPretty.format(Testdata.read(in), options));
    }

    static Stream<ArgumentSet> documents() {
        return Stream.of(
                argumentSet("flat record collapses however long it is",
                        "01-record.in.json", "01-record.want.json", Options.defaults()),
                argumentSet("max width expands only the container that overflows",
                        "01-record.in.json", "01-record.tags-inline.want.json", Options.defaults().withMaxWidth(120)),
                argumentSet("max items expands only the container that exceeds it",
                        "01-record.in.json", "01-record.tags-inline.want.json", Options.defaults().withMaxItems(3)),
                argumentSet("a tight item cap gives traditional output",
                        "01-record.in.json", "01-record.expanded.want.json", Options.defaults().withMaxItems(1)),
                argumentSet("a nested object expands its ancestors",
                        "02-nested.in.json", "02-nested.want.json", Options.defaults()),
                argumentSet("scalars keep their literal form",
                        "03-scalars.in.json", "03-scalars.want.json", Options.defaults()),
                argumentSet("arrays of arrays never force an expansion",
                        "04-matrix.in.json", "04-matrix.want.json", Options.defaults()),
                argumentSet("a config tree opens only where objects nest",
                        "05-config.in.json", "05-config.want.json", Options.defaults()),
                argumentSet("sorting reaches every level of the config tree",
                        "05-config.in.json", "05-config.sorted.want.json", Options.defaults().withSortKeys(true)),
                argumentSet("brace and bracket padding are independent",
                        "05-config.in.json", "05-config.tight-braces-padded-brackets.want.json",
                        Options.defaults().withSpaceInBraces(false).withSpaceInBrackets(true)),
                argumentSet("tab indent",
                        "05-config.in.json", "05-config.tab.want.json", Options.defaults().withIndent("\t")),
                argumentSet("a width cap expands from the inside out",
                        "05-config.in.json", "05-config.width-60.want.json", Options.defaults().withMaxWidth(60)),
                argumentSet("an item cap leaves containers at or below it alone",
                        "05-config.in.json", "05-config.items-2.want.json", Options.defaults().withMaxItems(2)),
                argumentSet("deep nesting indents one level at a time",
                        "06-deep.in.json", "06-deep.want.json", Options.defaults()),
                argumentSet("two space indent",
                        "06-deep.in.json", "06-deep.indent-2.want.json", Options.defaults().withIndent("  ")),
                argumentSet("empty and mixed containers follow the structural rule",
                        "07-shapes.in.json", "07-shapes.want.json", Options.defaults()),
                argumentSet("an item cap of one still inlines single element chains",
                        "07-shapes.in.json", "07-shapes.items-1.want.json", Options.defaults().withMaxItems(1)),
                argumentSet("string escapes survive a round trip",
                        "08-strings.in.json", "08-strings.want.json", Options.defaults()),
                argumentSet("keys sort by their decoded text, not their escaped form",
                        "08-strings.in.json", "08-strings.sorted-items-1.want.json", Options.defaults().withMaxItems(1).withSortKeys(true)),
                argumentSet("number literals are copied verbatim",
                        "09-numbers.in.json", "09-numbers.want.json", Options.defaults()),
                argumentSet("number literals survive an expansion too",
                        "09-numbers.in.json", "09-numbers.items-1.want.json", Options.defaults().withMaxItems(1)),
                argumentSet("a list of records gives one record per line",
                        "10-records.in.json", "10-records.want.json", Options.defaults()),
                argumentSet("a width cap breaks the records but keeps their short arrays",
                        "10-records.in.json", "10-records.width-40.want.json", Options.defaults().withMaxWidth(40)),
                argumentSet("an item cap is measured over the whole subtree",
                        "10-records.in.json", "10-records.items-3.want.json", Options.defaults().withMaxItems(3)),
                argumentSet("sorting and bracket padding combine",
                        "10-records.in.json", "10-records.sorted-padded.want.json", Options.defaults().withSpaceInBrackets(true).withSortKeys(true)),
                argumentSet("without a cap even a very wide line stays inline",
                        "11-wide.in.json", "11-wide.want.json", Options.defaults()),
                argumentSet("a tight width cap expands all but the shortest array",
                        "11-wide.in.json", "11-wide.width-30.want.json", Options.defaults().withMaxWidth(30)),
                argumentSet("a generous width cap changes nothing",
                        "11-wide.in.json", "11-wide.width-80.want.json", Options.defaults().withMaxWidth(80)));
    }

    /** A file that has come over from the Go library needs a case above, or it tests nothing. */
    @Test
    void everyDocumentIsUsed() {
        final List<Object> used = documents().map(document -> document.get()[1]).toList();
        assertEquals(List.of(), Testdata.names(".want.json").stream().filter(name -> !used.contains(name)).toList());
    }

}
