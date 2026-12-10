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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests of the map parameters of a {@link Schema}: the read of each key kind, the values, the defaults, the registered
 * objects and each refusal with its file, line, column, path and parameter (REQ-EDIT-002, REQ-DEF-002, ADR-0338).
 */
final class ParameterMapTest
{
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
     * A map keyed by free text is read in file order, unmodifiable, its default when missing; every member is an
     * entry, {@code comment} included, and marked as read.
     */
    @Test
    void testTextKeys()
    {
        final Parameter<Map<String, Double>> weights = new Schema().real("weights")
                                                                   .unit(Unit.METERS)
                                                                   .min(0.0)
                                                                   .map(Parameter.Type.TEXT)
                                                                   .description(DESCRIPTION)
                                                                   .defaultValue(Map.of());
        final Configuration configuration = parameters("{\"weights\": {\"b\": 2, \"a\": 0.5, \"comment\": 1}}");

        final Map<String, Double> read = weights.read(configuration);

        assertEquals(List.of("b", "a", "comment"), List.copyOf(read.keySet()));
        assertEquals(Double.valueOf(0.5), read.get("a"));
        assertEquals(Double.valueOf(2.0), read.get("b"));
        final Double one = Double.valueOf(1.0);
        assertThrows(UnsupportedOperationException.class, () -> read.put("c", one));
        configuration.checkAllRead();
        assertEquals(Map.of(), weights.read(parameters("{}")));
        assertEquals(Parameter.Type.MAP, weights.getType());
        assertEquals(Parameter.Type.TEXT, weights.getKey().getType());
        assertEquals("weights", weights.getKey().getName());
        assertTrue(weights.getKey().isRequired());
        assertEquals(List.of(), weights.getKey().getChoices());
        assertEquals(Parameter.Type.REAL, weights.getElement().getType());
        assertEquals(Unit.METERS, weights.getElement().getUnit());
        assertEquals(Double.valueOf(0.0), weights.getElement().getMin());
        assertEquals(Unit.NONE, weights.getUnit());
        assertNull(weights.getSchema());
        assertNull(weights.getElement().getKey());
    }

    /**
     * A map keyed by registry ids reads valid ids; a key that is not one is refused at the value of its entry, naming
     * the key.
     */
    @Test
    void testRegistryIdKeys()
    {
        final Parameter<Map<String, Integer>> items = new Schema().integer("items")
                                                                  .map(Parameter.Type.REGISTRY_ID)
                                                                  .description(DESCRIPTION)
                                                                  .required();

        assertEquals(Map.of("game:coin", Integer.valueOf(3)), items.read(parameters("{\"items\": {\"game:coin\": 3}}")));
        assertEquals(Parameter.Type.REGISTRY_ID, items.getKey().getType());
        final DefinitionException error = refused(items, "{\"items\": {\"Coin\": 1}}");
        assertEquals("Invalid key Coin, expected a registry id namespace:name (parameters.json:1:20, $.items.Coin, Coin)",
                     error.getMessage());
        assertEquals(SOURCE, error.getSource());
        assertEquals(1, error.getLine());
        assertEquals(20, error.getColumn());
        assertEquals("$.items.Coin", error.getPath());
        assertEquals("Coin", error.getParameter());
        assertNull(error.getId());
    }

    /**
     * A map keyed by a choice reads the listed keys; another key is refused at the value of its entry.
     */
    @Test
    void testChoiceKeys()
    {
        final Parameter<Map<String, Boolean>> sides = new Schema().bool("sides")
                                                                  .map(Parameter.Type.CHOICE, "left", "right")
                                                                  .description(DESCRIPTION)
                                                                  .required();

        assertEquals(Map.of("right", Boolean.TRUE), sides.read(parameters("{\"sides\": {\"right\": true}}")));
        assertEquals(List.of("left", "right"), sides.getKey().getChoices());
        assertEquals(Parameter.Type.CHOICE, sides.getKey().getType());
        final DefinitionException error = refused(sides, "{\"sides\": {\"up\": true}}");
        assertEquals("Invalid key up, expected one of left, right (parameters.json:1:18, $.sides.up, up)",
                     error.getMessage());
        assertEquals(18, error.getColumn());
    }

    /**
     * An invalid value of an entry is refused at the value, naming the key; a map that is not an object is refused,
     * naming the map.
     */
    @Test
    void testEntryRefused()
    {
        final Parameter<Map<String, Integer>> counts = new Schema().integer("counts")
                                                                   .min(0)
                                                                   .map(Parameter.Type.TEXT)
                                                                   .description(DESCRIPTION)
                                                                   .required();

        assertEquals("Below the minimum 0: -1 (parameters.json:1:26, $.counts.b, b)",
                     refused(counts, "{\"counts\": {\"a\": 1, \"b\": -1}}").getMessage());
        assertEquals("$.counts.a", refused(counts, "{\"counts\": {\"a\": \"x\"}}").getPath());
        assertEquals("a", refused(counts, "{\"counts\": {\"a\": 1.5}}").getParameter());
        final DefinitionException array = refused(counts, "{\"counts\": [1]}");
        assertEquals("$.counts", array.getPath());
        assertEquals("counts", array.getParameter());
        assertEquals("Missing value (parameters.json:1:1, $, counts)", refused(counts, "{}").getMessage());
    }

    /**
     * A map of nested objects gives the configuration of each value, the same instance on each read, checked with the
     * parent: an unread member of a value is refused.
     */
    @Test
    void testObjectValues()
    {
        final Schema point = new Schema();
        final Parameter<Double> x = point.real("x").description(DESCRIPTION).defaultValue(0.0);
        final Parameter<Map<String, Configuration>> slots = new Schema().object("slots", point)
                                                                        .map(Parameter.Type.TEXT)
                                                                        .description(DESCRIPTION)
                                                                        .required();
        final Configuration configuration = parameters("{\"slots\": {\"left\": {\"x\": 1.5}, \"right\": {\"y\": 2}}}");

        final Map<String, Configuration> read = slots.read(configuration);

        assertEquals(1.5, x.readDouble(read.get("left")));
        assertEquals(0.0, x.readDouble(read.get("right")));
        assertSame(read.get("left"), slots.read(configuration).get("left"));
        assertSame(point, slots.getElement().getSchema());
        final DefinitionException error = assertThrows(DefinitionException.class, configuration::checkAllRead);
        assertEquals("$.slots.right.y", error.getPath());
        assertEquals("$.slots.left", refused(slots, "{\"slots\": {\"left\": 1}}").getPath());
        assertEquals("left", refused(slots, "{\"slots\": {\"left\": 1}}").getParameter());
    }

    /**
     * A map of lists and a list of maps are read element by element, the errors naming the key or the list.
     */
    @Test
    void testNested()
    {
        final Parameter<Map<String, List<Integer>>> frames = new Schema().integer("frames")
                                                                         .min(0)
                                                                         .list()
                                                                         .map(Parameter.Type.TEXT)
                                                                         .description(DESCRIPTION)
                                                                         .required();
        final Parameter<List<Map<String, String>>> layers = new Schema().text("layers")
                                                                        .map(Parameter.Type.TEXT)
                                                                        .list()
                                                                        .description(DESCRIPTION)
                                                                        .required();

        assertEquals(Map.of("walk", List.of(Integer.valueOf(1), Integer.valueOf(2))),
                     frames.read(parameters("{\"frames\": {\"walk\": [1, 2]}}")));
        final DefinitionException error = refused(frames, "{\"frames\": {\"walk\": [1, -1]}}");
        assertEquals("$.frames.walk[1]", error.getPath());
        assertEquals("walk", error.getParameter());
        assertEquals(List.of(Map.of("a", "b")), layers.read(parameters("{\"layers\": [{\"a\": \"b\"}]}")));
        assertEquals("$.layers[0].a", refused(layers, "{\"layers\": [{\"a\": 1}]}").getPath());
        assertEquals("layers", refused(layers, "{\"layers\": [1]}").getParameter());
    }

    /**
     * A map of registered objects gives the configuration of each value, without schema; a key that is not a registry
     * id is refused naming it as the registry id.
     */
    @Test
    void testRegisteredObjects()
    {
        final Parameter<Map<String, Configuration>> traits = new Schema().registeredObject("traits")
                                                                         .map(Parameter.Type.REGISTRY_ID)
                                                                         .description(DESCRIPTION)
                                                                         .required();
        final Configuration configuration = parameters("{\"traits\": {\"game:health\": {\"points\": 3}}}");

        final Configuration health = traits.read(configuration).get("game:health");

        assertEquals(3, health.getInt("points"));
        configuration.checkAllRead();
        assertEquals(Parameter.Type.OBJECT, traits.getElement().getType());
        assertNull(traits.getElement().getSchema());
        assertTrue(traits.getElement().isRegistered());
        final DefinitionException error = refused(traits, "{\"traits\": {\"Health\": {}}}");
        assertEquals("Invalid key Health, expected a registry id namespace:name (parameters.json:1:23, $.traits.Health, "
                     + "Health)",
                     error.getMessage());
        assertEquals("Health", error.getId());
        assertNull(error.getParameter());
        assertEquals("game:health", refused(traits, "{\"traits\": {\"game:health\": 3}}").getParameter());
    }

    /**
     * The description and the flags of a map are kept, its value has none.
     */
    @Test
    void testFlags()
    {
        final Parameter<Map<String, Double>> volumes = new Schema().real("volumes")
                                                                   .description(DESCRIPTION)
                                                                   .basic()
                                                                   .playerEditable("label.volumes")
                                                                   .map(Parameter.Type.TEXT)
                                                                   .defaultValue(null);

        assertEquals(DESCRIPTION, volumes.getDescription());
        assertTrue(volumes.isBasic());
        assertEquals("label.volumes", volumes.getLabelKey());
        assertEquals("", volumes.getElement().getDescription());
        assertFalse(volumes.getElement().isBasic());
        assertFalse(volumes.getElement().isPlayerEditable());
        assertNull(volumes.read(parameters("{}")));
        assertFalse(volumes.isRequired());
    }

    /**
     * An invalid key kind, misplaced keys, a registered object outside a map keyed by registry ids and an invalid map
     * default are refused at the declaration.
     */
    @Test
    void testDeclarationRefused()
    {
        final Schema schema = new Schema();
        final ParameterBuilder<Double> real = schema.real("real").description(DESCRIPTION);
        final ParameterBuilder<Configuration> registered = schema.registeredObject("registered")
                                                                 .description(DESCRIPTION);
        final Map<String, Double> withNull = new LinkedHashMap<>();
        withNull.put("a", null);
        final ParameterBuilder<Map<String, Double>> map = schema.real("map")
                                                                .map(Parameter.Type.TEXT)
                                                                .description(DESCRIPTION);
        final ParameterBuilder<Map<String, Configuration>> objects = schema.object("objects", new Schema())
                                                                           .map(Parameter.Type.TEXT)
                                                                           .description(DESCRIPTION);
        final Map<String, Configuration> filled = Map.of("a", parameters("{}"));

        assertThrows(IllegalArgumentException.class, () -> real.map(Parameter.Type.REAL));
        assertThrows(IllegalArgumentException.class, () -> real.map(null));
        assertThrows(IllegalArgumentException.class, () -> real.map(Parameter.Type.CHOICE));
        assertThrows(IllegalArgumentException.class, () -> real.map(Parameter.Type.TEXT, "a"));
        assertThrows(IllegalArgumentException.class, () -> real.map(Parameter.Type.CHOICE, "a", "a"));
        assertThrows(IllegalStateException.class, registered::required);
        assertThrows(IllegalStateException.class, registered::list);
        assertThrows(IllegalArgumentException.class, () -> registered.map(Parameter.Type.TEXT));
        assertThrows(IllegalArgumentException.class, () -> map.defaultValue(withNull));
        assertThrows(IllegalArgumentException.class, () -> objects.defaultValue(filled));
        assertEquals(0, schema.getCount());
        final ParameterBuilder<Double> ended = schema.real("ended").description(DESCRIPTION);
        ended.map(Parameter.Type.TEXT);
        assertThrows(IllegalStateException.class, () -> ended.map(Parameter.Type.TEXT));
    }
}
