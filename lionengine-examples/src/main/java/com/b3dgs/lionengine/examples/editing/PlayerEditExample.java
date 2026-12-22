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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.live.LevelEdits;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.PlayerPatches;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The in-game editor of a player: the changes the scope allows saved into the patches of the player, read again when
 * the game starts again (REQ-EDIT-005, ADR-0335 decisions 1, 3 and 5, ADR-0411).
 *
 * <p>
 * The game of {@link PlayerScopeExample} lets its players place and move the crates of its yard. It creates its
 * {@link PlayerPatches} over its {@link SaveStore}, loads its data through {@link PlayerPatches#getProvider()} first,
 * and creates the editor of the player with
 * {@link LiveEditor#LiveEditor(Inbox, Resources, List, PlayerPatches, StringTable, Log)}, given the strings of its
 * interface. The player moves the first crate, applied at the next step (the game reloads its level from the document
 * of the editor), then tries to paint a cell, refused by the
 * scope; closing the editor writes the change into the patch of the level, never into the files of the game. When the
 * game starts again, new patches over the same storage give the yard with the crate moved.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerEditExample
{
    /** The layer of the objects of the yard. */
    private static final int THINGS = 1;
    /** The horizontal position the player moves the first crate to, in meters. */
    private static final double MOVED_X = 3.5;
    /** The root of the keys of the examples. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";

    /**
     * Private constructor.
     */
    private PlayerEditExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the editor of a player over the yard, then starts the game again.
     *
     * @param storage The writable storage of the game, empty.
     * @param log The log of the editor.
     * @return The lines of the run: the move applied, the refusal of the paint, then the crate after the restart.
     */
    public static List<String> run(ResourceProvider storage, Log log)
    {
        final ClassPathProvider files = new ClassPathProvider(PlayerEditExample.class.getClassLoader(), ROOT);
        final Resources shipped = new Resources(files);
        final SaveStore store = new SaveStore(storage);
        final StepInbox inbox = new StepInbox();

        final PlayerPatches patches = new PlayerPatches(store,
                                                        shipped,
                                                        List.of(PlayerScopeExample.FORMAT),
                                                        PlayerScopeExample.createScope());
        final Resources game = new Resources(patches.getProvider(), files);
        final LiveEditor editor = new LiveEditor(inbox,
                                                 game,
                                                 List.of(PlayerScopeExample.FORMAT),
                                                 patches,
                                                 PlayerScopeExample.strings(),
                                                 log);
        final EditDocument level = editor.getDocument(LevelEditExample.LEVEL);
        editor.post(LevelEditExample.LEVEL,
                    new LevelEdits(level.getRoot()).moveObject(THINGS, 0, MOVED_X, LevelEditExample.CRATE_Y));
        inbox.deliverAll();
        final List<String> lines = new ArrayList<>();
        lines.add("move: applied, " + editor.getJournalSize() + " group in the journal");

        editor.post(LevelEditExample.LEVEL, PlayerPatchExample.paintCell(level));
        inbox.deliverAll();
        lines.add("paint: " + editor.getLastRefusal().getMessage());
        editor.close();

        final PlayerPatches again = new PlayerPatches(store,
                                                      shipped,
                                                      List.of(PlayerScopeExample.FORMAT),
                                                      PlayerScopeExample.createScope());
        lines.add("after restart, crate at " + firstCrateX(new Resources(again.getProvider(), files)));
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

    /**
     * The inbox of the game: the events posted are delivered at the start of the next step.
     */
    private static final class StepInbox implements Inbox
    {
        /** The events posted. */
        private final List<InboxEvent> events = new ArrayList<>();

        /**
         * Creates the inbox, empty.
         */
        StepInbox()
        {
            super();
        }

        @Override
        public boolean post(InboxEvent event)
        {
            if (event == null)
            {
                throw new IllegalArgumentException("Event must not be null");
            }
            events.add(event);
            return true;
        }

        @Override
        public void deliverAll()
        {
            final List<InboxEvent> delivered = new ArrayList<>(events);
            events.clear();
            for (final InboxEvent event : delivered)
            {
                event.deliver();
            }
        }

        @Override
        public long getDroppedCount()
        {
            return 0L;
        }
    }
}
