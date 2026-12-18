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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The tools of the entries, checkpoints and exits of {@link LevelToolsExample}: an entry, a checkpoint and an exit back
 * to the entry placed in the object layer of the meadow, one group each, as the window applies them.
 */
final class LevelPlaces
{
    /** Index of the object layer of the meadow. */
    private static final int THINGS = 1;
    /** The name of the entry. */
    private static final String ENTRY = "west";
    /** The point of the entry, in meters. */
    private static final double ENTRY_X = 0.5;
    /** The height of the entry and of the restart point, in meters. */
    private static final double FLOOR = 1.0;
    /** The left of the area of the checkpoint, in meters. */
    private static final double CHECKPOINT_X = 3.0;
    /** The restart point of the checkpoint, in meters. */
    private static final double RESTART_X = 3.5;
    /** The left of the area of the exit, in meters: the last column of the meadow. */
    private static final double EXIT_X = 7.0;
    /** The height of the areas, in meters. */
    private static final double HEIGHT = 2.0;

    /**
     * Places an entry, a checkpoint and an exit back to the entry, one group each.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @param level The key of the level file, the target of the exit.
     */
    static void place(Workspace workspace, File file, ResourceKey level)
    {
        LevelTools.apply(workspace,
                         file,
                         LevelTools.edits(workspace, file).addEntry(THINGS, new LevelEntry(ENTRY, ENTRY_X, FLOOR)));
        final LevelArea middle = new LevelArea(CHECKPOINT_X, 0.0, 1.0, HEIGHT);
        final LevelCheckpoint checkpoint = new LevelCheckpoint("middle", middle, RESTART_X, FLOOR, 0);
        LevelTools.apply(workspace, file, LevelTools.edits(workspace, file).addCheckpoint(THINGS, checkpoint));
        final LevelArea east = new LevelArea(EXIT_X, 0.0, 1.0, HEIGHT);
        final LevelExit exit = new LevelExit("east", east, level, ENTRY, Transition.FADE);
        LevelTools.apply(workspace, file, LevelTools.edits(workspace, file).addExit(THINGS, exit));
    }

    /**
     * Private constructor.
     */
    private LevelPlaces()
    {
        throw new UnsupportedOperationException();
    }
}
