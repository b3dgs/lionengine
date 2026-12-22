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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link SheetReloadExample}: the duration of a frame changed in a step is applied before the next one, the
 * walking sprite follows it, and the saved journal replays on a copy of the file to the same bytes (REQ-DOC-001,
 * REQ-EDIT-004, REQ-EDIT-007).
 */
final class SheetReloadExampleTest
{
    /**
     * Writes bytes into memory.
     *
     * @param memory The memory provider.
     * @param key The key.
     * @param bytes The bytes.
     * @throws IOException If the bytes cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, byte[] bytes) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(bytes);
        }
    }

    /**
     * Before the change the walk changes frame about every six steps; after it the sprite stays on its frame; the
     * sprite and the sheet hold the new duration.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider files = new MemoryProvider();
        write(files, SheetReloadExample.IMAGE, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        write(files, SheetReloadExample.HERO, SheetReloadExample.HERO_FILE.getBytes(StandardCharsets.UTF_8));
        final MemoryProvider storage = new MemoryProvider();

        final SheetReloadExample.Result result = SheetReloadExample.run(new Resources(files),
                                                                        new RecordingBackend(),
                                                                        storage,
                                                                        new Log());

        assertEquals(3, result.switchesBefore());
        assertEquals(0, result.switchesAfter());
        assertEquals(SheetReloadExample.SLOW, result.spriteDuration());
        assertEquals(SheetReloadExample.SLOW, result.sheetDuration());

        final Journal journal = new SaveStore(storage).read(LiveEditor.JOURNAL,
                                                            (key, data) -> Journal.read(data, key.path()));
        final Resources resources = new Resources(files);
        final EditDocument copy = EditDocument.open(SheetReloadExample.HERO_FILE.getBytes(StandardCharsets.UTF_8),
                                                    SheetReloadExample.HERO,
                                                    new EditFormat(SheetLoader.FORMAT,
                                                                                   SheetLoader.getSchema(),
                                                                                   (root, res, key) -> root.asObject()),
                                                    resources);
        final ReplayResult replay = journal.replay(List.of(copy));

        assertEquals(1, journal.size());
        assertTrue(replay.isComplete());
        assertTrue(new String(copy.toBytes(), StandardCharsets.UTF_8).contains("\"frameDuration\": 100"));
    }
}
