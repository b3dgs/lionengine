/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test {@link JsonWriter} (REQ-SAVE-001).
 */
final class JsonWriterTest
{
    /** Source name of the documents read back. */
    private static final String SOURCE = "save.json";
    /** Every control character below {@code U+0020}, then the characters escaped by a letter. */
    private static final String CONTROLS;
    /** Escaped text of {@link #CONTROLS}, between quotes. */
    private static final String CONTROLS_ESCAPED = "\"\\u0000\\u0001\\u0002\\u0003\\u0004\\u0005\\u0006\\u0007"
                                                   + "\\b\\t\\n\\u000b\\f\\r\\u000e\\u000f"
                                                   + "\\u0010\\u0011\\u0012\\u0013\\u0014\\u0015\\u0016\\u0017"
                                                   + "\\u0018\\u0019\\u001a\\u001b\\u001c\\u001d\\u001e\\u001f"
                                                   + "\\\"\\\\/\"";
    /** A two-byte character in UTF-8: e with acute accent. */
    private static final char E_ACUTE = 0xE9;
    /** A three-byte character in UTF-8: the euro sign. */
    private static final char EURO = 0x20AC;
    /** A supplementary character, four bytes in UTF-8. */
    private static final int EMOJI = 0x1F600;
    /** Text of every kind of character. */
    private static final String UNICODE = "caf" + E_ACUTE + " " + EURO + " " + Character.toString(EMOJI);
    /** A lone high surrogate. */
    private static final char HIGH_SURROGATE = 0xD83D;
    /** A lone low surrogate. */
    private static final char LOW_SURROGATE = 0xDE00;
    /** A surrogate pair, after a lone high surrogate in a refused string. */
    private static final String PAIR = String.valueOf(new char[] {HIGH_SURROGATE, LOW_SURROGATE});
    /** Name of the test member. */
    private static final String NAME = "a";

    static
    {
        final StringBuilder controls = new StringBuilder();
        for (char c = 0; c < ' '; c++)
        {
            controls.append(c);
        }
        CONTROLS = controls.append("\"\\/").toString();
    }

    /**
     * Calls refused with the setup before them, the call, the exception, its message start and the calls that end the
     * document.
     *
     * @return The test cases.
     */
    static Stream<Arguments> refusals()
    {
        final String tooLong = "x".repeat(JsonReader.DEFAULT_MAX_STRING_LENGTH + 1);
        final Consumer<JsonWriter> none = JsonWriterTest::nothing;
        final Consumer<JsonWriter> inObject = w -> w.beginObject();
        final Consumer<JsonWriter> named = w -> w.beginObject().name(NAME);
        final Consumer<JsonWriter> inArray = w -> w.beginArray();
        final Consumer<JsonWriter> endObject = w -> w.endObject();
        final Consumer<JsonWriter> valueEndObject = w -> w.value(1).endObject();
        final Consumer<JsonWriter> endArray = w -> w.endArray();
        final Consumer<JsonWriter> rootValue = w -> w.value(1);
        final Class<IllegalArgumentException> argument = IllegalArgumentException.class;
        final Class<IllegalStateException> state = IllegalStateException.class;
        return Stream.of(Arguments.of(named,
                                      consumer(w -> w.value(Double.NaN)),
                                      argument,
                                      JsonWriter.ERROR_NOT_FINITE,
                                      valueEndObject),
                         Arguments.of(named,
                                      consumer(w -> w.value(Double.POSITIVE_INFINITY)),
                                      argument,
                                      JsonWriter.ERROR_NOT_FINITE,
                                      valueEndObject),
                         Arguments.of(none,
                                      consumer(w -> w.value(Double.NEGATIVE_INFINITY)),
                                      argument,
                                      JsonWriter.ERROR_NOT_FINITE,
                                      rootValue),
                         Arguments.of(named,
                                      consumer(w -> w.value((JsonValue) null)),
                                      argument,
                                      JsonWriter.ERROR_NULL_VALUE,
                                      valueEndObject),
                         Arguments.of(inObject,
                                      consumer(w -> w.value(new JsonReader().read("[1]", "a.json"))),
                                      state,
                                      JsonWriter.ERROR_NAME_EXPECTED,
                                      endObject),
                         Arguments.of(inArray,
                                      consumer(w -> w.value("a" + HIGH_SURROGATE)),
                                      argument,
                                      JsonWriter.ERROR_SURROGATE + "1",
                                      endArray),
                         Arguments.of(inArray,
                                      consumer(w -> w.value(LOW_SURROGATE + "a")),
                                      argument,
                                      JsonWriter.ERROR_SURROGATE + "0",
                                      endArray),
                         Arguments.of(inArray,
                                      consumer(w -> w.value(HIGH_SURROGATE + "a")),
                                      argument,
                                      JsonWriter.ERROR_SURROGATE + "0",
                                      endArray),
                         Arguments.of(inArray,
                                      consumer(w -> w.value(HIGH_SURROGATE + PAIR)),
                                      argument,
                                      JsonWriter.ERROR_SURROGATE + "0",
                                      endArray),
                         Arguments.of(inObject,
                                      consumer(w -> w.name(String.valueOf(LOW_SURROGATE))),
                                      argument,
                                      JsonWriter.ERROR_SURROGATE + "0",
                                      endObject),
                         Arguments.of(inObject,
                                      consumer(w -> w.name(null)),
                                      argument,
                                      JsonWriter.ERROR_NULL_NAME,
                                      endObject),
                         Arguments.of(inArray,
                                      consumer(w -> w.value((String) null)),
                                      argument,
                                      JsonWriter.ERROR_NULL_STRING,
                                      endArray),
                         Arguments.of(inArray,
                                      consumer(w -> w.value(tooLong)),
                                      argument,
                                      JsonWriter.ERROR_STRING_LENGTH,
                                      endArray),
                         Arguments.of(inObject,
                                      consumer(w -> w.name(tooLong)),
                                      argument,
                                      JsonWriter.ERROR_STRING_LENGTH,
                                      endObject),
                         Arguments.of(consumer(w -> w.beginObject().name(NAME).value(1)),
                                      consumer(w -> w.name(NAME)),
                                      state,
                                      JsonWriter.ERROR_DUPLICATE_NAME + NAME,
                                      endObject),
                         Arguments.of(inObject,
                                      consumer(w -> w.value(1)),
                                      state,
                                      JsonWriter.ERROR_NAME_EXPECTED,
                                      endObject),
                         Arguments.of(inObject,
                                      consumer(w -> w.nullValue()),
                                      state,
                                      JsonWriter.ERROR_NAME_EXPECTED,
                                      endObject),
                         Arguments.of(inObject,
                                      consumer(w -> w.beginArray()),
                                      state,
                                      JsonWriter.ERROR_NAME_EXPECTED,
                                      endObject),
                         Arguments.of(inArray,
                                      consumer(w -> w.name(NAME)),
                                      state,
                                      JsonWriter.ERROR_NAME_OUTSIDE_OBJECT,
                                      endArray),
                         Arguments.of(none,
                                      consumer(w -> w.name(NAME)),
                                      state,
                                      JsonWriter.ERROR_NAME_OUTSIDE_OBJECT,
                                      rootValue),
                         Arguments.of(named,
                                      consumer(w -> w.name("b")),
                                      state,
                                      JsonWriter.ERROR_VALUE_EXPECTED,
                                      valueEndObject),
                         Arguments.of(named,
                                      consumer(JsonWriter::endObject),
                                      state,
                                      JsonWriter.ERROR_VALUE_EXPECTED,
                                      valueEndObject),
                         Arguments.of(named,
                                      consumer(JsonWriter::endArray),
                                      state,
                                      JsonWriter.ERROR_END_ARRAY,
                                      valueEndObject),
                         Arguments.of(inArray,
                                      consumer(JsonWriter::endObject),
                                      state,
                                      JsonWriter.ERROR_END_OBJECT,
                                      endArray),
                         Arguments.of(inObject,
                                      consumer(JsonWriter::endArray),
                                      state,
                                      JsonWriter.ERROR_END_ARRAY,
                                      endObject),
                         Arguments.of(none,
                                      consumer(JsonWriter::endObject),
                                      state,
                                      JsonWriter.ERROR_END_OBJECT,
                                      rootValue),
                         Arguments.of(none,
                                      consumer(JsonWriter::endArray),
                                      state,
                                      JsonWriter.ERROR_END_ARRAY,
                                      rootValue),
                         Arguments.of(rootValue,
                                      consumer(w -> w.value(2)),
                                      state,
                                      JsonWriter.ERROR_SECOND_ROOT,
                                      none),
                         Arguments.of(consumer(w -> w.beginArray().endArray()),
                                      consumer(JsonWriter::beginObject),
                                      state,
                                      JsonWriter.ERROR_SECOND_ROOT,
                                      none),
                         Arguments.of(consumer(w -> w.beginObject().endObject()),
                                      consumer(JsonWriter::endObject),
                                      state,
                                      JsonWriter.ERROR_END_OBJECT,
                                      none));
    }

    /**
     * Writes nothing: the case needs no setup or no end.
     *
     * @param writer The writer, only checked.
     */
    private static void nothing(JsonWriter writer)
    {
        assertNotNull(writer);
    }

    /**
     * Returns the given action, typed for the arguments of a parameterized test.
     *
     * @param action The action.
     * @return The action.
     */
    private static Consumer<JsonWriter> consumer(Consumer<JsonWriter> action)
    {
        return action;
    }

    /**
     * Writes a document with the given calls.
     *
     * @param calls The calls.
     * @return The document, as text.
     */
    private static String write(Consumer<JsonWriter> calls)
    {
        final JsonWriter writer = new JsonWriter();
        calls.accept(writer);
        return new String(writer.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Writes a document and reads it back.
     *
     * @param calls The calls.
     * @return The root value read back.
     */
    private static JsonValue roundTrip(Consumer<JsonWriter> calls)
    {
        final JsonWriter writer = new JsonWriter();
        calls.accept(writer);
        return new JsonReader().read(writer.toBytes(), SOURCE);
    }

    /**
     * Writes a document of every value kind and reads it back.
     *
     * @return The root object read back.
     */
    private static JsonObject everyKind()
    {
        return roundTrip(w -> w.beginObject()
                               .name("format")
                               .value("test.save")
                               .name("version")
                               .value(1)
                               .name("longs")
                               .beginArray()
                               .value(Long.MIN_VALUE)
                               .value(Long.MAX_VALUE)
                               .value(0L)
                               .value(-1L)
                               .value(Integer.MIN_VALUE)
                               .endArray()
                               .name("doubles")
                               .beginArray()
                               .value(0.1)
                               .value(-0.0)
                               .value(1e300)
                               .value(Double.MIN_VALUE)
                               .value(-Double.MAX_VALUE)
                               .value(2.0)
                               .endArray()
                               .name("yes")
                               .value(true)
                               .name("no")
                               .value(false)
                               .name("nothing")
                               .nullValue()
                               .name(CONTROLS)
                               .value(CONTROLS)
                               .name("unicode")
                               .value(UNICODE)
                               .name("empty")
                               .beginObject()
                               .endObject()
                               .name("none")
                               .beginArray()
                               .endArray()
                               .endObject())
               .asObject();
    }

    /**
     * Numbers read back to equal values and kinds: a {@code long} as a {@code long}, a {@code double} as a
     * {@code double} with the same value, {@code -0.0} included.
     */
    @Test
    void testRoundTripNumbers()
    {
        final JsonObject root = everyKind();
        final JsonArray longs = root.get("longs").asArray();
        final JsonArray doubles = root.get("doubles").asArray();

        assertAll(() -> assertEquals(JsonValue.Kind.LONG, root.get("version").getKind()),
                  () -> assertEquals(1, root.get("version").asInt()),
                  () -> assertEquals(Long.MIN_VALUE, longs.get(0).asLong()),
                  () -> assertEquals(Long.MAX_VALUE, longs.get(1).asLong()),
                  () -> assertEquals(0L, longs.get(2).asLong()),
                  () -> assertEquals(-1L, longs.get(3).asLong()),
                  () -> assertEquals(Integer.MIN_VALUE, longs.get(4).asInt()),
                  () -> assertEquals(JsonValue.Kind.DOUBLE, doubles.get(0).getKind()),
                  () -> assertEquals(0.1, doubles.get(0).asDouble()),
                  () -> assertEquals(Double.doubleToRawLongBits(-0.0),
                                     Double.doubleToRawLongBits(doubles.get(1).asDouble())),
                  () -> assertEquals(1e300, doubles.get(2).asDouble()),
                  () -> assertEquals(Double.MIN_VALUE, doubles.get(3).asDouble()),
                  () -> assertEquals(-Double.MAX_VALUE, doubles.get(4).asDouble()),
                  () -> assertEquals(JsonValue.Kind.DOUBLE, doubles.get(5).getKind()));
    }

    /**
     * Strings, booleans, {@code null} and empty containers read back to equal values, members in the order written.
     */
    @Test
    void testRoundTripOthers()
    {
        final JsonObject root = everyKind();

        assertAll(() -> assertEquals(11, root.size()),
                  () -> assertEquals("format", root.getKey(0)),
                  () -> assertEquals("version", root.getKey(1)),
                  () -> assertEquals("none", root.getKey(10)),
                  () -> assertEquals("test.save", root.get("format").asString()),
                  () -> assertTrue(root.get("yes").asBoolean()),
                  () -> assertFalse(root.get("no").asBoolean()),
                  () -> assertTrue(root.get("nothing").isNull()),
                  () -> assertEquals(CONTROLS, root.get(CONTROLS).asString()),
                  () -> assertEquals(UNICODE, root.get("unicode").asString()),
                  () -> assertEquals(0, root.get("empty").asObject().size()),
                  () -> assertEquals(0, root.get("none").asArray().size()));
    }

    /**
     * A root value of each kind is a complete document.
     */
    @Test
    void testRootValues()
    {
        assertAll(() -> assertEquals("-42\n", write(w -> w.value(-42))),
                  () -> assertEquals("0.5\n", write(w -> w.value(0.5))),
                  () -> assertEquals("true\n", write(w -> w.value(true))),
                  () -> assertEquals("null\n", write(JsonWriter::nullValue)),
                  () -> assertEquals("\"\"\n", write(w -> w.value(""))),
                  () -> assertEquals("{}\n", write(w -> w.beginObject().endObject())),
                  () -> assertEquals("[]\n", write(w -> w.beginArray().endArray())));
    }

    /**
     * The exact text of a small document: indentation, separators, numbers and line ends.
     */
    @Test
    void testLayout()
    {
        final String expected = """
            {
              "format": "example.settings",
              "version": 1,
              "volume": 0.75,
              "big": 1.0E300,
              "tiny": -4.9E-324,
              "keys": [
                "LEFT",
                "RIGHT"
              ],
              "empty": {},
              "none": [],
              "nested": {
                "on": true,
                "list": [
                  [
                    null
                  ],
                  {}
                ]
              }
            }
            """;
        final String json = write(w -> w.beginObject()
                                         .name("format")
                                         .value("example.settings")
                                         .name("version")
                                         .value(1)
                                         .name("volume")
                                         .value(0.75)
                                         .name("big")
                                         .value(1e300)
                                         .name("tiny")
                                         .value(-Double.MIN_VALUE)
                                         .name("keys")
                                         .beginArray()
                                         .value("LEFT")
                                         .value("RIGHT")
                                         .endArray()
                                         .name("empty")
                                         .beginObject()
                                         .endObject()
                                         .name("none")
                                         .beginArray()
                                         .endArray()
                                         .name("nested")
                                         .beginObject()
                                         .name("on")
                                         .value(true)
                                         .name("list")
                                         .beginArray()
                                         .beginArray()
                                         .nullValue()
                                         .endArray()
                                         .beginObject()
                                         .endObject()
                                         .endArray()
                                         .endObject()
                                         .endObject());

        assertEquals(expected, json);
    }

    /**
     * A compact document is on one line without space or line end, the spaces and the line ends of the strings kept; it
     * reads back to the value written, and {@link JsonWriter#reset()} keeps the layout.
     */
    @Test
    void testCompact()
    {
        final String text = "{\"a b\":[1,-2.5,\"c d\\n\",[],{},{\"e\":null,\"f\":true}],\"g\":{}}";
        final JsonValue value = new JsonReader().read(text, SOURCE);
        final JsonWriter writer = JsonWriter.compact();

        final byte[] first = writer.value(value).toBytes();
        writer.reset();
        final byte[] second = writer.value(1L).toBytes();

        assertEquals(text, new String(first, StandardCharsets.UTF_8));
        assertEquals("1", new String(second, StandardCharsets.UTF_8));
        final JsonValue read = new JsonReader().read(first, SOURCE);
        assertEquals(write(w -> w.value(value)), write(w -> w.value(read)));
    }

    /**
     * A compact document of exactly the size limit is written; a byte more is refused by the call that would write it.
     */
    @Test
    void testCompactSize()
    {
        final String full = "x".repeat(JsonReader.DEFAULT_MAX_STRING_LENGTH);
        final int element = full.length() + 3;
        final int count = JsonReader.DEFAULT_MAX_DOCUMENT_SIZE / element;
        final JsonWriter writer = JsonWriter.compact().beginArray();
        for (int i = 0; i < count; i++)
        {
            writer.value(full);
        }
        final int last = JsonReader.DEFAULT_MAX_DOCUMENT_SIZE - count * element - 4;
        final String tooLong = "x".repeat(last + 2);

        assertThrows(IllegalStateException.class, () -> writer.value(tooLong));
        final byte[] bytes = writer.value("x".repeat(last)).endArray().toBytes();

        assertEquals(JsonReader.DEFAULT_MAX_DOCUMENT_SIZE, bytes.length);
    }

    /**
     * Strings: the escapes of every control character, quote and backslash; slash and other characters as is, in
     * UTF-8 without a byte-order mark.
     */
    @Test
    void testEscapes()
    {
        assertEquals(CONTROLS_ESCAPED + "\n", write(w -> w.value(CONTROLS)));

        final JsonWriter writer = new JsonWriter();
        final byte[] bytes = writer.value(UNICODE).toBytes();
        final byte[] expected = ("\"" + UNICODE + "\"\n").getBytes(StandardCharsets.UTF_8);

        assertArrayEquals(expected, bytes);
        assertEquals(1 + 3 + 2 + 1 + 3 + 1 + 4 + 1 + 1, bytes.length);
    }

    /**
     * Each refused call throws, writes nothing and leaves the writer able to end the document as without it.
     *
     * @param setup The calls before the refused one.
     * @param refused The refused call.
     * @param type The expected exception.
     * @param message The expected start of its message.
     * @param end The calls that end the document.
     */
    @ParameterizedTest
    @MethodSource("refusals")
    void testRefusal(Consumer<JsonWriter> setup,
                     Consumer<JsonWriter> refused,
                     Class<? extends RuntimeException> type,
                     String message,
                     Consumer<JsonWriter> end)
    {
        final JsonWriter writer = new JsonWriter();
        setup.accept(writer);
        final RuntimeException error = assertThrows(type, () -> refused.accept(writer));
        end.accept(writer);

        assertTrue(error.getMessage().startsWith(message), error::getMessage);
        assertEquals(write(setup.andThen(end)), new String(writer.toBytes(), StandardCharsets.UTF_8));
    }

    /**
     * A value read is written back with everything it holds: read again it is the same document, whatever the layout it
     * was read from, as the root, a member and an element (ADR-0458).
     */
    @Test
    void testReadValue()
    {
        final String text = "{\"object\": {\"b\":1,\"a\":[]}, \"array\": [1, -0.0, 2.5, true, null, \"x\\ny\", {}, [[3]]]}";
        final JsonValue value = new JsonReader().read(text, "a.json");
        final byte[] whole = new JsonWriter().value(value).toBytes();
        final String expected = """
            {
              "object": {
                "b": 1,
                "a": []
              },
              "array": [
                1,
                -0.0,
                2.5,
                true,
                null,
                "x\\ny",
                {},
                [
                  [
                    3
                  ]
                ]
              ]
            }
            """;
        assertEquals(expected, new String(whole, StandardCharsets.UTF_8));

        final byte[] inside = new JsonWriter().beginArray()
                                              .value(value.asObject().get("array").asArray().get(0))
                                              .beginObject()
                                              .name("copy")
                                              .value(value)
                                              .name("after")
                                              .value(1L)
                                              .endObject()
                                              .endArray()
                                              .toBytes();
        final JsonArray read = new JsonReader().read(inside, "b.json").asArray();
        assertEquals(1L, read.get(0).asLong());
        assertEquals(1L, read.get(1).asObject().get("after").asLong());
        assertArrayEquals(whole, new JsonWriter().value(read.get(1).asObject().get("copy")).toBytes());
    }

    /**
     * A value refused part way, nested too deep where it is written, writes nothing: the document goes on, with the
     * names of the refused value free again.
     */
    @Test
    void testReadValueRefusedPartWay()
    {
        final int depth = JsonReader.DEFAULT_MAX_DEPTH;
        final JsonValue value = new JsonReader().read("{\"a\": 1, \"b\": " + "[".repeat(depth - 1) + "]".repeat(depth - 1)
                                                      + "}",
                                                      "a.json");
        final JsonWriter writer = new JsonWriter().beginObject().name("a").value(2L).name("b");

        assertThrows(IllegalStateException.class, () -> writer.value(value));

        final byte[] expected = new JsonWriter().beginObject().name("a").value(2L).name("b").value(3L).endObject().toBytes();
        assertArrayEquals(expected, writer.value(3L).endObject().toBytes());
        final JsonObject read = new JsonReader().read(new JsonWriter().value(value).toBytes(), "b.json").asObject();
        assertEquals(1L, read.get("a").asLong());
    }

    /**
     * The bytes of an unfinished document are refused.
     */
    @Test
    void testUnfinished()
    {
        final JsonWriter writer = new JsonWriter();
        final IllegalStateException error = assertThrows(IllegalStateException.class, writer::toBytes);
        assertEquals(JsonWriter.ERROR_UNFINISHED, error.getMessage());

        writer.beginObject();
        assertThrows(IllegalStateException.class, writer::toBytes);

        writer.name(NAME);
        assertThrows(IllegalStateException.class, writer::toBytes);

        writer.value(1);
        assertThrows(IllegalStateException.class, writer::toBytes);

        writer.endObject();
        assertEquals("{\n  \"a\": 1\n}\n", new String(writer.toBytes(), StandardCharsets.UTF_8));
    }

    /**
     * A name is unique in its object only: nested and sibling objects may use it again, after the names table grew.
     */
    @Test
    void testNameScopes()
    {
        final int count = JsonWriter.INITIAL_NAMES * 4;
        final JsonWriter writer = new JsonWriter();
        writer.beginObject().name(NAME).beginObject().name(NAME).value(1).endObject();
        for (int i = 0; i < count; i++)
        {
            writer.name("member" + i).beginObject().name(NAME).value(i).name("b").value(i).endObject();
        }
        for (int i = 0; i < count; i++)
        {
            final String name = "member" + i;
            assertThrows(IllegalStateException.class, () -> writer.name(name));
        }
        assertThrows(IllegalStateException.class, () -> writer.name(NAME));
        writer.name("b").value(2).endObject();

        final JsonObject root = new JsonReader().read(writer.toBytes(), SOURCE).asObject();

        assertEquals(count + 2, root.size());
        assertEquals(1, root.get(NAME).asObject().get(NAME).asInt());
        assertEquals(count - 1, root.get("member" + (count - 1)).asObject().get("b").asInt());
    }

    /**
     * The nesting limit of the reader: as deep as it reads, and no deeper.
     */
    @Test
    void testDepth()
    {
        final JsonWriter writer = new JsonWriter();
        for (int i = 0; i < JsonReader.DEFAULT_MAX_DEPTH; i++)
        {
            writer.beginArray();
        }
        final IllegalStateException error = assertThrows(IllegalStateException.class, writer::beginObject);
        assertEquals(JsonWriter.ERROR_DEPTH + JsonReader.DEFAULT_MAX_DEPTH, error.getMessage());
        assertThrows(IllegalStateException.class, writer::beginArray);

        for (int i = 0; i < JsonReader.DEFAULT_MAX_DEPTH; i++)
        {
            writer.endArray();
        }
        JsonValue value = new JsonReader().read(writer.toBytes(), SOURCE);
        int depth = 0;
        while (value.getKind() == JsonValue.Kind.ARRAY && value.asArray().size() > 0)
        {
            value = value.asArray().get(0);
            depth++;
        }

        assertEquals(JsonReader.DEFAULT_MAX_DEPTH - 1, depth);
    }

    /**
     * The document size limit of the reader: a document of exactly the limit is written and read; a byte more is
     * refused, by the call that would write it.
     */
    @Test
    void testDocumentSize()
    {
        final String full = String.valueOf(EURO).repeat(JsonReader.DEFAULT_MAX_STRING_LENGTH);
        final int elements = 5;
        final int bracket = 1;
        final int firstSeparator = 3;
        final int separator = 4;
        final int quotes = 2;
        final int close = 3;
        final int encoded = full.length() * 3 + quotes;
        final int written = bracket + firstSeparator + (elements - 1) * separator + elements * encoded;
        final int last = JsonReader.DEFAULT_MAX_DOCUMENT_SIZE - written - separator - quotes - close;

        final JsonWriter writer = new JsonWriter();
        writer.beginArray();
        for (int i = 0; i < elements; i++)
        {
            writer.value(full);
        }
        final String tooLong = "x".repeat(last + close + 1);
        final IllegalStateException error = assertThrows(IllegalStateException.class, () -> writer.value(tooLong));
        assertEquals(JsonWriter.ERROR_DOCUMENT_SIZE + JsonReader.DEFAULT_MAX_DOCUMENT_SIZE + " bytes",
                     error.getMessage());

        writer.value("x".repeat(last + 1));
        assertThrows(IllegalStateException.class, writer::endArray);

        writer.reset();
        writer.beginArray();
        for (int i = 0; i < elements; i++)
        {
            writer.value(full);
        }
        final byte[] bytes = writer.value("x".repeat(last)).endArray().toBytes();

        assertEquals(JsonReader.DEFAULT_MAX_DOCUMENT_SIZE, bytes.length);
        assertEquals(elements + 1, new JsonReader().read(bytes, SOURCE).asArray().size());
    }

    /**
     * A reset writer writes the next document as a new one; each call of {@link JsonWriter#toBytes()} gives a new
     * array.
     */
    @Test
    void testReset()
    {
        final Consumer<JsonWriter> document = w -> w.beginObject().name(NAME).value("text").endObject();
        final JsonWriter writer = new JsonWriter();
        writer.beginArray().beginObject().name(NAME);
        writer.reset();
        document.accept(writer);
        final byte[] first = writer.toBytes();
        final byte[] second = writer.toBytes();

        assertNotSame(first, second);
        assertArrayEquals(first, second);
        assertEquals(write(document), new String(first, StandardCharsets.UTF_8));

        writer.reset();
        document.accept(writer);

        assertArrayEquals(first, writer.toBytes());
    }

    /**
     * The buffer grows past its initial capacity.
     */
    @Test
    void testGrowth()
    {
        final String text = "y".repeat(JsonWriter.INITIAL_CAPACITY * 3);
        final JsonValue value = roundTrip(w -> w.beginArray().value(text).value(text).endArray());

        assertEquals(text, value.asArray().get(1).asString());
    }

    /**
     * A reset writer writing names, {@code long} values, booleans, {@code null} and strings allocates nothing once its
     * buffer is large enough (ADR-0030, testing.md).
     */
    @Test
    void testNoAllocation()
    {
        final JsonWriter writer = new JsonWriter();
        final String[] names = new String[JsonWriter.INITIAL_NAMES * 2];
        for (int i = 0; i < names.length; i++)
        {
            names[i] = "name" + i;
        }
        final Runnable round = () -> writeSettings(writer, names);
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, 1L);

        assertEquals(0L, allocated);
    }

    /**
     * Writes a settings document many times over a reset writer.
     *
     * @param writer The writer.
     * @param names The member names.
     */
    private static void writeSettings(JsonWriter writer, String[] names)
    {
        for (int r = 0; r < 100; r++)
        {
            writer.reset();
            writer.beginObject().name("format").value("example.settings").name("version").value(1);
            writer.name("list").beginArray();
            for (int i = 0; i < names.length; i++)
            {
                writer.beginObject()
                      .name(names[i])
                      .value(Long.MIN_VALUE + i)
                      .name(CONTROLS)
                      .value(UNICODE)
                      .name("on")
                      .value((i & 1) == 0)
                      .name("none")
                      .nullValue()
                      .endObject();
            }
            writer.endArray();
            for (int i = 0; i < names.length; i++)
            {
                writer.name(names[i]).value(i);
            }
            writer.endObject();
        }
    }
}
