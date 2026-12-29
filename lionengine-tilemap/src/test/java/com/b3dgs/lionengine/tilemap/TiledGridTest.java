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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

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
 * Tests of the isometric, staggered and hexagonal maps of {@link TiledMapLoader}: each cell where Tiled draws it, the
 * drawing offset of a tileset, the objects, and what is refused (REQ-MAP-027, ADR-0610).
 */
final class TiledGridTest
{
    /** Key of the map. */
    private static final ResourceKey MAP = new ResourceKey("maps/level.tmj");
    /** Key of the image of its tileset. */
    private static final ResourceKey IMAGE = new ResourceKey("maps/tiles.png");
    /** The map. */
    private static final String JSON = """
        {"orientation": "%s", "width": 3, "height": %d, "tilewidth": 14, "tileheight": 12, %s
         "layers": [{"name": "ground", "type": "tilelayer", "data": [%s]}, {"type": "objectgroup", "objects": [
           {"name": "zone", "x": 12, "y": 6, "width": 24, "height": 12},
           {"name": "tree", "x": 12, "y": 18, "width": 14, "height": 24, "gid": 1}]}],
         "tilesets": [{"firstgid": 1, "name": "houses", "image": "tiles.png", "tilewidth": 14, "tileheight": 24,
                       "columns": 2, "tilecount": 2, "tileoffset": {"x": 1, "y": 3}}]}
        """;

    /** The provider. */
    private FakeResourceProvider provider;
    /** The group. */
    private SheetGroup group;
    /** The loader. */
    private TiledMapLoader loader;

    /**
     * Creates the test.
     */
    TiledGridTest()
    {
        super();
    }

    /**
     * Prepares the resources.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(28, 24, new int[28 * 24]).write());
        final Resources resources = new Resources(provider);
        group = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        loader = new TiledMapLoader(resources);
    }

    /**
     * Loads a map of 3 columns.
     *
     * @param orientation The orientation.
     * @param height The number of rows.
     * @param fields The fields of its shape, each followed by a comma.
     * @param first The first global tile id of the data, the other cells empty.
     * @return The layers.
     */
    private TiledLayers load(String orientation, int height, String fields, String first)
    {
        final String data = first + ", 0".repeat(3 * height - 1);
        provider.put(MAP, TiledJson.utf8(String.format(Locale.ROOT, JSON, orientation, height, fields, data)));
        return loader.loadLayers(group, MAP);
    }

    /**
     * Each cell is where Tiled draws it: its {@code tileToScreenCoords} for a hexagonal and a staggered map, the axis
     * and the parity of the stagger, an even and an odd number of rows.
     *
     * @param orientation The orientation.
     * @param axis The axis.
     * @param index The parity.
     * @param height The number of rows.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "hexagonal, y, odd, 4", "hexagonal, y, even, 4", "hexagonal, y, odd, 5", "hexagonal, y, even, 5",
        "hexagonal, x, odd, 4", "hexagonal, x, even, 4", "hexagonal, x, odd, 5", "staggered, y, odd, 4",
        "staggered, y, even, 5", "staggered, x, odd, 4", "staggered, x, even, 5"
    })
    void testStaggered(String orientation, String axis, String index, int height)
    {
        final String fields = "\"staggeraxis\": \"%s\", \"staggerindex\": \"%s\", \"hexsidelength\": 6,";
        final TiledLayers layers = load(orientation, height, String.format(Locale.ROOT, fields, axis, index), "2");
        final TileLayoutView view = layers.getView("ground");
        final HexagonalLayout layout = assertInstanceOf(HexagonalLayout.class, view.getLayout());
        final int side = "hexagonal".equals(orientation) ? 6 : 0;
        assertEquals(side, layout.getSideLength());
        assertEquals("y".equals(axis), layout.getStagger().isRows());
        assertSame(layers.layers().getMaps().get(0), view.getMap());
        assertEquals(1, view.getMap().get(0, height - 1));

        final int parity = "odd".equals(index) ? 1 : 0;
        for (int row = 0; row < height; row++)
        {
            for (int column = 0; column < 3; column++)
            {
                final int x;
                final int y;
                if ("y".equals(axis))
                {
                    x = column * 14 + ((row & 1) == parity ? 7 : 0);
                    y = row * ((12 - side) / 2 + side);
                }
                else
                {
                    x = column * ((14 - side) / 2 + side);
                    y = row * 12 + ((column & 1) == parity ? 6 : 0);
                }
                final int ty = height - 1 - row;
                assertEquals(x, layout.getCellLeft(column, ty));
                assertEquals(y, layout.getPixelHeight() - layout.getCellBottom(column, ty) - 12);
            }
        }
        layers.layers().close();
    }

    /**
     * An isometric map has the first cell of Tiled at its top, its columns down to the right, its objects on the ground
     * seen from above and the drawing offset of its tileset.
     */
    @Test
    void testIsometric()
    {
        final TiledLayers layers = load("isometric", 4, "", "3221225473");
        final TileLayoutView view = layers.views().get(0);
        final IsometricLayout layout = assertInstanceOf(IsometricLayout.class, view.getLayout());
        final int top = layout.getPixelHeight() - 12;
        final Tileset tileset = view.getMap().getTileset();
        assertAll(() -> assertEquals(0, view.getMap().get(0, 3)),
                  () -> assertEquals(TileOrientation.ROTATE_180, view.getMap().getOrientation(0, 3)),
                  () -> assertEquals(21, layout.getCellLeft(0, 3)),
                  () -> assertEquals(top, layout.getCellBottom(0, 3)),
                  () -> assertEquals(28, layout.getCellLeft(1, 3)),
                  () -> assertEquals(top - 6, layout.getCellBottom(1, 3)),
                  () -> assertEquals(14, layout.getCellLeft(0, 2)),
                  () -> assertEquals(1, tileset.getImageOffsetX()),
                  () -> assertEquals(-3, tileset.getImageOffsetY()));

        assertObject(layers.objects().get(0), 1.0, 2.5, 2.0, 1.0);
        assertObject(layers.objects().get(1), 1.0, 2.5, 0.0, 0.0);
        layers.layers().close();
    }

    /**
     * The objects of a hexagonal map are on the drawn map, in sizes of a cell.
     */
    @Test
    void testHexagonalObjects()
    {
        final TiledLayers layers = load("hexagonal", 3, "\"hexsidelength\": 6,", "0");
        final double height = layers.views().get(0).getLayout().getPixelHeight();

        assertObject(layers.objects().get(0), 12.0 / 14.0, (height - 18.0) / 12.0, 24.0 / 14.0, 1.0);
        assertObject(layers.objects().get(1), 12.0 / 14.0, (height - 18.0) / 12.0, 1.0, 2.0);
        layers.layers().close();
    }

    /**
     * Checks the place of an object.
     *
     * @param object The object.
     * @param x The left edge.
     * @param y The bottom edge.
     * @param width The width.
     * @param height The height.
     */
    private static void assertObject(TiledObject object, double x, double y, double width, double height)
    {
        assertEquals(x, object.x(), 1.0e-12);
        assertEquals(y, object.y(), 1.0e-12);
        assertEquals(width, object.width(), 1.0e-12);
        assertEquals(height, object.height(), 1.0e-12);
    }

    /**
     * Loads a map of 3 columns and 2 rows with a layer of heights before the layer of the ground.
     *
     * @param orientation The orientation.
     * @param step The value of the property {@code heightStep}.
     * @param data The global tile ids of the heights, the top row first.
     * @param more Another layer, followed by a comma, or an empty text.
     * @return The layers.
     */
    private TiledLayers loadHeights(String orientation, String step, String data, String more)
    {
        final String layer = """
            "layers": [%s{"name": "heights", "type": "tilelayer", "data": [%s],
                          "properties": [{"name": "heightStep", "type": "int", "value": %s}]},""";
        final String json = String.format(Locale.ROOT, JSON, orientation, 2, "", "1, 0, 0, 0, 0, 0");
        provider.put(MAP,
                     TiledJson.utf8(json.replace("\"layers\": [",
                                                 String.format(Locale.ROOT, layer, more, data, step))));
        return loader.loadLayers(group, MAP);
    }

    /**
     * A layer with the property of the heights raises the views, is no map, and its cells count the tiles of their
     * tileset; the auto-tiling of a hexagonal map has its stagger.
     */
    @Test
    void testHeights()
    {
        final TiledLayers layers = loadHeights("hexagonal", "8", "2, 0, 1, 0, 0, 2", "");
        final TileHeights heights = layers.heights();
        final TileLayoutView view = layers.getView("ground");
        assertAll(() -> assertEquals(1, layers.layers().getMaps().size()),
                  () -> assertEquals(new TileHeights(3, 2, 8, new int[] {0, 0, 1, 1, 0, 0}), heights),
                  () -> assertEquals(8, view.getHeight(0, 1)),
                  () -> assertEquals(0, view.getHeight(2, 1)),
                  () -> assertEquals(8, view.getHeight(2, 0)),
                  () -> assertEquals(TileStagger.of(view.getLayout()), view.getMap().getTileset().getStagger()));
        layers.layers().close();
    }

    /**
     * A map without that layer is flat, and an isometric map has no stagger.
     */
    @Test
    void testFlat()
    {
        final TiledLayers layers = load("isometric", 2, "", "1");
        assertNull(layers.heights());
        assertNull(layers.views().get(0).getMap().getTileset().getStagger());
        layers.layers().close();
    }

    /**
     * The property means nothing on an orthogonal map: the layer is a tile layer.
     */
    @Test
    void testHeightsOrthogonal()
    {
        provider.put(IMAGE, PngWriter.rgba(48, 32, new int[48 * 32]).write());
        final String layer = "\"type\": \"tilelayer\",";
        final String property = " \"properties\": [{\"name\": \"heightStep\", \"type\": \"int\", \"value\": 8}],";
        provider.put(MAP, TiledJson.utf8(TiledJson.map().replace(layer, layer + property)));
        final TiledLayers layers = loader.loadLayers(group, MAP);
        assertNull(layers.heights());
        assertEquals(1, layers.layers().getMaps().size());
        layers.layers().close();
    }

    /**
     * A step that is not positive or too large, and a second layer of heights, are refused.
     */
    @Test
    void testHeightsRefused()
    {
        final String second = "{\"type\": \"tilelayer\", \"properties\": [{\"name\": \"heightStep\"}]}, ";
        final String data = "0, 0, 0, 0, 0, 0";
        assertThrows(DefinitionException.class, () -> loadHeights("isometric", "0", data, ""));
        assertThrows(DefinitionException.class, () -> loadHeights("isometric", "8.5", data, ""));
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loadHeights("isometric", "8", data, second));
        assertTrue(exception.getMessage().startsWith("Several layers of heights"), exception.getMessage());
        assertFalse(group.has(MAP));
    }

    /**
     * An orthogonal map has no view.
     */
    @Test
    void testOrthogonal()
    {
        provider.put(IMAGE, PngWriter.rgba(48, 32, new int[48 * 32]).write());
        provider.put(MAP, TiledJson.utf8(TiledJson.map()));
        final TiledLayers layers = loader.loadLayers(group, MAP);

        assertTrue(layers.views().isEmpty());
        assertThrows(IllegalStateException.class, () -> layers.getView("ground"));
        assertThrows(IllegalArgumentException.class, () -> layers.getView("other"));
        layers.layers().close();
    }

    /**
     * What a layout cannot draw is refused at its place, with nothing added to the group.
     *
     * @param orientation The orientation.
     * @param fields The fields of its shape.
     * @param gid The first global tile id.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '~', value =
    {
        "oblique|~~|0|Unsupported orientation: oblique",
        "isometric|\"tilewidth\": 13,|0|Cell size not even: 13x12",
        "isometric|~~|536870913|Diagonal flip of tiles that are not square",
        "hexagonal|~~|536870913|Hexagonal rotation flag is not supported",
        "hexagonal|~~|268435457|Hexagonal rotation flag is not supported",
        "hexagonal|\"hexsidelength\": 13,|0|Side length outside [0, 12]: 13",
        "hexagonal|\"staggeraxis\": \"z\",|0|Neither y nor x: z",
        "staggered|\"staggerindex\": \"none\",|0|Neither odd nor even: none"
    })
    void testRefused(String orientation, String fields, String gid, String message)
    {
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loadRefused(orientation, fields, gid));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertFalse(group.has(MAP));
    }

    /**
     * Loads a map that is refused, its tile width given by its fields if they have one.
     *
     * @param orientation The orientation.
     * @param fields The fields of its shape.
     * @param gid The first global tile id.
     */
    private void loadRefused(String orientation, String fields, String gid)
    {
        if (fields.contains("tilewidth"))
        {
            final String json = String.format(Locale.ROOT, JSON, orientation, 1, "", gid + ", 0, 0");
            provider.put(MAP, TiledJson.utf8(json.replace("\"tilewidth\": 14, \"tileheight\": 12,",
                                                          fields + "\"tileheight\": 12,")));
            loader.loadLayers(group, MAP);
        }
        else
        {
            load(orientation, 1, fields, gid);
        }
    }
}
