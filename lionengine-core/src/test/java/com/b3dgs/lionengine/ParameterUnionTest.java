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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests of the union parameters of ADR-0340: a value of one of several forms told apart by its JSON kind, read by its
 * form, its form told by {@link Parameter#formOf(Object)}; as a member, an element of a list and the value of a map;
 * each refusal with its file, line, column, path and parameter, and each declaration refused (REQ-EDIT-002,
 * REQ-DEF-002).
 */
final class ParameterUnionTest
{
    /** Source of the test documents. */
    private static final String SOURCE = "parameters.json";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";
    /** Name of the value parameters. */
    private static final String VALUE = "value";
    /** Name of the icon parameters. */
    private static final String ICON = "icon";

    /** Schema of an area. */
    private static final Schema AREA = new Schema();
    /** The image of an area. */
    private static final Parameter<String> IMAGE = AREA.resourceKey("image")
                                                       .minLength(1)
                                                       .description(DESCRIPTION)
                                                       .required();
    /** The width of an area. */
    private static final Parameter<Integer> WIDTH = AREA.integer("width").min(1).description(DESCRIPTION).required();

    /**
     * Creates the configuration of an object.
     *
     * @param json The object.
     * @return The configuration.
     */
    private static Configuration parameters(String json)
    {
        return new Configuration(new JsonReader().read(json, SOURCE).asObject());
    }

    /**
     * Reads a parameter and expects a refusal located at a value of the first line.
     *
     * @param parameter The parameter.
     * @param json The object.
     * @param value The text of the faulty value, from its first character, unique in the document.
     * @param path The expected JSON path.
     * @param name The expected parameter.
     * @return The error description, without its location.
     */
    private static String refused(Parameter<?> parameter, String json, String value, String path, String name)
    {
        final Configuration configuration = parameters(json);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> parameter.read(configuration));
        assertEquals(SOURCE, error.getSource());
        assertEquals(1, error.getLine());
        assertEquals(json.indexOf(value) + 1, error.getColumn(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(name, error.getParameter(), error.getMessage());
        return error.getMessage().substring(0, error.getMessage().indexOf(" ("));
    }

    /**
     * Creates the test.
     */
    ParameterUnionTest()
    {
        super();
    }

    /**
     * A number or a text: each form is read by its own type, the value telling its form; the declaration gives the
     * type, the forms and the description.
     */
    @Test
    void testNumberOrText()
    {
        final Schema schema = new Schema();
        final Parameter<Double> number = schema.real(VALUE).min(0.0).form();
        final Parameter<String> text = schema.text(VALUE).minLength(1).form();
        final Parameter<Object> value = schema.union(VALUE, number, text).description(DESCRIPTION).required();

        assertEquals(Parameter.Type.UNION, value.getType());
        assertEquals(List.of(number, text), value.getForms());
        assertEquals(DESCRIPTION, value.getDescription());
        assertEquals("", number.getDescription());
        assertEquals(1, schema.getCount());
        assertSame(value, schema.get(0));
        final Configuration written = parameters("{\"value\": 2}");
        final Object read = value.read(written);
        assertEquals(Double.valueOf(2.0), read);
        assertEquals(0, value.formOf(read));
        written.checkAllRead();
        assertEquals("sharp", value.read(parameters("{\"value\": \"sharp\"}")));
        assertEquals(1, value.formOf("sharp"));
        assertEquals(-1, value.formOf(null));
        assertEquals(-1, value.formOf(Boolean.TRUE));
        assertEquals(-1, number.formOf(Double.valueOf(1.0)));
        assertTrue(number.getForms().isEmpty());
    }

    /**
     * A value of no form is refused at the value, naming the parameter and the kinds of the forms; a value of a form
     * that its form refuses is refused as by the form.
     */
    @Test
    void testRefusals()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> number = schema.integer(VALUE).min(0).form();
        final Parameter<String> text = schema.text(VALUE).minLength(1).form();
        final Parameter<Object> value = schema.union(VALUE, number, text).description(DESCRIPTION).required();

        assertEquals("Expected a number or a string, found a boolean",
                     refused(value, "{\"value\": true}", "true", "$.value", VALUE));
        assertEquals("Expected a number or a string, found an array",
                     refused(value, "{\"value\": [1]}", "[1]", "$.value", VALUE));
        assertEquals(ValueChecks.ERROR_MIN + "0: -1", refused(value, "{\"value\": -1}", "-1", "$.value", VALUE));
        assertEquals(ValueChecks.ERROR_MIN_LENGTH + "1: 0",
                     refused(value, "{\"value\": \"\"}", "\"\"", "$.value", VALUE));
        final String real = refused(value, "{\"value\": 1.5}", "1.5", "$.value", VALUE);
        assertTrue(real.startsWith("Expected an integer"), real);
        assertEquals("Expected a number or a string, found null",
                     refused(value, "{\"value\": null}", "null", "$.value", VALUE));
        final Configuration missing = parameters("{}");
        assertThrows(DefinitionException.class, () -> value.read(missing));
    }

    /**
     * A resource key or an object of a schema: the object form gives the configuration of the object, checked with its
     * parent, its members read through the parameters of its schema and refused at their values.
     */
    @Test
    void testKeyOrObject()
    {
        final Schema schema = new Schema();
        final Parameter<String> key = schema.resourceKey(ICON).minLength(1).form();
        final Parameter<Configuration> area = schema.object(ICON, AREA).form();
        final Parameter<Object> icon = schema.union(ICON, key, area).description(DESCRIPTION).optional();

        assertEquals("a.png", icon.read(parameters("{\"icon\": \"a.png\"}")));
        assertNull(icon.read(parameters("{}")));
        final Configuration parameters = parameters("{\"icon\": {\"image\": \"b.png\", \"width\": 4, \"extra\": 1}}");
        final Object read = icon.read(parameters);
        assertEquals(1, icon.formOf(read));
        final Configuration object = (Configuration) read;
        assertEquals("b.png", IMAGE.read(object));
        assertEquals(4, WIDTH.readInt(object));
        assertThrows(DefinitionException.class, parameters::checkAllRead);
        assertSame(object, area.read(parameters));
        assertEquals("Expected a string or an object, found an integer",
                     refused(icon, "{\"icon\": 3}", "3", "$.icon", ICON));
        final Configuration empty = parameters("{\"icon\": {\"image\": \"\", \"width\": 4}}");
        final Configuration emptyArea = (Configuration) icon.read(empty);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> IMAGE.read(emptyArea));
        assertEquals("$.icon.image", error.getPath());
        assertEquals("image", error.getParameter());
    }

    /**
     * A union is the value of a map keyed by text that skips its comment: each entry is read by its form, an entry of
     * no form refused at its value naming its key; a list of a union reads each element by its form.
     */
    @Test
    void testMapAndList()
    {
        final Schema schema = new Schema();
        final Parameter<Double> number = schema.real(VALUE).form();
        final Parameter<String> text = schema.text(VALUE).form();
        final Parameter<Map<String, Object>> values = schema.union(VALUE, number, text)
                                                            .map(Parameter.Type.TEXT)
                                                            .skipComment()
                                                            .description(DESCRIPTION)
                                                            .optional();
        final Parameter<Boolean> flag = schema.bool("flags").form();
        final Parameter<Long> count = schema.longInteger("flags").form();
        final Parameter<List<Object>> flags = schema.union("flags", flag, count)
                                                    .list()
                                                    .description(DESCRIPTION)
                                                    .optional();

        final Configuration parameters = parameters("{\"value\": {\"armor\": 5, \"comment\": \"c\", \"kind\": \"x\"}}");
        final Map<String, Object> read = values.read(parameters);
        assertEquals(Map.of("armor", Double.valueOf(5.0), "kind", "x"), read);
        parameters.checkAllRead();
        assertEquals(Parameter.Type.UNION, values.getElement().getType());
        assertEquals(0, values.getElement().formOf(read.get("armor")));
        assertEquals("Expected a number or a string, found a boolean",
                     refused(values, "{\"value\": {\"armor\": true}}", "true", "$.value.armor", "armor"));
        assertEquals(List.of(Boolean.TRUE, Long.valueOf(2L)), flags.read(parameters("{\"flags\": [true, 2]}")));
        assertEquals("Expected a boolean or a number, found a string",
                     refused(flags, "{\"flags\": [\"x\"]}", "\"x\"", "$.flags[0]", "flags"));
    }

    /**
     * A map or a list: an object is read by the map form, an array by the list form, each of its own value type.
     */
    @Test
    void testCollections()
    {
        final Schema schema = new Schema();
        final Parameter<Map<String, Integer>> table = schema.integer(VALUE).map(Parameter.Type.CHOICE, "a").form();
        final Parameter<List<Integer>> list = schema.integer(VALUE).list().form();
        final Parameter<Object> value = schema.union(VALUE, table, list).description(DESCRIPTION).required();

        final Object map = value.read(parameters("{\"value\": {\"a\": 1}}"));
        assertEquals(Map.of("a", Integer.valueOf(1)), map);
        assertEquals(0, value.formOf(map));
        final Object array = value.read(parameters("{\"value\": [2]}"));
        assertEquals(List.of(Integer.valueOf(2)), array);
        assertEquals(1, value.formOf(array));
        assertEquals("Expected an object or an array, found a string",
                     refused(value, "{\"value\": \"a\"}", "\"a\"", "$.value", VALUE));
        final String key = refused(value, "{\"value\": {\"b\": 1}}", "1", "$.value.b", "b");
        assertTrue(key.startsWith(ValueChecks.ERROR_KEY), key);
    }

    /**
     * A union may have a default of one of its forms, other than an object; a default of no form is refused.
     */
    @Test
    void testDefault()
    {
        final Schema schema = new Schema();
        final Parameter<Double> number = schema.real(VALUE).form();
        final Parameter<String> text = schema.text(VALUE).form();
        final Parameter<Object> value = schema.union(VALUE, number, text).description(DESCRIPTION).defaultValue("none");

        assertEquals("none", value.getDefault());
        assertEquals("none", value.read(parameters("{}")));
        final ParameterBuilder<Object> other = new Schema().union(VALUE,
                                                                  new Schema().real(VALUE).form(),
                                                                  new Schema().text(VALUE).form())
                                                           .description(DESCRIPTION);
        final Boolean invalid = Boolean.TRUE;
        assertThrows(IllegalArgumentException.class, () -> other.defaultValue(invalid));
        final Schema objects = new Schema();
        final Parameter<Configuration> area = objects.object(ICON, AREA).form();
        final Parameter<String> key = objects.resourceKey(ICON).form();
        final ParameterBuilder<Object> icon = objects.union(ICON, area, key).description(DESCRIPTION);
        final Configuration object = parameters("{}");
        assertThrows(IllegalArgumentException.class, () -> icon.defaultValue(object));
    }

    /**
     * The forms of a union are two at least, of its name, not members of its schema, of distinct JSON kinds and value
     * types, none a union or a registered object; a form declares no constraint between members.
     */
    @Test
    void testDeclarationRefused()
    {
        final Schema schema = new Schema();
        final Parameter<Double> number = schema.real(VALUE).form();
        final Parameter<String> text = schema.text(VALUE).form();
        final Parameter<Integer> integer = schema.integer(VALUE).form();
        final Parameter<Integer> color = schema.color(VALUE).form();
        final Parameter<List<Double>> range = schema.real(VALUE).orRange().form();
        final Parameter<List<Double>> list = schema.real(VALUE).list().form();
        final Parameter<String> other = schema.text("other").form();
        final Parameter<Double> member = schema.real("member").description(DESCRIPTION).required();
        final Parameter<Double> memberForm = schema.real("member").form();

        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, number));
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, (Parameter<?>[]) null));
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, number, null));
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, number, other));
        assertThrows(IllegalArgumentException.class, () -> schema.union("member", member, memberForm));
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, number, integer));
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, integer, color));
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, range, list));
        assertThrows(IllegalArgumentException.class, () -> schema.union(VALUE, range, number));
        assertThrows(IllegalArgumentException.class, () -> schema.union(null, number, text));
        final Parameter<Object> union = schema.union(VALUE, range, text).description(DESCRIPTION).required();
        final Parameter<Boolean> nestedFlag = schema.bool("nested").form();
        final Parameter<Double> nestedNumber = schema.real("nested").form();
        final Parameter<Object> nested = schema.union("nested", nestedFlag, nestedNumber).form();
        final Parameter<String> nestedText = schema.text("nested").form();
        final Schema outer = new Schema();
        assertThrows(IllegalArgumentException.class, () -> outer.union("nested", nested, nestedText));
        assertEquals(List.of(range, text), union.getForms());
        final ParameterBuilder<Configuration> registered = schema.registeredObject(ICON);
        assertThrows(IllegalStateException.class, registered::form);
        final Parameter<Integer> first = schema.integer("first").description(DESCRIPTION).required();
        final ParameterBuilder<Integer> last = schema.integer("last").notBelow(first);
        assertThrows(IllegalStateException.class, last::form);
        final ParameterBuilder<Double> done = schema.real("done");
        done.form();
        assertThrows(IllegalStateException.class, done::form);
    }
}
