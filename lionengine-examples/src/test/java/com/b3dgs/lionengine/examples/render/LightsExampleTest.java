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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedLight;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link LightsExample} on the recording backend of {@code test-support} (REQ-DOC-001, REQ-SPRITE-016,
 * REQ-SPRITE-017, REQ-FILTER-009).
 */
final class LightsExampleTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Frames of the allocation measurement. */
    private static final int FRAMES = 1000;

    /** The recording backend. */
    private RecordingBackend backend;
    /** The image cache of the backend. */
    private ImageCache cache;

    /**
     * Creates the backend and the cache of each test.
     */
    @BeforeEach
    void prepare()
    {
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(new MemoryProvider()), backend);
    }

    /**
     * Normal maps are image-shaped: flat is {@code 0x8080FF}, the ball faces right on its right side, up on its top
     * and the viewer at its center, and the wall is flat in the middle of a brick and tilted on its bevel.
     */
    @Test
    void testArt()
    {
        assertEquals(0xFF8080FF, LightsArt.encode(0.0, 0.0));
        final int side = LightsArt.BALL_SIDE;
        final int center = LightsArt.ballNormals().getPixel(side / 2, side / 2);
        final int right = LightsArt.ballNormals().getPixel(side - 2, side / 2);
        final int top = LightsArt.ballNormals().getPixel(side / 2, 1);

        assertTrue((center >> 16 & 0xFF) >= 127 && (center >> 16 & 0xFF) <= 144);
        assertTrue((right >> 16 & 0xFF) > 200);
        assertTrue((top >> 8 & 0xFF) > 200);
        assertEquals(0, LightsArt.ballColors().getPixel(0, 0));
        assertEquals(0xFF8080FF, LightsArt.wallNormals().getPixel(8, 4));
        assertTrue((LightsArt.wallNormals().getPixel(1, 4) >> 16 & 0xFF) < 100);
        assertEquals(0xFF303030, LightsArt.wallColors().getPixel(0, 0));
    }

    /**
     * The world has the floor, the walls and the ball, the last two with their normal map; the effect then the
     * lighting follow it at the world layer, with the torch at the pointer; the glow and the display are above.
     */
    @Test
    void testRun()
    {
        final LightsExample room = new LightsExample(backend, cache);
        final CommandBuffer buffer = new CommandBuffer(LightsExample.WIDTH, LightsExample.HEIGHT, LightsExample.ENTRIES);
        room.renderWithEffect(buffer, 50.0F, 60.0F);
        backend.present(buffer);
        room.close();
        final List<RecordedCommand> frame = backend.getLastFrame();

        assertEquals(LightsExample.ENTRIES, frame.size());
        final RecordedCommand floor = frame.get(0);
        assertEquals(CommandBuffer.NO_NORMAL_MAP, floor.getNormalMap());
        assertEquals(LightsExample.FLOOR_TINT, floor.getTint());
        for (int i = 1; i <= LightsExample.WALLS + 1; i++)
        {
            assertEquals(LightsExample.WORLD_LAYER, frame.get(i).getLayer());
            assertNotEquals(CommandBuffer.NO_NORMAL_MAP, frame.get(i).getNormalMap());
            assertNotEquals(frame.get(i).getTexture(), frame.get(i).getNormalMap());
        }
        final RecordedCommand glow = frame.get(LightsExample.WALLS + 2);
        assertEquals(LightsExample.GLOW_LAYER, glow.getLayer());
        assertEquals(BlendMode.ADDITIVE, glow.getBlend());
        assertEquals(50.0F, glow.getX());
        assertEquals(60.0F, glow.getY());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, glow.getNormalMap());
        final RecordedCommand hud = frame.get(LightsExample.WALLS + 3);
        assertEquals(LightsExample.HUD_LAYER, hud.getLayer());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, hud.getNormalMap());

        final List<RecordedStage> stages = backend.getStages(0);
        assertEquals(2, stages.size());
        assertEquals(ScanlinesExample.SCANLINES, stages.get(0).filter());
        assertEquals(LightsExample.WORLD_LAYER, stages.get(0).layer());
        assertEquals(LightsExample.WORLD_LAYER, stages.get(1).layer());
        assertEquals(LightsExample.AMBIENT, stages.get(1).ambient());
        final List<RecordedLight> lights = stages.get(1).lights();
        assertEquals(1, lights.size());
        assertEquals(new RecordedLight(50.0F,
                                       60.0F,
                                       LightsExample.TORCH_RADIUS,
                                       LightsExample.TORCH_COLOR,
                                       LightsExample.TORCH_INTENSITY,
                                       LightsExample.TORCH_HEIGHT),
                     lights.get(0));
    }

    /**
     * The key turns the effect off: the frame has the lighting stage only.
     */
    @Test
    void testEffectOff()
    {
        LightsExample.run(backend, cache, 10.0F, 20.0F);

        assertEquals(1, backend.getStages(0).size());
        assertEquals(LightsExample.AMBIENT, backend.getStages(0).get(0).ambient());
    }

    /**
     * Closing releases every texture and image of the room, and the cache is empty again.
     */
    @Test
    void testClose()
    {
        final LightsExample room = new LightsExample(backend, cache);
        final CommandBuffer commands = new CommandBuffer(LightsExample.WIDTH, LightsExample.HEIGHT, LightsExample.ENTRIES);
        room.render(commands, 0.0F, 0.0F);
        backend.present(commands);
        final List<RecordedCommand> frame = backend.getLastFrame();

        room.close();

        for (final RecordedCommand command : frame)
        {
            assertFalse(backend.isAlive(command.getTexture()));
            assertFalse(backend.isAlive(command.getNormalMap()));
        }
        assertEquals(0, cache.size());
    }

    /**
     * Frames of the room allocate nothing once the buffer fits them, measured in steady state.
     */
    @Test
    void testFramesAllocateNothing()
    {
        final LightsExample room = new LightsExample(backend, cache);
        final CommandBuffer commands = new CommandBuffer(LightsExample.WIDTH, LightsExample.HEIGHT, LightsExample.ENTRIES);
        final long[] total = new long[1];
        total[0] = frames(room, commands);

        final long allocated = AllocationMeasure.steadyState(() -> total[0] = frames(room, commands),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0L);
        room.close();
    }

    /**
     * Renders many frames, the torch moving and the effect toggling.
     *
     * @param room The room.
     * @param commands The command buffer.
     * @return The number of entries added.
     */
    private static long frames(LightsExample room, CommandBuffer commands)
    {
        long total = 0L;
        for (int frame = 0; frame < FRAMES; frame++)
        {
            commands.clear();
            final float x = (float) (frame % LightsExample.WIDTH);
            final float y = (float) (frame % LightsExample.HEIGHT);
            if ((frame & 1) == 0)
            {
                room.renderWithEffect(commands, x, y);
            }
            else
            {
                room.render(commands, x, y);
            }
            total += commands.size();
        }
        return total;
    }
}
