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
package com.b3dgs.lionengine.platform.web;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformContract;
import com.b3dgs.lionengine.platform.PlatformEvent;

/**
 * Binds the {@link PlatformContract} to the web platform on the JVM, over a page set by the test (REQ-PLATFORM-009,
 * ADR-0545).
 */
final class WebPlatformContractTest extends PlatformContract
{
    /** Page of each platform. */
    private final Map<Platform, FakePage> pages = new ConcurrentHashMap<>();

    @Override
    protected Platform createPlatform(int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        final boolean sized = request != null && request.windowSize() != null;
        final FakePage page = new FakePage(sized ? request.windowSize().width() : logicalWidth,
                                           sized ? request.windowSize().height() : logicalHeight,
                                           true);
        final Platform platform = new WebPlatform(page,
                                                  logicalWidth,
                                                  logicalHeight,
                                                  request,
                                                  (level, message, error) ->
                                                  {
                                                      // Not read.
                                                  },
                                                  true);
        pages.put(platform, page);
        return platform;
    }

    @Override
    protected void post(Platform platform, PlatformEvent.Kind kind)
    {
        final FakePage page = pages.get(platform);
        switch (kind)
        {
            case BACKGROUND -> page.setVisible(false);
            case FOREGROUND -> page.setVisible(true);
            case FOCUS_LOST -> page.getListener().onFocusChanged(false);
            case FOCUS_GAINED -> page.getListener().onFocusChanged(true);
            default -> ((WebPlatform) platform).receive(kind, page.getWidth(), page.getHeight());
        }
    }

    @Override
    protected void resize(Platform platform, int surfaceWidth, int surfaceHeight)
    {
        pages.get(platform).setSize(surfaceWidth, surfaceHeight);
    }

    @Override
    protected void frame(Platform platform)
    {
        ((WebPlatform) platform).frame();
    }
}
