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

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * The cell tools of the level tab that are not tile tools (REQ-EDIT-015, ADR-0436): the marks tool, whose drag adds the
 * mark selected in its palette to each cell it crosses, or removes it with the modifier of the system; the gesture is
 * one group of {@link LevelEdits#setMarks(int, List)}, the marks rows of the layer following (the member added with
 * its first mark, removed with its last). Thread: the Swing event thread.
 */
final class CellTools implements LevelGesture
{
    /** No layer. */
    private static final int NO_LAYER = -1;

    /**
     * Returns the marks of the cells of a gesture.
     *
     * @param tiles The tile layer.
     * @param cells The cells.
     * @param bit The bit of the mark.
     * @param remove {@code true} to remove the mark, {@code false} to add it.
     * @return The marks of the cells.
     */
    private static List<LevelEdits.Mark> marks(TileLayer tiles, List<Point> cells, int bit, boolean remove)
    {
        final List<LevelEdits.Mark> marks = new ArrayList<>(cells.size());
        for (int i = 0; i < cells.size(); i++)
        {
            final Point cell = cells.get(i);
            final int old = tiles.getMarks(cell.x, cell.y);
            marks.add(new LevelEdits.Mark(cell.x, cell.y, remove ? old & ~bit : old | bit));
        }
        return marks;
    }

    /** The view of the level. */
    private final LevelPreview preview;
    /** The palette of the marks. */
    private final MarkPalette palette;
    /** Applies the group of a gesture. */
    private final Predicate<LevelEdit> post;
    /** The cells of the gesture. */
    private final CellStroke stroke = new CellStroke();
    /** {@code true} while a gesture is in progress. */
    private boolean active;
    /** The layer of the gesture. */
    private int layer = NO_LAYER;
    /** {@code true} if the gesture removes. */
    private boolean removing;

    /**
     * Creates the tools.
     *
     * @param preview The view of the level.
     * @param names The names of the marks of the project, shown in the palette.
     * @param post Applies the group of a gesture, {@code true} if the document took it.
     */
    CellTools(LevelPreview preview, List<String> names, Predicate<LevelEdit> post)
    {
        super();

        this.preview = preview;
        this.post = post;
        palette = new MarkPalette(names);
    }

    /**
     * Starts a gesture on a cell, which removes the mark when free.
     *
     * @param press The pointer.
     * @return {@code true} if a gesture started; {@code false} for a cell outside the level or a layer that is not a
     *         tile layer.
     */
    @Override
    public boolean press(LevelPress press)
    {
        cancel();
        final TileLayer tiles = getTiles(press.layer());
        final Point cell = press.cell();
        final boolean done = tiles != null && isInside(tiles, cell.x, cell.y);
        if (done)
        {
            active = true;
            layer = press.layer();
            removing = press.free();
            stroke.begin(tiles.width(), tiles.height(), cell.x, cell.y, false);
        }
        return done;
    }

    /**
     * Tells whether a cell is inside a tile layer.
     *
     * @param tiles The tile layer.
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if inside.
     */
    private static boolean isInside(TileLayer tiles, int tx, int ty)
    {
        return tx >= 0 && ty >= 0 && tx < tiles.width() && ty < tiles.height();
    }

    @Override
    public void drag(LevelPress press)
    {
        stroke.drag(press.cell().x, press.cell().y);
    }

    /**
     * Ends the gesture: its cells become one group.
     *
     * @param press The pointer.
     * @return {@code true} if the group was applied.
     */
    @Override
    public boolean release(LevelPress press)
    {
        final List<Point> cells = stroke.getCells();
        final int released = layer;
        final int bit = 1 << palette.getMark();
        final boolean remove = removing;
        final boolean ended = active;
        cancel();
        return ended && !cells.isEmpty() && post.test(edits -> setMarks(edits, released, cells, bit, remove));
    }

    /**
     * Drops the gesture in progress.
     */
    @Override
    public void cancel()
    {
        active = false;
        layer = NO_LAYER;
        stroke.cancel();
    }

    /**
     * Tells whether a gesture is in progress.
     *
     * @return {@code true} from the press to the release.
     */
    @Override
    public boolean isActive()
    {
        return active;
    }

    /**
     * Returns the cells of the gesture in progress.
     *
     * @return The cells, in the order the pointer crossed them; a new list.
     */
    List<Point> getStroke()
    {
        return stroke.getCells();
    }

    /**
     * Returns the rectangle of the gesture in progress.
     *
     * @return The rectangle, {@code null} for a gesture of the cells crossed or without a gesture.
     */
    Rectangle getRectangle()
    {
        return stroke.getRectangle();
    }

    /**
     * Returns the palette of the marks.
     *
     * @return The palette.
     */
    MarkPalette getPalette()
    {
        return palette;
    }

    /**
     * Returns the group of the marks of a gesture.
     *
     * @param edits The groups of the document.
     * @param tileLayer The index of the layer.
     * @param cells The cells.
     * @param bit The bit of the mark.
     * @param remove {@code true} to remove the mark.
     * @return The group, {@code null} if the layer is no longer a tile layer.
     */
    private static OperationGroup setMarks(LevelEdits edits, int tileLayer, List<Point> cells, int bit, boolean remove)
    {
        final Level level = edits.getLevel();
        OperationGroup group = null;
        if (tileLayer < level.layers().size() && level.layers().get(tileLayer) instanceof final TileLayer tiles)
        {
            group = edits.setMarks(tileLayer, marks(tiles, cells, bit, remove));
        }
        return group;
    }

    /**
     * Returns a tile layer of the level shown.
     *
     * @param index The index of the layer.
     * @return The tile layer, {@code null} for another layer or no level.
     */
    private TileLayer getTiles(int index)
    {
        final Level level = preview.getLevel();
        TileLayer found = null;
        if (level != null && index >= 0 && index < level.layers().size()
            && level.layers().get(index) instanceof final TileLayer tiles)
        {
            found = tiles;
        }
        return found;
    }
}
