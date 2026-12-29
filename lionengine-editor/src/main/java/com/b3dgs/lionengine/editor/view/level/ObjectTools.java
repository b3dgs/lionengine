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
package com.b3dgs.lionengine.editor.view.level;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * The object and shape tools of the level tab (level-format.md, "Level tab", ADR-0391): a gesture of
 * the left button on the objects and the shapes of the object layers, each one group of the level document applied
 * through the workspace, and the selection of the tab.
 *
 * <p>
 * {@link LevelTool#SELECT} selects the object or the shape under the pointer ({@link LevelHits}), nothing on an empty
 * place; a drag moves it, or the point of the selected shape pressed, one group at the release.
 * {@link LevelTool#PLACE} places the selected definition at the pointer in the selected object layer, then selects it.
 * {@link LevelTool#POINT} adds a point at the pointer; {@link LevelTool#RECTANGLE} the rectangle of a drag;
 * {@link LevelTool#POLYGON} and {@link LevelTool#POLYLINE} a point at each click, the shape added by a double click
 * once it has enough points (three, two). A new shape is named by a question, a cancel adding nothing, then selected.
 * {@link #remove()} removes the selection. Positions snap to half a tile unless the gesture is free (the modifier of
 * the system held): an object to its position, a point to its place, a shape moved by its translation. Positions in
 * meters from the origin of the level, Y up. Thread: the thread of the view.
 * </p>
 *
 * @since 11.0.0
 */
public final class ObjectTools implements LevelGesture
{
    /** The question of the name of a new shape. */
    public static final String SHAPE_NAME = "Name of the shape";
    /** The fewest points of a polygon. */
    private static final int POLYGON_POINTS = 3;
    /** The fewest points of a polyline. */
    private static final int POLYLINE_POINTS = 2;

    /** The view of the level. */
    private final LevelPreview preview;
    /** The questions of the names. */
    private final LevelPrompt dialogs;
    /** Gives the selected definition, {@code null} if none. */
    private final Supplier<LevelObject> definition;
    /** Applies the group of a gesture, {@code true} if the document took it. */
    private final Predicate<LevelEdit> post;
    /** Told when the selection changes. */
    private final Runnable selected;
    /** The points of the shape in progress, {@code x} then {@code y} of each, in meters. */
    private final List<Double> pending = new ArrayList<>();
    /** The selection, {@code null} if none. */
    private LevelItem selection;
    /** The tool of the gesture or of the shape in progress, {@code null} if none. */
    private LevelTool tool;
    /** The index of the layer of the gesture. */
    private int layer;
    /** The point of the selected shape moved, {@link LevelHits#NO_POINT} for the whole item. */
    private int point = LevelHits.NO_POINT;
    /** The horizontal position of the press, in meters. */
    private double startX;
    /** The vertical position of the press, in meters. */
    private double startY;
    /** The horizontal position of the pointer, in meters. */
    private double pointerX;
    /** The vertical position of the pointer, in meters. */
    private double pointerY;
    /** {@code true} while the pointer moves freely, without snapping. */
    private boolean free;

    /**
     * Creates the tools.
     *
     * @param preview The view of the level (never {@code null}).
     * @param dialogs The questions of the names of the shapes (never {@code null}).
     * @param definition Gives the selected definition, its file or its id (never {@code null}).
     * @param post Applies the group of a gesture through the workspace, {@code true} if the document took it (never
     *            {@code null}).
     * @param selected Told when the selection changes (never {@code null}).
     */
    ObjectTools(LevelPreview preview,
                LevelPrompt dialogs,
                Supplier<LevelObject> definition,
                Predicate<LevelEdit> post,
                Runnable selected)
    {
        super();

        this.preview = preview;
        this.dialogs = dialogs;
        this.definition = definition;
        this.post = post;
        this.selected = selected;
    }

    @Override
    public boolean press(LevelPress press)
    {
        final LevelTool pressed = press.tool();
        if (pressed != tool || press.layer() != layer)
        {
            pending.clear();
        }
        tool = null;
        point(press);
        final boolean done;
        if (pressed == LevelTool.SELECT)
        {
            done = select(press.x(), press.y(), press.tolerance());
        }
        else if (pressed == LevelTool.PLACE)
        {
            done = place(press.layer());
        }
        else if (pressed.getShape() != null && getObjects(press.layer()) != null)
        {
            done = shape(pressed, press.layer(), press.clicks());
        }
        else
        {
            done = false;
        }
        return done;
    }

    /**
     * Follows the pointer: the position of the gesture in progress, and the last point of the shape in progress.
     *
     * @param press The pointer; free, its position does not snap to half a tile.
     */
    @Override
    public void point(LevelPress press)
    {
        pointerX = press.x();
        pointerY = press.y();
        free = press.free();
    }

    /**
     * Ends the gesture at a position: a move, or a rectangle, applied as one group.
     *
     * @param press The pointer.
     * @return {@code true} if a group was applied.
     */
    @Override
    public boolean release(LevelPress press)
    {
        point(press);
        boolean applied = false;
        if (tool == LevelTool.SELECT)
        {
            final LevelEdit edit = getMove();
            tool = null;
            applied = edit != null && post.test(edit);
        }
        else if (tool == LevelTool.RECTANGLE)
        {
            final LevelShape rectangle = toRectangle();
            tool = null;
            applied = rectangle != null && add(LevelShape.Kind.RECTANGLE, rectangle.coordinates());
        }
        return applied;
    }

    /**
     * Removes the selected object or shape, one group; the selection then empty.
     *
     * @return {@code true} if it was removed.
     */
    public boolean remove()
    {
        final LevelItem removed = selection;
        final boolean done = removed != null
                             && post.test(edits -> removed.shape()
                                                   ? edits.removeShape(removed.layer(), removed.index())
                                                   : edits.removeObject(removed.layer(), removed.index()));
        if (done)
        {
            select(null);
        }
        return done;
    }

    /**
     * Drops the gesture and the shape in progress.
     */
    @Override
    public void cancel()
    {
        tool = null;
        point = LevelHits.NO_POINT;
        pending.clear();
    }

    /**
     * Follows the level shown: the gesture dropped, the selection kept while the level holds it.
     */
    @Override
    public void update()
    {
        cancel();
        if (selection != null && !selection.isIn(preview.getLevel()))
        {
            select(null);
        }
    }

    /**
     * Selects an object or a shape.
     *
     * @param item The item, {@code null} for none.
     */
    public void select(LevelItem item)
    {
        selection = item;
        selected.run();
    }

    /**
     * Returns the selection.
     *
     * @return The selected object or shape, {@code null} if none.
     */
    public LevelItem getSelection()
    {
        return selection;
    }

    /**
     * Tells whether a gesture is in progress.
     *
     * @return {@code true} from the press of a move or a rectangle to its release, or while a polygon or a polyline
     *         has points.
     */
    @Override
    public boolean isActive()
    {
        return tool != null;
    }

    /**
     * Returns the position of the selected object moved by the gesture in progress.
     *
     * @return The position {@code x}, {@code y} in meters, {@code null} without a move of an object.
     */
    public double[] getMovedObject()
    {
        final LevelObject object = isMoving() ? selection.getObject(preview.getLevel()) : null;
        double[] moved = null;
        if (object != null)
        {
            moved = new double[]
            {
                snapX(object.x() + pointerX - startX), snapY(object.y() + pointerY - startY)
            };
        }
        return moved;
    }

    /**
     * Returns the shape of the gesture in progress: the selected shape moved or one of its points, the rectangle
     * dragged, or the points of a polygon or a polyline to the pointer.
     *
     * @return The shape as it would be, {@code null} if none or not valid.
     */
    public LevelShape getPendingShape()
    {
        LevelShape shape = null;
        if (tool == LevelTool.SELECT)
        {
            shape = getMovedShape();
        }
        else if (tool == LevelTool.RECTANGLE)
        {
            shape = toRectangle();
        }
        else if (tool != null && !pending.isEmpty())
        {
            final List<Double> points = new ArrayList<>(pending);
            points.add(Double.valueOf(snapX(pointerX)));
            points.add(Double.valueOf(snapY(pointerY)));
            shape = new LevelShape(tool.name(), LevelShape.Kind.POLYLINE, points);
        }
        return shape;
    }

    /**
     * Selects the item under a position, and starts its move.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param tolerance The distance a point may be from a shape, in meters.
     * @return {@code true} if an item is selected.
     */
    private boolean select(double x, double y, double tolerance)
    {
        final Level level = preview.getLevel();
        final LevelShape shape = selection == null ? null : selection.getShape(level);
        point = LevelHits.NO_POINT;
        if (shape != null && preview.isLayerVisible(selection.getLayer(level).name()))
        {
            point = LevelHits.findPoint(shape, x, y, tolerance);
        }
        if (point == LevelHits.NO_POINT)
        {
            select(LevelHits.find(level, preview::isLayerVisible, x, y, tolerance));
        }
        if (selection != null)
        {
            tool = LevelTool.SELECT;
            layer = selection.layer();
            startX = x;
            startY = y;
        }
        return selection != null;
    }

    /**
     * Places the selected definition at the pointer, then selects it.
     *
     * @param objectLayer The index of the selected layer.
     * @return {@code true} if the object was placed.
     */
    private boolean place(int objectLayer)
    {
        final LevelObject chosen = definition.get();
        final ObjectLayer objects = getObjects(objectLayer);
        boolean placed = false;
        if (chosen != null && objects != null)
        {
            final double x = snapX(pointerX);
            final double y = snapY(pointerY);
            final int index = objects.objects().size();
            placed = post.test(edits -> edits.addObject(objectLayer,
                                                        new LevelObject(chosen.file(), chosen.id(), null, x, y, null)));
            if (placed)
            {
                select(new LevelItem(objectLayer, false, index));
            }
        }
        return placed;
    }

    /**
     * Runs a press of a shape tool on an object layer.
     *
     * @param pressed The shape tool.
     * @param objectLayer The index of the object layer.
     * @param clicks The number of clicks of the press.
     * @return {@code true} if a gesture started, a point was added or a shape was added.
     */
    private boolean shape(LevelTool pressed, int objectLayer, int clicks)
    {
        final LevelShape.Kind kind = pressed.getShape();
        layer = objectLayer;
        boolean done = true;
        if (kind == LevelShape.Kind.POINT)
        {
            done = add(kind, List.of(Double.valueOf(snapX(pointerX)), Double.valueOf(snapY(pointerY))));
        }
        else if (kind == LevelShape.Kind.RECTANGLE)
        {
            tool = pressed;
            startX = pointerX;
            startY = pointerY;
        }
        else if (clicks > 1)
        {
            final List<Double> points = List.copyOf(pending);
            pending.clear();
            final int fewest = kind == LevelShape.Kind.POLYGON ? POLYGON_POINTS : POLYLINE_POINTS;
            done = points.size() >= 2 * fewest && add(kind, points);
        }
        else
        {
            tool = pressed;
            pending.add(Double.valueOf(snapX(pointerX)));
            pending.add(Double.valueOf(snapY(pointerY)));
        }
        return done;
    }

    /**
     * Asks the name of a new shape, then adds it to the layer of the gesture and selects it.
     *
     * @param kind The kind of the shape.
     * @param coordinates Its coordinates, in meters.
     * @return {@code true} if the shape was added.
     */
    private boolean add(LevelShape.Kind kind, List<Double> coordinates)
    {
        final ObjectLayer objects = getObjects(layer);
        final String offered = objects == null
                               ? null
                               : kind.name().toLowerCase(Locale.ROOT) + " " + (objects.shapes().size() + 1);
        final String name = offered == null ? null : dialogs.askText(SHAPE_NAME, offered);
        final int added = layer;
        tool = null;
        final boolean done = name != null
                             && post.test(edits -> edits.addShape(added, new LevelShape(name, kind, coordinates)));
        if (done)
        {
            selectLast(added);
        }
        return done;
    }

    /**
     * Selects the last shape of an object layer.
     *
     * @param objectLayer The index of the layer.
     */
    private void selectLast(int objectLayer)
    {
        final ObjectLayer objects = getObjects(objectLayer);
        if (objects != null && !objects.shapes().isEmpty())
        {
            select(new LevelItem(objectLayer, true, objects.shapes().size() - 1));
        }
    }

    /**
     * Returns the edit of the move in progress.
     *
     * @return The edit moving the selected object, the selected shape or its point; {@code null} if nothing moves.
     */
    private LevelEdit getMove()
    {
        final LevelItem moved = selection;
        final Level level = preview.getLevel();
        LevelEdit edit = null;
        final double[] object = getMovedObject();
        final LevelShape shape = getMovedShape();
        if (object != null && hasMoved(moved.getObject(level), object))
        {
            edit = edits -> edits.moveObject(moved.layer(), moved.index(), object[0], object[1]);
        }
        else if (shape != null && !shape.equals(moved.getShape(level)))
        {
            final int index = point;
            final double x = snapX(pointerX);
            final double y = snapY(pointerY);
            final double dx = snapDx(pointerX - startX);
            final double dy = snapDy(pointerY - startY);
            edit = edits -> index == LevelHits.NO_POINT
                            ? edits.moveShape(moved.layer(), moved.index(), dx, dy)
                            : edits.movePoint(moved.layer(), moved.index(), index, x, y);
        }
        return edit;
    }

    /**
     * Returns the selected shape as the move in progress would leave it.
     *
     * @return The shape moved, {@code null} without a move of a shape or for a rectangle without size.
     */
    private LevelShape getMovedShape()
    {
        final LevelShape shape = isMoving() ? selection.getShape(preview.getLevel()) : null;
        LevelShape moved = null;
        if (shape != null)
        {
            final double[] points = LevelHits.getPoints(shape);
            if (point == LevelHits.NO_POINT)
            {
                final double dx = snapDx(pointerX - startX);
                final double dy = snapDy(pointerY - startY);
                for (int i = 0; i < points.length; i += 2)
                {
                    points[i] += dx;
                    points[i + 1] += dy;
                }
            }
            else
            {
                points[2 * point] = snapX(pointerX);
                points[2 * point + 1] = snapY(pointerY);
            }
            moved = toShape(shape, points);
        }
        return moved;
    }

    /**
     * Returns the rectangle from the press to the pointer.
     *
     * @return The rectangle, named after its kind; {@code null} if it has no size.
     */
    private LevelShape toRectangle()
    {
        final double x0 = snapX(startX);
        final double y0 = snapY(startY);
        final double x1 = snapX(pointerX);
        final double y1 = snapY(pointerY);
        final double width = Math.abs(x1 - x0);
        final double height = Math.abs(y1 - y0);
        LevelShape rectangle = null;
        if (width > 0.0 && height > 0.0)
        {
            rectangle = new LevelShape(LevelShape.Kind.RECTANGLE.name(),
                                       LevelShape.Kind.RECTANGLE,
                                       List.of(Double.valueOf(Math.min(x0, x1)),
                                               Double.valueOf(Math.min(y0, y1)),
                                               Double.valueOf(width),
                                               Double.valueOf(height)));
        }
        return rectangle;
    }

    /**
     * Tells whether the move of a selected item is in progress.
     *
     * @return {@code true} from the press of the select tool on an item to its release.
     */
    private boolean isMoving()
    {
        return tool == LevelTool.SELECT && selection != null;
    }

    /**
     * Returns an object layer of the level shown.
     *
     * @param index The index of the layer.
     * @return The layer, {@code null} if it is not an object layer.
     */
    private ObjectLayer getObjects(int index)
    {
        final Level level = preview.getLevel();
        ObjectLayer found = null;
        if (level != null && index >= 0 && index < level.layers().size()
            && level.layers().get(index) instanceof final ObjectLayer objects)
        {
            found = objects;
        }
        return found;
    }

    /**
     * Returns a horizontal position snapped to the grid of the level shown, unless the pointer moves freely.
     *
     * @param meters The horizontal position, in meters.
     * @return The horizontal position snapped, in meters.
     */
    private double snapX(double meters)
    {
        final Level level = preview.getLevel();
        return free || level == null ? meters : new CellSnap(level).toX(meters);
    }

    /**
     * Returns a vertical position snapped to the grid of the level shown, unless the pointer moves freely.
     *
     * @param meters The vertical position, in meters.
     * @return The vertical position snapped, in meters.
     */
    private double snapY(double meters)
    {
        final Level level = preview.getLevel();
        return free || level == null ? meters : new CellSnap(level).toY(meters);
    }

    /**
     * Returns a horizontal distance snapped to the grid of the level shown, unless the pointer moves freely.
     *
     * @param meters The horizontal distance, in meters.
     * @return The horizontal distance snapped, in meters.
     */
    private double snapDx(double meters)
    {
        final Level level = preview.getLevel();
        return free || level == null ? meters : new CellSnap(level).toDistanceX(meters);
    }

    /**
     * Returns a vertical distance snapped to the grid of the level shown, unless the pointer moves freely.
     *
     * @param meters The vertical distance, in meters.
     * @return The vertical distance snapped, in meters.
     */
    private double snapDy(double meters)
    {
        final Level level = preview.getLevel();
        return free || level == null ? meters : new CellSnap(level).toDistanceY(meters);
    }

    /**
     * Tells whether an object has moved.
     *
     * @param object The object, {@code null} if gone.
     * @param position Its new position.
     * @return {@code true} if the object is there and its position changed.
     */
    private static boolean hasMoved(LevelObject object, double[] position)
    {
        return object != null
               && (Double.compare(object.x(), position[0]) != 0 || Double.compare(object.y(), position[1]) != 0);
    }

    /**
     * Returns a shape with new points.
     *
     * @param shape The shape.
     * @param points Its points ({@link LevelHits#getPoints(LevelShape)}).
     * @return The shape of the points, of the same name and kind, a rectangle from its two corners; {@code null} for
     *         a rectangle without size.
     */
    private static LevelShape toShape(LevelShape shape, double[] points)
    {
        final List<Double> coordinates = new ArrayList<>(points.length);
        LevelShape moved = null;
        if (shape.kind() == LevelShape.Kind.RECTANGLE)
        {
            final double width = points[2] - points[0];
            final double height = points[2 + 1] - points[1];
            if (width > 0.0 && height > 0.0)
            {
                moved = new LevelShape(shape.name(),
                                       shape.kind(),
                                       List.of(Double.valueOf(points[0]),
                                               Double.valueOf(points[1]),
                                               Double.valueOf(width),
                                               Double.valueOf(height)));
            }
        }
        else
        {
            for (final double value : points)
            {
                coordinates.add(Double.valueOf(value));
            }
            moved = new LevelShape(shape.name(), shape.kind(), coordinates);
        }
        return moved;
    }
}
