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

import java.util.IdentityHashMap;
import java.util.Map;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformContract;
import com.b3dgs.lionengine.platform.PlatformEvent;

/**
 * Binding of the {@link PlatformContract} suite on the LWJGL platform over a fake GLFW, without natives nor display
 * (ADR-0045, ADR-0124).
 *
 * <p>
 * A close request is the close flag of the window, read at the next frame; the window events go through the receiver
 * of the window, as GLFW calls it during a poll; the context events, which GLFW never sends, are posted directly. The
 * frames run on the test thread, which created the platform.
 * </p>
 */
final class LwjglPlatformContractTest extends PlatformContract
{
    /** Fake GLFW of each platform of the test. */
    private final Map<Platform, FakeGlfw> fakes = new IdentityHashMap<>();

    /**
     * Returns the fake GLFW of a platform of the suite.
     *
     * @param platform The platform.
     * @return The fake.
     */
    private FakeGlfw glfw(Platform platform)
    {
        return fakes.get(platform);
    }

    @Override
    protected Platform createPlatform(int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = new LwjglPlatform(logicalWidth,
                                                         logicalHeight,
                                                         request,
                                                         LwjglFixtures.SINK,
                                                         glfw,
                                                         true);
        fakes.put(platform, glfw);
        return platform;
    }

    @Override
    protected void post(Platform platform, PlatformEvent.Kind kind)
    {
        final Glfw.Receiver receiver = glfw(platform).getReceiver();
        switch (kind)
        {
            case CLOSE_REQUESTED -> glfw(platform).requestClose();
            case FOCUS_GAINED -> receiver.onFocus(true);
            case FOCUS_LOST -> receiver.onFocus(false);
            case BACKGROUND -> receiver.onIconify(true);
            case FOREGROUND -> receiver.onIconify(false);
            default -> ((LwjglEvents) receiver).post(kind);
        }
    }

    @Override
    protected void resize(Platform platform, int surfaceWidth, int surfaceHeight)
    {
        glfw(platform).resize(surfaceWidth, surfaceHeight);
    }

    @Override
    protected void frame(Platform platform)
    {
        ((LwjglPlatform) platform).iterate();
    }
}
