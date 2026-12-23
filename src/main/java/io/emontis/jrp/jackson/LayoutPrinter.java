package io.emontis.jrp.jackson;

import io.emontis.jrp.Options;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;

// tells LayoutContext that a document is to be laid out, and how; as a printer it only serves for what is written piece by piece: a printer has to
// write the line break after an opening bracket before anybody knows what follows
final class LayoutPrinter extends DefaultPrettyPrinter {

    private static final long serialVersionUID = 1L;

    private final Options options;

    LayoutPrinter(final Options options) {
        this.options = options;
        final Indenter indenter = new DefaultIndenter(options.indent(), "\n");
        indentArraysWith(indenter);
        indentObjectsWith(indenter);
    }

    Options options() {
        return this.options;
    }

    @Override
    public DefaultPrettyPrinter createInstance() {
        return new LayoutPrinter(this.options);
    }

}
