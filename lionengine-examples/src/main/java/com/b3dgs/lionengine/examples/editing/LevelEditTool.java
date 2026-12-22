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
package com.b3dgs.lionengine.examples.editing;

import java.util.List;

import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.live.LiveEditor;

/**
 * The tool of {@link LevelEditExample}: the groups of a change of the level, built over the document of the editor on
 * the runtime thread, then posted by a worker thread, as a tool or a peer would.
 */
final class LevelEditTool
{
    /** Index of the tile layer in the level. */
    private static final int GROUND = 0;
    /** Index of the object layer in the level. */
    private static final int THINGS = 1;

    /**
     * Builds the groups over the level document on the runtime thread, and posts them from a worker thread: the first
     * crate moved to {@value LevelEditExample#MOVED_X} m, then the cell set.
     *
     * @param editor The editor.
     * @throws IllegalStateException If the runtime thread is interrupted while the worker posts.
     */
    static void post(LiveEditor editor)
    {
        final LevelEdits level = new LevelEdits(editor.getDocument(LevelEditExample.LEVEL).getRoot());
        final OperationGroup move = level.moveObject(THINGS, 0, LevelEditExample.MOVED_X, LevelEditExample.CRATE_Y);
        final OperationGroup paint = level.setCells(GROUND,
                                                    List.of(new LevelEdits.Cell(LevelEditExample.CELL_X,
                                                                                LevelEditExample.CELL_Y,
                                                                                LevelEditExample.TILE,
                                                                                0)));
        final Thread worker = new Thread(() ->
        {
            editor.post(LevelEditExample.LEVEL, move);
            editor.post(LevelEditExample.LEVEL, paint);
        }, "level-tool");
        worker.start();
        try
        {
            worker.join();
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while posting", exception);
        }
    }

    /**
     * Private constructor.
     */
    private LevelEditTool()
    {
        throw new UnsupportedOperationException();
    }
}
