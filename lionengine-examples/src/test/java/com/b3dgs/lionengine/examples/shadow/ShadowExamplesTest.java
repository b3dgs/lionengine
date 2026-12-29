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
package com.b3dgs.lionengine.examples.shadow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.List;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedLight;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link CaveExample} and {@link ShadowPanel} on the recording backend of {@code test-support} and draws them with
 * the software renderer (REQ-DOC-001, REQ-SPRITE-023).
 */
final class ShadowExamplesTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Horizontal place of the torch. */
    private static final float TORCH_X = 84.0F;
    /** Vertical place of the torch. */
    private static final float TORCH_Y = 90.0F;

    /**
     * Draws a frame with the software renderer.
     *
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @param scene Adds the entries of the frame.
     * @return The pixels of the logical frame.
     */
    private static int[] draw(int width, int height, BiConsumer<AwtRenderBackend, CommandBuffer> scene)
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          null,
                                                          ScalingPolicy.INTEGER,
                                                          List.of());
        final HeadlessPlatform platform = new HeadlessPlatform(width, height, request, new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        final CommandBuffer commands = new CommandBuffer(width, height, 1);
        scene.accept(backend, commands);
        backend.present(commands);
        final int[] pixels = new int[width * height];
        backend.capture(FrameSource.LOGICAL, pixels);
        return pixels;
    }

    /**
     * The lighting has the walls, the crate at the angle it is drawn, and the door; the gem casts no shadow.
     */
    @Test
    void testCave()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CaveExample cave = new CaveExample(backend);
        final CommandBuffer commands = CaveExample.createCommands();
        cave.update(0.5);
        cave.render(commands, TORCH_X, TORCH_Y);
        backend.present(commands);
        cave.close();

        final RecordedStage stage = backend.getStages(0).get(0);
        assertEquals(CaveExample.AMBIENT, stage.ambient());
        assertEquals(List.of(true, true, false), stage.lights().stream().map(RecordedLight::shadowed).toList());
        assertEquals(CaveExample.TORCH_SIZE, stage.lights().get(0).size());
        assertEquals(3, stage.occluders().size());
        assertTrue(stage.occluders().get(0).edges().size() > 4 * 4);
        assertEquals(CaveExample.CRATE_X, stage.occluders().get(1).x());
        assertEquals(CaveExample.CRATE_Y, stage.occluders().get(1).y());
        assertEquals(10.0F, stage.occluders().get(1).rotation());
        backend.getLastFrame().forEach(command -> assertFalse(backend.isAlive(command.getTexture())));
    }

    /**
     * The room behind the rocks stays dark, but in front of the open door.
     */
    @Test
    void testCavePixels()
    {
        final int[] frame = draw(CaveExample.WIDTH, CaveExample.HEIGHT, (backend, commands) ->
        {
            final CaveExample cave = new CaveExample(backend);
            cave.render(commands, TORCH_X, TORCH_Y);
        });

        final int red = frame[100 * CaveExample.WIDTH + 84] >> 16 & 0xFF;
        final int hidden = frame[40 * CaveExample.WIDTH + 36] >> 16 & 0xFF;
        assertTrue(red > 100, "Lit: " + red);
        assertTrue(hidden < 16, "Behind the rocks: " + hidden);
    }

    /**
     * The panel drawn by the software renderer is as expected, and a panel without shadow is not.
     */
    @Test
    void testPanel()
    {
        final int[] frame = draw(ShadowPanel.WIDTH, ShadowPanel.HEIGHT, (backend, commands) ->
        {
            final ShadowPanel panel = new ShadowPanel(backend);
            panel.render(commands, 0, 0);
        });

        assertEquals("", ShadowPanel.check(frame, ShadowPanel.WIDTH, 0, 0));
        assertFalse(ShadowPanel.check(new int[frame.length], ShadowPanel.WIDTH, 0, 0).isEmpty());
    }

    /**
     * Frames of the cave allocate nothing once the shapes fit.
     */
    @Test
    void testNoAllocation()
    {
        final CaveExample cave = new CaveExample(new RecordingBackend());
        final CommandBuffer commands = CaveExample.createCommands();
        final Runnable frames = () ->
        {
            for (int i = 0; i < 200; i++)
            {
                commands.clear();
                cave.update(0.01);
                cave.render(commands, (float) (i % CaveExample.WIDTH), TORCH_Y);
            }
        };
        frames.run();

        final long allocated = AllocationMeasure.steadyState(frames, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
