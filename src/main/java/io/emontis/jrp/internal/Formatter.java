package io.emontis.jrp.internal;

import java.util.List;

import io.emontis.jrp.Options;

/**
 * The entrance to this package, which nobody outside of the library should use.
 */
public final class Formatter {

    private Formatter() {
    }

    /**
     * Goes through the text twice and builds no tree of it: first to check the document and measure its objects and arrays,
     * then to copy it value by value, where the measurements tell which containers have to be broken up.
     *
     * @param json             the document in UTF-8, without a byte order mark
     * @param options          how to lay it out
     * @param normalizeStrings whether strings lose the escapes they do not need, instead of being copied as they are
     * @return the document in its new layout
     */
    public static byte[] format(final byte[] json, final Options options, final boolean normalizeStrings) {
        final List<Box> boxes = new Scanner(json, options, normalizeStrings).scan();
        return new Writer(json, options, normalizeStrings, boxes).write();
    }

}
