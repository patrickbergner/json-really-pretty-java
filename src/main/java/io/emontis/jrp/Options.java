package io.emontis.jrp;

import java.io.Serializable;
import java.util.Objects;

/**
 * Controls how {@link JsonReallyPretty} lays out a document. Options are immutable: take the {@link #defaults()} and change
 * what should be different, as in {@code Options.defaults().withMaxWidth(100).withSortKeys(true)}.
 *
 * <p>The layout rule that gives the library its name is not optional: a container collapses onto one line unless it holds an
 * object somewhere inside it, so a plain record like <code>{ "id": 7, "name": "example" }</code> stays a single line however
 * long it gets, while anything with real structure below it opens up. {@link #maxItems()} and {@link #maxWidth()} sit on top
 * of that as hard caps for people who do want a ceiling; both are off by default.
 */
public final class Options implements Serializable {

    private static final long serialVersionUID = 1L;

    private static final Options DEFAULTS = new Options("    ", 0, 0, true, false, false, true);

    private final String indent;

    private final int maxWidth;

    private final int maxItems;

    private final boolean spaceInBraces;

    private final boolean spaceInBrackets;

    private final boolean sortKeys;

    private final boolean trailingNewline;

    // private, so that further options can be added without breaking anybody's code
    private Options(final String indent, final int maxWidth, final int maxItems, final boolean spaceInBraces, final boolean spaceInBrackets,
            final boolean sortKeys, final boolean trailingNewline) {
        this.indent = Objects.requireNonNull(indent, "indent");
        this.maxWidth = maxWidth;
        this.maxItems = maxItems;
        this.spaceInBraces = spaceInBraces;
        this.spaceInBrackets = spaceInBrackets;
        this.sortKeys = sortKeys;
        this.trailingNewline = trailingNewline;
    }

    /**
     * Returns the default options: an indentation of four spaces, no caps, spaces in braces but not in brackets, keys in the
     * order of the input and a trailing newline.
     *
     * @return the default options
     */
    public static Options defaults() {
        return DEFAULTS;
    }

    /**
     * One level of indentation in an expanded container.
     *
     * @return the indentation
     */
    public String indent() {
        return this.indent;
    }

    /**
     * When greater than zero, expands any container whose one-line form would reach past this column.
     *
     * <p>The limit is best effort: a single string literal longer than that still overflows its line, because JSON strings
     * cannot be wrapped. A tab in the indentation counts as four columns.
     *
     * @return the limit, zero for none
     */
    public int maxWidth() {
        return this.maxWidth;
    }

    /**
     * When greater than zero, expands any container that holds more than this many members or elements.
     *
     * @return the limit, zero for none
     */
    public int maxItems() {
        return this.maxItems;
    }

    /**
     * Pads inline objects, as <code>{ "a": 1 }</code> rather than <code>{"a": 1}</code>.
     *
     * @return whether they are padded
     */
    public boolean spaceInBraces() {
        return this.spaceInBraces;
    }

    /**
     * Pads inline arrays, as <code>[ 1, 2 ]</code> rather than <code>[1, 2]</code>.
     *
     * @return whether they are padded
     */
    public boolean spaceInBrackets() {
        return this.spaceInBrackets;
    }

    /**
     * Emits object members in lexicographic order instead of the order they appear in the input. Members with the same key
     * keep theirs.
     *
     * @return whether members are sorted
     */
    public boolean sortKeys() {
        return this.sortKeys;
    }

    /**
     * Appends a final newline to the output.
     *
     * @return whether there is one
     */
    public boolean trailingNewline() {
        return this.trailingNewline;
    }

    /**
     * Changes {@link #indent()}.
     *
     * @param value one level of indentation, such as four spaces or a tab
     * @return the changed copy
     */
    public Options withIndent(final String value) {
        return new Options(value, this.maxWidth, this.maxItems, this.spaceInBraces, this.spaceInBrackets, this.sortKeys, this.trailingNewline);
    }

    /**
     * Changes {@link #maxWidth()}.
     *
     * @param value the limit, zero for none
     * @return the changed copy
     */
    public Options withMaxWidth(final int value) {
        return new Options(this.indent, value, this.maxItems, this.spaceInBraces, this.spaceInBrackets, this.sortKeys, this.trailingNewline);
    }

    /**
     * Changes {@link #maxItems()}.
     *
     * @param value the limit, zero for none
     * @return the changed copy
     */
    public Options withMaxItems(final int value) {
        return new Options(this.indent, this.maxWidth, value, this.spaceInBraces, this.spaceInBrackets, this.sortKeys, this.trailingNewline);
    }

    /**
     * Changes {@link #spaceInBraces()}.
     *
     * @param value whether inline objects are padded
     * @return the changed copy
     */
    public Options withSpaceInBraces(final boolean value) {
        return new Options(this.indent, this.maxWidth, this.maxItems, value, this.spaceInBrackets, this.sortKeys, this.trailingNewline);
    }

    /**
     * Changes {@link #spaceInBrackets()}.
     *
     * @param value whether inline arrays are padded
     * @return the changed copy
     */
    public Options withSpaceInBrackets(final boolean value) {
        return new Options(this.indent, this.maxWidth, this.maxItems, this.spaceInBraces, value, this.sortKeys, this.trailingNewline);
    }

    /**
     * Changes {@link #sortKeys()}.
     *
     * @param value whether members are sorted
     * @return the changed copy
     */
    public Options withSortKeys(final boolean value) {
        return new Options(this.indent, this.maxWidth, this.maxItems, this.spaceInBraces, this.spaceInBrackets, value, this.trailingNewline);
    }

    /**
     * Changes {@link #trailingNewline()}.
     *
     * @param value whether the output ends with a newline
     * @return the changed copy
     */
    public Options withTrailingNewline(final boolean value) {
        return new Options(this.indent, this.maxWidth, this.maxItems, this.spaceInBraces, this.spaceInBrackets, this.sortKeys, value);
    }

}
