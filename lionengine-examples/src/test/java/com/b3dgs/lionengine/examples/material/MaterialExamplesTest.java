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
package com.b3dgs.lionengine.examples.material;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link DissolveExample}, {@link FlagExample}, {@link MinimapExample} and {@link GroundExample} on the recording
 * backend of {@code test-support} (REQ-DOC-001, REQ-SPRITE-020, REQ-SPRITE-021, REQ-SPRITE-022, REQ-RASTER-001).
 */
final class MaterialExamplesTest
{
    /** Logical frame width of the tests. */
    private static final int WIDTH = 160;
    /** Logical frame height of the tests. */
    private static final int HEIGHT = 120;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** Backend of the tests. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Buffer of the frames. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

    /**
     * One orb has the material, with the amount of the time; it is no longer drawn at the end.
     */
    @Test
    void testDissolve()
    {
        final ImageCache cache = new ImageCache(new Resources(new MemoryProvider()), backend);
        final DissolveExample example = new DissolveExample(backend, cache);
        example.update(DissolveExample.DURATION / 2.0);
        example.render(commands);
        backend.present(commands);

        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(2, frame.size());
        assertNull(frame.get(0).getMaterial());
        assertEquals(List.of(Float.valueOf(0.5F)), frame.get(1).getMaterial().values());
        assertTrue(backend.isAlive(frame.get(1).getMaterial().detail()));
        assertTrue(backend.prepareShader(frame.get(1).getMaterial().shader()));

        example.update(DissolveExample.DURATION);
        assertTrue(example.isGone());
        commands.clear();
        example.render(commands);
        assertEquals(1, commands.size());
        example.close();
        assertFalse(backend.isAlive(frame.get(1).getTexture()));
    }

    /**
     * The file of the shader is packaged and defines the function the engine calls.
     */
    @Test
    void testDissolveFile()
    {
        final byte[] bytes = DissolveShader.createResources().readBytes(DissolveShader.FILE, 4096);
        assertTrue(new String(bytes, StandardCharsets.UTF_8).contains("vec4 shade(vec2 pixel, vec4 color)"));
    }

    /**
     * The side of the pole stays in place while the others move; waving allocates nothing.
     */
    @Test
    void testFlag()
    {
        final FlagExample flag = new FlagExample(backend);
        flag.render(commands, 10.0F, 5.0F);
        backend.present(commands);
        final Mesh first = backend.getLastFrame().get(0).getMesh();
        commands.clear();
        flag.update(0.25);
        flag.render(commands, 10.0F, 5.0F);
        backend.present(commands);
        final Mesh second = backend.getLastFrame().get(0).getMesh();

        assertEquals(WrapMode.CLAMP, backend.getLastFrame().get(0).getMeshWrap());
        assertEquals(0.0F, second.getY(0), 0.0F);
        assertEquals(FlagExample.HEIGHT, second.getY(FlagExample.COLUMNS + 1));
        assertTrue(Math.abs(first.getY(FlagExample.COLUMNS) - second.getY(FlagExample.COLUMNS)) > 1.0F);
        final long bytes = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 100; i++)
            {
                commands.clear();
                flag.update(0.01);
                flag.render(commands, 0.0F, 0.0F);
            }
        }, ALLOCATION_TOLERANCE);
        assertTrue(bytes <= ALLOCATION_TOLERANCE, "Allocated: " + bytes);
        flag.close();
    }

    /**
     * The ground is one entry with a mesh and a raster, a strip per line; moving forward changes the picture its strips
     * show, not their places, and allocates nothing.
     */
    @Test
    void testGround()
    {
        final GroundExample ground = new GroundExample(backend, 20);
        ground.render(commands, 10.0F, 20.0F);
        backend.present(commands);
        final RecordedCommand first = backend.getLastFrame().get(0);
        commands.clear();
        ground.update(0.25);
        ground.render(commands, 10.0F, 20.0F);
        backend.present(commands);
        final RecordedCommand second = backend.getLastFrame().get(0);

        assertEquals(1, backend.getLastFrame().size());
        assertEquals(WrapMode.REPEAT, first.getMeshWrap());
        assertEquals(GroundExample.HEIGHT * 2, first.getMesh().getTriangleCount());
        assertNotEquals(CommandBuffer.NO_RASTER, first.getIndexMap());
        assertNotEquals(CommandBuffer.NO_RASTER, first.getLinePalette());
        assertEquals(first.getMesh().getY(5), second.getMesh().getY(5), 0.0F);
        assertEquals(6.0F, second.getMesh().getV(5) - first.getMesh().getV(5), 0.001F);
        final long bytes = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 100; i++)
            {
                commands.clear();
                ground.update(0.01);
                ground.render(commands, 0.0F, 20.0F);
            }
        }, ALLOCATION_TOLERANCE);
        assertTrue(bytes <= ALLOCATION_TOLERANCE, "Allocated: " + bytes);
        ground.close();
        assertFalse(backend.isAlive(first.getTexture()));
        final int linePalette = first.getLinePalette();
        assertThrows(IllegalArgumentException.class, () -> backend.update(linePalette));
    }

    /**
     * The minimap is drawn at the first frame and after a change only; each frame shows it as one entry.
     */
    @Test
    void testMinimap()
    {
        final MinimapExample example = new MinimapExample(backend);
        assertFalse(backend.isDrawn(example.getMap()));
        example.render(commands, 100.0F, 10.0F, 3, 2);
        final List<RecordedCommand> drawing = backend.getDrawing(example.getMap());
        assertEquals(2, commands.size());
        example.render(commands, 100.0F, 10.0F, 3, 2);
        assertEquals(drawing, backend.getDrawing(example.getMap()));

        example.dig(4, 4);
        example.dig(5, 5);
        commands.clear();
        example.render(commands, 100.0F, 10.0F, 3, 2);
        assertEquals(drawing.size() - 1, backend.getDrawing(example.getMap()).size());
        assertNotNull(drawing.get(0));
        example.close();
        assertFalse(backend.isAlive(example.getMap()));
    }
}
