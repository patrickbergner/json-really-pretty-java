package io.emontis.jrp.jackson;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.StringWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments.ArgumentSet;
import org.junit.jupiter.params.provider.MethodSource;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.emontis.jrp.JsonReallyPretty;
import io.emontis.jrp.Options;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.PrettyPrinter;
import tools.jackson.core.SerializableString;
import tools.jackson.core.StreamWriteFeature;
import tools.jackson.core.io.CharacterEscapes;
import tools.jackson.core.io.IOContext;
import tools.jackson.core.io.OutputDecorator;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.MinimalPrettyPrinter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SequenceWriter;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

class JsonReallyPrettyModuleTest {

    public record Limits(String cpu, String mem) {
    }

    public record Service(String name, int port, List<String> hosts, Limits limits, BigDecimal price, Object owner) {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.SIMPLE_NAME, property = "kind")
    public interface Shape {
    }

    public record Circle(int radius, Limits limits) implements Shape {
    }

    public record Broken(String fine) {

        public String getBroken() {
            throw new IllegalStateException("broken");
        }

    }

    private static final Limits LIMITS = new Limits("500m", "1Gi");

    private static final Service SERVICE = new Service("gate \"way\" / ü", 8080, List.of("a", "b"), LIMITS, new BigDecimal("1.50"), null);

    private static final JsonMapper PLAIN = JsonMapper.shared();

    // lays out what is asked for only
    private static final JsonMapper MAPPER = JsonMapper.builder().addModule(new JsonReallyPrettyModule()).build();

    // lays out everything
    private static final JsonMapper INDENTING = MAPPER.rebuild().enable(SerializationFeature.INDENT_OUTPUT).build();

    @Test
    void laysOutWhatJacksonWouldIndent() {
        final String pretty = """
                {
                    "name": "gate \\"way\\" / ü",
                    "port": 8080,
                    "hosts": ["a", "b"],
                    "limits": { "cpu": "500m", "mem": "1Gi" },
                    "price": 1.50,
                    "owner": null
                }""";
        assertEquals(pretty, INDENTING.writeValueAsString(SERVICE));
        assertEquals(pretty, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(SERVICE));
    }

    /** One mapper can write indented files and logs with an entry per line. */
    @Test
    void leavesEverythingElseCompact() {
        final String compact = PLAIN.writeValueAsString(SERVICE);
        assertEquals(compact, MAPPER.writeValueAsString(SERVICE));
        assertEquals(compact, INDENTING.writer().without(SerializationFeature.INDENT_OUTPUT).writeValueAsString(SERVICE));
    }

    @ParameterizedTest
    @MethodSource
    void writesTheSameEverywhere(final Object value, @TempDir final Path directory) throws IOException {
        final String want = JsonReallyPretty.format(PLAIN.writeValueAsString(value), Options.defaults().withTrailingNewline(false));
        assertEquals(want, INDENTING.writeValueAsString(value));
        assertEquals(want, new String(INDENTING.writeValueAsBytes(value), StandardCharsets.UTF_8));

        final Path file = directory.resolve("value.json");
        INDENTING.writeValue(file, value);
        assertEquals(want, Files.readString(file));

        final StringWriter writer = new StringWriter();
        INDENTING.writeValue(writer, value);
        assertEquals(want, writer.toString());

        // nothing tells the end of the document here except the end of the call
        final ByteArrayOutputStream stream = new ByteArrayOutputStream();
        INDENTING.writer().without(StreamWriteFeature.AUTO_CLOSE_TARGET).without(StreamWriteFeature.FLUSH_PASSED_TO_STREAM).writeValue(stream, value);
        assertEquals(want, stream.toString(StandardCharsets.UTF_8));
    }

    static Stream<ArgumentSet> writesTheSameEverywhere() {
        return Stream.of(
                argumentSet("record", SERVICE),
                argumentSet("list of records", List.of(SERVICE, SERVICE)),
                argumentSet("map", new TreeMap<>(Map.of("one", List.of(1, List.of(2)), "two", Map.of("service", SERVICE)))),
                argumentSet("tree", PLAIN.readTree("{\"z\":[1,2,{\"a\":[]}],\"ü\":\"😀 /\",\"n\":1.0}")),
                argumentSet("array", new int[] { 1, 2 }),
                argumentSet("empty list", List.of()),
                argumentSet("empty map", Map.of()),
                argumentSet("string", "text"),
                argumentSet("number", 42),
                argumentSet("null", (Object) null));
    }

    @Test
    void usesTheOptions() {
        final Options options = Options.defaults().withIndent("\t").withMaxItems(1).withSortKeys(true);
        final JsonMapper mapper = JsonMapper.builder().addModule(new JsonReallyPrettyModule(options)).build();
        assertEquals("{\n\t\"a\": [1],\n\t\"b\": 2\n}", mapper.writerWithDefaultPrettyPrinter().writeValueAsString(PLAIN.readTree("{\"b\":2,\"a\":[1]}")));

        final JsonMapper changed = mapper.rebuild().addModule(new JsonReallyPrettyModule()).build();
        assertEquals("[1, 2]", changed.writerWithDefaultPrettyPrinter().writeValueAsString(List.of(1, 2)));
    }

    /** Strings are the mapper's business: undoing its escapes could be dangerous, if they are there to put JSON into HTML. */
    @Test
    void keepsTheEscapesOfTheMapper() {
        final JsonMapper html = JsonMapper.builder(JsonFactory.builder().characterEscapes(new HtmlEscapes()).build())
                .addModule(new JsonReallyPrettyModule()).build();
        assertEquals("{ \"a\": \"\\u003C/script>\" }", html.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of("a", "</script>")));

        final JsonMapper ascii = JsonMapper.builder().enable(JsonWriteFeature.ESCAPE_NON_ASCII).addModule(new JsonReallyPrettyModule()).build();
        assertEquals("[\"\\u00FC\"]", ascii.writerWithDefaultPrettyPrinter().writeValueAsString(List.of("ü")));
    }

    /** The width of an escape is what the mapper makes of it, not what JsonReallyPretty would. */
    @Test
    void measuresTheEscapesOfTheMapper() {
        final JsonMapper ascii = INDENTING.rebuild().enable(JsonWriteFeature.ESCAPE_NON_ASCII).build();
        final JsonMapper wide = ascii.rebuild().addModule(new JsonReallyPrettyModule(Options.defaults().withMaxWidth(10))).build();
        assertEquals("[\"\\u00FC\"]", wide.writeValueAsString(List.of("ü")));
        final JsonMapper narrow = ascii.rebuild().addModule(new JsonReallyPrettyModule(Options.defaults().withMaxWidth(9))).build();
        assertEquals("[\n    \"\\u00FC\"\n]", narrow.writeValueAsString(List.of("ü")));
    }

    @Test
    void anotherPrinterTakesPrecedence() {
        for (final PrettyPrinter printer : new PrettyPrinter[] { new MinimalPrettyPrinter(), new DefaultPrettyPrinter() }) {
            assertEquals(PLAIN.writer().with(printer).writeValueAsString(SERVICE), INDENTING.writer().with(printer).writeValueAsString(SERVICE));
        }
    }

    @Test
    void treesAndConversionsWork() {
        assertEquals(PLAIN.<JsonNode>valueToTree(SERVICE), INDENTING.<JsonNode>valueToTree(SERVICE));
        assertEquals(LIMITS, INDENTING.convertValue(Map.of("cpu", "500m", "mem", "1Gi"), Limits.class));
        assertEquals(SERVICE, INDENTING.readValue(INDENTING.writeValueAsString(SERVICE), Service.class));
    }

    @Test
    void typesAndRootNamesWork() {
        assertEquals("""
                {
                    "kind": "Circle",
                    "radius": 1,
                    "limits": { "cpu": "500m", "mem": "1Gi" }
                }""", INDENTING.writerFor(Shape.class).writeValueAsString(new Circle(1, LIMITS)));
        assertEquals("""
                {
                    "root": { "cpu": "500m", "mem": "1Gi" }
                }""", INDENTING.writer().with(SerializationFeature.WRAP_ROOT_VALUE).withRootName("root").writeValueAsString(LIMITS));
    }

    /** Going through the value a second time would find nothing anymore. */
    @Test
    void readsAnIteratorOnce() {
        assertEquals("[1, 2]", INDENTING.writeValueAsString(List.of(1, 2).iterator()));
    }

    @Test
    void laysOutEveryDocumentOfASequence() {
        final StringWriter out = new StringWriter();
        try (SequenceWriter sequence = INDENTING.writer().writeValues(out)) {
            sequence.write(LIMITS).write(List.of(LIMITS));
        }
        assertEquals("""
                { "cpu": "500m", "mem": "1Gi" } [
                    { "cpu": "500m", "mem": "1Gi" }
                ]""", out.toString());
    }

    @Test
    void whatIsWrittenPieceByPieceGetsOneValuePerLine() {
        final StringWriter out = new StringWriter();
        try (JsonGenerator generator = INDENTING.createGenerator(out)) {
            generator.writeStartArray();
            generator.writePOJO(LIMITS);
            INDENTING.writeValue(generator, 1);
            generator.writeEndArray();
        }
        assertEquals("""
                [
                    {
                        "cpu": "500m",
                        "mem": "1Gi"
                    },
                    1
                ]""", out.toString().replace("\" :", "\":"));
    }

    @Test
    void aFailureLeavesNothingBehind() {
        final StringWriter out = new StringWriter();
        assertThrows(JacksonException.class, () -> INDENTING.writeValue(out, new Broken("fine")));
        assertEquals("", out.toString());
    }

    @Test
    void decoratesTheOutputOnce() {
        final JsonMapper mapper = JsonMapper.builder(JsonFactory.builder().outputDecorator(new Colons()).build())
                .addModule(new JsonReallyPrettyModule()).build();
        assertEquals("{ \"a\"= 1 }", mapper.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of("a", 1)));
    }

    @Test
    void theMapperStaysSerializable() throws IOException, ClassNotFoundException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(INDENTING);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals("{ \"cpu\": \"500m\", \"mem\": \"1Gi\" }", ((JsonMapper) in.readObject()).writeValueAsString(LIMITS));
        }
    }

    private static final class HtmlEscapes extends CharacterEscapes {

        private static final long serialVersionUID = 1L;

        @Override
        public int[] getEscapeCodesForAscii() {
            final int[] codes = standardAsciiEscapesForJSON();
            codes['<'] = ESCAPE_STANDARD;
            return codes;
        }

        @Override
        public SerializableString getEscapeSequence(final int character) {
            return null;
        }

    }

    /** Changes the output in a way that no JSON parser would accept. */
    private static final class Colons extends OutputDecorator {

        private static final long serialVersionUID = 1L;

        @Override
        public OutputStream decorate(final IOContext context, final OutputStream out) {
            throw new UnsupportedOperationException("only text is written here");
        }

        @Override
        public Writer decorate(final IOContext context, final Writer out) {
            return new FilterWriter(out) {

                @Override
                public void write(final char[] text, final int offset, final int length) throws IOException {
                    super.write(new String(text, offset, length).replace(':', '='), 0, length);
                }

            };
        }

    }

}
