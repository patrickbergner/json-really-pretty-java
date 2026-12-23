package io.emontis.jrp.internal;

// what the writer has to know about an object or array before it writes the first character of it; scalars need no such record: the writer
// copies them from the document as it comes across them
final class Box {

    final boolean isObject;

    // members or elements
    int count;

    // the display width of the fully inline form, including the brackets and every separator inside
    long width = 2;

    // set if the container cannot go on one line however wide that may be: it has an object somewhere inside, or a container in it, itself
    // included, exceeds maxItems; looking at everything inside keeps that limit consistent: whatever is part of an inline container can be
    // inline too
    boolean open;

    // offset after the closing bracket
    int end;

    // index of the first box after this one and those inside it
    int next;

    Box(final boolean isObject) {
        this.isObject = isObject;
    }

    char closingBracket() {
        return this.isObject ? '}' : ']';
    }

}
