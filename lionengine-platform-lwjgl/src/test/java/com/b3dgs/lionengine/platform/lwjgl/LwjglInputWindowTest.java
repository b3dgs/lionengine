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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryUtil;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;

/**
 * The input hook of the LWJGL platform in a real GLFW window (platform test, ADR-0129, REQ-IN-002): keys, mouse buttons
 * and cursor moves posted to the display by an AWT robot reach the input listeners through the GLFW callbacks, the
 * cursor in device pixels at the scale of the window, and the focus taken by another window too. The frames run on the
 * test thread, which created the platform.
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglInputWindowTest
{
    /** Longest wait of an event, in nanoseconds. */
    private static final long TIMEOUT_NANOS = 5_000_000_000L;
    /** Cursor x in the window content, in screen coordinates. */
    private static final int CURSOR_X = 10;
    /** Cursor y in the window content, in screen coordinates. */
    private static final int CURSOR_Y = 20;
    /** Size of the window that takes the focus, in screen coordinates. */
    private static final int OTHER_SIZE = 64;

    /**
     * Skips the test where GLFW or the AWT robot cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
    }

    /** Calls received by the listener. */
    private final List<String> calls = new ArrayList<>();
    /** Robot of the test, {@code null} before its start. */
    private DisplayRobot robot;
    /** Platform of the test. */
    private LwjglPlatform platform;

    /**
     * Ends the robot, and closes the platform, its window and GLFW.
     */
    @AfterEach
    void closePlatform()
    {
        if (robot != null)
        {
            robot.close();
        }
        if (platform != null)
        {
            platform.close();
        }
    }

    /**
     * Returns the scale of a window as the platform measures it: device pixels per screen coordinate on each axis, the
     * ratio of its framebuffer to its size ({@code 1} under Xvfb, {@code 2} on a Retina screen of macOS).
     *
     * @param window The window.
     * @return The horizontal and vertical scales.
     */
    private static double[] getScale(long window)
    {
        final int[] width = new int[1];
        final int[] height = new int[1];
        final int[] pixelsWidth = new int[1];
        final int[] pixelsHeight = new int[1];
        GLFW.glfwGetWindowSize(window, width, height);
        GLFW.glfwGetFramebufferSize(window, pixelsWidth, pixelsHeight);
        return new double[]
        {
            pixelsWidth[0] / (double) width[0], pixelsHeight[0] / (double) height[0]
        };
    }

    /**
     * Runs frames until a call is received, or fails after the timeout.
     *
     * @param expected The expected call.
     */
    private void await(String expected)
    {
        await(() -> calls.contains(expected), expected);
    }

    /**
     * Runs frames until a condition holds, or fails after the timeout.
     *
     * @param condition The condition.
     * @param description The description of the condition, for the failure.
     */
    private void await(BooleanSupplier condition, String description)
    {
        final long deadline = System.nanoTime() + TIMEOUT_NANOS;
        while (!condition.getAsBoolean())
        {
            if (System.nanoTime() > deadline)
            {
                throw new AssertionError("Not received: " + description + " in " + calls);
            }
            platform.iterate();
            GLFW.glfwWaitEventsTimeout(0.01);
        }
    }

    /**
     * Keys, mouse buttons, cursor moves, the cursor exit and the focus taken by another window reach the listener, the
     * cursor in device pixels from the window content.
     *
     * @throws IOException If the robot cannot be started.
     */
    @Test
    void testRobot() throws IOException
    {
        platform = new LwjglPlatform(320, 240, LwjglFixtures.WINDOWED, LwjglFixtures.SINK, new LwjglGlfw(), true);
        platform.addInputListener(new Recorder(calls));
        platform.start(new ManualLoopDriver(), new InboxSpy());
        final long window = platform.getWindow().getHandle();
        await(() -> GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE, "focus");
        robot = DisplayRobot.start();

        robot.keyPress(KeyEvent.VK_SPACE);
        await("key " + GLFW.GLFW_KEY_SPACE + " true");
        robot.keyRelease(KeyEvent.VK_SPACE);
        await("key " + GLFW.GLFW_KEY_SPACE + " false");
        // The robot presses the key that prints a letter, GLFW tells its place: E has the same one on the QWERTY, QWERTZ
        // and AZERTY layouts.
        robot.keyPress(KeyEvent.VK_E);
        robot.keyRelease(KeyEvent.VK_E);
        await("key " + GLFW.GLFW_KEY_E + " false");
        assertTrue(calls.contains("key " + GLFW.GLFW_KEY_E + " true"), calls::toString);

        final int[] x = new int[1];
        final int[] y = new int[1];
        GLFW.glfwGetWindowPos(window, x, y);
        // The robot moves in screen coordinates; the listener gets device pixels (twice as many on a Retina screen).
        final double[] scale = getScale(window);
        robot.mouseMove(x[0] + CURSOR_X, y[0] + CURSOR_Y);
        await("cursor " + CURSOR_X * scale[0] + ' ' + CURSOR_Y * scale[1]);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        await("button " + GLFW.GLFW_MOUSE_BUTTON_LEFT + " false");
        robot.mousePress(InputEvent.BUTTON3_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);
        await("button " + GLFW.GLFW_MOUSE_BUTTON_RIGHT + " false");
        robot.mousePress(InputEvent.BUTTON2_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON2_DOWN_MASK);
        await("button " + GLFW.GLFW_MOUSE_BUTTON_MIDDLE + " false");
        robot.mouseMove(x[0] - 1, y[0] - 1);
        await("exit");

        GLFW.glfwDefaultWindowHints();
        final long other = GLFW.glfwCreateWindow(OTHER_SIZE, OTHER_SIZE, "", MemoryUtil.NULL, MemoryUtil.NULL);
        try
        {
            GLFW.glfwFocusWindow(other);
            await("focus false");
        }
        finally
        {
            GLFW.glfwDestroyWindow(other);
        }
    }

    /**
     * Listener recording its calls as text.
     */
    private static final class Recorder implements LwjglInputListener
    {
        /** Calls of the listener. */
        private final List<String> calls;

        /**
         * Creates the listener.
         *
         * @param calls The calls of the listener.
         */
        Recorder(List<String> calls)
        {
            this.calls = calls;
        }

        @Override
        public void onKey(int key, boolean pressed)
        {
            calls.add("key " + key + ' ' + pressed);
        }

        @Override
        public void onCharacter(int codePoint)
        {
            calls.add("char " + codePoint);
        }

        @Override
        public void onErase()
        {
            calls.add("erase");
        }

        @Override
        public void onComposition(String text, int caret)
        {
            calls.add("composition " + text + ' ' + caret);
        }

        @Override
        public void onMouseButton(int button, boolean pressed)
        {
            calls.add("button " + button + ' ' + pressed);
        }

        @Override
        public void onCursorMoved(double x, double y)
        {
            calls.add("cursor " + x + ' ' + y);
        }

        @Override
        public void onCursorExited()
        {
            calls.add("exit");
        }

        @Override
        public void onFocusChanged(boolean focused)
        {
            calls.add("focus " + focused);
        }
    }
}
