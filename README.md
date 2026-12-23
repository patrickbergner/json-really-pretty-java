# JSON Really Pretty (jrp) Java Library

A Java library that lays out a JSON document by the *shape* of the data instead
of putting every single value on its own line. It works on its own, and as a
[formatter for Jackson 3](#with-jackson-3).

This is a port of the Golang library
[json-really-pretty-go](https://github.com/patrickbergner/json-really-pretty-go),
the formatting engine behind [jrp](https://github.com/patrickbergner/json-really-pretty-cli),
the JSON Really Pretty CLI. The output is the same, byte for byte. There is also
a port for PHP at [json-really-pretty-php](https://github.com/patrickbergner/json-really-pretty-php).

## Why this exists

Every common pretty printer, Jackson's included, treats JSON as a list of
members: one member, one line. That is fine for a small nested config, and
terrible for everything else. A file of 200 flat records turns into 1400 lines
of scroll, and a value you could have read at a glance is smeared over five
lines:

```json
{
    "id": 1,
    "name": "alpha",
    "scores": [
        10,
        20,
        30
    ],
    "active": true
}
```

Compact output has the opposite problem: it fits on one line, but nothing is
readable.

`JsonReallyPretty.format()` picks the middle. The rule is a single one:

> A container is written on one line **unless it holds an object somewhere
> inside it.**

So a plain record stays a single line however long it gets, while anything with
real structure below it opens up and shows that structure. The same data:

```json
[
    { "id": 1, "name": "alpha", "scores": [10, 20, 30], "active": true },
    { "id": 2, "name": "beta", "scores": [], "active": false },
    { "id": 3, "name": "gamma", "scores": [7], "active": null }
]
```

The result reads like a table where the data is tabular, and like a tree where
the data is a tree — which is normally what you wanted to see in the first
place.

A nested config behaves the same way. Leaf groups collapse, the structure that
carries them stays open:

```json
{
    "service": {
        "name": "gateway",
        "port": 8080,
        "tls": { "enabled": true, "ciphers": ["TLS_AES_128_GCM_SHA256", "TLS_AES_256_GCM_SHA384"] }
    },
    "replicas": 3,
    "hosts": ["a.example.com", "b.example.com", "c.example.com"],
    "labels": { "tier": "edge" },
    "flags": [],
    "limits": { "cpu": "500m", "mem": "512Mi" }
}
```

One more property worth knowing: **the rewrite is textual, not a round trip
through a parsed value.** Key order, repeated keys and number formatting survive
exactly as written — no `1e3` turning into `1000.0`, no reordered members, no
lost precision on big integers. Only strings are tidied up: an escape that JSON
does not need becomes the character it stands for, so `gr\u00fc\u00dfe` reads
`grüße` and `https:\/\/` reads `https://`.

## Usage

```xml
<dependency>
    <groupId>io.emontis</groupId>
    <artifactId>json-really-pretty</artifactId>
    <version>1.0.0</version>
</dependency>
```

With Gradle, that is `implementation("io.emontis:json-really-pretty:1.0.0")`.

Requires Java 17 or newer and nothing else. The name of the Java module is
`io.emontis.jrp`.

```java
import io.emontis.jrp.JsonReallyPretty;
import io.emontis.jrp.Options;

String pretty = JsonReallyPretty.format(json);
String narrow = JsonReallyPretty.format(json, Options.defaults().withMaxWidth(100).withSortKeys(true));

// the same for bytes in UTF-8
Files.write(path, JsonReallyPretty.format(Files.readAllBytes(path)));
```

The input has to be JSON in UTF-8, with or without a byte order mark, or a
`String` that could be written as such, and nest no deeper than 10,000 levels.
For anything else `format()` throws a `SyntaxException`, whose message starts
with the line and column of the problem:

```
3212:13: invalid character '"' after object key:value pair
```

They are also available from `getLine()` and `getColumn()`, and the rest from
`getDescription()`. The exception is an `IllegalArgumentException`.

## With Jackson 3

`JsonReallyPrettyModule` makes a mapper of
[Jackson 3](https://github.com/FasterXML/jackson) write this layout by itself:

```java
import io.emontis.jrp.jackson.JsonReallyPrettyModule;

JsonMapper mapper = JsonMapper.builder()
        .addModule(new JsonReallyPrettyModule()) // or with Options
        .enable(SerializationFeature.INDENT_OUTPUT)
        .build();

mapper.writeValueAsString(value); // a record, a bean, a map, a JsonNode
mapper.writeValue(path, value);
```

The module takes the place of Jackson's default pretty printer. That one is in
use with `INDENT_OUTPUT`, as above, or for a single document with
`mapper.writerWithDefaultPrettyPrinter()`. Everything else stays compact, so one
mapper can write readable files as well as logs with one entry per line.

- It only decides about the layout. How strings and numbers are written stays up
  to the mapper: escapes that it adds, for example to make JSON safe in HTML, are
  still there. No newline is added at the end, whatever `Options` says.
- A document is held in memory until it is complete, because the layout of an
  object depends on everything in it. JSON that is written piece by piece through
  a `JsonGenerator` cannot wait for that, and gets one value per line.

Jackson is an optional dependency: the library neither needs it nor brings it
along. The module works with version 3.0 and newer. With another library, or
with Jackson 2, format what it has written:

```java
JsonReallyPretty.format(gson.toJson(value));
```

## Options

`Options` is immutable. `Options.defaults()` has the values below, and each of
these methods returns a copy with another one:

| Method | Default | Description |
| --- | --- | --- |
| `withIndent` | `"    "` | The string used for one level of indentation in an expanded container, e.g. `"    "` or `"\t"`. |
| `withMaxWidth` | `0` | Expand containers whose one-line form would pass this column. `0` disables. |
| `withMaxItems` | `0` | Expand containers holding more than this many members or elements. `0` disables. |
| `withSpaceInBraces` | `true` | Write inline objects as `{ "a": 1 }` instead of `{"a": 1}`. |
| `withSpaceInBrackets` | `false` | Write inline arrays as `[ 1, 2 ]` instead of `[1, 2]`. |
| `withSortKeys` | `false` | Sort object keys instead of keeping the input order. |
| `withTrailingNewline` | `true` | Append a final newline to the output. |

### The two caps

The structural rule above is always in force and is not configurable — it is
what the library is for. `maxWidth` and `maxItems` sit *on top* of it as optional
ceilings for callers who do want a limit, and both are off by default.

- `withMaxWidth(40)` expands anything whose single line would reach past column
  40, so a long record falls back to conventional one-member-per-line output
  while its short neighbors stay inline. The cap is best effort: a single string
  literal longer than the limit still overflows, because JSON strings cannot be
  wrapped. A tab in the indentation counts as four columns.
- `withMaxItems(3)` expands anything with more than three members or elements,
  regardless of how short the line would be.

Both are measured over the whole subtree, so a container that is approved for
one line keeps everything below it on that line too.

### Style options

`spaceInBraces` and `spaceInBrackets` only affect *inline* containers. Turning
both off (`{"a": 1}` and `[1, 2]`) still keeps objects and arrays visually
distinct at a glance, since the bracket characters differ.

`sortKeys` is the only option that changes the data's presentation order;
without it the input order is preserved byte for byte. Members with the same key
stay in the order they are in.

## Development

```bash
./mvnw verify
```

This compiles, with every warning as an error, and runs the tests twice: with
Jackson and without it. `src/test/resources/testdata/` holds the same documents
as the `testdata/` of the Go library.
