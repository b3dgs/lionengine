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
import java.util.function.Predicate;

import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.tilemap.TileHeights;

/**
 * The heights tool of the level tab (REQ-MAP-030, ADR-0617): a drag raises the ground of each cell it crosses by one
 * step, or lowers it with the modifier of the system, never under the height {@code 0}; the gesture is one group of
 * {@link LevelEdits#setHeights(List)}, whatever the selected layer, since the ground carries every layer. A square grid
 * has no heights: the tool does nothing there. Thread: the thread of the view.
 *
 * @since 11.0.0
 */
public final class HeightTools implements LevelGesture
{
    /**
     * Returns the new heights of the cells of a gesture.
     *
     * @param level The level.
     * @param cells The cells.
     * @param change The steps added.
     * @return The heights, none under {@code 0}.
     */
    private static List<LevelEdits.Height> heights(Level level, List<TileCell> cells, int change)
    {
        final TileHeights ground = level.heights();
        final List<LevelEdits.Height> heights = new ArrayList<>(cells.size());
        for (int i = 0; i < cells.size(); i++)
        {
            final TileCell cell = cells.get(i);
            final int old = ground == null ? 0 : ground.getSteps(cell.tx(), cell.ty());
            heights.add(new LevelEdits.Height(cell.tx(), cell.ty(), Math.max(0, old + change)));
        }
        return heights;
    }

    /**
     * Tells whether a cell is in a level.
     *
     * @param level The level.
     * @param cell The cell.
     * @return {@code true} if it is.
     */
    private static boolean isIn(Level level, TileCell cell)
    {
        final boolean column = cell.tx() >= 0 && cell.tx() < level.width();
        return column && cell.ty() >= 0 && cell.ty() < level.height();
    }

    /** The view of the level. */
    private final LevelPreview preview;
    /** Applies the group of a gesture. */
    private final Predicate<LevelEdit> post;
    /** The cells of the gesture. */
    private final CellStroke stroke = new CellStroke();
    /** {@code true} while a gesture is in progress. */
    private boolean active;
    /** The steps added by the gesture. */
    private int change;

    /**
     * Creates the tool.
     *
     * @param preview The view of the level.
     * @param post Applies the group of a gesture, {@code true} if the document took it.
     */
    HeightTools(LevelPreview preview, Predicate<LevelEdit> post)
    {
        super();

        this.preview = preview;
        this.post = post;
    }

    /**
     * Starts a gesture on a cell, which lowers the ground when free.
     *
     * @param press The pointer.
     * @return {@code true} if a gesture started; {@code false} for a cell outside the level or a square grid.
     */
    @Override
    public boolean press(LevelPress press)
    {
        cancel();
        final Level level = preview.getLevel();
        final TileCell cell = press.cell();
        active = level != null && !level.grid().isSquare() && isIn(level, cell);
        if (active)
        {
            change = press.free() ? -1 : 1;
            stroke.begin(level.width(), level.height(), cell.tx(), cell.ty(), false);
        }
        return active;
    }

    @Override
    public void drag(LevelPress press)
    {
        stroke.drag(press.cell().tx(), press.cell().ty());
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
        final List<TileCell> cells = stroke.getCells();
        final int added = change;
        final boolean ended = active;
        cancel();
        return ended
               && !cells.isEmpty()
               && post.test(edits -> edits.setHeights(heights(edits.getLevel(), cells, added)));
    }

    /**
     * Drops the gesture in progress.
     */
    @Override
    public void cancel()
    {
        active = false;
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
    public List<TileCell> getStroke()
    {
        return stroke.getCells();
    }
}
