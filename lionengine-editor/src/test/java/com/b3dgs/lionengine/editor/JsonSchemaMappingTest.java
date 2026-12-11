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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Movable;

/**
 * Tests of the JSON Schema mapping of each parameter type and constraint (REQ-EDIT-010, ADR-0331 decision 5,
 * editor-command-line.md, "JSON Schema mapping"): the documents are read back with the strict JSON reader and their
 * keywords checked one by one.
 */
final class JsonSchemaMappingTest
{
    /** Description of the test parameters. */
    private static final String DESCRIPTION = "A test parameter.";
    /** Title of the test documents. */
    private static final String TITLE = "test.format";
    /** Name of the value parameters. */
    private static final String VALUE = "value";
    /** Keyword of the members. */
    private static final String PROPERTIES = "properties";
    /** Keyword of the type. */
    private static final String TYPE = "type";
    /** Keyword of the default. */
    private static final String DEFAULT = "default";
    /** Keyword of the minimum. */
    private static final String MINIMUM = "minimum";
    /** Keyword of the maximum. */
    private static final String MAXIMUM = "maximum";
    /** Keyword of any of the conditions. */
    private static final String ANY_OF = "anyOf";
    /** Keyword of the required members. */
    private static final String REQUIRED = "required";
    /** Keyword of the keys of a map. */
    private static final String PROPERTY_NAMES = "propertyNames";
    /** Keyword of the other members of an object. */
    private static final String ADDITIONAL = "additionalProperties";
    /** Keyword of the title. */
    private static final String TITLE_KEY = "title";
    /** Annotation of the type. */
    private static final String X_TYPE = "x-lionengine-type";
    /** JSON type of a string. */
    private static final String STRING = "string";
    /** JSON type of an object. */
    private static final String OBJECT = "object";
    /** JSON type of an array. */
    private static final String ARRAY = "array";

    /**
     * Writes and reads back the JSON Schema of a schema, without registered objects.
     *
     * @param schema The schema.
     * @return The root of the document.
     */
    private static JsonObject write(Schema schema)
    {
        return write(schema, new TraitFactoryRegistry(new World()));
    }

    /**
     * Writes and reads back the JSON Schema of a schema.
     *
     * @param schema The schema.
     * @param traits The registered objects.
     * @return The root of the document.
     */
    private static JsonObject write(Schema schema, TraitFactoryRegistry traits)
    {
        final byte[] bytes = new JsonSchemaMapping(traits).write(TITLE, schema);
        return new JsonReader().read(bytes, TITLE).asObject();
    }

    /**
     * Returns the schema of a member of an object schema.
     *
     * @param object The object schema.
     * @param name The member name.
     * @return The schema of the member.
     */
    private static JsonObject property(JsonObject object, String name)
    {
        return object.get(PROPERTIES).asObject().get(name).asObject();
    }

    /**
     * Returns the texts of an array.
     *
     * @param value The array.
     * @return The texts.
     */
    private static List<String> texts(JsonValue value)
    {
        final JsonArray array = value.asArray();
        final String[] texts = new String[array.size()];
        for (int i = 0; i < texts.length; i++)
        {
            texts[i] = array.get(i).asString();
        }
        return List.of(texts);
    }

    /**
     * Test the root: the dialect, the title, the object of the parameters, the comment, the required members and no
     * other member.
     */
    @Test
    void testRoot()
    {
        final Schema schema = new Schema();
        schema.integer("count").description(DESCRIPTION).required();
        schema.text("name").description(DESCRIPTION).defaultValue("hero");

        final JsonObject root = write(schema);

        assertEquals(JsonSchemaMapping.DIALECT, root.get("$schema").asString());
        assertEquals(TITLE, root.get(TITLE_KEY).asString());
        assertEquals(OBJECT, root.get(TYPE).asString());
        assertFalse(root.get(ADDITIONAL).asBoolean());
        assertEquals(List.of("count"), texts(root.get(REQUIRED)));
        assertEquals(JsonSchemaMapping.COMMENT_DESCRIPTION, property(root, "comment").get("description").asString());
        assertEquals(DESCRIPTION, property(root, "name").get("description").asString());
        assertNull(root.get("$defs"));
        assertNull(root.get("allOf"));
    }

    /**
     * Test the numbers: integer, long and real, with their bounds, step, unit, flags and default.
     */
    @Test
    void testNumbers()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> low = schema.integer("low").description(DESCRIPTION).min(1).max(9).defaultValue(3);
        schema.real("free")
              .description(DESCRIPTION)
              .min(Double.valueOf(Double.NEGATIVE_INFINITY))
              .defaultValue(Double.valueOf(Double.POSITIVE_INFINITY));
        schema.integer("high").description(DESCRIPTION).notBelow(low).step(2).basic().required();
        schema.longInteger("seed").description(DESCRIPTION).defaultValue(Long.valueOf(7L));
        schema.real("speed")
              .description(DESCRIPTION)
              .unit(Unit.METERS_PER_SECOND)
              .min(Double.valueOf(0.0))
              .playerEditable("option.speed")
              .defaultValue(Double.valueOf(2.5));

        final JsonObject root = write(schema);

        final JsonObject lowSchema = property(root, "low");
        assertEquals("integer", lowSchema.get(TYPE).asString());
        assertEquals("integer", lowSchema.get(X_TYPE).asString());
        assertEquals(1L, lowSchema.get(MINIMUM).asLong());
        assertEquals(9L, lowSchema.get(MAXIMUM).asLong());
        assertEquals(3L, lowSchema.get(DEFAULT).asLong());
        final JsonObject high = property(root, "high");
        assertEquals(Integer.MIN_VALUE, high.get(MINIMUM).asLong());
        assertEquals(Integer.MAX_VALUE, high.get(MAXIMUM).asLong());
        assertEquals(2L, high.get("x-lionengine-step").asLong());
        assertTrue(high.get("x-lionengine-basic").asBoolean());
        assertEquals("low", high.get("x-lionengine-not-below").asString());
        assertNull(high.get(DEFAULT));
        assertNull(property(root, "free").get(MINIMUM));
        assertNull(property(root, "free").get(DEFAULT));
        final JsonObject seed = property(root, "seed");
        assertEquals("long", seed.get(X_TYPE).asString());
        assertEquals(Long.MIN_VALUE, seed.get(MINIMUM).asLong());
        assertEquals(7L, seed.get(DEFAULT).asLong());
        final JsonObject speed = property(root, "speed");
        assertEquals("number", speed.get(TYPE).asString());
        assertEquals("meters-per-second", speed.get("x-lionengine-unit").asString());
        assertEquals(0.0, speed.get(MINIMUM).asDouble());
        assertNull(speed.get(MAXIMUM));
        assertEquals("option.speed", speed.get("x-lionengine-label-key").asString());
        assertEquals(2.5, speed.get(DEFAULT).asDouble());
    }

    /**
     * Test the texts: text with lengths, choice, resource key, registry id, colors and boolean.
     */
    @Test
    void testTexts()
    {
        final Schema schema = new Schema();
        schema.text("name").description(DESCRIPTION).minLength(1).maxLength(8).defaultValue("hero");
        schema.choice("mode", "walk", "fly").description(DESCRIPTION).defaultValue("fly");
        schema.resourceKey("image").description(DESCRIPTION).required();
        schema.registryId("kind").description(DESCRIPTION).defaultValue("game:hero");
        schema.color("tint").description(DESCRIPTION).defaultValue(Integer.valueOf(0x80FF_0000));
        schema.color("ground").description(DESCRIPTION).opaque().defaultValue(Integer.valueOf(0xFF12_AB34));
        schema.bool("visible").description(DESCRIPTION).defaultValue(Boolean.TRUE);

        final JsonObject root = write(schema);

        final JsonObject name = property(root, "name");
        assertEquals(STRING, name.get(TYPE).asString());
        assertEquals(1L, name.get("minLength").asLong());
        assertEquals(8L, name.get("maxLength").asLong());
        assertEquals("hero", name.get(DEFAULT).asString());
        assertEquals(List.of("walk", "fly"), texts(property(root, "mode").get("enum")));
        final JsonObject image = property(root, "image");
        assertEquals("resource-key", image.get(X_TYPE).asString());
        assertNull(image.get("pattern"));
        assertNull(image.get("minLength"));
        assertEquals(JsonSchemaTypes.REGISTRY_ID, property(root, "kind").get("pattern").asString());
        final JsonObject tint = property(root, "tint");
        assertEquals(JsonSchemaTypes.COLOR, tint.get("pattern").asString());
        assertEquals("#80FF0000", tint.get(DEFAULT).asString());
        final JsonObject ground = property(root, "ground");
        assertEquals(JsonSchemaTypes.COLOR_OPAQUE, ground.get("pattern").asString());
        assertEquals("#12AB34", ground.get(DEFAULT).asString());
        final JsonObject visible = property(root, "visible");
        assertEquals("boolean", visible.get(TYPE).asString());
        assertTrue(visible.get(DEFAULT).asBoolean());
        assertEquals(List.of("image"), texts(root.get(REQUIRED)));
    }

    /**
     * Test a nested object and the lists: elements, counts, same count, list of objects.
     */
    @Test
    void testObjectsAndLists()
    {
        final Schema point = new Schema();
        point.real("x").description(DESCRIPTION).unit(Unit.METERS).required();
        final Schema schema = new Schema();
        schema.object("origin", point).description(DESCRIPTION).optional();
        final Parameter<List<Integer>> frames = schema.integer("frames")
                                                      .min(0)
                                                      .list()
                                                      .minCount(1)
                                                      .maxCount(4)
                                                      .description(DESCRIPTION)
                                                      .defaultValue(List.of(Integer.valueOf(0)));
        schema.real("durations").list().sameCount(frames).description(DESCRIPTION).optional();
        schema.object("points", point).list().description(DESCRIPTION).defaultValue(List.of());

        final JsonObject root = write(schema);

        final JsonObject origin = property(root, "origin");
        assertEquals(OBJECT, origin.get(TYPE).asString());
        assertFalse(origin.get(ADDITIONAL).asBoolean());
        assertEquals(List.of("x"), texts(origin.get(REQUIRED)));
        assertEquals("meters", property(origin, "x").get("x-lionengine-unit").asString());
        final JsonObject frameSchema = property(root, "frames");
        assertEquals(ARRAY, frameSchema.get(TYPE).asString());
        assertEquals(1L, frameSchema.get("minItems").asLong());
        assertEquals(4L, frameSchema.get("maxItems").asLong());
        assertEquals(0L, frameSchema.get("items").asObject().get(MINIMUM).asLong());
        assertEquals(0L, frameSchema.get(DEFAULT).asArray().get(0).asLong());
        final JsonObject durations = property(root, "durations");
        assertEquals("frames", durations.get("x-lionengine-same-count").asString());
        assertNull(durations.get("minItems"));
        final JsonObject points = property(root, "points");
        assertEquals(OBJECT, points.get("items").asObject().get(TYPE).asString());
        assertEquals(0, points.get(DEFAULT).asArray().size());
    }

    /**
     * Test the maps: keys of free text, registry ids, one of a list and colors, a skipped comment, a default.
     */
    @Test
    void testMaps()
    {
        final Schema schema = new Schema();
        schema.real("weights")
              .map(Parameter.Type.TEXT)
              .description(DESCRIPTION)
              .defaultValue(Map.of("a", Double.valueOf(1.5)));
        schema.integer("counts").map(Parameter.Type.REGISTRY_ID).description(DESCRIPTION).optional();
        schema.bool("flags").map(Parameter.Type.CHOICE, "left", "right").description(DESCRIPTION).optional();
        schema.text("names").map(Parameter.Type.COLOR).skipComment().description(DESCRIPTION).optional();

        final JsonObject root = write(schema);

        final JsonObject weights = property(root, "weights");
        assertEquals(OBJECT, weights.get(TYPE).asString());
        assertEquals("map", weights.get(X_TYPE).asString());
        assertNull(weights.get(PROPERTY_NAMES));
        assertNull(weights.get(PROPERTIES));
        assertEquals("number", weights.get(ADDITIONAL).asObject().get(TYPE).asString());
        assertEquals(1.5, weights.get(DEFAULT).asObject().get("a").asDouble());
        final JsonObject counts = property(root, "counts");
        assertEquals(JsonSchemaTypes.REGISTRY_ID, counts.get(PROPERTY_NAMES).asObject().get("pattern").asString());
        final JsonObject flags = property(root, "flags");
        assertEquals(List.of("left", "right"), texts(flags.get(PROPERTY_NAMES).asObject().get("enum")));
        final JsonObject names = property(root, "names");
        assertEquals(JsonSchemaTypes.COLOR, names.get(PROPERTY_NAMES).asObject().get("pattern").asString());
        assertTrue(names.get(PROPERTIES).asObject().has("comment"));
        assertEquals(STRING, names.get(ADDITIONAL).asObject().get(TYPE).asString());
    }

    /**
     * Test a map of registered objects: a reference per registered id to its definition, kept once.
     */
    @Test
    void testRegisteredObjects()
    {
        final World world = new World();
        final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
        traits.register("lionengine:movable", world.register(Movable.TYPE), Movable.FACTORY);
        final Schema schema = new Schema();
        schema.registeredObject("traits").map(Parameter.Type.REGISTRY_ID).description(DESCRIPTION).required();

        final JsonObject root = write(schema, traits);

        final JsonObject map = property(root, "traits");
        assertFalse(map.get(ADDITIONAL).asBoolean());
        assertEquals(JsonSchemaTypes.REGISTRY_ID, map.get(PROPERTY_NAMES).asObject().get("pattern").asString());
        assertEquals("#/$defs/lionengine:movable", property(map, "lionengine:movable").get("$ref").asString());
        final JsonObject movable = root.get("$defs").asObject().get("lionengine:movable").asObject();
        assertEquals("lionengine:movable", movable.get(TITLE_KEY).asString());
        assertEquals("number", property(movable, "velocityX").get(TYPE).asString());
        assertEquals(1, root.get("$defs").asObject().size());
    }

    /**
     * Test a number or a range, and a union with its default.
     */
    @Test
    void testRangeAndUnion()
    {
        final Schema schema = new Schema();
        schema.real("speed").min(Double.valueOf(0.0)).orRange().description(DESCRIPTION).required();
        final Parameter<Double> number = schema.real(VALUE).min(Double.valueOf(1.0)).form();
        final Parameter<String> text = schema.text(VALUE).minLength(1).form();
        schema.union(VALUE, number, text).description(DESCRIPTION).defaultValue("none");

        final JsonObject root = write(schema);

        final JsonArray range = property(root, "speed").get(ANY_OF).asArray();
        assertEquals("number", range.get(0).asObject().get(TYPE).asString());
        assertEquals(0.0, range.get(0).asObject().get(MINIMUM).asDouble());
        final JsonObject pair = range.get(1).asObject();
        assertEquals(ARRAY, pair.get(TYPE).asString());
        assertEquals(2L, pair.get("minItems").asLong());
        assertEquals(2L, pair.get("maxItems").asLong());
        assertEquals(0.0, pair.get("items").asObject().get(MINIMUM).asDouble());
        final JsonObject union = property(root, VALUE);
        assertEquals("union", union.get(X_TYPE).asString());
        assertEquals("none", union.get(DEFAULT).asString());
        final JsonArray forms = union.get(ANY_OF).asArray();
        assertEquals(2, forms.size());
        assertEquals(1.0, forms.get(0).asObject().get(MINIMUM).asDouble());
        assertEquals(1L, forms.get(1).asObject().get("minLength").asLong());
    }

    /**
     * Test a free JSON value (ADR-0346): no type constraint and no default, its description and type annotation only,
     * required or not, and as the element of a list or the value of a map.
     */
    @Test
    void testFreeValue()
    {
        final Schema schema = new Schema();
        schema.value(VALUE).description(DESCRIPTION).required();
        schema.value("optional").description(DESCRIPTION).optional();
        schema.value("list").list().description(DESCRIPTION).required();
        schema.value("map").map(Parameter.Type.TEXT).description(DESCRIPTION).required();

        final JsonObject root = write(schema);

        final JsonObject value = property(root, VALUE);
        assertEquals(List.of("description", X_TYPE), List.of(value.getKey(0), value.getKey(1)));
        assertEquals(2, value.size());
        assertEquals(VALUE, value.get(X_TYPE).asString());
        assertEquals(2, property(root, "optional").size());
        assertEquals(List.of(VALUE, "list", "map"), texts(root.get(REQUIRED)));
        final JsonObject items = property(root, "list").get("items").asObject();
        assertEquals(VALUE, items.get(X_TYPE).asString());
        assertNull(items.get(TYPE));
        final JsonObject entries = property(root, "map").get(ADDITIONAL).asObject();
        assertEquals(VALUE, entries.get(X_TYPE).asString());
        assertNull(entries.get(TYPE));
    }

    /**
     * Test the groups of alternatives: each alternative present alone with its required members, none for an optional
     * group, the members out of the required members of the object.
     */
    @Test
    void testAlternatives()
    {
        final Schema schema = new Schema();
        final Parameter<Double> radius = schema.real("radius").description(DESCRIPTION).required();
        final Parameter<Double> width = schema.real("width").description(DESCRIPTION).required();
        final Parameter<Double> height = schema.real("height").description(DESCRIPTION).defaultValue(1.0);
        schema.alternatives("shape")
              .description(DESCRIPTION)
              .alternative("circle", radius)
              .alternative("box", width, height)
              .optional();

        final JsonObject root = write(schema);

        assertNull(root.get(REQUIRED));
        final JsonObject group = root.get("allOf").asArray().get(0).asObject();
        assertEquals("shape", group.get(TITLE_KEY).asString());
        final JsonArray alternatives = group.get(ANY_OF).asArray();
        assertEquals(3, alternatives.size());
        final JsonObject circle = alternatives.get(0).asObject();
        assertEquals("circle", circle.get(TITLE_KEY).asString());
        assertEquals(List.of("radius"), texts(circle.get(ANY_OF).asArray().get(0).asObject().get(REQUIRED)));
        assertEquals(List.of("radius"), texts(circle.get(REQUIRED)));
        final JsonArray notBox = circle.get("not").asObject().get(ANY_OF).asArray();
        assertEquals(2, notBox.size());
        final JsonObject box = alternatives.get(1).asObject();
        assertEquals(List.of("width"), texts(box.get(REQUIRED)));
        assertEquals(2, box.get(ANY_OF).asArray().size());
        final JsonObject none = alternatives.get(2).asObject();
        assertEquals(JsonSchemaAlternatives.NONE, none.get(TITLE_KEY).asString());
        assertEquals(3, none.get("not").asObject().get(ANY_OF).asArray().size());
    }

    /**
     * Test a required group: no entry for the absence of every alternative.
     */
    @Test
    void testRequiredAlternatives()
    {
        final Schema schema = new Schema();
        final Parameter<Double> radius = schema.real("radius").description(DESCRIPTION).optional();
        final Parameter<Double> side = schema.real("side").description(DESCRIPTION).optional();
        schema.alternatives("shape")
              .description(DESCRIPTION)
              .alternative("circle", radius)
              .alternative("square", side)
              .required();

        final JsonObject root = write(schema);

        final JsonObject group = root.get("allOf").asArray().get(0).asObject();
        assertEquals(DESCRIPTION, group.get("description").asString());
        final JsonArray alternatives = group.get(ANY_OF).asArray();
        assertEquals(2, alternatives.size());
        assertNull(alternatives.get(0).asObject().get(REQUIRED));
    }
}
