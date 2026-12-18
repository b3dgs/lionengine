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

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Draws what the collision sees of a tile map, for a debug overlay (REQ-DEBUG-005, ADR-0431): the solid sides of the
 * cells, their floors and the marks of their cells, each family switched on or off apart.
 *
 * <p>
 * Only the cells in view are read, with one cell of margin, through the queries of the map ({@link TileMap#query},
 * {@link TileMap#queryPlatforms}, {@link TileMap#querySlopes}, {@link TileMap#querySides}) and the mark query given,
 * so the map may come from code, Tiled, LDtk or a level file. The families are the bits of {@link #setFamilies(int)}:
 * </p>
 * <ul>
 * <li>{@link #SIDES}: a line on each solid side of a cell, after its orientation: the four sides of a solid cell, the
 * top of a one-way cell, each side of a sided cell, in {@link #getSidesColor()};</li>
 * <li>{@link #FLOORS}: the surface of each slope cell clipped to its cell, as the collision reads it, without the part
 * that has no floor, in {@link #getFloorsColor()}, and the top of each one-way cell in
 * {@link #getPlatformsColor()};</li>
 * <li>{@link #MARKS}: each cell with marks filled with the translucent color of its lowest mark
 * ({@link #setMarkColor(int, int)}); a cell of several marks has a second square, inset at the center of the cell, in
 * the color of its highest mark;</li>
 * <li>{@link #NAMES}: with {@link #MARKS}, the name of the lowest mark, and of the highest when different, at the top
 * left of the cell, in {@link #getNamesColor()} ({@link #setMarkNames(String[])}).</li>
 * </ul>
 *
 * <p>
 * The meters of the map become pixels of the logical frame through the {@link ViewTransform} of a camera. The lines,
 * fills and texts are entries of the {@link Shapes} given, with its line width, layer and blend mode, and of the font,
 * put on the layer of the shapes while drawing. A family off adds no command and reads nothing; every family off makes
 * {@link #draw(CommandBuffer, ViewTransform, int, int)} return at once. The buffers of the queries grow once, when a
 * view holds more cells than they do; drawing allocates nothing in steady state. Runtime thread only; nothing is owned
 * and nothing is closed.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileCollisionDrawing
{
    /** Family: the solid sides of the cells. */
    public static final int SIDES = 1;
    /** Family: the floors of the slopes and the tops of the one-way cells. */
    public static final int FLOORS = 2;
    /** Family: the cells with marks. */
    public static final int MARKS = 4;
    /** Family: the names of the marks. */
    public static final int NAMES = 8;
    /** Every family. */
    public static final int ALL = SIDES | FLOORS | MARKS | NAMES;
    /** Default color of the sides: opaque red. */
    public static final int DEFAULT_SIDES = 0xFFFF3030;
    /** Default color of the floors of the slopes: opaque cyan. */
    public static final int DEFAULT_FLOORS = 0xFF00FFFF;
    /** Default color of the tops of the one-way cells: opaque orange. */
    public static final int DEFAULT_PLATFORMS = 0xFFFFA000;
    /** Default color of the names: opaque white. */
    public static final int DEFAULT_NAMES = 0xFFFFFFFF;
    /** Alpha of the default color of a mark, translucent. */
    public static final int DEFAULT_MARK_ALPHA = 0x70;
    /** Number of marks of a cell: the bits of an {@code int}. */
    public static final int MARK_COUNT = Integer.SIZE;

    /** Cells the buffers hold before they grow. */
    private static final int INITIAL_CELLS = 512;
    /** Margin of the view, in cells. */
    private static final int MARGIN = 1;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Quarter of a size. */
    private static final double QUARTER = 0.25;
    /** Most cuts of a slope line: its two ends and the two places where it meets the top and the bottom. */
    private static final int MAX_CUTS = 4;
    /** Offset of the name of a mark from the corner of its cell, in pixels. */
    private static final int NAME_OFFSET = 1;
    /** Mask of every mark. */
    private static final int EVERY_MARK = -1;

    /** The map. */
    private final TileMap map;
    /** The mark query, or {@code null}. */
    private final MarkQuery markQuery;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final BitmapFont font;
    /** Color of each mark, packed {@code 0xAARRGGBB}. */
    private final int[] markColors = new int[MARK_COUNT];
    /** Name of each mark, {@code null} for none. */
    private final String[] markNames = new String[MARK_COUNT];
    /** The queried area. */
    private final Box area = new Box();
    /** The positions along a slope, in fractions of its width. */
    private final double[] cuts = new double[MAX_CUTS];
    /** Boxes found. */
    private Box[] boxes = new Box[0];
    /** Slopes found. */
    private Slope[] slopes = new Slope[0];
    /** Sided cells found. */
    private SidedBox[] sided = new SidedBox[0];
    /** The families drawn. */
    private int families = ALL;
    /** Color of the sides. */
    private int sidesColor = DEFAULT_SIDES;
    /** Color of the floors. */
    private int floorsColor = DEFAULT_FLOORS;
    /** Color of the tops of the one-way cells. */
    private int platformsColor = DEFAULT_PLATFORMS;
    /** Color of the names. */
    private int namesColor = DEFAULT_NAMES;

    /**
     * Creates the drawing of a map.
     *
     * @param map The map (never {@code null}); read at each draw.
     * @param marks The marks of its cells, {@code null} for a map without marks, drawing none.
     * @param shapes The shapes that draw the lines and fills, with their width, layer and blend mode (never
     *            {@code null}).
     * @param font The font of the names, at scale {@code 1} (never {@code null}).
     * @throws IllegalArgumentException If {@code map}, {@code shapes} or {@code font} is {@code null}.
     */
    public TileCollisionDrawing(TileMap map, MarkQuery marks, Shapes shapes, BitmapFont font)
    {
        CollisionBoxes.checkNotNull(map, "Map");
        CollisionBoxes.checkNotNull(shapes, "Shapes");
        CollisionBoxes.checkNotNull(font, "Font");
        this.map = map;
        this.markQuery = marks;
        this.shapes = shapes;
        this.font = font;
        grow(INITIAL_CELLS);
        for (int mark = 0; mark < MARK_COUNT; mark++)
        {
            markColors[mark] = MarkerColors.mark(mark, MARK_COUNT, DEFAULT_MARK_ALPHA);
        }
    }

    /**
     * Sets the families drawn.
     *
     * @param mask The families, the bits {@link #SIDES}, {@link #FLOORS}, {@link #MARKS} and {@link #NAMES}; {@code 0}
     *            for none. All of them by default.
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
     * Sets the colors of the sides, the floors, the tops of the one-way cells and the names.
     *
     * @param sides The color of the sides, packed {@code 0xAARRGGBB}.
     * @param floors The color of the floors of the slopes, packed {@code 0xAARRGGBB}.
     * @param platforms The color of the tops of the one-way cells, packed {@code 0xAARRGGBB}.
     * @param names The color of the names, packed {@code 0xAARRGGBB}.
     */
    public void setColors(int sides, int floors, int platforms, int names)
    {
        sidesColor = sides;
        floorsColor = floors;
        platformsColor = platforms;
        namesColor = names;
    }

    /**
     * Sets the color of a mark.
     *
     * @param mark The mark, from {@code 0} to {@link #MARK_COUNT} excluded.
     * @param argb The color of the cells whose lowest mark it is, packed {@code 0xAARRGGBB}, translucent by default.
     * @throws IllegalArgumentException If the mark is out of range.
     */
    public void setMarkColor(int mark, int argb)
    {
        checkMark(mark);
        markColors[mark] = argb;
    }

    /**
     * Returns the color of a mark.
     *
     * @param mark The mark, from {@code 0} to {@link #MARK_COUNT} excluded.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If the mark is out of range.
     */
    public int getMarkColor(int mark)
    {
        checkMark(mark);
        return markColors[mark];
    }

    /**
     * Sets the names of the marks, drawn with {@link #NAMES}: the name at an index is the name of the mark of that
     * number.
     *
     * @param names The names, the first {@link #MARK_COUNT} used, an element {@code null} for no name (never
     *            {@code null}); copied. The marks beyond its length have none.
     * @throws IllegalArgumentException If {@code names} is {@code null}.
     */
    public void setMarkNames(String[] names)
    {
        CollisionBoxes.checkNotNull(names, "Names");
        for (int mark = 0; mark < MARK_COUNT; mark++)
        {
            markNames[mark] = mark < names.length ? names[mark] : null;
        }
    }

    /**
     * Returns the color of the sides.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_SIDES} by default.
     */
    public int getSidesColor()
    {
        return sidesColor;
    }

    /**
     * Returns the color of the floors of the slopes.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_FLOORS} by default.
     */
    public int getFloorsColor()
    {
        return floorsColor;
    }

    /**
     * Returns the color of the tops of the one-way cells.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_PLATFORMS} by default.
     */
    public int getPlatformsColor()
    {
        return platformsColor;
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
     * Draws the families switched on, for the cells of the map in view.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param view The view of the camera, from meters to pixels of the logical frame (never {@code null}).
     * @param frameWidth The width of the logical frame, in pixels, positive.
     * @param frameHeight The height of the logical frame, in pixels, positive.
     * @return The number of entries added to the buffer; {@code 0}, with nothing read, for every family off.
     * @throws IllegalArgumentException If an argument is {@code null} or a size is not positive; nothing is drawn then.
     * @throws IllegalStateException If the map is closed, or the shapes are closed, or the image of the font is
     *             released.
     */
    public int draw(CommandBuffer commands, ViewTransform view, int frameWidth, int frameHeight)
    {
        CollisionBoxes.checkNotNull(commands, "Commands");
        CollisionBoxes.checkNotNull(view, "View");
        if (frameWidth <= 0 || frameHeight <= 0)
        {
            throw new IllegalArgumentException("Frame size not positive: " + frameWidth + " x " + frameHeight);
        }
        final int before = commands.size();
        if (families != 0)
        {
            setArea(view, frameWidth, frameHeight);
            if ((families & SIDES) != 0)
            {
                drawSides(commands, view);
            }
            if ((families & FLOORS) != 0)
            {
                drawFloors(commands, view);
            }
            if ((families & MARKS) != 0 && markQuery != null)
            {
                drawMarks(commands, view);
            }
        }
        return commands.size() - before;
    }

    /**
     * Checks a mark.
     *
     * @param mark The mark.
     * @throws IllegalArgumentException If the mark is out of range.
     */
    private static void checkMark(int mark)
    {
        if (mark < 0 || mark >= MARK_COUNT)
        {
            throw new IllegalArgumentException("Mark out of range: " + mark);
        }
    }

    /**
     * Sets the queried area: the frame in meters, with one cell of margin.
     *
     * @param view The view.
     * @param frameWidth The width of the frame, in pixels.
     * @param frameHeight The height of the frame, in pixels.
     */
    private void setArea(ViewTransform view, int frameWidth, int frameHeight)
    {
        final double margin = map.getTileSize() * MARGIN;
        final double minX = view.toWorldX(0.0) - margin;
        final double maxX = view.toWorldX(frameWidth) + margin;
        final double minY = view.toWorldY(frameHeight) - margin;
        final double maxY = view.toWorldY(0.0) + margin;
        area.set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX, maxY - minY);
    }

    /**
     * Grows the buffers of the queries to hold a number of cells.
     *
     * @param cells The cells to hold.
     */
    private void grow(int cells)
    {
        if (boxes.length < cells)
        {
            final Box[] newBoxes = new Box[cells];
            final Slope[] newSlopes = new Slope[cells];
            final SidedBox[] newSided = new SidedBox[cells];
            for (int i = 0; i < cells; i++)
            {
                newBoxes[i] = new Box();
                newSlopes[i] = new Slope();
                newSided[i] = new SidedBox();
            }
            boxes = newBoxes;
            slopes = newSlopes;
            sided = newSided;
        }
    }

    /**
     * Draws the sides: the four of a solid cell, the top of a one-way cell, those of a sided cell.
     *
     * @param commands The command buffer.
     * @param view The view.
     */
    private void drawSides(CommandBuffer commands, ViewTransform view)
    {
        shapes.color(sidesColor);
        int count = map.query(area, boxes);
        if (count > boxes.length)
        {
            grow(count);
            count = map.query(area, boxes);
        }
        for (int i = 0; i < count; i++)
        {
            sides(commands, view, boxes[i], TileSides.ALL);
        }
        count = platforms();
        for (int i = 0; i < count; i++)
        {
            sides(commands, view, boxes[i], TileSides.TOP);
        }
        count = map.querySides(area, sided);
        if (count > sided.length)
        {
            grow(count);
            count = map.querySides(area, sided);
        }
        for (int i = 0; i < count; i++)
        {
            sided[i].toBox(boxes[i]);
            sides(commands, view, boxes[i], sided[i].getSides());
        }
    }

    /**
     * Finds the one-way cells in view into the boxes.
     *
     * @return The number of cells found.
     */
    private int platforms()
    {
        int count = map.queryPlatforms(area, boxes);
        if (count > boxes.length)
        {
            grow(count);
            count = map.queryPlatforms(area, boxes);
        }
        return count;
    }

    /**
     * Draws a line on each side of a cell that the mask holds.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param cell The cell.
     * @param mask The sides, a mask of {@link TileSides}.
     */
    private void sides(CommandBuffer commands, ViewTransform view, Box cell, int mask)
    {
        final float left = (float) view.toScreenX(cell.getMinX());
        final float right = (float) view.toScreenX(cell.getMaxX());
        final float top = (float) view.toScreenY(cell.getMaxY());
        final float bottom = (float) view.toScreenY(cell.getMinY());
        if ((mask & TileSides.LEFT) != 0)
        {
            shapes.line(commands, left, top, left, bottom);
        }
        if ((mask & TileSides.RIGHT) != 0)
        {
            shapes.line(commands, right, top, right, bottom);
        }
        if ((mask & TileSides.TOP) != 0)
        {
            shapes.line(commands, left, top, right, top);
        }
        if ((mask & TileSides.BOTTOM) != 0)
        {
            shapes.line(commands, left, bottom, right, bottom);
        }
    }

    /**
     * Draws the floors: the clipped surface of each slope cell, the top of each one-way cell.
     *
     * @param commands The command buffer.
     * @param view The view.
     */
    private void drawFloors(CommandBuffer commands, ViewTransform view)
    {
        shapes.color(floorsColor);
        int count = map.querySlopes(area, slopes);
        if (count > slopes.length)
        {
            grow(count);
            count = map.querySlopes(area, slopes);
        }
        for (int i = 0; i < count; i++)
        {
            surface(commands, view, slopes[i]);
        }
        shapes.color(platformsColor);
        count = platforms();
        for (int i = 0; i < count; i++)
        {
            sides(commands, view, boxes[i], TileSides.TOP);
        }
    }

    /**
     * Draws the surface of a slope cell: its line clipped to the cell, cut where the line meets the top and the bottom
     * of the cell, the parts without floor left out.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param slope The slope cell.
     */
    private void surface(CommandBuffer commands, ViewTransform view, Slope slope)
    {
        final double left = slope.getLeft();
        final double rise = slope.getRight() - left;
        int count = 0;
        cuts[count] = 0.0;
        count++;
        if (Math.abs(rise) > 0.0)
        {
            final double toBottom = -left / rise;
            final double toTop = (1.0 - left) / rise;
            final double first = Math.min(toBottom, toTop);
            final double second = Math.max(toBottom, toTop);
            if (first > 0.0 && first < 1.0)
            {
                cuts[count] = first;
                count++;
            }
            if (second > 0.0 && second < 1.0)
            {
                cuts[count] = second;
                count++;
            }
        }
        cuts[count] = 1.0;
        count++;
        final double minX = slope.getMinX();
        final double width = slope.getWidth();
        for (int i = 1; i < count; i++)
        {
            final double fromX = minX + cuts[i - 1] * width;
            final double toX = minX + cuts[i] * width;
            if (slope.hasFloor((fromX + toX) * HALF))
            {
                shapes.line(commands,
                            (float) view.toScreenX(fromX),
                            (float) view.toScreenY(slope.getSurfaceY(fromX)),
                            (float) view.toScreenX(toX),
                            (float) view.toScreenY(slope.getSurfaceY(toX)));
            }
        }
    }

    /**
     * Draws the cells with marks, with their names.
     *
     * @param commands The command buffer.
     * @param view The view.
     */
    private void drawMarks(CommandBuffer commands, ViewTransform view)
    {
        int count = markQuery.query(area, EVERY_MARK, boxes);
        if (count > boxes.length)
        {
            grow(count);
            count = markQuery.query(area, EVERY_MARK, boxes);
        }
        final boolean names = (families & NAMES) != 0;
        final int previousLayer = font.getLayer();
        font.setLayer(shapes.getLayer());
        for (int i = 0; i < count; i++)
        {
            final Box cell = boxes[i];
            final int mask = markQuery.getMarks(cell.getX(), cell.getY());
            if (mask != 0)
            {
                mark(commands, view, cell, mask, names);
            }
        }
        font.setLayer(previousLayer);
    }

    /**
     * Draws one cell with marks: its fill, the inset square of its highest mark when it has several, its names.
     *
     * @param commands The command buffer.
     * @param view The view.
     * @param cell The cell.
     * @param mask The marks of the cell, not {@code 0}.
     * @param names {@code true} to draw the names.
     */
    private void mark(CommandBuffer commands, ViewTransform view, Box cell, int mask, boolean names)
    {
        final int lowest = Integer.numberOfTrailingZeros(mask);
        final int highest = MARK_COUNT - 1 - Integer.numberOfLeadingZeros(mask);
        final float left = (float) view.toScreenX(cell.getMinX());
        final float top = (float) view.toScreenY(cell.getMaxY());
        final float width = (float) (cell.getWidth() * view.scale());
        final float height = (float) (cell.getHeight() * view.scale());
        shapes.color(markColors[lowest]);
        shapes.fillRectangle(commands, left, top, width, height);
        if (highest != lowest)
        {
            shapes.color(markColors[highest]);
            shapes.fillRectangle(commands,
                                 (float) (left + width * QUARTER),
                                 (float) (top + height * QUARTER),
                                 (float) (width * HALF),
                                 (float) (height * HALF));
        }
        if (names)
        {
            name(commands, markNames[lowest], left, top, 0);
            if (highest != lowest)
            {
                name(commands, markNames[highest], left, top, font.getLineHeight());
            }
        }
    }

    /**
     * Draws the name of a mark, when it has one.
     *
     * @param commands The command buffer.
     * @param name The name, or {@code null}.
     * @param left The left of the cell, in pixels.
     * @param top The top of the cell, in pixels.
     * @param line The offset of the line, in pixels.
     */
    private void name(CommandBuffer commands, String name, float left, float top, int line)
    {
        if (name != null)
        {
            final double offset = NAME_OFFSET;
            final float x = (float) (left + offset);
            final float y = (float) (top + offset + line);
            font.draw(commands, name, x, y, TextAlign.LEFT, 1, namesColor);
        }
    }
}
