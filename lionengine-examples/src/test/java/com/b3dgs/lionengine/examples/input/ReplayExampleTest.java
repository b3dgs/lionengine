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
package com.b3dgs.lionengine.examples.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.resources.FileStorageProvider;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Test {@link ReplayExample} (REQ-DET-004, REQ-DOC-001).
 */
final class ReplayExampleTest
{
    /**
     * The replay read from the file ends where the run ended.
     *
     * @param folder The folder of the saves.
     */
    @Test
    void testRun(@TempDir Path folder)
    {
        final File root = folder.toFile();
        final ReplayExample.Result result = ReplayExample.run(new SaveStore(new FileStorageProvider(root)), new Log());

        assertEquals(result.live(), result.replayed());
        assertEquals(600, result.steps());
        assertEquals(-1, result.divergence());
        assertTrue(new File(root, ReplayExample.FILE.path()).length() < 1024L);
    }
}
