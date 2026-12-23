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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link Parameter}: the read of each type, the defaults, the ranges, the lists, the nested objects and each
 * refusal with its file, line, column, path and parameter (REQ-EDIT-002, REQ-DEF-002, ADR-0331).
 */
final class ParameterTest
{
    /** The digit one in full width: a decimal digit of Unicode, not of a color. */
    private static final char FULL_WIDTH_ONE = (char) 0xFF11;
    /** The Arabic-Indic digit zero. */
    private static final char ARABIC_ZERO = (char) 0x0660;
    /** Source of the test documents. */
    private static final String SOURCE = "parameters.json";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";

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
     * Reads a parameter and expects a refusal.
     *
     * @param parameter The parameter.
     * @param json The object.
     * @return The error.
     */
    private static DefinitionException refused(Parameter<?> parameter, String json)
    {
        final Configuration configuration = parameters(json);
        return assertThrows(DefinitionException.class, () -> parameter.read(configuration));
    }

    /**
     * An integer is read with its range, step and unit, and its default when missing.
     */
    @Test
    void testInteger()
    {
        final Parameter<Integer> count = new Schema().integer("count")
                                                     .description(DESCRIPTION)
                                                     .unit(Unit.TILES)
                                                     .min(Integer.valueOf(0))
                                                     .max(Integer.valueOf(10))
                                                     .step(Integer.valueOf(2))
                                                     .defaultValue(Integer.valueOf(3));

        assertEquals(Integer.valueOf(4), count.read(parameters("{\"count\": 4}")));
        assertEquals(4, count.readInt(parameters("{\"count\": 4}")));
        assertEquals(Integer.valueOf(3), count.read(parameters("{}")));
        assertEquals(3, count.readInt(parameters("{}")));
        assertEquals(10, count.readInt(parameters("{\"count\": 10}")));
        assertEquals(Parameter.Type.INTEGER, count.getType());
        assertEquals(Unit.TILES, count.getUnit());
        assertEquals(Integer.valueOf(0), count.getMin());
        assertEquals(Integer.valueOf(10), count.getMax());
        assertEquals(Integer.valueOf(2), count.getStep());
        assertEquals(Integer.valueOf(3), count.getDefault());
        assertFalse(count.isRequired());
    }

    /**
     * An integer outside its range, of the wrong type or outside the {@code int} range is refused at its value.
     */
    @Test
    void testIntegerRefused()
    {
        final Parameter<Integer> count = new Schema().integer("count")
                                                     .description(DESCRIPTION)
                                                     .min(Integer.valueOf(0))
                                                     .max(Integer.valueOf(10))
                                                     .required();
        final DefinitionException above = refused(count, "{\"count\": 11}");

        assertEquals("Above the maximum 10: 11 (parameters.json:1:11, $.count, count)", above.getMessage());
        assertEquals("Below the minimum 0: -1 (parameters.json:1:11, $.count, count)",
                     refused(count, "{\"count\": -1}").getMessage());
        assertEquals("$.count", refused(count, "{\"count\": 1.5}").getPath());
        assertEquals("count", refused(count, "{\"count\": \"many\"}").getParameter());
        assertEquals("count", refused(count, "{\"count\": 3000000000}").getParameter());
        final Configuration configuration = parameters("{\"count\": 11}");
        assertThrows(DefinitionException.class, () -> count.readInt(configuration));
    }

    /**
     * A required member that is missing is refused at the object, naming the parameter.
     */
    @Test
    void testRequiredMissing()
    {
        final Parameter<Integer> count = new Schema().integer("count").description(DESCRIPTION).required();
        final DefinitionException error = refused(count, "{\"other\": 1}");

        assertEquals("Missing value (parameters.json:1:1, $, count)", error.getMessage());
        assertEquals(1, error.getLine());
        assertEquals(1, error.getColumn());
        assertTrue(count.isRequired());
        assertNull(count.getDefault());
    }

    /**
     * A long is read with its range.
     */
    @Test
    void testLong()
    {
        final Parameter<Long> seed = new Schema().longInteger("seed")
                                                 .description(DESCRIPTION)
                                                 .min(Long.valueOf(1L))
                                                 .defaultValue(Long.valueOf(7L));

        assertEquals(3_000_000_000L, seed.readLong(parameters("{\"seed\": 3000000000}")));
        assertEquals(Long.valueOf(3_000_000_000L), seed.read(parameters("{\"seed\": 3000000000}")));
        assertEquals(7L, seed.readLong(parameters("{}")));
        assertEquals(Parameter.Type.LONG, seed.getType());
        assertEquals("seed", refused(seed, "{\"seed\": 0}").getParameter());
        final Configuration configuration = parameters("{\"seed\": 0}");
        assertThrows(DefinitionException.class, () -> seed.readLong(configuration));
    }

    /**
     * A real number is read in its unit, an integer converted; the bounds compare as {@code <} and {@code >}.
     */
    @Test
    void testReal()
    {
        final Parameter<Double> speed = new Schema().real("speed")
                                                    .description(DESCRIPTION)
                                                    .unit(Unit.METERS_PER_SECOND)
                                                    .min(Double.valueOf(0.0))
                                                    .max(Double.valueOf(8.0))
                                                    .step(Double.valueOf(0.5))
                                                    .defaultValue(Double.valueOf(2.0));

        assertEquals(6.5, speed.readDouble(parameters("{\"speed\": 6.5}")));
        assertEquals(Double.valueOf(3.0), speed.read(parameters("{\"speed\": 3}")));
        assertEquals(2.0, speed.readDouble(parameters("{}")));
        assertEquals(-0.0, speed.readDouble(parameters("{\"speed\": -0.0}")));
        assertEquals(Unit.METERS_PER_SECOND, speed.getUnit());
        assertEquals(Double.valueOf(0.5), speed.getStep());
        assertEquals("Below the minimum 0.0: -0.5 (parameters.json:1:11, $.speed, speed)",
                     refused(speed, "{\"speed\": -0.5}").getMessage());
        assertEquals("speed", refused(speed, "{\"speed\": 8.5}").getParameter());
        final Configuration configuration = parameters("{\"speed\": true}");
        assertThrows(DefinitionException.class, () -> speed.readDouble(configuration));
    }

    /**
     * A boolean is read, its default when missing.
     */
    @Test
    void testBoolean()
    {
        final Parameter<Boolean> trigger = new Schema().bool("trigger")
                                                       .description(DESCRIPTION)
                                                       .defaultValue(Boolean.FALSE);

        assertTrue(trigger.readBoolean(parameters("{\"trigger\": true}")));
        assertEquals(Boolean.TRUE, trigger.read(parameters("{\"trigger\": true}")));
        assertFalse(trigger.readBoolean(parameters("{}")));
        assertEquals(Parameter.Type.BOOLEAN, trigger.getType());
        assertEquals("trigger", refused(trigger, "{\"trigger\": \"yes\"}").getParameter());
    }

    /**
     * A text, a resource key and a registry id are read as strings; an optional one may have no default.
     */
    @Test
    void testTexts()
    {
        final Schema schema = new Schema();
        final Parameter<String> label = schema.text("label").description(DESCRIPTION).optional();
        final Parameter<String> image = schema.resourceKey("image").description(DESCRIPTION).defaultValue("a.png");
        final Parameter<String> target = schema.registryId("target").description(DESCRIPTION).required();
        final Configuration configuration = parameters("{\"label\": \"Hero\", \"image\": \"b.png\", \"target\": "
                                                       + "\"game:enemy\"}");

        assertEquals("Hero", label.read(configuration));
        assertEquals("b.png", image.read(configuration));
        assertEquals("game:enemy", target.read(configuration));
        assertNull(label.read(parameters("{}")));
        assertEquals("a.png", image.read(parameters("{}")));
        assertEquals(Parameter.Type.TEXT, label.getType());
        assertEquals(Parameter.Type.RESOURCE_KEY, image.getType());
        assertEquals(Parameter.Type.REGISTRY_ID, target.getType());
        assertEquals(Unit.NONE, label.getUnit());
        assertNull(label.getMin());
        assertEquals("label", refused(label, "{\"label\": 1}").getParameter());
    }

    /**
     * A registry id that is not {@code namespace:name} is refused at its value.
     *
     * @param id The invalid id.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "enemy", "Game:enemy", "game:", "game:enemy:boss"
    })
    void testRegistryIdRefused(String id)
    {
        final Parameter<String> target = new Schema().registryId("target").description(DESCRIPTION).required();
        final DefinitionException error = refused(target, "{\"target\": \"" + id + "\"}");

        assertEquals(ValueChecks.ERROR_REGISTRY_ID + id + " (parameters.json:1:12, $.target, target)",
                     error.getMessage());
    }

    /**
     * A choice accepts its values only.
     */
    @Test
    void testChoice()
    {
        final Parameter<String> role = new Schema().choice("role", "none", "pusher", "pushed")
                                                   .description(DESCRIPTION)
                                                   .defaultValue("none");

        assertEquals("pusher", role.read(parameters("{\"role\": \"pusher\"}")));
        assertEquals("none", role.read(parameters("{}")));
        assertEquals(List.of("none", "pusher", "pushed"), role.getChoices());
        assertEquals(Parameter.Type.CHOICE, role.getType());
        assertEquals("Unknown value other, expected one of none, pusher, pushed (parameters.json:1:10, $.role, role)",
                     refused(role, "{\"role\": \"other\"}").getMessage());
        assertEquals(List.of(), new Schema().text("a").description(DESCRIPTION).required().getChoices());
    }

    /**
     * A color is read packed {@code 0xAARRGGBB}, opaque without alpha.
     */
    @Test
    void testColor()
    {
        final Parameter<Integer> tint = new Schema().color("tint")
                                                    .description(DESCRIPTION)
                                                    .defaultValue(Integer.valueOf(0xFF102030));

        assertEquals(0xFFFF0000, tint.readInt(parameters("{\"tint\": \"#FF0000\"}")));
        assertEquals(Integer.valueOf(0x80FF0000), tint.read(parameters("{\"tint\": \"#80ff0000\"}")));
        assertEquals(0xFF102030, tint.readInt(parameters("{}")));
        assertEquals(Parameter.Type.COLOR, tint.getType());
    }

    /**
     * A text that is not a color is refused at its value, a decimal digit that is not ASCII included (ADR-0458).
     *
     * @param color The invalid color.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "red", "#FF00", "FF0000", "#GG0000", "#FF0000000", "#" + FULL_WIDTH_ONE + "02030", "#80FF000" + ARABIC_ZERO
    })
    void testColorRefused(String color)
    {
        final Parameter<Integer> tint = new Schema().color("tint").description(DESCRIPTION).required();
        final Configuration configuration = parameters("{\"tint\": \"" + color + "\"}");
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> tint.readInt(configuration));

        assertEquals(ValueChecks.ERROR_COLOR + color + " (parameters.json:1:10, $.tint, tint)", error.getMessage());
    }

    /**
     * A nested object is read as the configuration of its object, checked with its parent.
     */
    @Test
    void testObject()
    {
        final Schema size = new Schema();
        final Parameter<Double> width = size.real("width").description(DESCRIPTION).unit(Unit.METERS).required();
        final Schema schema = new Schema();
        final Parameter<Configuration> box = schema.object("box", size).description(DESCRIPTION).required();
        final Parameter<Configuration> extra = schema.object("extra", size).description(DESCRIPTION).optional();
        final Configuration configuration = parameters("{\"box\": {\"width\": 2.5}}");

        final Configuration read = box.read(configuration);

        assertSame(configuration.getObject("box"), read);
        assertEquals(2.5, width.readDouble(read));
        assertNull(extra.read(configuration));
        assertSame(size, box.getSchema());
        assertEquals(Parameter.Type.OBJECT, box.getType());
        configuration.checkAllRead();
        assertEquals("box", refused(box, "{\"box\": 3}").getParameter());
    }

    /**
     * A member of a nested object that is not read is refused by the check of its parent.
     */
    @Test
    void testObjectUnread()
    {
        final Schema size = new Schema();
        final Parameter<Double> width = size.real("width").description(DESCRIPTION).required();
        final Parameter<Configuration> box = new Schema().object("box", size).description(DESCRIPTION).required();
        final Configuration configuration = parameters("{\"box\": {\"width\": 2.5, \"height\": 1}}");
        width.readDouble(box.read(configuration));

        final DefinitionException error = assertThrows(DefinitionException.class, configuration::checkAllRead);

        assertEquals("$.box.height", error.getPath());
    }

    /**
     * A list of numbers is read in order, each element checked at its own place.
     */
    @Test
    void testList()
    {
        final Parameter<List<Integer>> frames = new Schema().integer("frames")
                                                            .min(Integer.valueOf(0))
                                                            .description(DESCRIPTION)
                                                            .list()
                                                            .defaultValue(List.of());

        assertEquals(List.of(Integer.valueOf(3), Integer.valueOf(1)), frames.read(parameters("{\"frames\": [3, 1]}")));
        assertEquals(List.of(), frames.read(parameters("{}")));
        assertEquals(Parameter.Type.LIST, frames.getType());
        assertEquals(Parameter.Type.INTEGER, frames.getElement().getType());
        assertEquals(Integer.valueOf(0), frames.getElement().getMin());
        assertEquals("frames", frames.getElement().getName());
        assertTrue(frames.getElement().isRequired());
        assertEquals(DESCRIPTION, frames.getDescription());
        assertEquals("", frames.getElement().getDescription());
        assertNull(frames.getMin());
        assertNull(frames.getElement().getElement());
        final DefinitionException error = refused(frames, "{\"frames\": [3, -1]}");
        assertEquals("Below the minimum 0: -1 (parameters.json:1:16, $.frames[1], frames)", error.getMessage());
        assertEquals("$.frames", refused(frames, "{\"frames\": 3}").getPath());
    }

    /**
     * A list read is unmodifiable.
     */
    @Test
    void testListUnmodifiable()
    {
        final Parameter<List<String>> tags = new Schema().text("tags").description(DESCRIPTION).list().required();
        final List<String> read = tags.read(parameters("{\"tags\": [\"a\"]}"));

        assertThrows(UnsupportedOperationException.class, () -> read.add("b"));
    }

    /**
     * A list of nested objects gives the configuration of each element, checked with the parent.
     */
    @Test
    void testListOfObjects()
    {
        final Schema point = new Schema();
        final Parameter<Double> x = point.real("x").description(DESCRIPTION).unit(Unit.METERS).defaultValue(0.0);
        final Parameter<List<Configuration>> points = new Schema().object("points", point)
                                                                  .list()
                                                                  .description(DESCRIPTION)
                                                                  .required();
        final Configuration configuration = parameters("{\"points\": [{\"x\": 1.5}, {}]}");

        final List<Configuration> read = points.read(configuration);

        assertEquals(2, read.size());
        assertEquals(1.5, x.readDouble(read.get(0)));
        assertEquals(0.0, x.readDouble(read.get(1)));
        assertSame(read.get(0), points.read(configuration).get(0));
        assertSame(point, points.getElement().getSchema());
        configuration.checkAllRead();
        assertEquals("$.points[1]", refused(points, "{\"points\": [{}, 2]}").getPath());
    }

    /**
     * A member of an object of a list that is not read is refused by the check of the parent.
     */
    @Test
    void testListOfObjectsUnread()
    {
        final Schema point = new Schema();
        final Parameter<Double> x = point.real("x").description(DESCRIPTION).defaultValue(0.0);
        final Parameter<List<Configuration>> points = new Schema().object("points", point)
                                                                  .description(DESCRIPTION)
                                                                  .list()
                                                                  .required();
        final Configuration configuration = parameters("{\"points\": [{\"x\": 1.5, \"y\": 2}]}");
        x.readDouble(points.read(configuration).get(0));

        final DefinitionException error = assertThrows(DefinitionException.class, configuration::checkAllRead);

        assertEquals("$.points[0].y", error.getPath());
    }

    /**
     * A list of lists is read element by element.
     */
    @Test
    void testListOfLists()
    {
        final Parameter<List<List<Double>>> path = new Schema().real("path")
                                                               .unit(Unit.METERS)
                                                               .list()
                                                               .list()
                                                               .description(DESCRIPTION)
                                                               .required();

        assertEquals(List.of(List.of(1.0, 2.0), List.of()), path.read(parameters("{\"path\": [[1, 2.0], []]}")));
        assertEquals(Parameter.Type.LIST, path.getElement().getType());
        assertEquals(Unit.METERS, path.getElement().getElement().getUnit());
        assertEquals("$.path[0][1]", refused(path, "{\"path\": [[1, \"2\"]]}").getPath());
    }

    /**
     * The flags and the description are kept; a list keeps those given before {@link ParameterBuilder#list()}.
     */
    @Test
    void testFlags()
    {
        final Schema schema = new Schema();
        final Parameter<Double> speed = schema.real("speed")
                                              .description(DESCRIPTION)
                                              .basic()
                                              .playerEditable("options.speed")
                                              .defaultValue(1.0);
        final Parameter<Double> plain = schema.real("plain").description(DESCRIPTION).defaultValue(1.0);
        final Parameter<List<Double>> list = schema.real("list")
                                                   .description(DESCRIPTION)
                                                   .basic()
                                                   .playerEditable("options.list")
                                                   .list()
                                                   .required();

        assertTrue(speed.isBasic());
        assertTrue(speed.isPlayerEditable());
        assertEquals("options.speed", speed.getLabelKey());
        assertEquals(DESCRIPTION, speed.getDescription());
        assertFalse(plain.isBasic());
        assertFalse(plain.isPlayerEditable());
        assertNull(plain.getLabelKey());
        assertTrue(list.isBasic());
        assertEquals("options.list", list.getLabelKey());
        assertFalse(list.getElement().isBasic());
        assertFalse(list.getElement().isPlayerEditable());
    }

    /**
     * Reading through a parameter marks the member as read: an unknown member is still refused.
     */
    @Test
    void testMarksRead()
    {
        final Parameter<Integer> count = new Schema().integer("count").description(DESCRIPTION).defaultValue(1);
        final Configuration configuration = parameters("{\"count\": 2, \"cuont\": 3}");
        count.readInt(configuration);

        final DefinitionException error = assertThrows(DefinitionException.class, configuration::checkAllRead);

        assertEquals("cuont", error.getParameter());
    }

    /**
     * The error of a read through a registry names the registry id.
     */
    @Test
    void testRegistryId()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> count = schema.integer("count").description(DESCRIPTION).max(5).required();
        final Registry<Integer> registry = new Registry<>();
        registry.register("game:counter", schema, count::read);
        final Configuration configuration = parameters("{\"count\": 6}");

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> registry.create("game:counter", configuration));

        assertEquals("Above the maximum 5: 6 (parameters.json:1:11, $.count, game:counter, count)", error.getMessage());
    }

    /**
     * A primitive read of another type, or of a {@code null} configuration, is refused.
     */
    @Test
    void testReadMisuse()
    {
        final Schema schema = new Schema();
        final Parameter<String> text = schema.text("text").description(DESCRIPTION).defaultValue("a");
        final Parameter<Integer> count = schema.integer("count").description(DESCRIPTION).defaultValue(1);
        final Configuration configuration = parameters("{}");

        assertThrows(IllegalStateException.class, () -> text.readInt(configuration));
        assertThrows(IllegalStateException.class, () -> text.readLong(configuration));
        assertThrows(IllegalStateException.class, () -> text.readDouble(configuration));
        assertThrows(IllegalStateException.class, () -> text.readBoolean(configuration));
        assertThrows(IllegalStateException.class, () -> count.readLong(configuration));
        assertThrows(IllegalArgumentException.class, () -> text.read(null));
        assertThrows(IllegalArgumentException.class, () -> count.readInt(null));
    }
}
