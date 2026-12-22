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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link GameAttachmentExample}: the workspace attached, no file different, its change reloaded by the game
 * (REQ-DOC-001, REQ-EDIT-005, ADR-0403).
 */
final class GameAttachmentExampleTest
{
    /** The project folder. */
    @TempDir Path folder;

    /**
     * The events of the example, in order.
     *
     * @throws IOException If the example fails.
     */
    @Test
    void testRun() throws IOException
    {
        final List<String> events = GameAttachmentExample.run(folder.toFile(), new MemoryProvider(), new Log());

        assertEquals(List.of("attached example:game", "different 0", "reloaded " + GameAttachmentExample.RATE), events);
    }
}
