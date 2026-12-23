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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Schema} and {@link ParameterBuilder}: the declaration order, the declaration rules and the closing
 * of a registered schema (REQ-EDIT-002, ADR-0331).
 */
final class SchemaTest
{
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";

    /**
     * The parameters are listed in declaration order.
     */
    @Test
    void testOrder()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> first = schema.integer("first").description(DESCRIPTION).required();
        final Parameter<String> second = schema.text("second").description(DESCRIPTION).defaultValue("");

        assertEquals(2, schema.getCount());
        assertSame(first, schema.get(0));
        assertSame(second, schema.get(1));
        assertEquals("first", first.getName());
        assertThrows(IndexOutOfBoundsException.class, () -> schema.get(2));
        assertEquals(0, new Schema().getCount());
    }

    /**
     * A name is declared once in a schema; another schema may use it.
     */
    @Test
    void testDuplicateName()
    {
        final Schema schema = new Schema();
        schema.integer("count").description(DESCRIPTION).required();
        final ParameterBuilder<Double> builder = schema.real("count").description(DESCRIPTION);

        assertThrows(IllegalArgumentException.class, builder::required);
        assertEquals(1, schema.getCount());
        assertEquals("count", new Schema().real("count").description(DESCRIPTION).required().getName());
    }

    /**
     * Registering a schema closes it with the schemas of its nested objects and lists: a later declaration fails.
     */
    @Test
    void testClosedByRegistration()
    {
        final Schema point = new Schema();
        final Schema part = new Schema();
        final Schema schema = new Schema();
        schema.object("point", point).description(DESCRIPTION).required();
        schema.object("parts", part).list().description(DESCRIPTION).required();
        final ParameterBuilder<Integer> late = schema.integer("late").description(DESCRIPTION);
        assertFalse(schema.isClosed());

        new Registry<Object>().register("game:shape", schema, configuration -> configuration);

        assertTrue(schema.isClosed());
        assertTrue(point.isClosed());
        assertTrue(part.isClosed());
        assertThrows(IllegalStateException.class, late::required);
        final ParameterBuilder<Integer> nested = point.integer("x").description(DESCRIPTION);
        assertThrows(IllegalStateException.class, nested::required);
        new Registry<Object>().register("game:other", schema, configuration -> configuration);
        assertEquals(2, schema.getCount());
    }

    /**
     * A schema published without a registry is closed by its holder, with its nested objects: a later declaration
     * fails, a second close does nothing and a registry still registers it.
     */
    @Test
    void testClosedByHolder()
    {
        final Schema point = new Schema();
        final Schema schema = new Schema();
        schema.object("point", point).description(DESCRIPTION).required();
        final ParameterBuilder<Integer> late = schema.integer("late").description(DESCRIPTION);
        final ParameterBuilder<Integer> nested = point.integer("x").description(DESCRIPTION);

        schema.close();
        schema.close();

        assertTrue(schema.isClosed());
        assertTrue(point.isClosed());
        assertThrows(IllegalStateException.class, late::required);
        assertThrows(IllegalStateException.class, nested::required);
        new Registry<Object>().register("game:point", schema, configuration -> configuration);
        assertEquals(1, schema.getCount());
    }

    /**
     * A schema may hold itself, through a list of its objects.
     */
    @Test
    void testRecursive()
    {
        final Schema node = new Schema();
        node.object("children", node).list().description(DESCRIPTION).defaultValue(List.of());

        new Registry<Object>().register("game:node", node, configuration -> configuration);

        assertTrue(node.isClosed());
    }

    /**
     * A name is required.
     */
    @Test
    void testName()
    {
        final Schema schema = new Schema();

        assertThrows(IllegalArgumentException.class, () -> schema.integer(null));
        assertThrows(IllegalArgumentException.class, () -> schema.integer(""));
    }

    /**
     * A description is required, never blank.
     */
    @Test
    void testDescription()
    {
        final ParameterBuilder<Integer> builder = new Schema().integer("count");

        assertThrows(IllegalStateException.class, builder::required);
        assertThrows(IllegalArgumentException.class, () -> builder.description(null));
        assertThrows(IllegalArgumentException.class, () -> builder.description(" "));
        assertEquals(DESCRIPTION, builder.description(DESCRIPTION).required().getDescription());
    }

    /**
     * A unit, a range and a step are for numbers only.
     */
    @Test
    void testNumberOnly()
    {
        final ParameterBuilder<String> text = new Schema().text("text");
        final ParameterBuilder<Boolean> flag = new Schema().bool("flag");
        final ParameterBuilder<List<Integer>> list = new Schema().integer("list").list();

        assertThrows(IllegalStateException.class, () -> text.unit(Unit.METERS));
        assertThrows(IllegalStateException.class, () -> text.min("a"));
        assertThrows(IllegalStateException.class, () -> text.max("b"));
        assertThrows(IllegalStateException.class, () -> text.step("c"));
        assertThrows(IllegalStateException.class, () -> flag.min(Boolean.FALSE));
        assertThrows(IllegalStateException.class, () -> list.unit(Unit.METERS));
    }

    /**
     * The arguments of a number are checked: a bound, a step and a unit.
     */
    @Test
    void testNumberArguments()
    {
        final ParameterBuilder<Double> real = new Schema().real("real").min(1.0).max(2.0);
        final ParameterBuilder<Integer> integer = new Schema().integer("integer");

        assertThrows(IllegalArgumentException.class, () -> real.min(2.5));
        assertThrows(IllegalArgumentException.class, () -> real.max(0.5));
        assertThrows(IllegalArgumentException.class, () -> real.min(null));
        assertThrows(IllegalArgumentException.class, () -> real.unit(null));
        assertThrows(IllegalArgumentException.class, () -> real.step(0.0));
        assertThrows(IllegalArgumentException.class, () -> integer.step(-1));
        assertThrows(IllegalArgumentException.class, () -> integer.step(null));
        assertEquals(Double.valueOf(2.0), real.min(2.0).description(DESCRIPTION).required().getMin());
    }

    /**
     * The values of a choice are checked.
     */
    @Test
    void testChoiceArguments()
    {
        final Schema schema = new Schema();

        assertThrows(IllegalArgumentException.class, () -> schema.choice("role"));
        assertThrows(IllegalArgumentException.class, () -> schema.choice("role", (String[]) null));
        assertThrows(IllegalArgumentException.class, () -> schema.choice("role", "a", null));
        assertThrows(IllegalArgumentException.class, () -> schema.choice("role", "a", "b", "a"));
    }

    /**
     * The values of a choice are copied.
     */
    @Test
    void testChoiceCopied()
    {
        final String[] values =
        {
            "a", "b"
        };
        final Parameter<String> role = new Schema().choice("role", values).description(DESCRIPTION).required();
        Arrays.fill(values, "c");

        assertEquals(List.of("a", "b"), role.getChoices());
    }

    /**
     * Only a choice has values: every other type gives an empty list, never {@code null}, a nested object included.
     */
    @Test
    void testChoicesOfEveryType()
    {
        final Schema schema = new Schema();
        schema.integer("integer").description(DESCRIPTION).required();
        schema.longInteger("long").description(DESCRIPTION).required();
        schema.real("real").description(DESCRIPTION).required();
        schema.bool("flag").description(DESCRIPTION).required();
        schema.text("text").description(DESCRIPTION).required();
        schema.choice("choice", "a", "b").description(DESCRIPTION).required();
        schema.resourceKey("key").description(DESCRIPTION).required();
        schema.registryId("id").description(DESCRIPTION).required();
        schema.color("color").description(DESCRIPTION).required();
        schema.object("object", new Schema()).description(DESCRIPTION).required();
        schema.text("list").list().description(DESCRIPTION).required();
        schema.registeredObject("map").map(Parameter.Type.REGISTRY_ID).description(DESCRIPTION).required();
        schema.real("range").orRange().description(DESCRIPTION).required();
        final Parameter<String> text = schema.text("union").form();
        final Parameter<Double> number = schema.real("union").form();
        schema.union("union", text, number).description(DESCRIPTION).required();
        schema.value("value").description(DESCRIPTION).required();

        final Set<Parameter.Type> types = EnumSet.noneOf(Parameter.Type.class);
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            types.add(parameter.getType());
            if (parameter.getType() == Parameter.Type.CHOICE)
            {
                assertEquals(List.of("a", "b"), parameter.getChoices());
            }
            else
            {
                assertEquals(List.of(), parameter.getChoices(), parameter.getName());
            }
        }
        assertEquals(EnumSet.allOf(Parameter.Type.class), types);
    }

    /**
     * A nested object needs its schema.
     */
    @Test
    void testObjectArguments()
    {
        final Schema schema = new Schema();

        assertThrows(IllegalArgumentException.class, () -> schema.object("box", null));
    }

    /**
     * A default suits its type: an object has none, a list of objects is empty, a list has no {@code null} element.
     */
    @Test
    void testDefaultArguments()
    {
        final Schema schema = new Schema();
        final Schema point = new Schema();
        final ParameterBuilder<Configuration> object = schema.object("object", point).description(DESCRIPTION);
        final ParameterBuilder<List<Configuration>> objects = schema.object("objects", point).list();
        final ParameterBuilder<List<String>> texts = schema.text("texts").list().description(DESCRIPTION);
        final Configuration configuration = new Configuration(new JsonReader().read("{}", "a.json").asObject());

        assertThrows(IllegalArgumentException.class, () -> object.defaultValue(configuration));
        final List<Configuration> configurations = List.of(configuration);
        assertThrows(IllegalArgumentException.class, () -> objects.defaultValue(configurations));
        final List<String> withNull = Arrays.asList("a", null);
        assertThrows(IllegalArgumentException.class, () -> texts.defaultValue(withNull));
        assertEquals(List.of("a"), texts.defaultValue(List.of("a")).getDefault());
    }

    /**
     * A {@code null} default is refused for every type, naming the declaration that says it (ADR-0458); the parameter
     * may still be declared, optional without default.
     */
    @Test
    void testNullDefaultRefused()
    {
        final Schema schema = new Schema();
        final Parameter<String> text = schema.text("union").form();
        final Parameter<Double> number = schema.real("union").form();
        final List<ParameterBuilder<?>> builders = List.of(schema.integer("integer"),
                                                           schema.longInteger("long"),
                                                           schema.real("real"),
                                                           schema.bool("flag"),
                                                           schema.text("text"),
                                                           schema.choice("choice", "a"),
                                                           schema.resourceKey("key"),
                                                           schema.registryId("id"),
                                                           schema.color("color"),
                                                           schema.object("object", new Schema()),
                                                           schema.text("list").list(),
                                                           schema.text("map").map(Parameter.Type.TEXT),
                                                           schema.real("range").orRange(),
                                                           schema.union("union", text, number),
                                                           schema.value("value"));
        for (final ParameterBuilder<?> builder : builders)
        {
            builder.description(DESCRIPTION);
            final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                                () -> builder.defaultValue(null));
            assertEquals("Invalid default of " + builder.getName() + ": null, use optional()", error.getMessage());
            assertNull(builder.optional().getDefault());
        }
        assertEquals(Parameter.Type.values().length, schema.getCount());
    }

    /**
     * A declaration ends once: a call afterwards fails.
     */
    @Test
    void testDeclaredOnce()
    {
        final ParameterBuilder<Integer> builder = new Schema().integer("count").description(DESCRIPTION);
        builder.required();

        assertThrows(IllegalStateException.class, builder::required);
        assertThrows(IllegalStateException.class, () -> builder.defaultValue(1));
        assertThrows(IllegalStateException.class, () -> builder.description(DESCRIPTION));
        assertThrows(IllegalStateException.class, builder::basic);
        assertThrows(IllegalStateException.class, () -> builder.playerEditable("key"));
        assertThrows(IllegalStateException.class, builder::list);
        assertThrows(IllegalStateException.class, () -> builder.min(0));
        final ParameterBuilder<Integer> element = new Schema().integer("element").description(DESCRIPTION);
        element.list();
        assertThrows(IllegalStateException.class, element::required);
    }

    /**
     * The label key of a player-editable parameter is required.
     */
    @Test
    void testLabelKey()
    {
        final ParameterBuilder<Integer> builder = new Schema().integer("count");

        assertThrows(IllegalArgumentException.class, () -> builder.playerEditable(null));
        assertThrows(IllegalArgumentException.class, () -> builder.playerEditable(""));
    }
}
