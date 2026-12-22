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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.examples.floor.FloorArt;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link BackgroundReloadExample} on the files packaged with the examples: the near scale of the floor changed in
 * a step is applied before the next one, drawn by the next frame and never during a step, and the saved journal
 * replays on a copy of the file to the same bytes (REQ-DOC-001, REQ-EDIT-004, REQ-EDIT-007).
 */
final class BackgroundReloadExampleTest
{
    /** Tolerance of a scale: the nearest row is a little under the near scale. */
    private static final double TOLERANCE = 0.1;

    /**
     * The frame of the step of the post draws the old floor, the next frame the new one, the definition never changing
     * during a step.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider storage = new MemoryProvider();
        final Resources resources = new Resources(new ClassPathProvider(BackgroundReloadExample.class.getClassLoader(),
                                                                        FloorArt.ROOT));

        final BackgroundReloadExample.Result result = BackgroundReloadExample.run(resources,
                                                                                  new RecordingBackend(),
                                                                                  storage,
                                                                                  new Log());

        assertFalse(result.changedDuringStep());
        assertEquals(BackgroundReloadExample.SHALLOW, result.scaleAtPost(), TOLERANCE);
        assertEquals(BackgroundReloadExample.DEEP, result.scaleNext(), TOLERANCE);
        assertEquals(BackgroundReloadExample.DEEP, result.scaleFinal(), TOLERANCE);
        assertEquals(0, result.refusals());

        final Journal journal = new SaveStore(storage).read(LiveEditor.JOURNAL,
                                                            (key, data) -> Journal.read(data, key.path()));
        final byte[] file;
        try (InputStream input = resources.open(BackgroundReloadExample.VALLEY))
        {
            file = input.readAllBytes();
        }
        final EditDocument copy = EditDocument.open(file,
                                                    BackgroundReloadExample.VALLEY,
                                                    new EditFormat(BackgroundLoader.FORMAT,
                                                                   BackgroundLoader.getSchema(),
                                                                   (root, res, key) -> root.asObject()),
                                                    resources);
        final ReplayResult replay = journal.replay(List.of(copy));

        assertEquals(1, journal.size());
        assertTrue(replay.isComplete());
        assertTrue(new String(copy.toBytes(), StandardCharsets.UTF_8).contains("\"near\": 3"));
    }
}
