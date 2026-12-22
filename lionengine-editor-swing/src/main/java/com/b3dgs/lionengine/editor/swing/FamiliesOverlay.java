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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

import com.b3dgs.lionengine.debug.drawing.LevelMarkersDrawing;
import com.b3dgs.lionengine.debug.drawing.TileCollisionDrawing;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The families of the debug drawing of the engine drawn over the view of a level by the overlay of the level tab
 * (REQ-EDIT-015, ADR-0436, debug-tiles-and-markers.md): the solid sides, the floors and the marks of the cells of the
 * selected tile layer, as the classes of its tileset see them ({@link TileClasses}), and the entries, checkpoints and
 * exits of the object layers shown, with their names; each family switched by a toggle of the bar of the tab, in the
 * default colors of {@link TileCollisionDrawing} and {@link LevelMarkersDrawing}. Drawn by Swing as the other markers
 * of the overlay (ADR-0387: the editor has no font of the game for the names). Thread: the Swing event thread.
 */
final class FamiliesOverlay
{
    /** Family: the solid sides of the cells. */
    static final int SIDES = 1;
    /** Family: the floors of the cells. */
    static final int FLOORS = 2;
    /** Family: the marks of the cells. */
    static final int MARKS = 4;
    /** Family: the entries, checkpoints and exits. */
    static final int MARKERS = 8;
    /** Family: the names of the markers. */
    static final int NAMES = 16;
    /** The families drawn over the cells. */
    private static final int CELLS = SIDES | FLOORS | MARKS;
    /** The half side of the cross of a point, in AWT units. */
    private static final int CROSS = 3;
    /** The saturation of the colors of the marks. */
    private static final float SATURATION = 0.8F;
    /** The alpha of the colors of the marks. */
    private static final int MARK_ALPHA = TileCollisionDrawing.DEFAULT_MARK_ALPHA;
    /** The bits of a color without alpha. */
    private static final int RGB = 0xFFFFFF;
    /** The shift of the alpha of a color. */
    private static final int ALPHA_SHIFT = 24;

    /**
     * Returns the color of a mark.
     *
     * @param mark The mark, in {@code [0, 32)}.
     * @return Its color, translucent.
     */
    static Color markColor(int mark)
    {
        final int rgb = Color.HSBtoRGB((float) ((double) mark / MarkPalette.MARK_COUNT), SATURATION, 1.0F) & RGB;
        return new Color(MARK_ALPHA << ALPHA_SHIFT | rgb, true);
    }

    /** The view of the level. */
    private final LevelPreview preview;
    /** The map whose classes are kept, {@code null} for none. */
    private TileMap classified;
    /** The classes of the tileset of {@link #classified}. */
    private TileClasses classes;

    /**
     * Creates the drawing of the families.
     *
     * @param preview The view of the level.
     */
    FamiliesOverlay(LevelPreview preview)
    {
        super();

        this.preview = preview;
    }

    /**
     * Paints the families shown.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     * @param layer The index of the selected layer.
     * @param families The families shown, bits of {@link #SIDES}, {@link #FLOORS}, {@link #MARKS}, {@link #MARKERS} and
     *            {@link #NAMES}.
     */
    void paint(Graphics2D g, ViewPanel view, Level level, int layer, int families)
    {
        final TileMap map = preview.getMap(layer);
        if (map != null && (families & CELLS) != 0)
        {
            paintCells(g, view, level, (TileLayer) level.layers().get(layer), map, families);
        }
        if ((families & MARKERS) != 0)
        {
            final List<LevelLayer> layers = level.layers();
            for (int i = 0; i < layers.size(); i++)
            {
                if (layers.get(i) instanceof final ObjectLayer objects && preview.isLayerVisible(objects.name()))
                {
                    paintMarkers(g, view, objects, (families & NAMES) != 0);
                }
            }
        }
    }

    /**
     * Returns the classes of the tileset of a map, kept while the map is the same.
     *
     * @param map The map.
     * @return The classes.
     */
    TileClasses getClasses(TileMap map)
    {
        if (map != classified)
        {
            classes = new TileClasses(map.getTileset());
            classified = map;
        }
        return classes;
    }

    /**
     * Paints the families of the cells of a tile layer.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level.
     * @param tiles The tile layer of the model, which gives the own marks.
     * @param map The map of the layer.
     * @param families The families shown.
     */
    private void paintCells(Graphics2D g, ViewPanel view, Level level, TileLayer tiles, TileMap map, int families)
    {
        final TileClasses read = getClasses(map);
        final double size = level.tileSize();
        for (int ty = 0; ty < map.getHeight(); ty++)
        {
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                final int index = read.classOf(TileClasses.valueAt(map, tx, ty));
                final int left = toX(view, tx * size);
                final int right = toX(view, (tx + 1) * size);
                final int bottom = toY(view, ty * size);
                final int top = toY(view, (ty + 1) * size);
                if ((families & MARKS) != 0)
                {
                    paintMarks(g, read.getMarks(index) | tiles.getMarks(tx, ty), left, top, right, bottom);
                }
                if ((families & SIDES) != 0)
                {
                    paintSides(g, read.getSides(index), left, top, right, bottom);
                }
                if ((families & FLOORS) != 0)
                {
                    paintFloor(g, read, index, left, top, right, bottom);
                }
            }
        }
    }

    /**
     * Paints the marks of a cell: filled in the color of its lowest mark.
     *
     * @param g The graphics.
     * @param marks The marks of the cell.
     * @param left The left of the cell.
     * @param top The top of the cell.
     * @param right The right of the cell.
     * @param bottom The bottom of the cell.
     */
    private static void paintMarks(Graphics2D g, int marks, int left, int top, int right, int bottom)
    {
        if (marks != 0)
        {
            g.setColor(markColor(Integer.numberOfTrailingZeros(marks)));
            g.fillRect(left, top, right - left, bottom - top);
        }
    }

    /**
     * Paints the solid sides of a cell.
     *
     * @param g The graphics.
     * @param sides The sides, bits of {@link TileSides}.
     * @param left The left of the cell.
     * @param top The top of the cell.
     * @param right The right of the cell.
     * @param bottom The bottom of the cell.
     */
    private static void paintSides(Graphics2D g, int sides, int left, int top, int right, int bottom)
    {
        g.setColor(new Color(TileCollisionDrawing.DEFAULT_SIDES, true));
        if ((sides & TileSides.LEFT) != 0)
        {
            g.drawLine(left, top, left, bottom - 1);
        }
        if ((sides & TileSides.RIGHT) != 0)
        {
            g.drawLine(right - 1, top, right - 1, bottom - 1);
        }
        if ((sides & TileSides.TOP) != 0)
        {
            g.drawLine(left, top, right - 1, top);
        }
        if ((sides & TileSides.BOTTOM) != 0)
        {
            g.drawLine(left, bottom - 1, right - 1, bottom - 1);
        }
    }

    /**
     * Paints the floor of a cell: the top of a solid or one-way cell, the surface of a slope.
     *
     * @param g The graphics.
     * @param read The classes.
     * @param index The class of the cell.
     * @param left The left of the cell.
     * @param top The top of the cell.
     * @param right The right of the cell.
     * @param bottom The bottom of the cell.
     */
    private static void paintFloor(Graphics2D g,
                                   TileClasses read,
                                   int index,
                                   int left,
                                   int top,
                                   int right,
                                   int bottom)
    {
        final TileCollision collision = read.getCollision(index);
        if (collision == TileCollision.SOLID)
        {
            g.setColor(new Color(TileCollisionDrawing.DEFAULT_FLOORS, true));
            g.drawLine(left, top, right - 1, top);
        }
        else if (collision == TileCollision.ONE_WAY)
        {
            g.setColor(new Color(TileCollisionDrawing.DEFAULT_PLATFORMS, true));
            g.drawLine(left, top, right - 1, top);
        }
        else if (collision == TileCollision.SLOPE)
        {
            final int height = bottom - top;
            g.setColor(new Color(TileCollisionDrawing.DEFAULT_FLOORS, true));
            g.drawLine(left,
                       bottom - (int) Math.round(read.getSlopeLeft(index) * height),
                       right - 1,
                       bottom - (int) Math.round(read.getSlopeRight(index) * height));
        }
    }

    /**
     * Paints the entries, the checkpoints and the exits of a layer.
     *
     * @param g The graphics.
     * @param view The view.
     * @param objects The layer.
     * @param names {@code true} to paint their names.
     */
    private void paintMarkers(Graphics2D g, ViewPanel view, ObjectLayer objects, boolean names)
    {
        g.setColor(new Color(LevelMarkersDrawing.DEFAULT_ENTRIES, true));
        final List<LevelEntry> entries = objects.entries();
        for (int i = 0; i < entries.size(); i++)
        {
            final LevelEntry entry = entries.get(i);
            paintCross(g, view, entry.x(), entry.y(), names ? entry.name() : null);
        }
        g.setColor(new Color(LevelMarkersDrawing.DEFAULT_CHECKPOINTS, true));
        final List<LevelCheckpoint> checkpoints = objects.checkpoints();
        for (int i = 0; i < checkpoints.size(); i++)
        {
            final LevelCheckpoint checkpoint = checkpoints.get(i);
            paintArea(g, view, checkpoint.area(), names ? checkpoint.name() + " #" + checkpoint.order() : null);
            paintCross(g, view, checkpoint.restartX(), checkpoint.restartY(), null);
        }
        g.setColor(new Color(LevelMarkersDrawing.DEFAULT_EXITS, true));
        final List<LevelExit> exits = objects.exits();
        for (int i = 0; i < exits.size(); i++)
        {
            final LevelExit exit = exits.get(i);
            final String text = exit.name() + " > " + exit.level().path() + ':' + exit.entry();
            paintArea(g, view, exit.area(), names ? text : null);
        }
    }

    /**
     * Paints an area outlined, with its name at its top left corner.
     *
     * @param g The graphics.
     * @param view The view.
     * @param area The area, in meters.
     * @param name The name, {@code null} for none.
     */
    void paintArea(Graphics2D g, ViewPanel view, LevelArea area, String name)
    {
        final int left = toX(view, area.x());
        final int right = toX(view, area.x() + area.width());
        final int top = toY(view, area.y() + area.height());
        final int bottom = toY(view, area.y());
        g.drawRect(left, top, Math.max(0, right - left - 1), Math.max(0, bottom - top - 1));
        if (name != null)
        {
            g.drawString(name, left + 1, top - 1);
        }
    }

    /**
     * Paints a point as a cross, with its name beside it.
     *
     * @param g The graphics.
     * @param view The view.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param name The name, {@code null} for none.
     */
    private void paintCross(Graphics2D g, ViewPanel view, double x, double y, String name)
    {
        final int px = toX(view, x);
        final int py = toY(view, y);
        g.drawLine(px - CROSS, py - CROSS, px + CROSS, py + CROSS);
        g.drawLine(px - CROSS, py + CROSS, px + CROSS, py - CROSS);
        if (name != null)
        {
            g.drawString(name, px + CROSS + 1, py - CROSS);
        }
    }

    /**
     * Converts a horizontal position into the component.
     *
     * @param view The view.
     * @param meters The position, in meters.
     * @return The position, in AWT units.
     */
    private int toX(ViewPanel view, double meters)
    {
        return view.toComponentX(preview.toFrameX(meters));
    }

    /**
     * Converts a vertical position into the component.
     *
     * @param view The view.
     * @param meters The position, in meters, Y up.
     * @return The position, in AWT units.
     */
    private int toY(ViewPanel view, double meters)
    {
        return view.toComponentY(preview.toFrameY(meters));
    }
}
