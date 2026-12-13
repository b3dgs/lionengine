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
package com.b3dgs.lionengine.edit.live;

import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * The groups of the gestures on a level document ({@code lionengine.level}, ADR-0382, decision 24 of the level
 * format), shared by the in-game editor and the desktop level tab: set cells of a tile layer, resize the level, add,
 * remove and move an object or a shape, set and reset a value of an object, add, remove, move and rename a layer.
 *
 * <p>
 * Built over the root of a level document at one revision ({@link EditDocument#getRoot()}), whose model it reads with
 * the reader of {@code level}, the level properties left out; each method returns the group of one gesture, to apply
 * to that document at that revision (an undo step, a journal entry), or to post to the in-game editor. The parts a
 * group writes (the text of a row, an object, a shape, a layer) are written by the writer of {@code level}, in the
 * encoding of the level file. Each group carries the {@code test} of the old values it replaces, removes or moves
 * (ADR-0332 decision 5): a row and its text, a position, an object, a shape or a layer; an {@code add} is preceded by
 * the test of the object that receives the member it adds when that object lacks it, or by the test of the name of
 * the layer it adds to, so that a journal replayed on a changed level applies a group only where the level still
 * holds them. A gesture that changes nothing (a cell painted with its own tile, the level resized to its own size)
 * gives the tests only, which change nothing and add no undo step (ADR-0344 decision 7). Every check of the level is
 * the document's: a group whose result the level reader refuses (a tile outside its tileset, a value its definition
 * refuses, two layers of one name) is refused when it applies and changes nothing.
 * </p>
 *
 * <p>
 * Layers, objects and shapes by index, in the order of the file; cells by column and row from the bottom-left;
 * positions in meters from the origin of the level, Y up. Immutable once built: a builder of the root of one revision,
 * any thread may call it; a new one is built for the next revision. A group allocates its operations and the parts it
 * writes.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelEdits
{
    /** Label of the group of cells set. */
    public static final String SET_CELLS = "Set cells";
    /** Label of the group of a resize. */
    public static final String RESIZE_LEVEL = "Resize level";
    /** Label of the group of an object added. */
    public static final String ADD_OBJECT = "Add object";
    /** Label of the group of an object removed. */
    public static final String REMOVE_OBJECT = "Remove object";
    /** Label of the group of an object moved. */
    public static final String MOVE_OBJECT = "Move object";
    /** Label of the group of a value set. */
    public static final String SET_VALUE = "Set value";
    /** Label of the group of a value reset. */
    public static final String RESET_VALUE = "Reset value";
    /** Label of the group of a shape added. */
    public static final String ADD_SHAPE = "Add shape";
    /** Label of the group of a shape removed. */
    public static final String REMOVE_SHAPE = "Remove shape";
    /** Label of the group of a shape moved, or of one of its points. */
    public static final String MOVE_SHAPE = "Move shape";
    /** Label of the group of a layer added. */
    public static final String ADD_LAYER = "Add layer";
    /** Label of the group of a layer removed. */
    public static final String REMOVE_LAYER = "Remove layer";
    /** Label of the group of a layer moved. */
    public static final String MOVE_LAYER = "Move layer";
    /** Label of the group of a layer renamed. */
    public static final String RENAME_LAYER = "Rename layer";

    /** Member of the name of a layer. */
    private static final String NAME = "name";
    /** Member of the position of an object. */
    private static final String X = "x";
    /** Member of the position of an object. */
    private static final String Y = "y";
    /** Error start: an index without layer. */
    private static final String ERROR_LAYER = "No layer at index ";
    /** Error start: a layer of another kind. */
    private static final String ERROR_KIND = "Not a layer of this kind: ";
    /** Error start: an index without object. */
    private static final String ERROR_OBJECT = "No object at index ";
    /** Error start: an index without shape. */
    private static final String ERROR_SHAPE = "No shape at index ";
    /** Error start: a name another layer has. */
    private static final String ERROR_NAME = "Layer name given twice: ";
    /** Separator of an index in a layer. */
    private static final String IN = " in layer ";

    /**
     * Returns the pointer of a layer.
     *
     * @param layer The index of the layer.
     * @return The pointer.
     */
    private static String layerPointer(int layer)
    {
        return GroupBuilder.below(GroupBuilder.below("", LevelJson.LAYERS), Integer.toString(layer));
    }

    /**
     * Returns the pointer of an element of a list of a layer.
     *
     * @param layer The index of the layer.
     * @param list The member of the list.
     * @param index The index of the element.
     * @return The pointer.
     */
    private static String elementPointer(int layer, String list, int index)
    {
        return GroupBuilder.below(GroupBuilder.below(layerPointer(layer), list), Integer.toString(index));
    }

    /**
     * Checks a position.
     *
     * @param value The coordinate.
     * @param name The name of the coordinate.
     * @throws IllegalArgumentException If the coordinate is not finite.
     */
    private static void checkFinite(double value, String name)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException("Coordinate not finite: " + name + " = " + value);
        }
    }

    /** The root of the document. */
    private final JsonObject root;
    /** The level of the root, without properties. */
    private final Level level;

    /**
     * Creates the groups of a level document at one revision.
     *
     * @param root The root of the level document ({@link EditDocument#getRoot()}; never {@code null}), not changed.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws com.b3dgs.lionengine.DefinitionException If the root is not a level the reader of {@code level} reads,
     *             its properties left out and its values not checked.
     */
    public LevelEdits(JsonObject root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException("Root must not be null");
        }
        this.root = root;
        level = LevelJson.read(root);
    }

    /**
     * Returns the model of the level the groups are built from.
     *
     * @return The level, its properties left out (never {@code null}).
     */
    public Level getLevel()
    {
        return level;
    }

    /**
     * Returns the group that sets cells of a tile layer: one gesture of the paint, erase, fill or auto-tiling tools.
     *
     * @param layer The index of the tile layer.
     * @param cells The cells (never {@code null}, at least one, no {@code null}); for one place given twice, the
     *            later cell wins.
     * @return The group: for each row touched, from the bottom, the test of its text, then its {@code replace} when
     *         the cells change it.
     * @throws IllegalArgumentException If the index is not that of a tile layer, the cells are {@code null}, empty or
     *             hold {@code null}, a cell is outside the layer, or a tile or an orientation is not valid.
     */
    public OperationGroup setCells(int layer, List<Cell> cells)
    {
        return TileEdits.setCells(root, layer, layer(layer, TileLayer.class), cells, SET_CELLS);
    }

    /**
     * Returns the group that resizes the level, anchored at its bottom-left corner: the rows of every tile layer cut,
     * or filled with empty cells. Objects and shapes keep their places, even outside the new size.
     *
     * @param width The new width, in tiles, from {@code 1}.
     * @param height The new height, in tiles, from {@code 1}.
     * @return The group: the test of {@code width} and {@code height}, the {@code replace} of each that changes; when
     *         the size changes, the test and the {@code replace} of the rows of each tile layer.
     * @throws IllegalArgumentException If a dimension is below {@code 1}, or a layer would have more than
     *             {@link Integer#MAX_VALUE} cells.
     */
    public OperationGroup resize(int width, int height)
    {
        return TileEdits.resize(root, level, width, height, RESIZE_LEVEL);
    }

    /**
     * Returns the group that adds an object at the end of an object layer, drawn last.
     *
     * @param layer The index of the object layer.
     * @param object The object (never {@code null}), its values kept as given.
     * @return The group: the test of the name of the layer, then the {@code add} of the object.
     * @throws IllegalArgumentException If the index is not that of an object layer, or the object is {@code null}.
     */
    public OperationGroup addObject(int layer, LevelObject object)
    {
        layer(layer, ObjectLayer.class);
        if (object == null)
        {
            throw new IllegalArgumentException("Object must not be null");
        }
        final GroupBuilder builder = new GroupBuilder(root);
        builder.test(GroupBuilder.below(layerPointer(layer), NAME));
        final String objects = GroupBuilder.below(layerPointer(layer), LevelJson.OBJECTS);
        builder.add(GroupBuilder.below(objects, JsonPointer.END), LevelJson.object(object));
        return builder.build(ADD_OBJECT);
    }

    /**
     * Returns the group that removes an object.
     *
     * @param layer The index of the object layer.
     * @param object The index of the object in the layer.
     * @return The group: the test of the object, then its {@code remove}.
     * @throws IllegalArgumentException If the indexes are not those of an object.
     */
    public OperationGroup removeObject(int layer, int object)
    {
        final GroupBuilder builder = new GroupBuilder(root);
        builder.remove(objectPointer(layer, object));
        return builder.build(REMOVE_OBJECT);
    }

    /**
     * Returns the group that moves an object.
     *
     * @param layer The index of the object layer.
     * @param object The index of the object in the layer.
     * @param x The new horizontal position, in meters from the left of the level.
     * @param y The new vertical position, in meters from the bottom of the level, Y up.
     * @return The group: the test then the {@code replace} of {@code x}, then of {@code y}.
     * @throws IllegalArgumentException If the indexes are not those of an object, or a position is not finite.
     */
    public OperationGroup moveObject(int layer, int object, double x, double y)
    {
        final String pointer = objectPointer(layer, object);
        checkFinite(x, X);
        checkFinite(y, Y);
        final GroupBuilder builder = new GroupBuilder(root);
        builder.replace(GroupBuilder.below(pointer, X), x);
        builder.replace(GroupBuilder.below(pointer, Y), y);
        return builder.build(MOVE_OBJECT);
    }

    /**
     * Returns the group that sets a value of an object over its definition.
     *
     * @param layer The index of the object layer.
     * @param object The index of the object in the layer.
     * @param path The JSON Pointer of the value in the {@code values} of the object (never {@code null}): for an
     *            object file, its trait id then its parameter ({@code /game:health/points}); for a registry id, its
     *            parameter ({@code /kind}).
     * @param value The value (never {@code null}; the JSON literal {@code null} is a value), any JSON value.
     * @return The group: the test then the {@code replace} of a value written; otherwise the test of the object that
     *         lacks the first missing member (the object itself when it has no {@code values}), then the {@code add}
     *         of that member, holding an empty object above the value.
     * @throws IllegalArgumentException If the indexes are not those of an object, the path is not a valid pointer
     *             below the values, a value on its way is neither an object nor a list or lacks an element, or the
     *             value is {@code null}.
     */
    public OperationGroup setValue(int layer, int object, String path, JsonValue value)
    {
        if (value == null)
        {
            throw new IllegalArgumentException("Value must not be null");
        }
        final String pointer = objectPointer(layer, object);
        return ValueEdits.set(root, pointer, path, value, SET_VALUE);
    }

    /**
     * Returns the group that resets a value of an object, which gets the value of its definition again.
     *
     * @param layer The index of the object layer.
     * @param object The index of the object in the layer.
     * @param path The JSON Pointer of the value in the {@code values} of the object, a member of an object (never
     *            {@code null}).
     * @return The group: the test then the {@code remove} of the member, or of its outermost enclosing object in the
     *         values, {@code values} itself included, that would hold nothing else.
     * @throws IllegalArgumentException If the indexes are not those of an object, the path is not a valid pointer
     *             below the values, the value is not written, or it is an element of a list.
     */
    public OperationGroup resetValue(int layer, int object, String path)
    {
        return ValueEdits.reset(root, objectPointer(layer, object), path, RESET_VALUE);
    }

    /**
     * Returns the group that adds a shape at the end of the shapes of an object layer.
     *
     * @param layer The index of the object layer.
     * @param shape The shape (never {@code null}).
     * @return The group: the test of the name of the layer then the {@code add} of the shape; or, for a layer without
     *         {@code shapes}, the test of the layer then the {@code add} of its {@code shapes} holding the shape.
     * @throws IllegalArgumentException If the index is not that of an object layer, or the shape is {@code null}.
     */
    public OperationGroup addShape(int layer, LevelShape shape)
    {
        layer(layer, ObjectLayer.class);
        if (shape == null)
        {
            throw new IllegalArgumentException("Shape must not be null");
        }
        final GroupBuilder builder = new GroupBuilder(root);
        final String pointer = layerPointer(layer);
        final String shapes = GroupBuilder.below(pointer, LevelJson.SHAPES);
        final JsonArray written = LevelJson.writtenShapes(shape);
        if (builder.find(shapes) == null)
        {
            builder.test(pointer);
            builder.add(shapes, written);
        }
        else
        {
            builder.test(GroupBuilder.below(pointer, NAME));
            builder.add(GroupBuilder.below(shapes, JsonPointer.END), written.get(0));
        }
        return builder.build(ADD_SHAPE);
    }

    /**
     * Returns the group that removes a shape. The {@code shapes} of the layer stay, empty after the last one.
     *
     * @param layer The index of the object layer.
     * @param shape The index of the shape in the layer.
     * @return The group: the test of the shape, then its {@code remove}.
     * @throws IllegalArgumentException If the indexes are not those of a shape.
     */
    public OperationGroup removeShape(int layer, int shape)
    {
        shape(layer, shape);
        final GroupBuilder builder = new GroupBuilder(root);
        builder.remove(elementPointer(layer, LevelJson.SHAPES, shape));
        return builder.build(REMOVE_SHAPE);
    }

    /**
     * Returns the group that translates a shape: every point of a point, a polygon or a polyline, the corner of a
     * rectangle, whose size stays.
     *
     * @param layer The index of the object layer.
     * @param shape The index of the shape in the layer.
     * @param dx The horizontal translation, in meters.
     * @param dy The vertical translation, in meters, Y up.
     * @return The group: the test then the {@code replace} of the coordinates of the shape.
     * @throws IllegalArgumentException If the indexes are not those of a shape, or a coordinate would not be finite.
     */
    public OperationGroup moveShape(int layer, int shape, double dx, double dy)
    {
        return reshape(layer, shape, ShapeMoves.translate(shape(layer, shape), dx, dy));
    }

    /**
     * Returns the group that moves one point of a shape: the point of a point, a point of a polygon or a polyline in
     * the order of its coordinates, or a corner of a rectangle, {@code 0} its bottom-left corner and {@code 1} its
     * top-right corner, the other corner staying in place.
     *
     * @param layer The index of the object layer.
     * @param shape The index of the shape in the layer.
     * @param point The index of the point, from {@code 0}.
     * @param x The new horizontal position of the point, in meters.
     * @param y The new vertical position of the point, in meters, Y up.
     * @return The group: the test then the {@code replace} of the coordinates of the shape.
     * @throws IllegalArgumentException If the indexes are not those of a shape and of one of its points, a coordinate
     *             is not finite, or a rectangle would not have a positive size.
     */
    public OperationGroup movePoint(int layer, int shape, int point, double x, double y)
    {
        return reshape(layer, shape, ShapeMoves.movePoint(shape(layer, shape), point, x, y));
    }

    /**
     * Returns the group that adds a layer: a tile layer of the size of the level with its tileset, or an object layer.
     *
     * @param index The index of the new layer, in drawing order from the bottom, in {@code [0, count]}: {@code 0}
     *            below every layer, the count of the layers above them.
     * @param layer The layer (never {@code null}); a tile layer of the size of the level, of a name no layer has.
     * @return The group: the test of the name of the layer it goes below (or above, for the last place), then the
     *         {@code add} of the layer; for a level without {@code layers}, the test of the root then the
     *         {@code add} of the {@code layers} holding the layer.
     * @throws IllegalArgumentException If the index is outside {@code [0, count]}, the layer is {@code null}, has the
     *             name of another layer, or is a tile layer of another size than the level.
     */
    public OperationGroup addLayer(int index, LevelLayer layer)
    {
        final List<LevelLayer> layers = level.layers();
        final int count = layers.size();
        if (index < 0 || index > count)
        {
            throw new IllegalArgumentException(ERROR_LAYER + index);
        }
        if (layer == null)
        {
            throw new IllegalArgumentException("Layer must not be null");
        }
        checkName(layer.name(), -1);
        if (layer instanceof final TileLayer tiles
            && (tiles.width() != level.width() || tiles.height() != level.height()))
        {
            throw new IllegalArgumentException("Tile layer of another size than the level: " + layer.name());
        }
        final GroupBuilder builder = new GroupBuilder(root);
        final JsonArray written = LevelJson.writtenLayers(layer);
        final String list = GroupBuilder.below("", LevelJson.LAYERS);
        if (builder.find(list) == null)
        {
            builder.test("");
            builder.add(list, written);
        }
        else if (count == 0)
        {
            builder.test(list);
            builder.add(GroupBuilder.below(list, JsonPointer.END), written.get(0));
        }
        else
        {
            builder.test(GroupBuilder.below(layerPointer(Math.min(index, count - 1)), NAME));
            builder.add(GroupBuilder.below(list, index == count ? JsonPointer.END : Integer.toString(index)),
                        written.get(0));
        }
        return builder.build(ADD_LAYER);
    }

    /**
     * Returns the group that removes a layer. The {@code layers} of the level stay, empty after the last one.
     *
     * @param layer The index of the layer.
     * @return The group: the test of the layer, then its {@code remove}.
     * @throws IllegalArgumentException If the index is not that of a layer.
     */
    public OperationGroup removeLayer(int layer)
    {
        layer(layer, LevelLayer.class);
        final GroupBuilder builder = new GroupBuilder(root);
        builder.remove(layerPointer(layer));
        return builder.build(REMOVE_LAYER);
    }

    /**
     * Returns the group that moves a layer in the drawing order.
     *
     * @param from The index of the layer.
     * @param to The index the layer takes, the layers between shifted by one.
     * @return The group: the test of the layer, then its {@code move}.
     * @throws IllegalArgumentException If an index is not that of a layer.
     */
    public OperationGroup moveLayer(int from, int to)
    {
        layer(from, LevelLayer.class);
        layer(to, LevelLayer.class);
        final GroupBuilder builder = new GroupBuilder(root);
        builder.move(layerPointer(from), layerPointer(to));
        return builder.build(MOVE_LAYER);
    }

    /**
     * Returns the group that renames a layer.
     *
     * @param layer The index of the layer.
     * @param name The new name (never {@code null} or empty), which no other layer has.
     * @return The group: the test then the {@code replace} of the name.
     * @throws IllegalArgumentException If the index is not that of a layer, or the name is {@code null}, empty or the
     *             name of another layer.
     */
    public OperationGroup renameLayer(int layer, String name)
    {
        layer(layer, LevelLayer.class);
        if (name == null || name.isEmpty())
        {
            throw new IllegalArgumentException("Name must not be empty");
        }
        checkName(name, layer);
        final GroupBuilder builder = new GroupBuilder(root);
        builder.replace(GroupBuilder.below(layerPointer(layer), NAME), name);
        return builder.build(RENAME_LAYER);
    }

    /**
     * Returns a layer of a kind.
     *
     * @param <T> The kind of the layer.
     * @param index The index of the layer.
     * @param kind The kind of the layer.
     * @return The layer.
     * @throws IllegalArgumentException If the index is not that of a layer of the kind.
     */
    private <T extends LevelLayer> T layer(int index, Class<T> kind)
    {
        final List<LevelLayer> layers = level.layers();
        if (index < 0 || index >= layers.size())
        {
            throw new IllegalArgumentException(ERROR_LAYER + index);
        }
        final LevelLayer layer = layers.get(index);
        if (!kind.isInstance(layer))
        {
            throw new IllegalArgumentException(ERROR_KIND + index);
        }
        return kind.cast(layer);
    }

    /**
     * Returns the pointer of an object, checked.
     *
     * @param layer The index of the object layer.
     * @param object The index of the object.
     * @return The pointer.
     * @throws IllegalArgumentException If the indexes are not those of an object.
     */
    private String objectPointer(int layer, int object)
    {
        final List<LevelObject> objects = layer(layer, ObjectLayer.class).objects();
        if (object < 0 || object >= objects.size())
        {
            throw new IllegalArgumentException(ERROR_OBJECT + object + IN + layer);
        }
        return elementPointer(layer, LevelJson.OBJECTS, object);
    }

    /**
     * Returns a shape, checked.
     *
     * @param layer The index of the object layer.
     * @param shape The index of the shape.
     * @return The shape.
     * @throws IllegalArgumentException If the indexes are not those of a shape.
     */
    private LevelShape shape(int layer, int shape)
    {
        final List<LevelShape> shapes = layer(layer, ObjectLayer.class).shapes();
        if (shape < 0 || shape >= shapes.size())
        {
            throw new IllegalArgumentException(ERROR_SHAPE + shape + IN + layer);
        }
        return shapes.get(shape);
    }

    /**
     * Returns the group that replaces the coordinates of a shape.
     *
     * @param layer The index of the object layer.
     * @param shape The index of the shape.
     * @param moved The shape with its new coordinates.
     * @return The group: the test then the {@code replace} of the member of the coordinates.
     */
    private OperationGroup reshape(int layer, int shape, LevelShape moved)
    {
        final JsonObject written = LevelJson.writtenShapes(moved).get(0).asObject();
        final int member = written.size() - 1;
        final GroupBuilder builder = new GroupBuilder(root);
        builder.replace(GroupBuilder.below(elementPointer(layer, LevelJson.SHAPES, shape), written.getKey(member)),
                        written.getValue(member));
        return builder.build(MOVE_SHAPE);
    }

    /**
     * Checks that no other layer has a name.
     *
     * @param name The name.
     * @param except The index of the layer that may have it, {@code -1} for none.
     * @throws IllegalArgumentException If another layer has the name.
     */
    private void checkName(String name, int except)
    {
        final List<LevelLayer> layers = level.layers();
        final int count = layers.size();
        for (int i = 0; i < count; i++)
        {
            if (i != except && layers.get(i).name().equals(name))
            {
                throw new IllegalArgumentException(ERROR_NAME + name);
            }
        }
    }

    /**
     * A cell of a tile layer set by a gesture.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @param tile The index of the tile in the tileset of the layer, from {@code 0}, or {@code -1}
     *            ({@code TileMap.EMPTY}) to empty the cell.
     * @param orientation The orientation of the tile, a value of {@code TileOrientation}, {@code 0}
     *            ({@code TileOrientation.NONE}) for an empty cell.
     * @since 11.0.0
     */
    public record Cell(int tx, int ty, int tile, int orientation)
    {
    }
}
