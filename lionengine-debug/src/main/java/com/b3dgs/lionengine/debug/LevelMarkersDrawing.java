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
package com.b3dgs.lionengine.debug;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * Draws the markers of a level model, for a debug overlay (REQ-DEBUG-005, ADR-0431): the shapes, the entries, the
 * checkpoints and the exits of its object layers, each family switched on or off apart.
 *
 * <p>
 * The families are the bits of {@link #setFamilies(int)}:
 * </p>
 * <ul>
 * <li>{@link #AREAS}: the rectangles and the polygons of the shapes, outlined, and the points as a small square, in
 * {@link #getAreasColor()};</li>
 * <li>{@link #PATHS}: the polylines of the shapes, each point a small square, in {@link #getPathsColor()};</li>
 * <li>{@link #ENTRIES}: each entry as a cross at its position, in {@link #getEntriesColor()};</li>
 * <li>{@link #CHECKPOINTS}: the area of each checkpoint outlined, its restart point as a cross, in
 * {@link #getCheckpointsColor()};</li>
 * <li>{@link #EXITS}: the area of each exit outlined, in {@link #getExitsColor()};</li>
 * <li>{@link #NAMES}: the name of each marker drawn, at its top left corner, in its first point or at its position,
 * in {@link #getNamesColor()}: the name of a shape or an entry, the name and the order of a checkpoint
 * ({@code name #order}), the name and the target of an exit ({@code name > level:entry}).</li>
 * </ul>
 *
 * <p>
 * The coordinates of the level are meters from its origin, Y up, which the {@link ViewTransform} of a camera turns
 * into pixels of the logical frame; the origin of the level is the origin of the world, or the offset given at the
 * creation for a level placed elsewhere (ADR-0467). The lines and fills are entries
 * of the {@link Shapes} given, with its line width, layer and blend mode, and the names of the font, on the layer of
 * the shapes. The markers are read from the level when the drawing is created (a level is immutable)
 * and their texts built then, so a family off adds no command and reads nothing, every family off makes
 * {@link #draw(CommandBuffer, ViewTransform)} return at once, and drawing allocates nothing. Runtime thread only;
 * nothing is owned and nothing is closed.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelMarkersDrawing
{
    /** Family: the rectangles, the polygons and the points of the shapes. */
    public static final int AREAS = 1;
    /** Family: the polylines of the shapes. */
    public static final int PATHS = 2;
    /** Family: the entries. */
    public static final int ENTRIES = 4;
    /** Family: the checkpoints. */
    public static final int CHECKPOINTS = 8;
    /** Family: the exits. */
    public static final int EXITS = 16;
    /** Family: the names of the markers. */
    public static final int NAMES = 32;
    /** Every family. */
    public static final int ALL = AREAS | PATHS | ENTRIES | CHECKPOINTS | EXITS | NAMES;
    /** Default color of the areas: opaque green. */
    public static final int DEFAULT_AREAS = 0xFF40FF40;
    /** Default color of the paths: opaque yellow. */
    public static final int DEFAULT_PATHS = 0xFFFFFF40;
    /** Default color of the entries: opaque cyan. */
    public static final int DEFAULT_ENTRIES = 0xFF40FFFF;
    /** Default color of the checkpoints: opaque blue. */
    public static final int DEFAULT_CHECKPOINTS = 0xFF6080FF;
    /** Default color of the exits: opaque magenta. */
    public static final int DEFAULT_EXITS = 0xFFFF40FF;
    /** Default color of the names: opaque white. */
    public static final int DEFAULT_NAMES = 0xFFFFFFFF;
    /** Half of the size of the cross of a position, in pixels. */
    public static final float CROSS = 3.0F;

    /** Offset of a name from its marker, in pixels. */
    private static final float NAME_OFFSET = 2.0F;
    /** Size of the square of a point, in pixels. */
    private static final float POINT = 3.0F;
    /** Separator of the order of a checkpoint. */
    private static final String ORDER = " #";
    /** Separator of the target of an exit. */
    private static final String TARGET = " > ";
    /** Separator of the level and the entry of a target. */
    private static final String ENTRY = ":";
    /** Number of coordinates of a point. */
    private static final int PAIR = 2;

    /** The shapes of the level. */
    private final List<LevelShape> levelShapes = new ArrayList<>();
    /** The entries of the level. */
    private final List<LevelEntry> levelEntries = new ArrayList<>();
    /** The checkpoints of the level. */
    private final List<LevelCheckpoint> levelCheckpoints = new ArrayList<>();
    /** The exits of the level. */
    private final List<LevelExit> levelExits = new ArrayList<>();
    /** The labels of the checkpoints. */
    private final List<String> checkpointLabels = new ArrayList<>();
    /** The labels of the exits. */
    private final List<String> exitLabels = new ArrayList<>();
    /** The horizontal position of the origin of the level in the world, in meters. */
    private final double offsetX;
    /** The vertical position of the origin of the level in the world, in meters. */
    private final double offsetY;
    /** The shapes that draw. */
    private final Shapes shapes;
    /** The font of the names. */
    private final BitmapFont font;
    /** The style of the names. */
    private final TextStyle style = new TextStyle();
    /** The families drawn. */
    private int families = ALL;
    /** Color of the areas. */
    private int areasColor = DEFAULT_AREAS;
    /** Color of the paths. */
    private int pathsColor = DEFAULT_PATHS;
    /** Color of the entries. */
    private int entriesColor = DEFAULT_ENTRIES;
    /** Color of the checkpoints. */
    private int checkpointsColor = DEFAULT_CHECKPOINTS;
    /** Color of the exits. */
    private int exitsColor = DEFAULT_EXITS;
    /** Color of the names. */
    private int namesColor = DEFAULT_NAMES;

    /**
     * Creates the drawing of a level whose origin is the origin of the world.
     *
     * @param level The level (never {@code null}); its object layers are read now.
     * @param shapes The shapes that draw the lines and fills, with their width, layer and blend mode (never
     *            {@code null}).
     * @param font The font of the names, at scale {@code 1} (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public LevelMarkersDrawing(Level level, Shapes shapes, BitmapFont font)
    {
        this(level, 0.0, 0.0, shapes, font);
    }

    /**
     * Creates the drawing of a level placed in the world.
     *
     * @param level The level (never {@code null}); its object layers are read now.
     * @param offsetX The horizontal position of its origin in the world, in meters (finite).
     * @param offsetY The vertical position of its origin in the world, in meters, Y up (finite).
     * @param shapes The shapes that draw the lines and fills, with their width, layer and blend mode (never
     *            {@code null}).
     * @param font The font of the names, at scale {@code 1} (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or an offset not finite.
     */
    public LevelMarkersDrawing(Level level, double offsetX, double offsetY, Shapes shapes, BitmapFont font)
    {
        CollisionBoxes.checkNotNull(level, "Level");
        CollisionBoxes.checkNotNull(shapes, "Shapes");
        CollisionBoxes.checkNotNull(font, "Font");
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY))
        {
            throw new IllegalArgumentException("Offset not finite: " + offsetX + ", " + offsetY);
        }
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.shapes = shapes;
        this.font = font;
        for (final ObjectLayer layer : level.getObjectLayers())
        {
            add(layer);
        }
    }

    /**
     * Sets the families drawn.
     *
     * @param mask The families, the bits {@link #AREAS}, {@link #PATHS}, {@link #ENTRIES}, {@link #CHECKPOINTS},
     *            {@link #EXITS} and {@link #NAMES}; {@code 0} for none. All of them by default.
     * @throws IllegalArgumentException If the mask has another bit.
     */
    public void setFamilies(int mask)
    {
        if ((mask & ~ALL) != 0)
        {
            throw new IllegalArgumentException("Families are not a mask of the families of the drawing: " + mask);
        }
        families = mask;
    }

    /**
     * Returns the families drawn.
     *
     * @return The mask of the families.
     */
    public int getFamilies()
    {
        return families;
    }

    /**
     * Sets the colors of the families.
     *
     * @param areas The color of the areas, packed {@code 0xAARRGGBB}.
     * @param paths The color of the paths, packed {@code 0xAARRGGBB}.
     * @param entries The color of the entries, packed {@code 0xAARRGGBB}.
     * @param checkpoints The color of the checkpoints, packed {@code 0xAARRGGBB}.
     * @param exits The color of the exits, packed {@code 0xAARRGGBB}.
     * @param names The color of the names, packed {@code 0xAARRGGBB}.
     */
    public void setColors(int areas, int paths, int entries, int checkpoints, int exits, int names)
    {
        areasColor = areas;
        pathsColor = paths;
        entriesColor = entries;
        checkpointsColor = checkpoints;
        exitsColor = exits;
        namesColor = names;
    }

    /**
     * Returns the color of the areas.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_AREAS} by default.
     */
    public int getAreasColor()
    {
        return areasColor;
    }

    /**
     * Returns the color of the paths.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_PATHS} by default.
     */
    public int getPathsColor()
    {
        return pathsColor;
    }

    /**
     * Returns the color of the entries.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_ENTRIES} by default.
     */
    public int getEntriesColor()
    {
        return entriesColor;
    }

    /**
     * Returns the color of the checkpoints.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_CHECKPOINTS} by default.
     */
    public int getCheckpointsColor()
    {
        return checkpointsColor;
    }

    /**
     * Returns the color of the exits.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_EXITS} by default.
     */
    public int getExitsColor()
    {
        return exitsColor;
    }

    /**
     * Returns the color of the names.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_NAMES} by default.
     */
    public int getNamesColor()
    {
        return namesColor;
    }

    /**
     * Draws the families switched on.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param view The view of the camera, from meters to pixels of the logical frame (never {@code null}).
     * @return The number of entries added to the buffer; {@code 0}, with nothing read, for every family off.
     * @throws IllegalArgumentException If an argument is {@code null}; nothing is drawn then.
     * @throws IllegalStateException If the shapes are closed, or the image of the font is released.
     */
    public int draw(CommandBuffer commands, ViewTransform view)
    {
        CollisionBoxes.checkNotNull(commands, "Commands");
        CollisionBoxes.checkNotNull(view, "View");
        final int before = commands.size();
        if (families != 0)
        {
            style.tint(namesColor).layer(shapes.getLayer());
            drawShapes(commands, view);
            drawEntries(commands, view);
            drawCheckpoints(commands, view);
            drawExits(commands, view);
        }
        return commands.size() - before;
    }

    /**
     * Returns the horizontal position of a coordinate of the level on the frame.
     *
     * @param view The view.
     * @param x The coordinate, in meters from the origin of the level.
     * @return The position, in pixels.
     */
    private double screenX(ViewTransform view, double x)
    {
        return view.toScreenX(offsetX + x);
    }

    /**
     * Returns the vertical position of a coordinate of the level on the frame.
     *
     * @param view The view.
     * @param y The coordinate, in meters from the origin of the level, Y up.
     * @return The position, in pixels, Y down.
     */
    private double screenY(ViewTransform view, double y)
    {
        return view.toScreenY(offsetY + y);
    }

    /**
     * Adds the markers of an object layer.
     *
     * @param layer The layer.
     */
    private void add(ObjectLayer layer)
    {
        levelShapes.addAll(layer.shapes());
        levelEntries.addAll(layer.entries());
        for (final LevelCheckpoint checkpoint : layer.checkpoints())
        {
            levelCheckpoints.add(checkpoint);
            checkpointLabels.add(checkpoint.name() + ORDER + checkpoint.order());
        }
        for (final LevelExit exit : layer.exits())
        {
            levelExits.add(exit);
            exitLabels.add(exit.name() + TARGET + exit.level() + ENTRY + exit.entry());
        }
    }

    /**
     * Draws the shapes of the families {@link #AREAS} and {@link #PATHS}.
     *
     * @param commands The command buffer.
     * @param view The view.
     */
    private void drawShapes(CommandBuffer commands, ViewTransform view)
    {
        for (int i = 0; i < levelShapes.size(); i++)
        {
            final LevelShape shape = levelShapes.get(i);
            final boolean path = shape.kind() == LevelShape.Kind.POLYLINE;
            if ((families & (path ? PATHS : AREAS)) != 0)
            {
                shapes.color(path ? pathsColor : areasColor);
                drawShape(commands, view, shape);
                name(commands, shape.name(), screenX(view, place(shape, 0)), screenY(view, place(shape, 1)));
            }
        }
    }

    /**
     * Returns a coordinate of the place a shape is named at: its first point, the top left corner of a rectangle.
     *
     * @param shape The shape.
     * @param index The index of the coordinate: {@code 0} for the horizontal one, {@code 1} for the vertical one.
     * @return The coordinate, in meters.
     */
    private static double place(LevelShape shape, int index)
    {
        final List<Double> coordinates = shape.coordinates();
        double value = coordinates.get(index).doubleValue();
        if (shape.kind() == LevelShape.Kind.RECTANGLE && index == 1)
        {
            value += coordinates.get(PAIR + 1).doubleValue();
        }
        return value;
    }

    /**
     * Draws a shape by its kind.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param shape The shape.
     */
    private void drawShape(CommandBuffer commands, ViewTransform view, LevelShape shape)
    {
        final List<Double> coordinates = shape.coordinates();
        switch (shape.kind())
        {
            case POINT:
                square(commands, view, shape.getX(0), shape.getY(0));
                break;
            case RECTANGLE:
                outline(commands, view, coordinates);
                break;
            case POLYGON:
                polyline(commands, view, coordinates, true);
                break;
            default:
                polyline(commands, view, coordinates, false);
                break;
        }
    }

    /**
     * Draws a polygon or a polyline: a line between consecutive points, with a square on each point of a polyline.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param coordinates The coordinates of the points, in meters.
     * @param closed {@code true} for a polygon, closed with a last line.
     */
    private void polyline(CommandBuffer commands, ViewTransform view, List<Double> coordinates, boolean closed)
    {
        final int size = coordinates.size();
        for (int i = 0; i < size; i += PAIR)
        {
            final int next = i + PAIR < size ? i + PAIR : 0;
            final double x = coordinates.get(i).doubleValue();
            final double y = coordinates.get(i + 1).doubleValue();
            if (closed || next != 0)
            {
                shapes.line(commands,
                            (float) screenX(view, x),
                            (float) screenY(view, y),
                            (float) screenX(view, coordinates.get(next).doubleValue()),
                            (float) screenY(view, coordinates.get(next + 1).doubleValue()));
            }
            if (!closed)
            {
                square(commands, view, x, y);
            }
        }
    }

    /**
     * Draws the outline of a rectangle.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param x The left, in meters.
     * @param y The bottom, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     */
    private void outline(CommandBuffer commands, ViewTransform view, double x, double y, double width, double height)
    {
        final float left = (float) screenX(view, x);
        final float top = (float) screenY(view, y + height);
        shapes.rectangle(commands, left, top, (float) (screenX(view, x + width) - left),
                         (float) (screenY(view, y) - top));
    }

    /**
     * Draws the outline of a rectangle shape.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param coordinates The coordinates of the rectangle: its position, then its size, in meters.
     */
    private void outline(CommandBuffer commands, ViewTransform view, List<Double> coordinates)
    {
        outline(commands,
                view,
                coordinates.get(0).doubleValue(),
                coordinates.get(1).doubleValue(),
                coordinates.get(PAIR).doubleValue(),
                coordinates.get(PAIR + 1).doubleValue());
    }

    /**
     * Draws a small square centered on a position.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     */
    private void square(CommandBuffer commands, ViewTransform view, double x, double y)
    {
        final double half = (double) POINT / PAIR;
        final float left = (float) (screenX(view, x) - half);
        final float top = (float) (screenY(view, y) - half);
        shapes.fillRectangle(commands, left, top, POINT, POINT);
    }

    /**
     * Draws a cross centered on a position.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     */
    private void cross(CommandBuffer commands, ViewTransform view, double x, double y)
    {
        final double screenX = screenX(view, x);
        final double screenY = screenY(view, y);
        final float left = (float) (screenX - CROSS);
        final float right = (float) (screenX + CROSS);
        final float top = (float) (screenY - CROSS);
        final float bottom = (float) (screenY + CROSS);
        shapes.line(commands, left, (float) screenY, right, (float) screenY);
        shapes.line(commands, (float) screenX, top, (float) screenX, bottom);
    }

    /**
     * Draws the entries.
     *
     * @param commands The command buffer.
     * @param view The view.
     */
    private void drawEntries(CommandBuffer commands, ViewTransform view)
    {
        if ((families & ENTRIES) != 0)
        {
            shapes.color(entriesColor);
            for (int i = 0; i < levelEntries.size(); i++)
            {
                final LevelEntry entry = levelEntries.get(i);
                cross(commands, view, entry.x(), entry.y());
                name(commands, entry.name(), screenX(view, entry.x()), screenY(view, entry.y()));
            }
        }
    }

    /**
     * Draws the checkpoints: their area, their restart point and their name with their order.
     *
     * @param commands The command buffer.
     * @param view The view.
     */
    private void drawCheckpoints(CommandBuffer commands, ViewTransform view)
    {
        if ((families & CHECKPOINTS) != 0)
        {
            shapes.color(checkpointsColor);
            for (int i = 0; i < levelCheckpoints.size(); i++)
            {
                final LevelCheckpoint checkpoint = levelCheckpoints.get(i);
                final LevelArea area = checkpoint.area();
                outline(commands, view, area.x(), area.y(), area.width(), area.height());
                cross(commands, view, checkpoint.restartX(), checkpoint.restartY());
                name(commands,
                     checkpointLabels.get(i),
                     screenX(view, area.x()),
                     screenY(view, area.y() + area.height()));
            }
        }
    }

    /**
     * Draws the exits: their area and their name with their target.
     *
     * @param commands The command buffer.
     * @param view The view.
     */
    private void drawExits(CommandBuffer commands, ViewTransform view)
    {
        if ((families & EXITS) != 0)
        {
            shapes.color(exitsColor);
            for (int i = 0; i < levelExits.size(); i++)
            {
                final LevelArea area = levelExits.get(i).area();
                outline(commands, view, area.x(), area.y(), area.width(), area.height());
                name(commands, exitLabels.get(i), screenX(view, area.x()), screenY(view, area.y() + area.height()));
            }
        }
    }

    /**
     * Draws the name of a marker beside it, when the names are on.
     *
     * @param commands The command buffer.
     * @param text The text.
     * @param x The left of the marker, in pixels.
     * @param y The top of the marker, in pixels.
     */
    private void name(CommandBuffer commands, String text, double x, double y)
    {
        if ((families & NAMES) != 0)
        {
            font.draw(commands, text, x + NAME_OFFSET, y + NAME_OFFSET, style);
        }
    }
}
