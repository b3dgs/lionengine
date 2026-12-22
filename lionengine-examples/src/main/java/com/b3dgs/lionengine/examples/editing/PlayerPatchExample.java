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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.edit.live.LevelEdits;
import com.b3dgs.lionengine.edit.live.PlayerPatches;
import com.b3dgs.lionengine.edit.live.PlayerScope;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The changes of a player kept in the storage of the game and applied over the shipped level when the game loads it
 * (REQ-EDIT-005, ADR-0335 decision 5).
 *
 * <p>
 * The game of {@link PlayerScopeExample} lets its players place and move the crates of its yard. A player moved the
 * first crate: the storage holds the patch of the level, a journal of one group, and a second group written there by
 * hand that paints a cell. The game creates its {@link PlayerPatches} over its {@link SaveStore}, its shipped
 * resources and its scope, and places {@link PlayerPatches#getProvider()} first in the resources it loads its data
 * with: the level reader reads the yard with the crate moved, the painted cell refused and reported. A reset brings
 * the shipped yard back.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerPatchExample
{
    /** The layer of the objects of the yard. */
    private static final int THINGS = 1;
    /** The largest level read, in bytes. */
    private static final int LIMIT = 1 << 16;
    /** The horizontal position the player moved the first crate to, in meters. */
    private static final double MOVED_X = 3.5;
    /** The root of the keys of the examples. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";

    /**
     * Private constructor.
     */
    private PlayerPatchExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Writes in the storage the patch a player left: the first crate moved, and a cell painted by hand.
     *
     * @param store The save store of the game.
     * @param shipped The shipped resources.
     */
    static void writePatch(SaveStore store, Resources shipped)
    {
        final EditDocument level = EditDocument.open(shipped.readBytes(LevelEditExample.LEVEL, LIMIT),
                                                     LevelEditExample.LEVEL,
                                                     PlayerScopeExample.FORMAT,
                                                     shipped);
        final Journal journal = new Journal();
        journal.apply(level, new LevelEdits(level.getRoot()).moveObject(THINGS, 0, MOVED_X, LevelEditExample.CRATE_Y));
        journal.apply(level, paintCell(level));
        store.write(PlayerPatches.getPatchKey(LevelEditExample.LEVEL), journal.toBytes());
    }

    /**
     * Returns the group a player would build to paint a cell of the ground of the yard, out of the scope.
     *
     * @param level The document of the yard.
     * @return The group.
     */
    static OperationGroup paintCell(EditDocument level)
    {
        final LevelEdits.Cell cell = new LevelEdits.Cell(0, LevelEditExample.CELL_Y, LevelEditExample.TILE, 0);
        return new LevelEdits(level.getRoot()).setCells(0, List.of(cell));
    }

    /**
     * Loads the yard through the patches, then resets them and loads it again.
     *
     * @param storage The writable storage of the game, empty.
     * @return The lines of the run: the position of the first crate, the report, then the position after the reset.
     */
    public static List<String> run(ResourceProvider storage)
    {
        final ClassPathProvider files = new ClassPathProvider(PlayerPatchExample.class.getClassLoader(), ROOT);
        final Resources shipped = new Resources(files);
        final SaveStore store = new SaveStore(storage);
        writePatch(store, shipped);

        final PlayerScope scope = PlayerScopeExample.createScope();
        final PlayerPatches patches = new PlayerPatches(store, shipped, List.of(PlayerScopeExample.FORMAT), scope);
        final Resources game = new Resources(patches.getProvider(), files);

        final List<String> lines = new ArrayList<>();
        lines.add("crate at " + firstCrateX(game));
        final ReplayResult report = patches.getReport(LevelEditExample.LEVEL);
        lines.add("applied " + report.getApplied() + ", refused " + report.getRefused());
        for (final ReplayResult.Entry entry : report.getEntries())
        {
            if (entry.status() != ReplayResult.Status.APPLIED)
            {
                lines.add(entry.status() + ": " + entry.reason());
            }
        }
        patches.reset(LevelEditExample.LEVEL);
        lines.add("after reset, crate at " + firstCrateX(game));
        return lines;
    }

    /**
     * Loads the yard with the level reader and returns the position of its first crate.
     *
     * @param game The resources of the game.
     * @return The horizontal position of the first crate, in meters.
     */
    private static double firstCrateX(Resources game)
    {
        final Level level = LevelReader.load(game, LevelEditExample.LEVEL, null, null);
        return ((ObjectLayer) level.layers().get(THINGS)).objects().get(0).x();
    }
}
