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
package com.b3dgs.lionengine.input.glfw;

import java.util.List;
import java.util.function.Consumer;

import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglInputListener;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Shared values of the tests of the GLFW adapter: a headless platform for the presentation geometry, and a fake of the
 * input listener hook of the LWJGL platform, which keeps the listener so that the tests call it as GLFW would.
 */
final class GlfwInputFixtures
{
    /** Logical frame width. */
    static final int WIDTH = 320;
    /** Logical frame height. */
    static final int HEIGHT = 240;
    /** Log sink writing nothing. */
    static final LogSink SINK = (level, message, error) ->
    {
        // Nothing to write.
    };

    /** Names of the keys of a French layout, for a few keys; none for the others. */
    static final KeyNames NAMES = token -> switch (token)
    {
        case GLFW.GLFW_KEY_W -> "z";
        case GLFW.GLFW_KEY_1 -> "&";
        case GLFW.GLFW_KEY_2 -> String.valueOf((char) 0xE9);
        case GLFW.GLFW_KEY_MINUS -> String.valueOf((char) 0xDF);
        case GLFW.GLFW_KEY_GRAVE_ACCENT -> "^^";
        case GLFW.GLFW_KEY_KP_1 -> "1";
        case GLFW.GLFW_KEY_COMMA -> "";
        default -> null;
    };

    /**
     * Creates a started headless platform with a scaling policy, whose surface takes a size at once.
     *
     * @param policy The scaling policy.
     * @param surfaceWidth The surface width in device pixels.
     * @param surfaceHeight The surface height in device pixels.
     * @return The platform.
     */
    static HeadlessPlatform platform(ScalingPolicy policy, int surfaceWidth, int surfaceHeight)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH,
                                                               HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  policy,
                                                                                  List.of()),
                                                               SINK);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        platform.resize(surfaceWidth, surfaceHeight);
        inbox.deliverAll();
        return platform;
    }

    /**
     * Creates a started headless platform presenting the logical frame at the scale {@code 1} with {@code FIT}.
     *
     * @return The platform.
     */
    static HeadlessPlatform platform()
    {
        return platform(ScalingPolicy.FIT, WIDTH, HEIGHT);
    }

    /**
     * Fake of the input listener hook: keeps the listeners added.
     */
    static final class Hook implements Consumer<LwjglInputListener>
    {
        /** Listener added last, {@code null} if none. */
        private LwjglInputListener listener;
        /** Number of listeners added. */
        private int added;

        @Override
        public void accept(LwjglInputListener value)
        {
            listener = value;
            added++;
        }

        /**
         * Returns the listener added last.
         *
         * @return The listener, {@code null} if none.
         */
        LwjglInputListener getListener()
        {
            return listener;
        }

        /**
         * Returns the number of listeners added.
         *
         * @return The number of listeners.
         */
        int getAdded()
        {
            return added;
        }
    }

    /**
     * Private constructor.
     */
    private GlfwInputFixtures()
    {
        throw new AssertionError();
    }
}
