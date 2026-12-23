package io.emontis.jrp.jackson;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import io.emontis.jrp.internal.Formatter;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.PrettyPrinter;
import tools.jackson.core.TokenStreamFactory;
import tools.jackson.core.json.JsonGeneratorBase;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.cfg.GeneratorSettings;
import tools.jackson.databind.jsontype.TypeSerializer;
import tools.jackson.databind.ser.SerializationContextExt;
import tools.jackson.databind.ser.SerializerCache;
import tools.jackson.databind.ser.SerializerFactory;

// lets Jackson write a document into memory if it is to be laid out, and passes it on when it is complete; there is one context per document
final class LayoutContext extends SerializationContextExt {

    private final TokenStreamFactory memoryFactory;

    private boolean writingIntoMemory;

    LayoutContext(final TokenStreamFactory streamFactory, final TokenStreamFactory memoryFactory, final SerializationConfig config,
            final GeneratorSettings settings, final SerializerFactory serializerFactory, final SerializerCache cache) {
        super(streamFactory, config, settings, serializerFactory, cache);
        this.memoryFactory = memoryFactory;
    }

    @Override
    public PrettyPrinter getPrettyPrinter() {
        return this.writingIntoMemory ? null : super.getPrettyPrinter();
    }

    @Override
    public void serializeValue(final JsonGenerator generator, final Object value) {
        write(generator, target -> super.serializeValue(target, value));
    }

    @Override
    public void serializeValue(final JsonGenerator generator, final Object value, final JavaType rootType) {
        write(generator, target -> super.serializeValue(target, value, rootType));
    }

    @Override
    public void serializeValue(final JsonGenerator generator, final Object value, final JavaType rootType, final ValueSerializer<Object> serializer) {
        write(generator, target -> super.serializeValue(target, value, rootType, serializer));
    }

    @Override
    public void serializePolymorphic(final JsonGenerator generator, final Object value, final JavaType rootType,
            final ValueSerializer<Object> serializer, final TypeSerializer typeSerializer) {
        write(generator, target -> super.serializePolymorphic(target, value, rootType, serializer, typeSerializer));
    }

    private void write(final JsonGenerator generator, final Consumer<JsonGenerator> serialization) {
        // everything else is written the way Jackson does it: with another printer or none, a value inside of a document that somebody writes piece
        // by piece, and what does not become text, as in ObjectMapper.valueToTree
        if (this.writingIntoMemory || !(getPrettyPrinter() instanceof final LayoutPrinter printer) || !generator.streamWriteContext().inRoot()
                || !(generator instanceof JsonGeneratorBase)) {
            serialization.accept(generator);
            return;
        }

        final ByteArrayOutputStream json = new ByteArrayOutputStream();
        this.writingIntoMemory = true;
        try (JsonGenerator target = this.memoryFactory.createGenerator(this, json)) {
            serialization.accept(target);
        } finally {
            this.writingIntoMemory = false;
        }
        final byte[] formatted = Formatter.format(json.toByteArray(), printer.options().withTrailingNewline(false), false);
        generator.writeRawValue(new String(formatted, StandardCharsets.UTF_8));
    }

}
