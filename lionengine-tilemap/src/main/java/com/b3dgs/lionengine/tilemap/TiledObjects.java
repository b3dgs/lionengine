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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Reads the objects of the object layers of a Tiled map (REQ-MAP-010, ADR-0136).
 *
 * <p>
 * Each object layer ({@code "type": "objectgroup"}) at the top level holds an array {@code objects}; each object has
 * {@code x}, {@code y} (required) and optional {@code width}, {@code height} (in pixels, {@code 0} by default),
 * {@code name}, {@code type} or {@code class} (Tiled 1.9), {@code rotation} ({@code 0} only), {@code point},
 * {@code ellipse}, {@code gid} (a tile object, whose {@code y} is its bottom edge in Tiled) and {@code properties}
 * (each {@code name}, {@code value} a string, an integer, a real number or a boolean). Polygons, polylines, texts and a
 * rotation are refused with their place in the file. Pixels become tiles of the map, Y flipped to start from the
 * bottom: cells of the grid for an orthogonal or isometric map, sizes of a cell on the drawn map for a staggered or
 * hexagonal one (ADR-0610).
 * </p>
 */
final class TiledObjects
{
    /** Field of the objects of a layer. */
    private static final String OBJECTS = "objects";
    /** Field of a name. */
    private static final String NAME = "name";
    /** Field of the type of an object. */
    private static final String TYPE = "type";
    /** Field of the class of an object, Tiled 1.9. */
    private static final String CLASS = "class";
    /** Field of the left edge, in pixels. */
    private static final String X = "x";
    /** Field of the top edge, in pixels, Y down. */
    private static final String Y = "y";
    /** Field of the rotation. */
    private static final String ROTATION = "rotation";
    /** Field of the tile of a tile object. */
    private static final String GID = "gid";
    /** Field of the properties. */
    private static final String PROPERTIES = "properties";
    /** Field of a value. */
    private static final String VALUE = "value";
    /** Shapes refused. */
    private static final String[] REFUSED =
    {
        "polygon", "polyline", "text"
    };
    /** No name or type. */
    private static final String NONE = "";

    /**
     * Reads the objects of object layers.
     *
     * @param layers The object layers, in their order.
     * @param map The map, for its size and its tile size.
     * @return The objects, unmodifiable.
     * @throws DefinitionException If an object is not valid.
     */
    static List<TiledObject> read(List<Configuration> layers, TiledMap map)
    {
        final List<TiledObject> objects = new ArrayList<>();
        for (final Configuration layer : layers)
        {
            final JsonArray array = layer.getArray(OBJECTS);
            for (int i = 0; i < array.size(); i++)
            {
                final JsonObject raw = array.get(i).asObject();
                objects.add(readObject(raw, new Configuration(raw), map));
            }
        }
        return Collections.unmodifiableList(objects);
    }

    /**
     * Reads the names of the tile layers of a map.
     *
     * @param layers The tile layers, in their order.
     * @return The name of each tile layer, in the same order, empty for a layer without name.
     * @throws DefinitionException If a name is not a text.
     */
    static List<String> readNames(List<Configuration> layers)
    {
        final List<String> names = new ArrayList<>();
        for (final Configuration layer : layers)
        {
            names.add(layer.getString(NAME, NONE));
        }
        return names;
    }

    /**
     * Creates the layers of a map.
     *
     * @param names The name of each tile layer, in their order.
     * @param maps The tile map of each tile layer, in the same order.
     * @param objects The objects.
     * @param grid The shape of the grid, for the views of the maps.
     * @param heights The heights of the ground, {@code null} for none.
     * @return The layers.
     */
    static TiledLayers layers(List<String> names,
                              List<TileMap> maps,
                              List<TiledObject> objects,
                              TiledGrid grid,
                              TileHeights heights)
    {
        final List<TileLayoutView> views = new ArrayList<>();
        if (grid.getLayout() != null)
        {
            for (final TileMap map : maps)
            {
                final TileLayoutView view = new TileLayoutView(map, grid.getLayout());
                view.setHeights(heights);
                views.add(view);
                map.getTileset().setStagger(TileStagger.of(grid.getLayout()));
            }
        }
        return new TiledLayers(new MapLayers(names, maps), objects, Collections.unmodifiableList(views), heights);
    }

    /**
     * Reads an object.
     *
     * @param raw The object, for its fields of any kind.
     * @param object The object.
     * @param map The map.
     * @return The object, in tiles, Y up.
     * @throws DefinitionException If the object is not valid.
     */
    private static TiledObject readObject(JsonObject raw, Configuration object, TiledMap map)
    {
        for (final String shape : REFUSED)
        {
            if (raw.has(shape))
            {
                throw object.createError(shape, "Object shape not supported: " + shape);
            }
        }
        if (Double.compare(object.getDouble(ROTATION, 0.0), 0.0) != 0)
        {
            throw object.createError(ROTATION, "Rotated objects are not supported");
        }
        final TileLayout layout = map.getGrid().getLayout();
        final boolean tile = object.getLong(GID, 0L) > 0L;
        double tileWidth = map.getTileWidth();
        double tileHeight = map.getTileHeight();
        double rows = map.getHeight();
        double width = readSize(object, TiledLayer.WIDTH_FIELD);
        double height = readSize(object, TiledLayer.HEIGHT_FIELD);
        if (layout instanceof IsometricLayout)
        {
            // The ground of Tiled counts the height of a tile on both axes, and a tile object is not on the ground.
            tileWidth = tileHeight;
            width = tile ? 0.0 : width;
            height = tile ? 0.0 : height;
        }
        else if (layout != null)
        {
            tileWidth = layout.getCellWidth();
            tileHeight = layout.getCellHeight();
            rows = layout.getPixelHeight() / tileHeight;
        }
        final double top = object.getDouble(Y);
        final double bottom = tile ? top : top + height;
        final String type = object.getString(TYPE, object.getString(CLASS, NONE));
        return new TiledObject(object.getString(NAME, NONE),
                               type,
                               object.getDouble(X) / tileWidth,
                               rows - bottom / tileHeight,
                               width / tileWidth,
                               height / tileHeight,
                               readProperties(object.getArray(PROPERTIES, null)));
    }

    /**
     * Reads a size, {@code 0} by default.
     *
     * @param object The object.
     * @param field The field.
     * @return The size, in pixels.
     * @throws DefinitionException If the size is negative.
     */
    private static double readSize(Configuration object, String field)
    {
        final double size = object.getDouble(field, 0.0);
        if (size < 0.0)
        {
            throw object.createError(field, "Negative object size: " + size);
        }
        return size;
    }

    /**
     * Reads the custom properties.
     *
     * @param properties The array, {@code null} if none.
     * @return The values as text, by name, in their order; unmodifiable.
     * @throws DefinitionException If a property has no name, or a value of another kind.
     */
    private static Map<String, String> readProperties(JsonArray properties)
    {
        if (properties == null)
        {
            return Collections.emptyMap();
        }
        final Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < properties.size(); i++)
        {
            final JsonObject raw = properties.get(i).asObject();
            final Configuration property = new Configuration(raw);
            values.putIfAbsent(property.getString(NAME), text(raw.get(VALUE), property));
        }
        return Collections.unmodifiableMap(values);
    }

    /**
     * Returns the value of a property as text.
     *
     * @param value The value, {@code null} if missing.
     * @param property The property, for the errors.
     * @return The text.
     * @throws DefinitionException If the value is missing, an object, an array or {@code null}.
     */
    private static String text(JsonValue value, Configuration property)
    {
        if (value == null)
        {
            throw property.createError(VALUE, "Property value missing");
        }
        return switch (value.getKind())
        {
            case STRING -> value.asString();
            case LONG -> Long.toString(value.asLong());
            case DOUBLE -> Double.toString(value.asDouble());
            case BOOLEAN -> Boolean.toString(value.asBoolean());
            default -> throw property.createError(VALUE, "Property value not a string, a number or a boolean");
        };
    }

    /**
     * Private constructor.
     */
    private TiledObjects()
    {
        throw new UnsupportedOperationException();
    }
}
