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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of the free JSON value parameters of ADR-0346: any JSON value read as written, with no constraint on its
 * content, counted as read with its members; required or optional without default; as a member, an element of a list
 * and the value of a map; each refusal of a declaration (REQ-EDIT-002, REQ-DEF-002).
 */
final class ParameterValueTest
{
    /** Source of the test documents. */
    private static final String SOURCE = "parameters.json";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";
    /** Name of the value parameters. */
    private static final String VALUE = "value";

    /**
     * Reads an object.
     *
     * @param json The object.
     * @return The object read.
     */
    private static JsonObject object(String json)
    {
        return new JsonReader().read(json, SOURCE).asObject();
    }

    /**
     * Creates the test.
     */
    ParameterValueTest()
    {
        super();
    }

    /**
     * Each JSON kind is read as the value written, the same instance, its members counted as read with it.
     *
     * @param json The value as JSON text.
     * @param kind The expected kind.
     */
    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = ';',
               value = {"{\"a\": [1, {\"b\": null}], \"c\": \"d\"}; OBJECT",
                        "[1, \"two\", {\"three\": 3}, null]; ARRAY",
                        "null; NULL",
                        "-7; LONG",
                        "2.5; DOUBLE",
                        "true; BOOLEAN",
                        "\"text\"; STRING"})
    void testEachKind(String json, JsonValue.Kind kind)
    {
        final Schema schema = new Schema();
        final Parameter<JsonValue> value = schema.value(VALUE).description(DESCRIPTION).required();
        final JsonObject object = object("{\"value\": " + json + "}");
        final Configuration configuration = new Configuration(object);

        final JsonValue read = value.read(configuration);

        assertSame(object.get(VALUE), read);
        assertEquals(kind, read.getKind());
        assertDoesNotThrow(configuration::checkAllRead);
    }

    /**
     * The declaration gives the type, the description and no default, forms, element or key.
     */
    @Test
    void testDeclaration()
    {
        final Schema schema = new Schema();
        final Parameter<JsonValue> value = schema.value(VALUE).description(DESCRIPTION).basic().required();

        assertEquals(Parameter.Type.VALUE, value.getType());
        assertEquals(VALUE, value.getName());
        assertEquals(DESCRIPTION, value.getDescription());
        assertTrue(value.isRequired());
        assertTrue(value.isBasic());
        assertNull(value.getDefault());
        assertNull(value.getElement());
        assertNull(value.getKey());
        assertNull(value.getSchema());
        assertTrue(value.getForms().isEmpty());
        assertEquals(Unit.NONE, value.getUnit());
        assertSame(value, schema.get(0));
    }

    /**
     * A missing required free value is refused at the object, naming the parameter; a member that no parameter reads
     * beside a free value stays an error.
     */
    @Test
    void testMissingAndUnread()
    {
        final Schema schema = new Schema();
        final Parameter<JsonValue> value = schema.value(VALUE).description(DESCRIPTION).required();
        final Configuration missing = new Configuration(object("{\"other\": {}}"));

        final DefinitionException error = assertThrows(DefinitionException.class, () -> value.read(missing));

        assertEquals(SOURCE, error.getSource());
        assertEquals(1, error.getLine());
        assertEquals(1, error.getColumn());
        assertEquals("$", error.getPath());
        assertEquals(VALUE, error.getParameter());
        assertTrue(error.getMessage().startsWith(Configuration.ERROR_MISSING), error.getMessage());
        final String json = "{\"value\": {\"a\": 1}, \"typo\": 2}";
        final Configuration unread = new Configuration(object(json));
        value.read(unread);

        final DefinitionException typo = assertThrows(DefinitionException.class, unread::checkAllRead);

        assertEquals(json.indexOf('2') + 1, typo.getColumn());
        assertEquals("$.typo", typo.getPath());
        assertEquals("typo", typo.getParameter());
    }

    /**
     * An optional free value without default gives {@code null} when missing, and a written {@code null} as a value;
     * {@link Parameter#isPresent(Configuration)} tells them apart.
     */
    @Test
    void testOptional()
    {
        final Schema schema = new Schema();
        final Parameter<JsonValue> value = schema.value(VALUE).description(DESCRIPTION).optional();
        final Parameter<JsonValue> other = schema.value("other").description(DESCRIPTION).defaultValue(null);
        final Configuration missing = new Configuration(object("{}"));
        final Configuration written = new Configuration(object("{\"value\": null}"));

        assertFalse(value.isRequired());
        assertNull(value.read(missing));
        assertFalse(value.isPresent(missing));
        assertNull(other.read(missing));
        assertEquals(JsonValue.Kind.NULL, value.read(written).getKind());
        assertTrue(value.isPresent(written));
        assertNull(other.getDefault());
    }

    /**
     * A list and a map of free values read each element and entry value as written, of any kind, with no default but
     * an empty one.
     */
    @Test
    void testCollections()
    {
        final Schema schema = new Schema();
        final Parameter<List<JsonValue>> list = schema.value("list").list().minCount(1).description(DESCRIPTION)
                                                      .required();
        final Parameter<Map<String, JsonValue>> map = schema.value("map")
                                                           .map(Parameter.Type.TEXT)
                                                           .description(DESCRIPTION)
                                                           .defaultValue(Map.of());
        final JsonObject object = object("{\"list\": [1, {\"k\": [true]}, null], \"map\": {\"a\": [], \"b\": \"t\"}}");
        final Configuration configuration = new Configuration(object);

        final List<JsonValue> elements = list.read(configuration);
        final Map<String, JsonValue> entries = map.read(configuration);

        assertEquals(3, elements.size());
        assertSame(object.get("list").asArray().get(1), elements.get(1));
        assertEquals(JsonValue.Kind.NULL, elements.get(2).getKind());
        assertEquals(List.of("a", "b"), List.copyOf(entries.keySet()));
        assertEquals(JsonValue.Kind.ARRAY, entries.get("a").getKind());
        assertEquals("t", entries.get("b").asString());
        assertDoesNotThrow(configuration::checkAllRead);
        assertEquals(Map.of(), map.read(new Configuration(object("{\"list\": [0]}"))));
    }

    /**
     * A free value has no default, nor a list or a map of free values but an empty one; it has no number, text or
     * union constraint, no primitive read, and is no form of a union.
     */
    @Test
    void testDeclarationRefused()
    {
        final JsonValue some = new JsonReader().read("{\"a\": 1}", SOURCE);
        final ParameterBuilder<JsonValue> value = new Schema().value(VALUE).description(DESCRIPTION);
        final ParameterBuilder<List<JsonValue>> list = new Schema().value(VALUE).list().description(DESCRIPTION);
        final List<JsonValue> elements = List.of(some);
        final ParameterBuilder<Map<String, JsonValue>> map = new Schema().value(VALUE)
                                                                         .map(Parameter.Type.TEXT)
                                                                         .description(DESCRIPTION);
        final Map<String, JsonValue> entries = Map.of("a", some);
        final ParameterBuilder<JsonValue> constrained = new Schema().value(VALUE);
        final Schema schema = new Schema();
        final Parameter<JsonValue> free = schema.value(VALUE).form();
        final Parameter<String> text = schema.text(VALUE).form();
        final Parameter<JsonValue> required = new Schema().value(VALUE).description(DESCRIPTION).required();
        final Configuration configuration = new Configuration(object("{\"value\": 1}"));

        assertThrows(IllegalArgumentException.class, () -> value.defaultValue(some));
        assertThrows(IllegalArgumentException.class, () -> list.defaultValue(elements));
        assertThrows(IllegalArgumentException.class, () -> map.defaultValue(entries));
        assertThrows(IllegalStateException.class, constrained::orRange);
        assertThrows(IllegalStateException.class, () -> constrained.minLength(1));
        assertThrows(IllegalStateException.class, () -> constrained.unit(Unit.METERS));
        assertThrows(IllegalStateException.class, constrained::skipComment);
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, free, text));
        assertThrows(IllegalStateException.class, () -> required.readInt(configuration));
        assertEquals(List.of(), list.defaultValue(List.of()).getDefault());
    }
}
