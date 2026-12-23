package io.emontis.jrp;

/**
 * Tells where and why a document could not be read.
 */
public final class SyntaxException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final int line;

    private final int column;

    private final String description;

    /**
     * Creates an exception with the message {@code line:column: description}.
     *
     * @param line        see {@link #getLine()}
     * @param column      see {@link #getColumn()}
     * @param description see {@link #getDescription()}
     */
    public SyntaxException(final int line, final int column, final String description) {
        super(line + ":" + column + ": " + description);
        this.line = line;
        this.column = column;
        this.description = description;
    }

    /**
     * Returns the line of the offending character.
     *
     * @return the line, counted from 1
     */
    public int getLine() {
        return this.line;
    }

    /**
     * Returns the column of the offending character.
     *
     * @return the column, counted from 1 in characters, not in bytes
     */
    public int getColumn() {
        return this.column;
    }

    /**
     * Returns what is wrong. The message has the position in front of it.
     *
     * @return the description
     */
    public String getDescription() {
        return this.description;
    }

}
