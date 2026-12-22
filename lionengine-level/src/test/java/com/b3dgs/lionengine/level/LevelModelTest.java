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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of the records of the model of a level: each invalid value refused, the defaults of the missing ones, the
 * lists copied, and the equality by content of the values kept as read (ADR-0380).
 */
final class LevelModelTest
{
    /** A key. */
    private static final ResourceKey KEY = new ResourceKey("objects/crate.json");
    /** A tile layer of 2 by 1 cells. */
    private static final TileLayer TILES = new TileLayer("ground", new ResourceKey("t.json"), 2, 1, new int[2], null);

    /**
     * Parses an object.
     *
     * @param text The object.
     * @return The object.
     */
    private static JsonObject object(String text)
    {
        return LevelReaderTest.json(text).asObject();
    }

    /**
     * Each invalid size, tile size or layer of a level is refused.
     */
    @Test
    void testLevelInvalid()
    {
        final List<LevelLayer> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> new Level(0, 1, 1.0, none, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Level(1, 0, 1.0, none, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Level(65_536, 65_536, 1.0, none, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Level(1, 1, 0.0, none, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Level(1, 1, -1.0, none, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Level(1, 1, Double.NaN, none, null, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new Level(1, 1, Double.POSITIVE_INFINITY, none, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Level(1, 1, 1.0, null, null, null));
        final List<LevelLayer> withNull = Arrays.asList(TILES, null);
        assertThrows(IllegalArgumentException.class, () -> new Level(2, 1, 1.0, withNull, null, null));
        final List<LevelLayer> twice = List.of(TILES, new ObjectLayer("ground", List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Level(2, 1, 1.0, twice, null, null));
        final List<LevelLayer> tiles = List.of(TILES);
        assertThrows(IllegalArgumentException.class, () -> new Level(3, 1, 1.0, tiles, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Level(2, 2, 1.0, tiles, null, null));
    }

    /**
     * A level without properties or references has none; its layers are copied; it is equal to a level of the same
     * content, its properties compared by content.
     */
    @Test
    void testLevel()
    {
        final List<LevelLayer> layers = new ArrayList<>(List.of(TILES));
        final Level level = new Level(2, 1, 1.0, layers, null, null);
        layers.clear();

        assertEquals(List.of(TILES), level.layers());
        assertEquals(0, level.properties().size());
        assertSame(LevelReferences.NONE, level.references());
        final Level first = new Level(2, 1, 0.5, List.of(TILES), object("{\"a\": 1}"), null);
        final Level second = new Level(2, 1, 0.5, List.of(TILES), object("{\"a\": 1}"), LevelReferences.NONE);
        final Level same = first;
        assertEquals(first, same);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertNotEquals(first, new Level(2, 1, 0.5, List.of(TILES), object("{\"a\": 2}"), null));
        assertNotEquals(first, new Level(2, 1, 1.0, List.of(TILES), object("{\"a\": 1}"), null));
        assertNotEquals(first, new Level(2, 1, 0.5, List.of(), object("{\"a\": 1}"), null));
        assertNotEquals(first, new Level(4, 1, 0.5, List.of(), object("{\"a\": 1}"), null));
        assertNotEquals(first, new Level(2, 3, 0.5, List.of(), object("{\"a\": 1}"), null));
        final LevelReferences music = new LevelReferences(List.of(), List.of(), KEY);
        assertNotEquals(first, new Level(2, 1, 0.5, List.of(TILES), object("{\"a\": 1}"), music));
        assertNotEquals(first, new Object());
    }

    /**
     * Each invalid registry id is refused.
     *
     * @param id The id.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "game", "Game:a", ":a", "a:", "a:b:c", "a:B", "1a:b", "a:b c", "a:-b", "", "a_:b."
    })
    void testObjectInvalidId(String id)
    {
        assertThrows(IllegalArgumentException.class, () -> new LevelObject(null, id, null, 0.0, 0.0, null));
    }

    /**
     * An object has a file or an id, never both; its name is not empty; its position is finite.
     */
    @Test
    void testObjectInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new LevelObject(KEY, "a:b", null, 0.0, 0.0, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelObject(null, null, null, 0.0, 0.0, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelObject(KEY, null, "", 0.0, 0.0, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelObject(KEY, null, null, Double.NaN, 0.0, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelObject(KEY, null, null, 0.0, Double.NEGATIVE_INFINITY, null));
    }

    /**
     * An object without values has none; two objects are equal when their values have the same content.
     */
    @Test
    void testObject()
    {
        final LevelObject object = new LevelObject(null, "game-1:kind_2", "a", 1.0, 2.0, null);
        assertEquals(0, object.values().size());

        final LevelObject first = new LevelObject(KEY, null, "a", 1.0, 2.0, object("{\"x\": [1, 2.5]}"));
        final LevelObject second = new LevelObject(KEY, null, "a", 1.0, 2.0, object("{\"x\": [1, 2.5]}"));
        final LevelObject same = first;
        assertEquals(first, same);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertNotEquals(first, new LevelObject(KEY, null, "a", 1.0, 2.0, object("{\"x\": [1, 2.0]}")));
        assertNotEquals(first, new LevelObject(KEY, null, "b", 1.0, 2.0, object("{\"x\": [1, 2.5]}")));
        assertNotEquals(first, new LevelObject(KEY, null, "a", 0.0, 2.0, object("{\"x\": [1, 2.5]}")));
        assertNotEquals(first, new LevelObject(KEY, null, "a", 1.0, 0.0, object("{\"x\": [1, 2.5]}")));
        assertNotEquals(first, new LevelObject(null, "a:b", "a", 1.0, 2.0, object("{\"x\": [1, 2.5]}")));
        assertNotEquals(first, new Object());
    }

    /**
     * Each invalid shape is refused: a name, a kind, the number of its coordinates, a coordinate, the size of a
     * rectangle.
     */
    @Test
    void testShapeInvalid()
    {
        final List<Double> point = List.of(0.0, 0.0);
        assertThrows(IllegalArgumentException.class, () -> new LevelShape(null, LevelShape.Kind.POINT, point));
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("", LevelShape.Kind.POINT, point));
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", null, point));
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.POINT, null));
        final List<Double> withNull = Arrays.asList(0.0, null);
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.POINT, withNull));
        final List<Double> nan = List.of(0.0, Double.NaN);
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.POINT, nan));
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.RECTANGLE, point));
        final List<Double> flat = List.of(0.0, 0.0, 1.0, 0.0);
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.RECTANGLE, flat));
        final List<Double> thin = List.of(0.0, 0.0, -1.0, 1.0);
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.RECTANGLE, thin));
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.POLYGON, flat));
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.POLYLINE, point));
        final List<Double> odd = List.of(0.0, 0.0, 1.0, 1.0, 2.0);
        assertThrows(IllegalArgumentException.class, () -> new LevelShape("a", LevelShape.Kind.POLYLINE, odd));
    }

    /**
     * A shape copies its coordinates; a polygon and a polyline take any even number from their minimum.
     */
    @Test
    void testShape()
    {
        final List<Double> coordinates = new ArrayList<>(List.of(0.0, 0.0, 1.0, 0.0, 1.0, 1.0, 0.0, 1.0));
        final LevelShape polygon = new LevelShape("area", LevelShape.Kind.POLYGON, coordinates);
        coordinates.clear();

        assertEquals(8, polygon.coordinates().size());
        assertEquals(4, new LevelShape("a", LevelShape.Kind.POLYLINE, List.of(0.0, 0.0, 1.0, 1.0)).coordinates().size());
        final List<Double> read = polygon.coordinates();
        assertThrows(UnsupportedOperationException.class, read::clear);
    }

    /**
     * An object layer, an emitter and the references refuse a missing value and copy their lists.
     */
    @Test
    void testLayerAndReferences()
    {
        final List<LevelObject> none = List.of();
        final List<LevelShape> noShape = List.of();
        assertThrows(IllegalArgumentException.class, () -> new ObjectLayer("", none, noShape));
        assertThrows(IllegalArgumentException.class, () -> new ObjectLayer("a", null, noShape));
        assertThrows(IllegalArgumentException.class, () -> new ObjectLayer("a", none, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelEmitter(null, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelEmitter(KEY, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelEmitter(KEY, 0.0, Double.NaN));
        final List<ResourceKey> keys = List.of();
        assertThrows(IllegalArgumentException.class, () -> new LevelReferences(null, keys, null));
        final List<LevelEmitter> emitters = List.of();
        assertThrows(IllegalArgumentException.class, () -> new LevelReferences(emitters, null, null));
        final List<ResourceKey> withNull = Arrays.asList(KEY, null);
        assertThrows(IllegalArgumentException.class, () -> new LevelReferences(emitters, withNull, null));

        final List<ResourceKey> backgrounds = new ArrayList<>(List.of(KEY));
        final LevelReferences references = new LevelReferences(emitters, backgrounds, null);
        backgrounds.clear();
        assertEquals(List.of(KEY), references.backgrounds());
        assertEquals(LevelReferences.NONE, new LevelReferences(List.of(), List.of(), null));
    }

    /**
     * The lookups of a level find its layers by kind and by name, its objects, entries and exits layer after layer, an
     * entry by its name and the checkpoints by their order (ADR-0462).
     */
    @Test
    void testLookups()
    {
        final ResourceKey tileset = new ResourceKey("tiles.json");
        final TileLayer ground = new TileLayer("ground", tileset, 1, 1, new int[] {0}, null);
        final TileLayer front = new TileLayer("front", tileset, 1, 1, new int[] {1}, null);
        final LevelArea area = new LevelArea(0.0, 0.0, 1.0, 1.0);
        final LevelObject crate = new LevelObject(null, "game:crate", null, 0.5, 0.0, null);
        final LevelObject coin = new LevelObject(null, "game:coin", null, 0.5, 0.0, null);
        final LevelEntry start = new LevelEntry("start", 0.0, 0.0);
        final LevelEntry door = new LevelEntry("door", 1.0, 0.0);
        final LevelCheckpoint late = new LevelCheckpoint("late", area, 0.0, 0.0, 7);
        final LevelCheckpoint early = new LevelCheckpoint("early", area, 0.0, 0.0, 2);
        final LevelExit exit = new LevelExit("exit", area, new ResourceKey("next.json"), "start", Transition.CUT);
        final ObjectLayer things = new ObjectLayer("things",
                                                   List.of(crate),
                                                   List.of(),
                                                   List.of(start),
                                                   List.of(late),
                                                   List.of());
        final ObjectLayer more = new ObjectLayer("more",
                                                 List.of(coin),
                                                 List.of(),
                                                 List.of(door),
                                                 List.of(early),
                                                 List.of(exit));
        final Level level = new Level(1, 1, 1.0, List.of(ground, things, front, more), null, null);

        assertEquals(List.of(ground, front), level.getTileLayers());
        assertEquals(List.of(things, more), level.getObjectLayers());
        assertSame(front, level.getTileLayer("front"));
        assertSame(more, level.getObjectLayer("more"));
        assertEquals(List.of(crate, coin), level.getObjects());
        assertEquals(List.of(start, door), level.getEntries());
        assertSame(door, level.findEntry("door"));
        assertNull(level.findEntry("window"));
        assertEquals(List.of(early, late), level.getCheckpoints());
        assertEquals(List.of(exit), level.getExits());
        assertThrows(IllegalArgumentException.class, () -> level.getTileLayer("things"));
        assertThrows(IllegalArgumentException.class, () -> level.getTileLayer(null));
        assertThrows(IllegalArgumentException.class, () -> level.getObjectLayer("ground"));
        assertThrows(IllegalArgumentException.class, () -> level.getObjectLayer("none"));
    }

    /**
     * A level and a tile layer of more than {@link com.b3dgs.lionengine.tilemap.TileMap#MAX_CELLS} cells are refused.
     */
    @Test
    void testTooManyCells()
    {
        final ResourceKey tileset = new ResourceKey("tiles.json");
        final List<LevelLayer> none = List.of();
        final int[] one = {0};

        assertThrows(IllegalArgumentException.class, () -> new Level(8192, 8193, 1.0, none, null, null));
        assertThrows(IllegalArgumentException.class, () -> new TileLayer("ground", tileset, 8193, 8192, one, null));
        assertEquals(8192, new Level(8192, 8192, 1.0, none, null, null).width());
    }

    /**
     * The points of a shape are read by their index and a rectangle as an area; a rectangle has one point, and the
     * other kinds no area (ADR-0462).
     */
    @Test
    void testShapePoints()
    {
        final LevelShape path = new LevelShape("path", LevelShape.Kind.POLYLINE, List.of(0.0, 1.0, 2.0, 3.0, 4.0, 5.0));
        final LevelShape pit = new LevelShape("pit", LevelShape.Kind.RECTANGLE, List.of(1.0, 2.0, 3.0, 4.0));

        assertEquals(3, path.getPointCount());
        assertEquals(4.0, path.getX(2));
        assertEquals(5.0, path.getY(2));
        assertEquals(1, pit.getPointCount());
        assertEquals(1.0, pit.getX(0));
        assertEquals(2.0, pit.getY(0));
        assertEquals(new LevelArea(1.0, 2.0, 3.0, 4.0), pit.getArea());
        assertThrows(IndexOutOfBoundsException.class, () -> path.getX(3));
        assertThrows(IndexOutOfBoundsException.class, () -> path.getY(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> pit.getX(1));
        assertThrows(IllegalStateException.class, path::getArea);
    }
}
