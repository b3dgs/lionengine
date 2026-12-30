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

import java.nio.charset.StandardCharsets;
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
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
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
    /** File of the shader. */
    private static final ResourceKey SHADER = new ResourceKey("shaders/amount.frag");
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

    /**
     * Returns the resources holding the shader of the tests.
     *
     * @return The resources.
     */
    private static Resources resources()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(SHADER, "vec4 shade(vec2 p, vec4 c) { return c * amount; }".getBytes(StandardCharsets.UTF_8));
        return new Resources(provider);
    }

    /**
     * Creates a material whose shader has a parameter.
     *
     * @param backend The backend.
     * @return The material.
     */
    private static Material material(GlRenderBackend backend)
    {
        final CustomShader shader = new CustomShader()
        {
            @Override
            public ResourceKey getFragmentShader()
            {
                return SHADER;
            }

            @Override
            public List<FilterParameter> getParameters()
            {
                return List.of(new FilterParameter("amount", 1.0F, 0.0F, 1.0F));
            }
        };
        backend.registerShader(shader);
        return new Material(shader);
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
     * Frames drawing entries and a light with its shadows, with a scaling filter, then frames drawing nothing, allocate
     * nothing, measured in steady state by {@link AllocationMeasure}.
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
        final GlRenderBackend backend = new GlRenderBackend(platform, resources());
        platform.attach(backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 2);
        final int texture = backend.getTextureStore()
                                   .create(TEXTURE_SIZE, TEXTURE_SIZE, new int[TEXTURE_SIZE * TEXTURE_SIZE]);
        for (int i = 0; i < ENTRIES; i++)
        {
            commands.add(texture, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE).position((float) i, (float) i).layer(i % 2);
        }
        final Mesh mesh = Mesh.grid(2, 2, TEXTURE_SIZE, TEXTURE_SIZE);
        final int target = backend.getTextureStore().createTarget(TEXTURE_SIZE, TEXTURE_SIZE);
        commands.add(texture, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE).mesh(mesh, WrapMode.REPEAT);
        commands.add(target, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE).material(material(backend));
        final int indexMap = backend.getTextureStore()
                                    .createIndexMap(0,
                                                    0,
                                                    TEXTURE_SIZE,
                                                    TEXTURE_SIZE,
                                                    1,
                                                    new byte[TEXTURE_SIZE * TEXTURE_SIZE]);
        final int palette = backend.getTextureStore().createLinePalette(1, 1, new int[1]);
        commands.add(texture, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE)
                .material(material(backend))
                .mesh(mesh, WrapMode.CLAMP)
                .raster(indexMap, palette);
        commands.lighting(1, 0x404040);
        commands.light(8.0F, 8.0F, 40.0F, 0xFFFFFF, 1.0F).lightSize(2.0F);
        commands.occluder(Occluder.rectangle(-2.0, -2.0, 4.0, 4.0), 20.0F, 16.0F, 30.0F);
        final DrawingDriver driver = new DrawingDriver(backend, commands, target);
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
        /** Texture drawn into at each iteration. */
        private final int target;
        /** Commands drawn into it. */
        private final CommandBuffer content = new CommandBuffer(TEXTURE_SIZE, TEXTURE_SIZE, 1);
        /** {@code true} to present the commands at each iteration. */
        private boolean drawing = true;

        /**
         * Creates the driver.
         *
         * @param backend The backend.
         * @param commands The commands of each frame.
         * @param target The texture drawn into.
         */
        DrawingDriver(GlRenderBackend backend, CommandBuffer commands, int target)
        {
            this.backend = backend;
            this.commands = commands;
            this.target = target;
        }

        @Override
        public void iterate()
        {
            manual.iterate();
            if (drawing)
            {
                backend.drawOver(target, content);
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
