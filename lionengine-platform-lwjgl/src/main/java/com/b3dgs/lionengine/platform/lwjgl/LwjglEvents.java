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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PlatformEventHandler;
import com.b3dgs.lionengine.platform.PostedPlatformEvent;

/**
 * Converter of the window events of GLFW into platform events posted to the inbox of the loop (ADR-0018, ADR-0124): a
 * framebuffer resize is a surface resize, the focus gives the focus events, and iconifying and restoring the window go
 * to the background and come back to the foreground. The platform posts its close requests and its first surface size
 * through it too. The key, mouse button, cursor and focus events go to the input listeners of the platform at once,
 * during the poll (ADR-0129).
 */
final class LwjglEvents implements Glfw.Receiver
{
    /** Platform that applies the events. */
    private final LwjglPlatform platform;
    /** Inbox of the loop. */
    private final Inbox inbox;
    /** Input of the window. */
    private final LwjglInput input;
    /** Applies the delivered events on the platform. */
    private final PlatformEventHandler handler;

    /**
     * Creates the converter of a started platform.
     *
     * @param platform The platform that applies the events.
     * @param inbox The inbox of the loop.
     * @param input The input of the window.
     */
    LwjglEvents(LwjglPlatform platform, Inbox inbox, LwjglInput input)
    {
        this.platform = platform;
        this.inbox = inbox;
        this.input = input;
        handler = event -> platform.deliver(event.getKind(), event.getSurfaceWidth(), event.getSurfaceHeight());
    }

    /**
     * Posts an event with the surface size after it.
     *
     * @param kind The kind of event.
     * @param surfaceWidth The surface width in device pixels.
     * @param surfaceHeight The surface height in device pixels.
     */
    void post(PlatformEvent.Kind kind, int surfaceWidth, int surfaceHeight)
    {
        inbox.post(new PostedPlatformEvent(handler, kind, surfaceWidth, surfaceHeight));
    }

    /**
     * Posts an event that keeps the surface size.
     *
     * @param kind The kind of event.
     */
    void post(PlatformEvent.Kind kind)
    {
        post(kind, platform.getSurfaceWidth(), platform.getSurfaceHeight());
    }

    @Override
    public void onResize(int width, int height)
    {
        post(PlatformEvent.Kind.SURFACE_RESIZED, width, height);
    }

    @Override
    public void onFocus(boolean focused)
    {
        post(focused ? PlatformEvent.Kind.FOCUS_GAINED : PlatformEvent.Kind.FOCUS_LOST);
        input.focus(focused);
    }

    @Override
    public void onIconify(boolean iconified)
    {
        post(iconified ? PlatformEvent.Kind.BACKGROUND : PlatformEvent.Kind.FOREGROUND);
    }

    @Override
    public void onKey(int key, int action)
    {
        input.key(key, action);
    }

    @Override
    public void onCharacter(int codePoint)
    {
        input.character(codePoint);
    }

    @Override
    public void onMouseButton(int button, int action)
    {
        input.button(button, action);
    }

    @Override
    public void onCursorPosition(double x, double y)
    {
        input.cursor(x, y);
    }

    @Override
    public void onCursorEnter(boolean entered)
    {
        input.enter(entered);
    }

    @Override
    public void onScroll(double xOffset, double yOffset)
    {
        input.scroll(xOffset, yOffset);
    }
}
