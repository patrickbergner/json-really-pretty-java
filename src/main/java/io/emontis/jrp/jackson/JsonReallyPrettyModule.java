package io.emontis.jrp.jackson;

import java.io.Serializable;
import java.util.Objects;

import io.emontis.jrp.Options;
import tools.jackson.core.Version;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.cfg.MapperBuilder;

/**
 * Makes a Jackson 3 mapper write JSON in the layout of {@link io.emontis.jrp.JsonReallyPretty}, wherever it would use its
 * default pretty printer: always with {@link tools.jackson.databind.SerializationFeature#INDENT_OUTPUT}, or for a single
 * document with {@link tools.jackson.databind.ObjectMapper#writerWithDefaultPrettyPrinter()}.
 *
 * <pre>{@code
 * JsonMapper mapper = JsonMapper.builder()
 *         .addModule(new JsonReallyPrettyModule())
 *         .enable(SerializationFeature.INDENT_OUTPUT)
 *         .build();
 * }</pre>
 *
 * <p>The module only decides about the layout. How strings and numbers are written stays up to the mapper, and so does what
 * follows the document, so {@link Options#trailingNewline()} has no effect.
 *
 * <p>A document is held in memory until it is complete, as the layout of an object depends on everything in it. What is
 * written piece by piece through a {@link tools.jackson.core.JsonGenerator} cannot wait for that, and gets one value per line.
 */
public final class JsonReallyPrettyModule extends JacksonModule implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Options options;

    /**
     * Creates a module with the default options.
     */
    public JsonReallyPrettyModule() {
        this(Options.defaults());
    }

    /**
     * Creates a module.
     *
     * @param options how to lay out the documents
     */
    public JsonReallyPrettyModule(final Options options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    @Override
    public String getModuleName() {
        return "json-really-pretty";
    }

    @Override
    public Version version() {
        return Version.unknownVersion();
    }

    @Override
    public void setupModule(final SetupContext context) {
        ((MapperBuilder<?, ?>) context.getOwner())
                .defaultPrettyPrinter(new LayoutPrinter(this.options))
                .serializationContexts(new LayoutContexts());
    }

}
