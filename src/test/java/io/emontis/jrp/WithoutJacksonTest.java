package io.emontis.jrp;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Makes sure that the second run of the tests really has no Jackson, see pom.xml. It is left out of the first one. */
class WithoutJacksonTest {

    @Test
    void jacksonIsMissing() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("tools.jackson.core.JsonGenerator"));
        assertThrows(ClassNotFoundException.class, () -> Class.forName("tools.jackson.databind.ObjectMapper"));
    }

}
