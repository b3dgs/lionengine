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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

/**
 * Binds the {@link SchemaContract} to a registry whose factories declare a parameter of each type, maps and
 * alternatives included, and shows that it fails on a factory that reads an undeclared value (in a map entry and in
 * an alternative too), declares a parameter it does not read, ignores its alternatives, or declares a default its range
 * refuses; the constraints of ADR-0339 are written valid by the suite and their defaults checked; the unions and text
 * lengths of ADR-0340 are written in each form and at their minimum length, and their defaults checked; the free values
 * of ADR-0346 are written and read whole (REQ-EDIT-002, ADR-0331, ADR-0338, ADR-0339, ADR-0340, ADR-0346, ADR-0045).
 */
final class SchemaContractTest extends SchemaContract
{
    /** Registry id of the factory of every type. */
    private static final String ALL = "test:all";
    /** Registry id of the factory of a recursive schema. */
    private static final String NODE = "test:node";
    /** Registry id of the factory of maps and alternatives. */
    private static final String SHAPE_ID = "test:shape";
    /** Registry id of the factory of the constraints of ADR-0339. */
    private static final String CONSTRAINTS_ID = "test:constraints";
    /** Registry id of the factory of the unions and lengths of ADR-0340. */
    private static final String UNIONS_ID = "test:unions";
    /** Registry id of the factory of the free values of ADR-0346. */
    private static final String FREE_ID = "test:free";
    /** Registry id of a faulty factory. */
    private static final String FAULTY = "test:faulty";
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";
    /** Name of an undeclared value. */
    private static final String EXTRA = "extra";
    /** Name of the value unions. */
    private static final String VALUE = "value";
    /** Name of the icon unions. */
    private static final String ICON = "icon";

    /** Schema of a point. */
    private static final Schema POINT = new Schema();
    /** Abscissa of a point. */
    private static final Parameter<Double> X = POINT.real("x")
                                                    .description(DESCRIPTION)
                                                    .unit(Unit.METERS)
                                                    .defaultValue(0.0);
    /** Ordinate of a point. */
    private static final Parameter<Double> Y = POINT.real("y").description(DESCRIPTION).unit(Unit.METERS).required();

    /** Schema of a node of a tree. */
    private static final Schema TREE = new Schema();
    /** Name of a node. */
    private static final Parameter<String> NAME = TREE.text("name").description(DESCRIPTION).required();
    /** Children of a node. */
    private static final Parameter<List<Configuration>> CHILDREN = TREE.object("children", TREE)
                                                                       .list()
                                                                       .description(DESCRIPTION)
                                                                       .defaultValue(null);
    /** Parent of a node. */
    private static final Parameter<Configuration> PARENT = TREE.object("parent", TREE)
                                                               .description(DESCRIPTION)
                                                               .defaultValue(null);

    /** Schema of every type. */
    private static final Schema TYPES = new Schema();
    /** An integer. */
    private static final Parameter<Integer> COUNT = TYPES.integer("count")
                                                         .description(DESCRIPTION)
                                                         .min(1)
                                                         .max(9)
                                                         .required();
    /** A long. */
    private static final Parameter<Long> SEED = TYPES.longInteger("seed").description(DESCRIPTION).defaultValue(7L);
    /** A real number. */
    private static final Parameter<Double> SPEED = TYPES.real("speed")
                                                        .description(DESCRIPTION)
                                                        .unit(Unit.METERS_PER_SECOND)
                                                        .max(8.0)
                                                        .defaultValue(Double.NaN);
    /** A boolean. */
    private static final Parameter<Boolean> TRIGGER = TYPES.bool("trigger").description(DESCRIPTION).defaultValue(true);
    /** A text without default. */
    private static final Parameter<String> LABEL = TYPES.text("label").description(DESCRIPTION).defaultValue(null);
    /** A choice. */
    private static final Parameter<String> ROLE = TYPES.choice("role", "none", "pusher")
                                                       .description(DESCRIPTION)
                                                       .defaultValue("pusher");
    /** A resource key. */
    private static final Parameter<String> IMAGE = TYPES.resourceKey("image").description(DESCRIPTION).required();
    /** A registry id. */
    private static final Parameter<String> TARGET = TYPES.registryId("target").description(DESCRIPTION).required();
    /** A color. */
    private static final Parameter<Integer> TINT = TYPES.color("tint").description(DESCRIPTION).defaultValue(0x80FF0000);
    /** A nested object. */
    private static final Parameter<Configuration> ORIGIN = TYPES.object("origin", POINT).description(DESCRIPTION).required();
    /** An optional nested object. */
    private static final Parameter<Configuration> SPOT = TYPES.object("spot", POINT)
                                                              .description(DESCRIPTION)
                                                              .defaultValue(null);
    /** A list of integers. */
    private static final Parameter<List<Integer>> FRAMES = TYPES.integer("frames")
                                                                .min(0)
                                                                .list()
                                                                .description(DESCRIPTION)
                                                                .defaultValue(List.of(1, 2));
    /** A list of objects. */
    private static final Parameter<List<Configuration>> POINTS = TYPES.object("points", POINT)
                                                                      .list()
                                                                      .description(DESCRIPTION)
                                                                      .required();
    /** A list of lists of colors without default. */
    private static final Parameter<List<List<Integer>>> PALETTES = TYPES.color("palettes")
                                                                        .list()
                                                                        .list()
                                                                        .description(DESCRIPTION)
                                                                        .defaultValue(null);

    /** Schema of maps and alternatives. */
    private static final Schema SHAPES = new Schema();
    /** The radius of a circle. */
    private static final Parameter<Double> RADIUS = SHAPES.real("radius").description(DESCRIPTION).min(0.5).required();
    /** The width of a box. */
    private static final Parameter<Double> WIDTH = SHAPES.real("width").description(DESCRIPTION).required();
    /** The height of a box. */
    private static final Parameter<Double> HEIGHT = SHAPES.real("height").description(DESCRIPTION).defaultValue(1.0);
    /** The shape: a circle or a box. */
    private static final Alternatives SHAPE = SHAPES.alternatives("shape")
                                                    .description(DESCRIPTION)
                                                    .alternative("circle", RADIUS)
                                                    .alternative("box", WIDTH, HEIGHT)
                                                    .required();
    /** The top anchor. */
    private static final Parameter<Integer> TOP = SHAPES.integer("top").description(DESCRIPTION).defaultValue(0);
    /** The bottom anchor. */
    private static final Parameter<Integer> BOTTOM = SHAPES.integer("bottom").description(DESCRIPTION).required();
    /** The middle anchor. */
    private static final Parameter<Integer> MIDDLE = SHAPES.integer("middle").description(DESCRIPTION).required();
    /** The anchor: optional, three alternatives. */
    private static final Alternatives ANCHOR = SHAPES.alternatives("anchor")
                                                     .description(DESCRIPTION)
                                                     .alternative("top", TOP)
                                                     .alternative("bottom", BOTTOM)
                                                     .alternative("middle", MIDDLE)
                                                     .optional();
    /** A map of reals by text. */
    private static final Parameter<Map<String, Double>> WEIGHTS = SHAPES.real("weights")
                                                                        .min(0.0)
                                                                        .map(Parameter.Type.TEXT)
                                                                        .description(DESCRIPTION)
                                                                        .defaultValue(Map.of("a", 0.5));
    /** A map of points by choice. */
    private static final Parameter<Map<String, Configuration>> SLOTS = SHAPES.object("slots", POINT)
                                                                             .map(Parameter.Type.CHOICE, "left", "right")
                                                                             .description(DESCRIPTION)
                                                                             .required();
    /** A map of integers by registry id. */
    private static final Parameter<Map<String, Integer>> ITEMS = SHAPES.integer("items")
                                                                       .min(1)
                                                                       .map(Parameter.Type.REGISTRY_ID)
                                                                       .description(DESCRIPTION)
                                                                       .required();
    /** A map of registered objects. */
    private static final Parameter<Map<String, Configuration>> PARTS = SHAPES.registeredObject("parts")
                                                                             .map(Parameter.Type.REGISTRY_ID)
                                                                             .description(DESCRIPTION)
                                                                             .defaultValue(null);

    /** Schema of the constraints of ADR-0339. */
    private static final Schema CONSTRAINTS = new Schema();
    /** An optional count without default. */
    private static final Parameter<Integer> COLUMNS = CONSTRAINTS.integer("columns")
                                                                 .description(DESCRIPTION)
                                                                 .min(1)
                                                                 .optional();
    /** A real range, required. */
    private static final Parameter<List<Double>> LIFE = CONSTRAINTS.real("life")
                                                                   .min(0.5)
                                                                   .orRange()
                                                                   .description(DESCRIPTION)
                                                                   .required();
    /** An integer range, with default. */
    private static final Parameter<List<Integer>> SPAN = CONSTRAINTS.integer("span")
                                                                    .max(5)
                                                                    .orRange()
                                                                    .description(DESCRIPTION)
                                                                    .defaultValue(List.of(1, 3));
    /** A list of two numbers exactly. */
    private static final Parameter<List<Double>> GRAVITY = CONSTRAINTS.real("gravity")
                                                                      .list()
                                                                      .minCount(2)
                                                                      .maxCount(2)
                                                                      .description(DESCRIPTION)
                                                                      .required();
    /** A list of the same count as the gravity. */
    private static final Parameter<List<Boolean>> FLAGS = CONSTRAINTS.bool("flags")
                                                                     .list()
                                                                     .sameCount(GRAVITY)
                                                                     .description(DESCRIPTION)
                                                                     .optional();
    /** The first frame, from 3. */
    private static final Parameter<Integer> FIRST = CONSTRAINTS.integer("first")
                                                               .description(DESCRIPTION)
                                                               .min(3)
                                                               .required();
    /** The last frame, not below the first. */
    private static final Parameter<Integer> LAST = CONSTRAINTS.integer("last")
                                                              .description(DESCRIPTION)
                                                              .notBelow(FIRST)
                                                              .required();
    /** An opaque color. */
    private static final Parameter<Integer> SHADE = CONSTRAINTS.color("shade")
                                                               .opaque()
                                                               .description(DESCRIPTION)
                                                               .required();
    /** An opaque color with default. */
    private static final Parameter<Integer> GLOW = CONSTRAINTS.color("glow")
                                                              .opaque()
                                                              .description(DESCRIPTION)
                                                              .defaultValue(0xFF102030);
    /** A map keyed by colors, skipping its comment. */
    private static final Parameter<Map<String, Integer>> SWAPS = CONSTRAINTS.color("swaps")
                                                                            .map(Parameter.Type.COLOR)
                                                                            .skipComment()
                                                                            .description(DESCRIPTION)
                                                                            .required();
    /** A nested object with dotted names. */
    private static final Parameter<Configuration> AREA = CONSTRAINTS.object("area", POINT)
                                                                    .dottedNames()
                                                                    .description(DESCRIPTION)
                                                                    .optional();

    /** Schema of the unions and lengths of ADR-0340. */
    private static final Schema UNIONS = new Schema();
    /** The number form of a value. */
    private static final Parameter<Double> VALUE_NUMBER = UNIONS.real(VALUE).min(0.5).form();
    /** The text form of a value. */
    private static final Parameter<String> VALUE_TEXT = UNIONS.text(VALUE).minLength(2).form();
    /** A number or a text, required. */
    private static final Parameter<Object> UNION_VALUE = UNIONS.union(VALUE, VALUE_NUMBER, VALUE_TEXT)
                                                               .description(DESCRIPTION)
                                                               .required();
    /** The key form of an icon. */
    private static final Parameter<String> ICON_KEY = UNIONS.resourceKey(ICON).minLength(1).form();
    /** The object form of an icon. */
    private static final Parameter<Configuration> ICON_AREA = UNIONS.object(ICON, POINT).form();
    /** A resource key or a point, optional. */
    private static final Parameter<Object> UNION_ICON = UNIONS.union(ICON, ICON_KEY, ICON_AREA)
                                                              .description(DESCRIPTION)
                                                              .optional();
    /** A map of numbers or texts, skipping its comment. */
    private static final Parameter<Map<String, Object>> VALUES = UNIONS.union("values",
                                                                              UNIONS.real("values").form(),
                                                                              UNIONS.text("values").form())
                                                                       .map(Parameter.Type.TEXT)
                                                                       .skipComment()
                                                                       .description(DESCRIPTION)
                                                                       .optional();
    /** A boolean or an integer, with a default. */
    private static final Parameter<Object> TOGGLE = UNIONS.union("toggle",
                                                                 UNIONS.bool("toggle").form(),
                                                                 UNIONS.integer("toggle").min(1).form())
                                                          .description(DESCRIPTION)
                                                          .defaultValue(Integer.valueOf(2));
    /** A text of three to five characters. */
    private static final Parameter<String> CODE = UNIONS.text("code")
                                                        .minLength(3)
                                                        .maxLength(5)
                                                        .description(DESCRIPTION)
                                                        .required();
    /** A list of texts not empty. */
    private static final Parameter<List<String>> TAGS = UNIONS.text("tags")
                                                              .minLength(1)
                                                              .list()
                                                              .description(DESCRIPTION)
                                                              .required();
    /** A text of at most two characters. */
    private static final Parameter<String> MARK = UNIONS.text("mark").maxLength(2).description(DESCRIPTION).required();

    /** Schema of the free values of ADR-0346. */
    private static final Schema FREE = new Schema();
    /** A required free value. */
    private static final Parameter<JsonValue> PAYLOAD = FREE.value("payload").description(DESCRIPTION).required();
    /** An optional free value. */
    private static final Parameter<JsonValue> EXTRA_PAYLOAD = FREE.value("extraPayload")
                                                                  .description(DESCRIPTION)
                                                                  .optional();
    /** A list of free values. */
    private static final Parameter<List<JsonValue>> PAYLOADS = FREE.value("payloads")
                                                                   .list()
                                                                   .description(DESCRIPTION)
                                                                   .required();
    /** A map of free values. */
    private static final Parameter<Map<String, JsonValue>> NAMED = FREE.value("named")
                                                                       .map(Parameter.Type.TEXT)
                                                                       .description(DESCRIPTION)
                                                                       .required();

    /**
     * Reads a point.
     *
     * @param point The point.
     */
    private static void readPoint(Configuration point)
    {
        X.readDouble(point);
        Y.readDouble(point);
    }

    /**
     * Reads every type.
     *
     * @param parameters The parameters.
     * @return The parameters.
     */
    private static Object readTypes(Configuration parameters)
    {
        COUNT.readInt(parameters);
        SEED.readLong(parameters);
        SPEED.readDouble(parameters);
        TRIGGER.readBoolean(parameters);
        LABEL.read(parameters);
        ROLE.read(parameters);
        IMAGE.read(parameters);
        TARGET.read(parameters);
        TINT.readInt(parameters);
        readPoint(ORIGIN.read(parameters));
        final Configuration spot = SPOT.read(parameters);
        if (spot != null)
        {
            readPoint(spot);
        }
        FRAMES.read(parameters);
        for (final Configuration point : POINTS.read(parameters))
        {
            readPoint(point);
        }
        PALETTES.read(parameters);
        return parameters;
    }

    /**
     * Reads a node and its children.
     *
     * @param node The node.
     * @return The node.
     */
    private static Object readNode(Configuration node)
    {
        NAME.read(node);
        final List<Configuration> children = CHILDREN.read(node);
        if (children != null)
        {
            for (final Configuration child : children)
            {
                readNode(child);
            }
        }
        final Configuration parent = PARENT.read(node);
        if (parent != null)
        {
            readNode(parent);
        }
        return node;
    }

    /**
     * Reads the maps and the alternatives.
     *
     * @param parameters The parameters.
     * @return The parameters.
     */
    private static Object readShape(Configuration parameters)
    {
        if (SHAPE.read(parameters) == 0)
        {
            RADIUS.readDouble(parameters);
        }
        else
        {
            WIDTH.readDouble(parameters);
            HEIGHT.readDouble(parameters);
        }
        final int anchor = ANCHOR.read(parameters);
        if (anchor >= 0)
        {
            List.of(TOP, BOTTOM, MIDDLE).get(anchor).readInt(parameters);
        }
        WEIGHTS.read(parameters);
        for (final Configuration point : SLOTS.read(parameters).values())
        {
            readPoint(point);
        }
        ITEMS.read(parameters);
        PARTS.read(parameters);
        return parameters;
    }

    /**
     * Reads the constraints of ADR-0339: every value read is checked by its parameter.
     *
     * @param parameters The parameters.
     * @return The parameters.
     */
    private static Object readConstraints(Configuration parameters)
    {
        if (COLUMNS.isPresent(parameters))
        {
            COLUMNS.readInt(parameters);
        }
        LIFE.read(parameters);
        SPAN.read(parameters);
        GRAVITY.read(parameters);
        FLAGS.read(parameters);
        FIRST.readInt(parameters);
        LAST.readInt(parameters);
        SHADE.readInt(parameters);
        GLOW.readInt(parameters);
        SWAPS.read(parameters);
        final Configuration area = AREA.read(parameters);
        if (area != null)
        {
            readPoint(area);
        }
        return parameters;
    }

    /**
     * Reads the unions and the lengths of ADR-0340, recording the forms read and the texts.
     *
     * @param parameters The parameters.
     * @param read The forms of the value and the icon read, and the texts read.
     * @return The parameters.
     */
    private static Object readUnions(Configuration parameters, List<Object> read)
    {
        read.add(Integer.valueOf(UNION_VALUE.formOf(UNION_VALUE.read(parameters))));
        final Object icon = UNION_ICON.read(parameters);
        read.add(Integer.valueOf(UNION_ICON.formOf(icon)));
        if (icon instanceof final Configuration point)
        {
            readPoint(point);
        }
        VALUES.read(parameters);
        TOGGLE.read(parameters);
        read.add(CODE.read(parameters));
        read.addAll(TAGS.read(parameters));
        read.add(MARK.read(parameters));
        return parameters;
    }

    /**
     * Reads the free values of ADR-0346, recording the values read.
     *
     * @param parameters The parameters.
     * @param read The values read.
     * @return The parameters.
     */
    private static Object readFree(Configuration parameters, List<JsonValue> read)
    {
        read.add(PAYLOAD.read(parameters));
        read.add(EXTRA_PAYLOAD.read(parameters));
        read.addAll(PAYLOADS.read(parameters));
        read.addAll(NAMED.read(parameters).values());
        return parameters;
    }

    /**
     * Creates a registry with one faulty factory.
     *
     * @param schema The schema of the factory.
     * @param factory The factory.
     * @return The registry.
     */
    private static Registry<Object> faulty(Schema schema, RegistryFactory<Object> factory)
    {
        final Registry<Object> registry = new Registry<>();
        registry.register(FAULTY, schema, factory);
        return registry;
    }

    /** The registry under test. */
    private final Registry<Object> registry = new Registry<>();

    /**
     * Creates the binding.
     */
    SchemaContractTest()
    {
        super();

        registry.register(ALL, TYPES, SchemaContractTest::readTypes);
        registry.register(NODE, TREE, SchemaContractTest::readNode);
        registry.register(SHAPE_ID, SHAPES, SchemaContractTest::readShape);
        registry.register(CONSTRAINTS_ID, CONSTRAINTS, SchemaContractTest::readConstraints);
    }

    @Override
    protected List<String> getIds()
    {
        return registry.getIds();
    }

    @Override
    protected Schema getSchema(String id)
    {
        return registry.getSchema(id);
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        registry.create(id, parameters);
    }

    /**
     * The suite fails on a factory that reads a value its schema does not declare.
     */
    @Test
    void testUndeclaredReadFails()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> count = schema.integer("count").description(DESCRIPTION).defaultValue(1);
        final Binding binding = new Binding(faulty(schema, parameters ->
        {
            count.readInt(parameters);
            return Integer.valueOf(parameters.getInt(EXTRA, 0));
        }), Map.of());

        binding.testParametersRead();
        final AssertionFailedError error = assertThrows(AssertionFailedError.class, binding::testReadsDeclared);

        assertTrue(error.getMessage().contains("$.extra"), error.getMessage());
    }

    /**
     * The suite fails on a factory that reads a value a nested schema does not declare.
     */
    @Test
    void testUndeclaredNestedReadFails()
    {
        final Schema schema = new Schema();
        final Parameter<Configuration> origin = schema.object("origin", POINT).description(DESCRIPTION).required();
        final Binding binding = new Binding(faulty(schema, parameters ->
        {
            final Configuration point = origin.read(parameters);
            readPoint(point);
            return Double.valueOf(point.getDouble("z", 0.0));
        }), Map.of());

        final AssertionFailedError error = assertThrows(AssertionFailedError.class, binding::testReadsDeclared);

        assertTrue(error.getMessage().contains("$.origin.z"), error.getMessage());
    }

    /**
     * The suite fails on a factory that declares a parameter it does not read.
     */
    @Test
    void testUnreadDeclarationFails()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> count = schema.integer("count").description(DESCRIPTION).defaultValue(1);
        schema.integer("unused").description(DESCRIPTION).defaultValue(2);
        final Binding binding = new Binding(faulty(schema, count::read), Map.of());

        final AssertionFailedError error = assertThrows(AssertionFailedError.class, binding::testParametersRead);

        assertTrue(error.getMessage().contains("unused"), error.getMessage());
    }

    /**
     * The suite fails on a factory that declares a parameter without default it does not read.
     */
    @Test
    void testUnreadOptionalFails()
    {
        final Schema schema = new Schema();
        schema.text("unused").description(DESCRIPTION).defaultValue(null);
        final Binding binding = new Binding(faulty(schema, parameters -> parameters), Map.of());

        assertThrows(AssertionFailedError.class, binding::testParametersRead);
    }

    /**
     * The suite fails on a default its range or its values refuse, in a nested schema and a list too.
     */
    @Test
    void testDefaultOutsideFails()
    {
        final Schema below = new Schema();
        below.integer("count").description(DESCRIPTION).min(1).defaultValue(0);
        final Schema choice = new Schema();
        choice.choice("role", "a").description(DESCRIPTION).defaultValue("b");
        final Schema nested = new Schema();
        nested.object("inner", below).description(DESCRIPTION).defaultValue(null);
        final Schema list = new Schema();
        list.real("values").max(1.0).list().description(DESCRIPTION).defaultValue(List.of(0.5, 2.0));

        for (final Schema schema : List.of(below, choice, nested, list))
        {
            final Binding binding = new Binding(faulty(schema, parameters -> parameters), Map.of());

            assertThrows(AssertionFailedError.class, binding::testRangesHoldDefaults);
        }
    }

    /**
     * The suite fails on an id registered without schema, and on a registry without id.
     */
    @Test
    void testNoSchemaFails()
    {
        final Registry<Object> without = new Registry<>();
        without.register(FAULTY, parameters -> parameters);

        assertThrows(AssertionFailedError.class, new Binding(without, Map.of())::testSchemas);
        assertThrows(AssertionFailedError.class, new Binding(without, Map.of())::testParametersRead);
        assertThrows(AssertionFailedError.class, new Binding(new Registry<>(), Map.of())::testSchemas);
    }

    /**
     * The values of the binding replace those the suite writes, a {@code null} leaves a member out, and a value for an
     * undeclared name fails.
     */
    @Test
    void testValues()
    {
        final Schema schema = new Schema();
        final Parameter<String> image = schema.resourceKey("image").description(DESCRIPTION).required();
        final Parameter<Configuration> origin = schema.object("origin", POINT).description(DESCRIPTION).required();
        schema.text("left").description(DESCRIPTION).defaultValue("out");
        final Registry<Object> checking = faulty(schema, parameters ->
        {
            assertEquals("hero.png", image.read(parameters));
            assertEquals(2.0, Y.readDouble(origin.read(parameters)));
            return parameters;
        });
        final Binding binding = new Binding(checking,
                                            Map.of(FAULTY,
                                                   "{\"image\": \"hero.png\", \"origin\": {\"y\": 2.0}, "
                                                           + "\"left\": null}"));

        binding.testSchemas();
        binding.testParametersRead();
        binding.testReadsDeclared();
        final Binding undeclared = new Binding(checking, Map.of(FAULTY, "{\"" + EXTRA + "\": 1}"));
        assertThrows(AssertionFailedError.class, undeclared::testSchemas);
    }

    /**
     * The suite fails on a factory that reads a value the schema of the values of a map does not declare.
     */
    @Test
    void testUndeclaredMapReadFails()
    {
        final Schema schema = new Schema();
        final Parameter<Map<String, Configuration>> slots = schema.object("slots", POINT)
                                                                  .map(Parameter.Type.TEXT)
                                                                  .description(DESCRIPTION)
                                                                  .required();
        final Binding binding = new Binding(faulty(schema, parameters ->
        {
            final Configuration point = slots.read(parameters).get(TEXT);
            readPoint(point);
            return Double.valueOf(point.getDouble("z", 0.0));
        }), Map.of());

        binding.testParametersRead();
        final AssertionFailedError error = assertThrows(AssertionFailedError.class, binding::testReadsDeclared);

        assertTrue(error.getMessage().contains("$.slots.text.z"), error.getMessage());
    }

    /**
     * The suite fails on a factory that reads an undeclared value in its second alternative only: each alternative is
     * written once.
     */
    @Test
    void testUndeclaredAlternativeReadFails()
    {
        final Schema schema = new Schema();
        final Parameter<Double> radius = schema.real("radius").description(DESCRIPTION).required();
        final Parameter<Double> width = schema.real("width").description(DESCRIPTION).required();
        final Alternatives shape = schema.alternatives("shape")
                                         .description(DESCRIPTION)
                                         .alternative("circle", radius)
                                         .alternative("box", width)
                                         .required();
        final Binding binding = new Binding(faulty(schema, parameters ->
        {
            final double size;
            if (shape.read(parameters) == 0)
            {
                size = radius.readDouble(parameters);
            }
            else
            {
                size = width.readDouble(parameters) + parameters.getDouble("depth", 0.0);
            }
            return Double.valueOf(size);
        }), Map.of());

        binding.testParametersRead();
        final AssertionFailedError error = assertThrows(AssertionFailedError.class, binding::testReadsDeclared);

        assertTrue(error.getMessage().contains("$.depth"), error.getMessage());
        assertTrue(error.getMessage().contains("variant 1"), error.getMessage());
    }

    /**
     * The suite fails on a factory that reads the members of every alternative instead of the one present.
     */
    @Test
    void testAlternativesIgnoredFails()
    {
        final Schema schema = new Schema();
        final Parameter<Double> radius = schema.real("radius").description(DESCRIPTION).required();
        final Parameter<Double> width = schema.real("width").description(DESCRIPTION).required();
        schema.alternatives("shape")
              .description(DESCRIPTION)
              .alternative("circle", radius)
              .alternative("box", width)
              .required();
        final Binding binding = new Binding(faulty(schema,
                                                   parameters -> Double.valueOf(radius.readDouble(parameters)
                                                                                + width.readDouble(parameters))),
                                            Map.of());

        final AssertionFailedError error = assertThrows(AssertionFailedError.class, binding::testParametersRead);

        assertTrue(error.getMessage().contains("variant 0"), error.getMessage());
    }

    /**
     * The suite fails on a map default whose values the range, or whose keys the kind, refuse.
     */
    @Test
    void testMapDefaultOutsideFails()
    {
        final Schema value = new Schema();
        value.real("weights").max(1.0).map(Parameter.Type.TEXT).description(DESCRIPTION).defaultValue(Map.of("a", 2.0));
        final Schema choice = new Schema();
        choice.real("slots")
              .map(Parameter.Type.CHOICE, "left")
              .description(DESCRIPTION)
              .defaultValue(Map.of("right", 0.0));
        final Schema id = new Schema();
        id.real("items").map(Parameter.Type.REGISTRY_ID).description(DESCRIPTION).defaultValue(Map.of("Coin", 0.0));

        for (final Schema schema : List.of(value, choice, id))
        {
            final Binding binding = new Binding(faulty(schema, parameters -> parameters), Map.of());

            assertThrows(AssertionFailedError.class, binding::testRangesHoldDefaults);
        }
    }

    /**
     * The suite fails on a default the constraints of ADR-0339 refuse: a list of another count, an opaque color with
     * alpha, a number below the default of the number it may not be below, a color key not in its read form.
     */
    @Test
    void testConstraintDefaultsOutsideFails()
    {
        final Schema count = new Schema();
        count.real("pair").list().minCount(2).description(DESCRIPTION).defaultValue(List.of(1.0));
        final Schema opaque = new Schema();
        opaque.color("tint").opaque().description(DESCRIPTION).defaultValue(0x80102030);
        final Schema order = new Schema();
        final Parameter<Integer> first = order.integer("first").description(DESCRIPTION).defaultValue(2);
        order.integer("last").notBelow(first).description(DESCRIPTION).defaultValue(1);
        final Schema key = new Schema();
        key.real("swaps").map(Parameter.Type.COLOR).description(DESCRIPTION).defaultValue(Map.of("#ff0000", 0.0));

        for (final Schema schema : List.of(count, opaque, order, key))
        {
            final Binding binding = new Binding(faulty(schema, parameters -> parameters), Map.of());

            assertThrows(AssertionFailedError.class, binding::testRangesHoldDefaults);
        }
    }

    /**
     * The suite writes the values of the constraints of ADR-0339 valid in each variant: a range as two numbers then as
     * one, a list at its count, the count of another list, a number not below another, an opaque color, a color key and
     * a comment the map skips; a factory reading through its parameters then accepts each variant.
     */
    @Test
    void testConstraintsWritten()
    {
        final Registry<Object> constraints = new Registry<>();
        constraints.register(CONSTRAINTS_ID, CONSTRAINTS, SchemaContractTest::readConstraints);
        final Binding binding = new Binding(constraints, Map.of());

        binding.testParametersRead();
        binding.testReadsDeclared();
        binding.testRangesHoldDefaults();
        assertEquals(List.of(CONSTRAINTS_ID), constraints.getIds());
    }

    /**
     * The suite writes each form of a union in its own variant, a text at its minimum length and within its maximum,
     * and a comment in a map of unions that skips it; a factory reading through its parameters then accepts each
     * variant, and the defaults of the unions hold.
     */
    @Test
    void testUnionsWritten()
    {
        final List<Object> read = new ArrayList<>();
        final Registry<Object> unions = new Registry<>();
        unions.register(UNIONS_ID, UNIONS, parameters -> readUnions(parameters, read));
        final Binding binding = new Binding(unions, Map.of());

        binding.testParametersRead();
        binding.testRangesHoldDefaults();
        assertEquals(List.of(Integer.valueOf(0), Integer.valueOf(0), "tex", "t", "te",
                             Integer.valueOf(1), Integer.valueOf(1), "tex", "t", "te"),
                     read);
        read.clear();
        binding.testReadsDeclared();
        assertEquals(10, read.size());
    }

    /**
     * The suite fails on a factory that reads an undeclared value in the object form of a union.
     */
    @Test
    void testUndeclaredUnionReadFails()
    {
        final Binding binding = new Binding(faulty(UNIONS, parameters ->
        {
            readUnions(parameters, new ArrayList<>());
            if (UNION_ICON.read(parameters) instanceof final Configuration point)
            {
                point.getInt(EXTRA, 0);
            }
            return parameters;
        }), Map.of());

        assertThrows(AssertionFailedError.class, binding::testReadsDeclared);
    }

    /**
     * The suite fails on a default the constraints of ADR-0340 refuse: a text shorter than its minimum length or longer
     * than its maximum, a union default that its form refuses.
     */
    @Test
    void testUnionDefaultsOutsideFails()
    {
        final Schema shorter = new Schema();
        shorter.text("name").minLength(2).description(DESCRIPTION).defaultValue("a");
        final Schema longer = new Schema();
        longer.resourceKey("image").maxLength(2).description(DESCRIPTION).defaultValue("abc");
        final Schema form = new Schema();
        form.union(VALUE, form.real(VALUE).min(1.0).form(), form.text(VALUE).form())
            .description(DESCRIPTION)
            .defaultValue(Double.valueOf(0.0));
        final Schema element = new Schema();
        element.text("tags").minLength(1).list().description(DESCRIPTION).defaultValue(List.of(""));

        for (final Schema schema : List.of(shorter, longer, form, element))
        {
            final Binding binding = new Binding(faulty(schema, parameters -> parameters), Map.of());

            assertThrows(AssertionFailedError.class, binding::testRangesHoldDefaults);
        }
    }

    /**
     * The suite writes a free value as an object whose members no parameter reads, in a member, an optional member, a
     * list and a map; a factory reading through its parameters accepts it, its members not reported as unread, and a
     * factory that reads a member of a free value by name outside the schema fails.
     */
    @Test
    void testFreeValuesWritten()
    {
        final List<JsonValue> read = new ArrayList<>();
        final Registry<Object> free = new Registry<>();
        free.register(FREE_ID, FREE, parameters -> readFree(parameters, read));
        final Binding binding = new Binding(free, Map.of());

        binding.testParametersRead();
        binding.testReadsDeclared();
        binding.testRangesHoldDefaults();
        assertEquals(8, read.size());
        for (final JsonValue value : read)
        {
            assertEquals(SchemaContract.TEXT, value.asObject().get(SchemaContract.TEXT).asString());
        }
        final Binding faulty = new Binding(faulty(FREE, parameters ->
        {
            readFree(parameters, new ArrayList<>());
            parameters.getObject("payload").getString(SchemaContract.TEXT);
            return parameters;
        }), Map.of());

        assertThrows(AssertionFailedError.class, faulty::testReadsDeclared);
    }

    /**
     * A binding of the suite on a registry, for the failure tests.
     */
    private static final class Binding extends SchemaContract
    {
        /** The registry. */
        private final Registry<Object> registry;
        /** The values by id. */
        private final Map<String, String> values;

        /**
         * Creates the binding.
         *
         * @param registry The registry.
         * @param values The values by id.
         */
        Binding(Registry<Object> registry, Map<String, String> values)
        {
            super();

            this.registry = registry;
            this.values = values;
        }

        @Override
        protected List<String> getIds()
        {
            return registry.getIds();
        }

        @Override
        protected Schema getSchema(String id)
        {
            return registry.getSchema(id);
        }

        @Override
        protected void create(String id, Configuration parameters)
        {
            registry.create(id, parameters);
        }

        @Override
        protected String getValues(String id)
        {
            return values.getOrDefault(id, super.getValues(id));
        }
    }
}
