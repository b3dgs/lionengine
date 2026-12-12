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
package com.b3dgs.lionengine.ecs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * Tests of {@link ObjectDefinition#read(JsonValue, TraitFactoryRegistry, JsonObject)}: the values of a placed object
 * over the parameters of its file, member by member, and their errors at their place (REQ-EDIT-008, REQ-DEF-002,
 * ADR-0333, ADR-0379).
 */
final class ObjectDefinitionValuesTest
{
    /** Source of the object definition file. */
    private static final String FILE = "objects/crate.json";
    /** Source of the level holding the values. */
    private static final String LEVEL = "levels/meadow.json";
    /** Registry id of the gauge. */
    private static final String GAUGE = "test:gauge";
    /** Registry id of the health, registered but not named by the file. */
    private static final String HEALTH = "test:health";
    /** Path of the values in the level. */
    private static final String VALUES_PATH = "$.objects[0].values['test:gauge']";
    /** The file: a gauge with points and a range, its armor at its default; no health. */
    private static final String CRATE = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "test:gauge": {"points": 3, "range": {"low": 2, "high": 8}}
          }
        }""";

    /**
     * Returns the values of the first object of a level.
     *
     * @param values The values, as JSON text, written on the third line of the level.
     * @return The values.
     */
    private static JsonObject values(String values)
    {
        final String level = "{\n  \"objects\": [{\n    \"values\": " + values + "\n  }]\n}";
        return new JsonReader().read(level, LEVEL)
                               .asObject()
                               .get("objects")
                               .asArray()
                               .get(0)
                               .asObject()
                               .get("values")
                               .asObject();
    }

    /** The world. */
    private final World world = new World();
    /** The gauges. */
    private final TraitStorage<Gauge> gauges = world.register(new GaugeType());
    /** The registry. */
    private final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
    /** The file. */
    private final JsonValue crate = new JsonReader().read(CRATE, FILE);

    /**
     * Creates the test.
     */
    ObjectDefinitionValuesTest()
    {
        registry.register(GAUGE, gauges, new GaugeFactory());
        registry.register(HEALTH, world.register(new HealthType()), new HealthFactory());
    }

    /**
     * Reads the crate with values, creates one object and flushes.
     *
     * @param values The values, as JSON text.
     * @return The gauge of the object.
     */
    private Gauge create(String values)
    {
        final ObjectDefinition definition = ObjectDefinition.read(crate, registry, values(values));
        assertEquals(0, world.getObjectCount());
        final long id = definition.create();
        world.flush();
        return gauges.get(id);
    }

    /**
     * Reads the crate with values and expects an error.
     *
     * @param values The values, as JSON text.
     * @return The error.
     */
    private DefinitionException assertRefused(String values)
    {
        final JsonObject object = values(values);
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinition.read(crate, registry, object));
        assertEquals(0, world.getObjectCount());
        return error;
    }

    /**
     * Empty values give the definition of the file alone.
     */
    @Test
    void testWithoutValuesUnchanged()
    {
        final Gauge gauge = create("{}");
        final long id = ObjectDefinition.read(crate, registry).create();
        world.flush();
        final Gauge alone = gauges.get(id);

        assertEquals(alone.points, gauge.points);
        assertEquals(alone.armor, gauge.armor);
        assertEquals(alone.low, gauge.low);
        assertEquals(alone.high, gauge.high);
        assertEquals(3, gauge.points);
        assertEquals(GaugeFactory.DEFAULT_ARMOR, gauge.armor);
    }

    /**
     * A value over a value of the file replaces it; every other parameter stays as the file gives it.
     */
    @Test
    void testValueOverFile()
    {
        final Gauge gauge = create("{\"test:gauge\": {\"points\": 5}}");

        assertEquals(5, gauge.points);
        assertEquals(GaugeFactory.DEFAULT_ARMOR, gauge.armor);
        assertEquals(2, gauge.low);
        assertEquals(8, gauge.high);
    }

    /**
     * A value of a parameter the file leaves at its default replaces the default.
     */
    @Test
    void testValueOverDefault()
    {
        final Gauge gauge = create("{\"test:gauge\": {\"armor\": 4}}");

        assertEquals(4, gauge.armor);
        assertEquals(3, gauge.points);
    }

    /**
     * A nested object is merged member by member with the object of the file.
     */
    @Test
    void testNestedObject()
    {
        final Gauge gauge = create("{\"test:gauge\": {\"range\": {\"high\": 9}}}");

        assertEquals(2, gauge.low);
        assertEquals(9, gauge.high);
        assertEquals(3, gauge.points);
    }

    /**
     * A refused value is located at its line and path in the level, naming the trait and the parameter.
     */
    @Test
    void testRefusedValueAtItsPlace()
    {
        final DefinitionException error = assertRefused("{\"test:gauge\": {\"points\": -1}}");

        assertEquals(LEVEL, error.getSource());
        assertEquals(3, error.getLine());
        assertEquals(VALUES_PATH + ".points", error.getPath());
        assertEquals(GAUGE, error.getId());
        assertEquals(GaugeFactory.POINTS, error.getParameter());
    }

    /**
     * A refused value of a nested object is located at its place in the level.
     */
    @Test
    void testRefusedNestedValueAtItsPlace()
    {
        final DefinitionException error = assertRefused("{\"test:gauge\": {\"range\": {\"high\": \"nine\"}}}");

        assertEquals(LEVEL, error.getSource());
        assertEquals(VALUES_PATH + ".range.high", error.getPath());
    }

    /**
     * A member of the values no factory reads is refused at its place in the level.
     */
    @Test
    void testUnreadValueAtItsPlace()
    {
        final DefinitionException error = assertRefused("{\"test:gauge\": {\"pointz\": 5}}");

        assertEquals(LEVEL, error.getSource());
        assertEquals(VALUES_PATH + ".pointz", error.getPath());
    }

    /**
     * Values of a trait that are not an object are refused at their place in the level.
     */
    @Test
    void testValuesNotObject()
    {
        final DefinitionException error = assertRefused("{\"test:gauge\": 5}");

        assertEquals(LEVEL, error.getSource());
        assertEquals(VALUES_PATH, error.getPath());
    }

    /**
     * A trait the file does not name is refused at its place in the level, even when it is registered.
     */
    @Test
    void testTraitNotInFile()
    {
        final DefinitionException error = assertRefused("{\"test:health\": {\"points\": 5}}");

        assertEquals(LEVEL, error.getSource());
        assertEquals(3, error.getLine());
        assertEquals("$.objects[0].values['test:health']", error.getPath());
        assertEquals(HEALTH, error.getId());
        assertTrue(error.getMessage().startsWith(ObjectDefinition.ERROR_NOT_IN_FILE + FILE), error.getMessage());
    }

    /**
     * The errors of the file stay its own, at its place, values or not.
     */
    @Test
    void testFileErrorsKept()
    {
        final JsonValue noTraits = new JsonReader().read("{\"format\": \"lionengine.object\", \"version\": 1}", FILE);
        final JsonValue notObject = new JsonReader().read(CRATE.replace("{\"points\": 3, \"range\": "
                                                                        + "{\"low\": 2, \"high\": 8}}",
                                                                        "7"),
                                                          FILE);
        final JsonObject values = values("{\"test:gauge\": {\"points\": 5}}");

        final DefinitionException missing = assertThrows(DefinitionException.class,
                                                         () -> ObjectDefinition.read(noTraits, registry, values));
        final DefinitionException kind = assertThrows(DefinitionException.class,
                                                      () -> ObjectDefinition.read(notObject, registry, values));

        assertEquals(FILE, missing.getSource());
        assertEquals(FILE, kind.getSource());
        assertEquals("$.traits['test:gauge']", kind.getPath());
    }

    /**
     * A required parameter neither the file nor the values give is missing at the object of the file.
     */
    @Test
    void testMissingAtFile()
    {
        final JsonValue file = new JsonReader().read(CRATE.replace("\"points\": 3, ", ""), FILE);
        final JsonObject values = values("{\"test:gauge\": {\"armor\": 2}}");

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinition.read(file, registry, values));

        assertEquals(FILE, error.getSource());
        assertEquals("$.traits['test:gauge']", error.getPath());
        assertEquals(GaugeFactory.POINTS, error.getParameter());
    }

    /**
     * The values change nothing of the file: an object of the file alone keeps its parameters.
     */
    @Test
    void testFileUnchanged()
    {
        final ObjectDefinition placed = ObjectDefinition.read(crate, registry, values("{\"test:gauge\": "
                                                                                      + "{\"points\": 5}}"));
        final long first = placed.create();
        final long second = ObjectDefinition.read(crate, registry).create();
        world.flush();

        assertEquals(5, gauges.get(first).points);
        assertEquals(3, gauges.get(second).points);
        assertEquals(1, placed.getTraitCount());
    }

    /**
     * {@code null} arguments are refused.
     */
    @Test
    void testNullRefused()
    {
        final JsonObject values = values("{}");

        assertThrows(IllegalArgumentException.class, () -> ObjectDefinition.read(null, registry, values));
        assertThrows(IllegalArgumentException.class, () -> ObjectDefinition.read(crate, null, values));
        assertThrows(IllegalArgumentException.class, () -> ObjectDefinition.read(crate, registry, null));
    }

    /**
     * A trait of the test: points, an armor and a range.
     */
    private static final class Gauge
    {
        /** Points. */
        private int points;
        /** Armor. */
        private int armor;
        /** Low end of the range. */
        private int low;
        /** High end of the range. */
        private int high;

        /**
         * Creates a trait in its reset state.
         */
        Gauge()
        {
            super();
        }
    }

    /**
     * The type of the gauge.
     */
    private static final class GaugeType implements TraitType<Gauge>
    {
        /**
         * Creates the type.
         */
        GaugeType()
        {
            super();
        }

        @Override
        public Gauge create()
        {
            return new Gauge();
        }

        @Override
        public void reset(Gauge trait)
        {
            trait.points = 0;
            trait.armor = 0;
            trait.low = 0;
            trait.high = 0;
        }
    }

    /**
     * The factory of the gauge: {@code points} required, from 0; {@code armor} 1 by default; {@code range} an object
     * of {@code low} and {@code high}, 0 and 100 by default.
     */
    private static final class GaugeFactory implements TraitFactory<Gauge>
    {
        /** Parameter of the points. */
        static final String POINTS = "points";
        /** Default armor. */
        static final int DEFAULT_ARMOR = 1;
        /** Default high end. */
        static final int DEFAULT_HIGH = 100;
        /** The members of the range. */
        private static final Schema RANGE = new Schema();
        /** The low end. */
        private static final Parameter<Integer> LOW = RANGE.integer("low").description("Low end.").defaultValue(0);
        /** The high end. */
        private static final Parameter<Integer> HIGH = RANGE.integer("high")
                                                            .description("High end.")
                                                            .defaultValue(DEFAULT_HIGH);
        /** The parameters. */
        private static final Schema SCHEMA = new Schema();
        /** The points. */
        private static final Parameter<Integer> POINTS_VALUE = SCHEMA.integer(POINTS)
                                                                     .description("Points.")
                                                                     .min(0)
                                                                     .required();
        /** The armor. */
        private static final Parameter<Integer> ARMOR = SCHEMA.integer("armor")
                                                              .description("Armor.")
                                                              .defaultValue(DEFAULT_ARMOR);
        /** The range. */
        private static final Parameter<Configuration> RANGE_VALUE = SCHEMA.object("range", RANGE)
                                                                          .description("Range.")
                                                                          .defaultValue(null);

        /**
         * Creates the factory.
         */
        GaugeFactory()
        {
            super();
        }

        @Override
        public TraitInitializer<Gauge> read(Configuration parameters)
        {
            final int points = POINTS_VALUE.readInt(parameters);
            final int armor = ARMOR.readInt(parameters);
            final Configuration range = RANGE_VALUE.read(parameters);
            final int low;
            final int high;
            if (range == null)
            {
                low = 0;
                high = DEFAULT_HIGH;
            }
            else
            {
                low = LOW.readInt(range);
                high = HIGH.readInt(range);
            }
            return trait ->
            {
                trait.points = points;
                trait.armor = armor;
                trait.low = low;
                trait.high = high;
            };
        }

        @Override
        public Schema getSchema()
        {
            return SCHEMA;
        }
    }
}
