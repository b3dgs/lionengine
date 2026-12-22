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
package com.b3dgs.lionengine.edit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Test {@link JsonPointer} (REQ-EDIT-007): the syntax and escapes of RFC 6901, its examples, {@code -}, and the JSON
 * paths of the errors.
 */
final class JsonPointerTest
{
    /**
     * Creates the test.
     */
    JsonPointerTest()
    {
        super();
    }

    /**
     * The pointers of the examples of RFC 6901 section 5 give their decoded tokens.
     */
    @Test
    void testRfcExamples()
    {
        assertEquals(List.of(), JsonPointer.parse("").getTokens());
        assertEquals(List.of("foo"), JsonPointer.parse("/foo").getTokens());
        assertEquals(List.of("foo", "0"), JsonPointer.parse("/foo/0").getTokens());
        assertEquals(List.of(""), JsonPointer.parse("/").getTokens());
        assertEquals(List.of("a/b"), JsonPointer.parse("/a~1b").getTokens());
        assertEquals(List.of("c%d"), JsonPointer.parse("/c%d").getTokens());
        assertEquals(List.of("e^f"), JsonPointer.parse("/e^f").getTokens());
        assertEquals(List.of("g|h"), JsonPointer.parse("/g|h").getTokens());
        assertEquals(List.of("i\\j"), JsonPointer.parse("/i\\j").getTokens());
        assertEquals(List.of("k\"l"), JsonPointer.parse("/k\"l").getTokens());
        assertEquals(List.of(" "), JsonPointer.parse("/ ").getTokens());
        assertEquals(List.of("m~n"), JsonPointer.parse("/m~0n").getTokens());
    }

    /**
     * {@code ~01} decodes to {@code ~1}, not to {@code /}: {@code ~1} is decoded first (RFC 6901 section 4); empty
     * tokens are kept.
     */
    @Test
    void testEscapeOrder()
    {
        assertEquals(List.of("~1"), JsonPointer.parse("/~01").getTokens());
        assertEquals(List.of("/0", "~", "", ""), JsonPointer.parse("/~10/~0//").getTokens());
    }

    /**
     * The root pointer has no token; the text, the string form, equality and the tokens list.
     */
    @Test
    void testRootAndText()
    {
        final JsonPointer root = JsonPointer.parse("");
        final JsonPointer pointer = JsonPointer.parse("/a~1b/-");

        assertTrue(root.isRoot());
        assertEquals(JsonPointer.ROOT, root);
        assertFalse(pointer.isRoot());
        assertEquals("/a~1b/-", pointer.getText());
        assertEquals("/a~1b/-", pointer.toString());
        assertEquals(List.of("a/b", JsonPointer.END), pointer.getTokens());
        assertEquals(JsonPointer.parse("/a~1b/-"), pointer);
        assertEquals(JsonPointer.parse("/a~1b/-").hashCode(), pointer.hashCode());
        assertNotEquals(JsonPointer.parse("/a~1b"), pointer);
        assertNotEquals(pointer, (Object) "/a~1b/-");
        final List<String> tokens = pointer.getTokens();
        assertThrows(UnsupportedOperationException.class, () -> tokens.add("x"));
    }

    /**
     * A text not starting with {@code /}, a {@code ~} followed by anything but {@code 0} or {@code 1}, and
     * {@code null} are refused.
     *
     * @param text The invalid text.
     */
    @ParameterizedTest
    @ValueSource(strings = {"foo", " /foo", "/~2", "/a~", "/~/b", "#/foo"})
    void testInvalid(String text)
    {
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> JsonPointer.parse(text));

        assertTrue(error.getMessage().startsWith("Invalid JSON Pointer"), error.getMessage());
        assertTrue(error.getMessage().endsWith(": " + text), error.getMessage());
    }

    /**
     * A {@code null} text is refused.
     */
    @Test
    void testNull()
    {
        assertThrows(IllegalArgumentException.class, () -> JsonPointer.parse(null));
    }

    /**
     * The JSON path of a pointer, in the syntax of the errors of {@code core}: an index form gives an index, any other
     * token a member, quoted when it is not an identifier.
     *
     * @param pointer The pointer.
     * @param path The expected path.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {"\"\"|$",
                                                               "/traits/lionengine:movable/maxSpeed|"
                                                                   + "$.traits['lionengine:movable'].maxSpeed",
                                                               "/frames/3|$.frames[3]",
                                                               "/frames/0/x_1|$.frames[0].x_1",
                                                               "/01|$['01']",
                                                               "/-|$['-']",
                                                               "/|$['']",
                                                               "/a'b\\c|$['a\\'b\\\\c']",
                                                               "/2d|$['2d']"})
    void testPath(String pointer, String path)
    {
        assertEquals(path, JsonPointer.parse(pointer).getPath());
    }

    /**
     * The index form: {@code 0} or digits without leading zero; more than nine digits is past the end of any array.
     */
    @Test
    void testToIndex()
    {
        assertEquals(0, JsonPointer.toIndex("0"));
        assertEquals(42, JsonPointer.toIndex("42"));
        assertEquals(999_999_999, JsonPointer.toIndex("999999999"));
        assertEquals(Integer.MAX_VALUE, JsonPointer.toIndex("1234567890"));
        assertEquals(-1, JsonPointer.toIndex("01"));
        assertEquals(-1, JsonPointer.toIndex("-"));
        assertEquals(-1, JsonPointer.toIndex(""));
        assertEquals(-1, JsonPointer.toIndex("1a"));
        assertEquals(-1, JsonPointer.toIndex("+1"));
    }

    /**
     * A proper prefix names a value inside: not the same pointer, not a sibling with a longer name.
     */
    @Test
    void testProperPrefix()
    {
        final JsonPointer a = JsonPointer.parse("/a");

        assertTrue(a.isProperPrefixOf(JsonPointer.parse("/a/b")));
        assertTrue(JsonPointer.ROOT.isProperPrefixOf(a));
        assertFalse(a.isProperPrefixOf(a));
        assertFalse(a.isProperPrefixOf(JsonPointer.parse("/ab/c")));
        assertFalse(JsonPointer.parse("/a/b").isProperPrefixOf(a));
    }

    /**
     * A pointer built token by token has the text and the tokens of the one parsed, its tokens encoded.
     */
    @Test
    void testChild()
    {
        final JsonPointer built = JsonPointer.ROOT.child("layers").child(3).child("a/b~c").child(JsonPointer.END);

        assertEquals("/layers/3/a~1b~0c/-", built.getText());
        assertEquals(JsonPointer.parse("/layers/3/a~1b~0c/-"), built);
        assertEquals(List.of("layers", "3", "a/b~c", "-"), built.getTokens());
        assertEquals("/", JsonPointer.ROOT.child("").getText());
        assertEquals("/layers/3/a~1b~0c/~1", built.withLast("/").getText());
        assertThrows(IllegalArgumentException.class, () -> built.child(null));
        assertThrows(IllegalArgumentException.class, () -> built.child(-1));
    }

    /**
     * The value named: a member, an element, the root; none for a missing member, an index out of the array, the end
     * of the array, a token that is not an index and a value below a scalar.
     */
    @Test
    void testFind()
    {
        final JsonValue root = new JsonReader().read("{\"a\": [5, {\"b/c\": null}], \"0\": 7}", "test.json");

        assertSame(root, JsonPointer.ROOT.find(root));
        assertEquals(5L, JsonPointer.parse("/a/0").find(root).asLong());
        assertTrue(JsonPointer.parse("/a/1/b~1c").find(root).isNull());
        assertEquals(7L, JsonPointer.parse("/0").find(root).asLong());
        assertNull(JsonPointer.parse("/z/0").find(root));
        assertNull(JsonPointer.parse("/a/2").find(root));
        assertNull(JsonPointer.parse("/a/-").find(root));
        assertNull(JsonPointer.parse("/a/01").find(root));
        assertNull(JsonPointer.parse("/a/9999999999").find(root));
        assertNull(JsonPointer.parse("/a/" + (char) 0x0661).find(root));
        assertNull(JsonPointer.parse("/a/0/b").find(root));
        final JsonPointer pointer = JsonPointer.parse("/a");
        assertThrows(IllegalArgumentException.class, () -> pointer.find(null));
    }
}
