/** A JSON formatter that lays out a document by the shape of the data. */
module io.emontis.jrp {
    // not "static transitive", which would make Jackson mandatory for every module that uses this one
    requires static tools.jackson.core;
    requires static tools.jackson.databind;

    exports io.emontis.jrp;
    exports io.emontis.jrp.jackson;
}
