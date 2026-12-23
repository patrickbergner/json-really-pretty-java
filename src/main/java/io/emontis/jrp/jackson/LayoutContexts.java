package io.emontis.jrp.jackson;

import tools.jackson.core.TokenStreamFactory;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.cfg.GeneratorSettings;
import tools.jackson.databind.cfg.SerializationContexts;
import tools.jackson.databind.ser.SerializationContextExt;
import tools.jackson.databind.ser.SerializerCache;
import tools.jackson.databind.ser.SerializerFactory;

// creates a LayoutContext for everything that a mapper writes
final class LayoutContexts extends SerializationContexts {

    private static final long serialVersionUID = 1L;

    // creates the generators that write into memory
    private final transient TokenStreamFactory memoryFactory;

    LayoutContexts() {
        this.memoryFactory = null;
    }

    private LayoutContexts(final TokenStreamFactory streamFactory, final SerializerFactory serializerFactory, final SerializerCache cache) {
        super(streamFactory, serializerFactory, cache);
        // what decorates the output, such as an encryption, is meant for the final document
        this.memoryFactory = ((streamFactory instanceof final JsonFactory jsonFactory) && (null != jsonFactory.getOutputDecorator()))
                ? jsonFactory.rebuild().outputDecorator(null).build()
                : streamFactory;
    }

    @Override
    protected SerializationContexts forMapper(final Object mapper, final TokenStreamFactory streamFactory, final SerializerFactory serializerFactory,
            final SerializerCache cache) {
        return new LayoutContexts(streamFactory, serializerFactory, cache);
    }

    @Override
    public SerializationContextExt createContext(final SerializationConfig config, final GeneratorSettings settings) {
        return new LayoutContext(this._streamFactory, this.memoryFactory, config, settings, this._serializerFactory, this._cache);
    }

}
