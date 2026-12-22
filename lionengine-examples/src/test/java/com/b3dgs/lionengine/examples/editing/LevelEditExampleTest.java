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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link LevelEditExample}: the groups posted from another thread after a step apply before the next one, the
 * cell is set in the map, the objects of the level are built again at their new positions and the player is not
 * touched; the journal saved replays on the level file to the level the editor holds (REQ-DOC-001, REQ-EDIT-004,
 * ADR-0385).
 */
final class LevelEditExampleTest
{
    /** Largest size of the level file read, in bytes. */
    private static final int LIMIT = 1 << 16;

    /**
     * The crate is seen moved at step {@value LevelEditExample#CHANGE_STEP} + 1, never during the step of the post;
     * the cell is set; the objects of the level are new, the player kept; nothing refused.
     */
    @Test
    void testRun()
    {
        final MemoryProvider storage = new MemoryProvider();
        final LevelEditExample.Result result = LevelEditExample.run(new RecordingBackend(), storage, new Log());

        assertEquals(LevelEditExample.CHANGE_STEP + 1, result.movedAt());
        assertEquals(LevelEditExample.MOVED_X, result.crateX());
        assertTrue(result.rebuilt());
        assertTrue(result.playerKept());
        assertEquals(LevelEditExample.TILE, result.tile());
        assertEquals(0, result.refusals());
        assertTrue(result.document().contains("\"x\": 4.5"), result.document());
    }

    /**
     * The journal of the run holds the two groups and replays on the level file to the level the editor held: the
     * crate moved, the cell set.
     */
    @Test
    void testJournal()
    {
        final MemoryProvider storage = new MemoryProvider();
        final LevelEditExample.Result result = LevelEditExample.run(new RecordingBackend(), storage, new Log());
        final Journal journal = new SaveStore(storage).read(LiveEditor.JOURNAL,
                                                            (key, data) -> Journal.read(data, key.path()));
        final Resources resources = LevelEditExample.resources();
        final EditDocument copy = EditDocument.open(resources.readBytes(LevelEditExample.LEVEL, LIMIT),
                                                    LevelEditExample.LEVEL,
                                                    new LevelEditWorld(resources).createFormat(),
                                                    resources);

        final ReplayResult replay = journal.replay(List.of(copy));

        assertEquals(2, journal.size());
        assertTrue(replay.isComplete());
        final Level level = LevelReader.read(copy.getRoot(), null, null);
        assertEquals(LevelEditExample.MOVED_X, ((ObjectLayer) level.layers().get(1)).objects().get(0).x());
        assertEquals(LevelEditExample.TILE,
                     ((TileLayer) level.layers().get(0)).getTile(LevelEditExample.CELL_X, LevelEditExample.CELL_Y));
        assertEquals(result.document(), new String(copy.toBytes(), StandardCharsets.UTF_8));
    }
}
