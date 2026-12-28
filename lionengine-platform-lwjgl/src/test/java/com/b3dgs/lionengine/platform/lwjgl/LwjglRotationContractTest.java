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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.RotationBackendContract;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binding of the {@link RotationBackendContract} suite on the OpenGL renderer over the OpenGL 2.1 context of a real GLFW
 * window: the rotated pixels are those the driver drew, read through the capture (platform test, ADR-0557,
 * REQ-SPRITE-019). Each backend has its own platform, opened as by {@link LwjglRenderBackendContractTest} and closed
 * before the next one.
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglRotationContractTest extends RotationBackendContract
{
    /**
     * Skips the suite where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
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
        platform = LwjglRenderBackendContractTest.open(request);
        final GlRenderBackend backend = new GlRenderBackend(platform,
                                                            new Resources(new FakeResourceProvider(false)));
        platform.attach(backend);
        platform.start(new ManualLoopDriver(), new InboxSpy());
        return backend;
    }

    @Override
    protected boolean isGpu()
    {
        return true;
    }
}
