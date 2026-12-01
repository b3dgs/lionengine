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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the object layers of {@link TiledMapLoader#loadLevel(SheetGroup, ResourceKey)}: rectangles, points, tile
 * objects and ellipses in tiles from the bottom-left, Y up, names, types and classes, properties as text, layers in
 * order, a map without objects, {@code load} still ignoring the object layers, and the refused objects (REQ-MAP-010,
 * ADR-0135).
 */
final class TiledLevelTest
{
    /** Key of the map. */
    private static final ResourceKey MAP = new ResourceKey("levels/one.tmj");
    /** Key of the tileset image, next to the map. */
    private static final ResourceKey IMAGE = new ResourceKey("levels/tiles.png");
    /** Two object layers of the 3 by 2 map of 16 pixel tiles (48 by 32 pixels). */
    private static final String OBJECTS = """
        {"id": 2, "name": "spawns", "type": "objectgroup", "objects": [
          {"id": 1, "name": "start", "type": "player", "x": 8, "y": 24, "point": true},
          {"id": 2, "name": "", "type": "enemy", "x": 16, "y": 0, "width": 32, "height": 16,
           "properties": [{"name": "kind", "type": "string", "value": "bat"},
                          {"name": "range", "type": "int", "value": 3},
                          {"name": "speed", "type": "float", "value": 2.5},
                          {"name": "flying", "type": "bool", "value": true},
                          {"name": "kind", "value": "ignored"}]}]},
        {"id": 3, "name": "goals", "type": "objectgroup", "objects": [
          {"id": 3, "class": "goal", "x": 32, "y": 32, "width": 16, "height": 16, "gid": 2},
          {"id": 4, "x": 0, "y": 16, "width": 8, "height": 8, "ellipse": true}]}""";

    /** The provider. */
    private FakeResourceProvider provider;
    /** The group. */
    private SheetGroup group;
    /** The loader. */
    private TiledMapLoader loader;

    /**
     * Creates the test.
     */
    TiledLevelTest()
    {
        super();
    }

    /**
     * Prepares the resources with the tileset image next to the map.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(48, 32, new int[48 * 32]).write());
        final Resources resources = new Resources(provider);
        group = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        loader = new TiledMapLoader(resources);
    }

    /**
     * Loads a level.
     *
     * @param layers The layers.
     * @return The level.
     */
    private TiledLevel load(String layers)
    {
        provider.put(MAP, TiledJson.utf8(TiledJson.map(layers, TiledJson.EMBEDDED)));
        return loader.loadLevel(group, MAP);
    }

    /**
     * The objects of every object layer, in order, in tiles from the bottom-left of the map, Y up.
     */
    @Test
    void testObjects()
    {
        final TiledLevel level = load(TiledJson.LAYER.replace("DATA", TiledJson.DATA) + ", " + OBJECTS);
        final List<TiledObject> objects = level.objects();

        assertEquals(4, objects.size());
        assertObject(objects.get(0), "start", "player", 0.5, 0.5, 0.0, 0.0);
        assertObject(objects.get(1), "", "enemy", 1.0, 1.0, 2.0, 1.0);
        assertObject(objects.get(2), "", "goal", 2.0, 0.0, 1.0, 1.0);
        assertObject(objects.get(3), "", "", 0.0, 0.5, 0.5, 0.5);
        assertEquals("bat", objects.get(1).getProperty("kind", null));
        assertEquals("3", objects.get(1).getProperty("range", null));
        assertEquals("2.5", objects.get(1).getProperty("speed", null));
        assertEquals("true", objects.get(1).getProperty("flying", null));
        assertEquals("none", objects.get(1).getProperty("other", "none"));
        assertEquals(4, objects.get(1).properties().size());
        assertTrue(objects.get(0).properties().isEmpty());
        assertEquals(2.0, objects.get(1).getCenterX());
        assertEquals(1.5, objects.get(1).getCenterY());
        assertEquals(1, level.getObjects("enemy").size());
        assertEquals(3, level.map().getWidth());
        assertEquals(1, level.map().get(0, 1) + 1);
        final TiledObject first = objects.get(0);
        assertThrows(UnsupportedOperationException.class, () -> objects.add(first));
        level.map().close();
    }

    /**
     * Checks an object.
     *
     * @param object The object.
     * @param name The name.
     * @param type The type.
     * @param x The left edge.
     * @param y The bottom edge.
     * @param width The width.
     * @param height The height.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private static void assertObject(TiledObject object,
                                     String name,
                                     String type,
                                     double x,
                                     double y,
                                     double width,
                                     double height)
    {
        assertEquals(name, object.name());
        assertEquals(type, object.type());
        assertEquals(x, object.x());
        assertEquals(y, object.y());
        assertEquals(width, object.width());
        assertEquals(height, object.height());
    }

    /**
     * A map without object layer has no object; {@code load} ignores the object layers, even invalid ones.
     */
    @Test
    void testWithoutObjects()
    {
        final TiledLevel level = load(TiledJson.LAYER.replace("DATA", TiledJson.DATA));
        assertTrue(level.objects().isEmpty());
        level.map().close();

        provider.put(MAP,
                     TiledJson.utf8(TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA)
                                                  + ", {\"type\": \"objectgroup\", \"objects\": [{\"x\": 0, \"y\": 0, "
                                                  + "\"polygon\": []}]}",
                                                  TiledJson.EMBEDDED)));
        loader.load(group, MAP).close();
    }

    /**
     * Polygons, polylines, texts, rotations, negative sizes and properties without a value of a simple kind are
     * refused, with nothing added to the group.
     *
     * @param object The object.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"x\": 0, \"y\": 0, \"polygon\": []}|Object shape not supported: polygon",
        "{\"x\": 0, \"y\": 0, \"polyline\": []}|Object shape not supported: polyline",
        "{\"x\": 0, \"y\": 0, \"text\": {}}|Object shape not supported: text",
        "{\"x\": 0, \"y\": 0, \"rotation\": 45}|Rotated objects are not supported",
        "{\"x\": 0, \"y\": 0, \"width\": -1}|Negative object size: -1.0",
        "{\"x\": 0, \"y\": 0, \"properties\": [{\"name\": \"a\"}]}|Property value missing",
        "{\"x\": 0, \"y\": 0, \"properties\": [{\"name\": \"a\", \"value\": [1]}]}|Property value not a string",
        "{\"y\": 0}|Missing value"
    })
    void testRefused(String object, String message)
    {
        final String layers = TiledJson.LAYER.replace("DATA", TiledJson.DATA)
                              + ", {\"type\": \"objectgroup\", \"objects\": ["
                              + object
                              + "]}";
        provider.put(MAP, TiledJson.utf8(TiledJson.map(layers, TiledJson.EMBEDDED)));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.loadLevel(group, MAP));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(0, group.size());
    }

    /**
     * {@code null} arguments are refused.
     */
    @Test
    void testNull()
    {
        assertThrows(IllegalArgumentException.class, () -> loader.loadLevel(null, MAP));
        assertThrows(IllegalArgumentException.class, () -> loader.loadLevel(group, null));
    }
}
