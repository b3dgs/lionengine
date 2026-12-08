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

import java.util.List;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.LineBackendContract;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binds the line contract of the {@code render-api} test JAR to the OpenGL renderer on a real desktop context: the
 * pixels of the entries given a line table, the plane of the perspective floor, and of the line scroll, exactly for an
 * opaque texel of an untinted entry at full opacity and for a line scroll, and within 2 units per channel for a
 * translucent texel, a tint, an alpha or a blend mode (ADR-0256, ADR-0260, REQ-FLOOR-002, REQ-FLOOR-003,
 * REQ-RASTER-002).
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglLineContractTest extends LineBackendContract
{
    /** Largest difference per channel of a translucent, tinted, faded or blended pixel (ADR-0196). */
    private static final int TOLERANCE = 2;
    /** Time given to the window system to accept GLFW again, in nanoseconds. */
    private static final long OPEN_NANOS = 2_000_000_000L;
    /** Pause between two attempts to open a platform, in nanoseconds. */
    private static final long RETRY_NANOS = 50_000_000L;

    /**
     * Skips the suite where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
    }

    /**
     * Opens the platform of a backend, trying until the window system answers, for at most {@link #OPEN_NANOS}: under
     * {@code xvfb-run} the X server resets when its last client leaves, which closing the previous platform is.
     *
     * @param request The display request.
     * @return The platform, not started.
     */
    private static LwjglPlatform open(DisplayRequest request)
    {
        final long start = System.nanoTime();
        LwjglPlatform opened = null;
        while (opened == null)
        {
            try
            {
                opened = new LwjglPlatform(WIDTH, HEIGHT, request, LwjglFixtures.SINK, new LwjglGlfw(), true);
            }
            catch (final IllegalStateException exception)
            {
                if (System.nanoTime() - start > OPEN_NANOS)
                {
                    throw exception;
                }
                LockSupport.parkNanos(RETRY_NANOS);
            }
        }
        return opened;
    }

    /** Platform of the last backend, {@code null} once closed. */
    private LwjglPlatform platform;

    /**
     * Closes the platform of the last backend.
     */
    @AfterEach
    void close()
    {
        if (platform != null)
        {
            platform.close();
            platform = null;
        }
    }

    @Override
    protected RenderBackend createBackend()
    {
        close();
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          new WindowSize(WIDTH, HEIGHT),
                                                          ScalingPolicy.FIT,
                                                          List.of());
        platform = open(request);
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources(new FakeResourceProvider(false)));
        platform.attach(backend);
        platform.start(new ManualLoopDriver(), new InboxSpy());
        return backend;
    }

    @Override
    protected int getTolerance()
    {
        return TOLERANCE;
    }
}
