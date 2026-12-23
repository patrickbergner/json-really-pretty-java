package io.emontis.jrp;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** The documents in testdata/, which are the same as those of the Go library. */
final class Testdata {

    private static final Path DIRECTORY = Path.of("src/test/resources/testdata");

    private Testdata() {
    }

    static String read(final String name) {
        try {
            return Files.readString(DIRECTORY.resolve(name));
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Returns the names of the files that end in the suffix. */
    static List<String> names(final String suffix) {
        try (Stream<Path> files = Files.list(DIRECTORY)) {
            return files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(suffix)).sorted().toList();
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

}
