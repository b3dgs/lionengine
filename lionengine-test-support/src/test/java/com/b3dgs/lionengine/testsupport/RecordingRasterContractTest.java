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
package com.b3dgs.lionengine.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RasterBackendContract;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Test the raster resources of {@link RecordingBackend} against the raster contract of the {@code render-api} test
 * JAR, and their records (ADR-0245, REQ-TEST-001, REQ-RASTER-001).
 */
final class RecordingRasterContractTest extends RasterBackendContract
{
    @Override
    protected RenderBackend createBackend()
    {
        return new RecordingBackend();
    }

    /**
     * The recording backend draws no pixel: the checks of the pixels are skipped.
     */
    @Override
    protected boolean isDrawn()
    {
        return false;
    }

    /**
     * An index map is recorded with its rectangle, its number of colors and its shared slots, until it is released; it
     * is not a texture.
     */
    @Test
    void testIndexMapRecords()
    {
        final RecordingBackend backend = new RecordingBackend();
        final byte[] slots =
        {
            0, 1, 2, 3, 4, 0
        };
        final int indexMap = backend.createIndexMap(2, 1, 3, 2, 4, slots);

        assertEquals(new RecordedIndexMap(2, 1, 3, 2, 4), backend.getIndexMap(indexMap));
        assertSame(slots, backend.getSlots(indexMap));
        assertNull(backend.getLinePalette(indexMap));
        assertNull(backend.getLineColors(indexMap));
        assertFalse(backend.isAlive(indexMap));
        assertNull(backend.getPixels(indexMap));
        assertFalse(backend.isPrepared(indexMap));

        backend.prepare(indexMap);
        assertTrue(backend.isPrepared(indexMap));

        backend.release(indexMap);
        assertNull(backend.getIndexMap(indexMap));
        assertNull(backend.getSlots(indexMap));
        assertFalse(backend.isPrepared(indexMap));
        assertThrows(IllegalArgumentException.class, () -> backend.createIndexMap(0, 0, 3, 2, 3, slots));
        assertEquals(indexMap + 1, backend.create(1, 1, new int[1]));
    }

    /**
     * A line palette is recorded with its sizes, its shared colors and the number of its updates, until it is
     * released; it is not a texture.
     */
    @Test
    void testLinePaletteRecords()
    {
        final RecordingBackend backend = new RecordingBackend();
        final int[] rgb = new int[8];
        final int linePalette = backend.createLinePalette(4, 2, rgb);

        assertEquals(new RecordedLinePalette(4, 2, 0), backend.getLinePalette(linePalette));
        assertSame(rgb, backend.getLineColors(linePalette));
        assertNull(backend.getIndexMap(linePalette));
        assertNull(backend.getSlots(linePalette));
        assertFalse(backend.isAlive(linePalette));

        backend.update(linePalette);
        backend.update(linePalette);
        backend.prepare(linePalette);
        assertEquals(new RecordedLinePalette(4, 2, 2), backend.getLinePalette(linePalette));
        assertTrue(backend.isPrepared(linePalette));

        backend.release(linePalette);
        assertNull(backend.getLinePalette(linePalette));
        assertNull(backend.getLineColors(linePalette));
        assertFalse(backend.isPrepared(linePalette));
        assertThrows(IllegalArgumentException.class, () -> backend.createLinePalette(4, 3, rgb));
        assertEquals(linePalette + 1, backend.createLinePalette(4, 2, rgb));
    }

    /**
     * Each recorded command gives the raster of its entry, as written: no raster by default, and the handles of an
     * entry with one, alive or not.
     */
    @Test
    void testCommandRecords()
    {
        final RecordingBackend backend = new RecordingBackend();
        final int texture = backend.create(1, 1, new int[1]);
        final CommandBuffer commands = new CommandBuffer(16, 16, 2);
        commands.add(texture, 0, 0, 1, 1);
        commands.add(texture, 0, 0, 1, 1).raster(7, 9);

        backend.present(commands);

        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(CommandBuffer.NO_RASTER, frame.get(0).getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, frame.get(0).getLinePalette());
        assertEquals(7, frame.get(1).getIndexMap());
        assertEquals(9, frame.get(1).getLinePalette());
    }
}
