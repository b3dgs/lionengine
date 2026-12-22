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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A steady frame of the LWJGL platform, the window events, the close flag, the OpenGL drawing of the entries and the
 * swap, allocates nothing (platform test, ADR-0030, ADR-0208).
 *
 * <p>
 * The module runs its tests without escape analysis ({@code -XX:-DoEscapeAnalysis}, ADR-0208): an object that a binding
 * call creates and that only the JIT compiler would remove is counted.
 * </p>
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglFrameAllocationTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Entries drawn in each frame. */
    private static final int ENTRIES = 8;
    /** Size of the texture of the entries, in pixels. */
    private static final int TEXTURE_SIZE = 4;
    /** Frames of a measured round: one allocation per frame exceeds the tolerance. */
    private static final int FRAMES = 40;
    /** Allocation tolerance of a steady-state round, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Skips the test where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
    }

    /** Platform of the test. */
    private LwjglPlatform platform;

    /**
     * Closes the platform, its window and GLFW.
     */
    @AfterEach
    void closePlatform()
    {
        if (platform != null)
        {
            platform.close();
        }
    }

    /**
     * Frames drawing entries with a scaling filter, then frames drawing nothing, allocate nothing, measured in steady
     * state by {@link AllocationMeasure}.
     */
    @Test
    void testFrameAllocatesNothing()
    {
        platform = new LwjglPlatform(WIDTH,
                                     HEIGHT,
                                     new DisplayRequest(ScreenMode.WINDOWED,
                                                        null,
                                                        new WindowSize(WIDTH * 2, HEIGHT * 2),
                                                        ScalingPolicy.INTEGER,
                                                        List.of(OutputFilter.BILINEAR)),
                                     LwjglFixtures.SINK,
                                     new LwjglGlfw(),
                                     true);
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources(new FakeResourceProvider(false)));
        platform.attach(backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 2);
        final int texture = backend.getTextureStore()
                                   .create(TEXTURE_SIZE, TEXTURE_SIZE, new int[TEXTURE_SIZE * TEXTURE_SIZE]);
        for (int i = 0; i < ENTRIES; i++)
        {
            commands.add(texture, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE).position((float) i, (float) i).layer(i % 2);
        }
        final DrawingDriver driver = new DrawingDriver(backend, commands);
        platform.start(driver, new InboxSpy());
        final Runnable round = () ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                platform.iterate();
            }
        };

        final long drawing = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);
        driver.drawing = false;
        final long empty = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(drawing < ALLOCATION_TOLERANCE, () -> "Allocated bytes while drawing: " + drawing);
        assertTrue(empty < ALLOCATION_TOLERANCE, () -> "Allocated bytes without drawing: " + empty);
    }

    /**
     * Loop driver presenting the same commands at each iteration while drawing.
     */
    private static final class DrawingDriver implements LoopDriver
    {
        /** Recorded control requests. */
        private final ManualLoopDriver manual = new ManualLoopDriver();
        /** Backend presenting the commands. */
        private final GlRenderBackend backend;
        /** Commands of each frame. */
        private final CommandBuffer commands;
        /** {@code true} to present the commands at each iteration. */
        private boolean drawing = true;

        /**
         * Creates the driver.
         *
         * @param backend The backend.
         * @param commands The commands of each frame.
         */
        DrawingDriver(GlRenderBackend backend, CommandBuffer commands)
        {
            this.backend = backend;
            this.commands = commands;
        }

        @Override
        public void iterate()
        {
            manual.iterate();
            if (drawing)
            {
                backend.present(commands);
            }
        }

        @Override
        public boolean isRunning()
        {
            return manual.isRunning();
        }

        @Override
        public void pause()
        {
            manual.pause();
        }

        @Override
        public void resume()
        {
            manual.resume();
        }

        @Override
        public void dropLag()
        {
            manual.dropLag();
        }

        @Override
        public void stop()
        {
            manual.stop();
        }

        @Override
        public void setTimeScale(double scale)
        {
            manual.setTimeScale(scale);
        }
    }
}
