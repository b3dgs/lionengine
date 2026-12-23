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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.AWTException;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryUtil;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * The GLFW adapter in a real window of the LWJGL platform (platform test, REQ-IN-002, REQ-IN-004, REQ-IN-005,
 * ADR-0129): an AWT robot posts keys, mouse buttons and cursor moves to the display, GLFW reports them to the platform,
 * and each reaches the input state of the game; a focus taken by another window releases a held key. The game runs on
 * the test thread, which created the platform; the robot plays from another thread, and stops the loop at the end.
 */
@Tag(GlfwInputWindowTest.PLATFORM)
@DisabledOnOs(value = OS.MAC,
              disabledReason = "The AWT robot and a GLFW window cannot share a JVM on macOS: "
                               + "GLFW hangs once AWT started (ADR-0167)")
final class GlfwInputWindowTest
{
    /** Tag of the tests that need a display (docs/testing.md). */
    static final String PLATFORM = "platform";

    /** Longest wait of a change, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Pause between two checks, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Delay of the robot after each action, in milliseconds. */
    private static final int ROBOT_DELAY = 10;
    /** Horizontal move of the cursor, in screen coordinates. */
    private static final int MOVE_X = 20;
    /** Vertical move of the cursor, in screen coordinates. */
    private static final int MOVE_Y = 10;
    /** Largest difference between a pointer position and its expected value, in logical-frame pixels. */
    private static final double TOLERANCE = 1.0E-6;
    /** Size of the window that takes the focus, in screen coordinates. */
    private static final int OTHER_SIZE = 64;
    /** Action bound to space. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Action bound to the left shift key. */
    private static final Action WALK = new Action(1, "walk", ActionKind.DIGITAL);
    /** Action bound to the left pointer button. */
    private static final Action FIRE = new Action(2, "fire", ActionKind.DIGITAL);
    /** Action bound to the right pointer button. */
    private static final Action AIM = new Action(3, "aim", ActionKind.DIGITAL);
    /** Bindings of the test. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                  .bind(WALK, Key.SHIFT_LEFT)
                                                                  .bind(FIRE, PointerButton.LEFT)
                                                                  .bind(AIM, PointerButton.RIGHT)
                                                                  .build();

    /**
     * Waits until a condition holds.
     *
     * @param condition The condition.
     * @param description What is waited for, for the failure.
     * @throws AssertionError If the condition does not hold in time.
     */
    private static void await(BooleanSupplier condition, String description)
    {
        final long end = System.nanoTime() + TIMEOUT;
        while (!condition.getAsBoolean())
        {
            if (System.nanoTime() > end)
            {
                throw new AssertionError("Not seen in time: " + description);
            }
            LockSupport.parkNanos(PAUSE_NANOS);
        }
    }

    /**
     * Keys by position, mouse buttons, the cursor converted to the logical frame and the release on a focus loss, from
     * the display to the input state.
     *
     * @throws AWTException If the robot cannot be created.
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRobot() throws AWTException, InterruptedException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the robot");
        final LwjglPlatform platform;
        try
        {
            platform = new LwjglPlatform(GlfwInputFixtures.WIDTH,
                                         GlfwInputFixtures.HEIGHT,
                                         new DisplayRequest(ScreenMode.WINDOWED,
                                                            null,
                                                            null,
                                                            ScalingPolicy.FIT,
                                                            List.of()),
                                         GlfwInputFixtures.SINK);
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final Game game = new Game(platform);
        final Robot robot = new Robot();
        robot.setAutoDelay(ROBOT_DELAY);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread player = new Thread(() ->
        {
            try
            {
                play(robot, game);
            }
            catch (final AssertionError | RuntimeException exception)
            {
                failure.set(exception);
            }
            finally
            {
                robot.keyRelease(KeyEvent.VK_SPACE);
                game.loop.stop();
            }
        }, "robot");
        player.start();
        platform.start(game.loop, game.loop.getInbox());
        player.join();

        assertNull(failure.get(), () -> String.valueOf(failure.get()));
        // The letter depends on the layout of the system: W on a US one, Z on a French one
        assertNotNull(game.character);
        assertEquals(1, game.character.length());
        assertEquals(LoopState.STOPPED, game.loop.getState());
        assertEquals(0L, game.input.getDroppedCount());
    }

    /**
     * Plays the game with the robot.
     *
     * @param robot The robot.
     * @param game The game.
     */
    private static void play(Robot robot, Game game)
    {
        await(game.focused::get, "focus");
        robot.keyPress(KeyEvent.VK_SPACE);
        await(() -> game.isDown(JUMP), "space pressed");
        robot.keyRelease(KeyEvent.VK_SPACE);
        await(() -> !game.isDown(JUMP), "space released");
        robot.keyPress(KeyEvent.VK_SHIFT);
        await(() -> game.isDown(WALK), "left shift pressed");
        robot.keyRelease(KeyEvent.VK_SHIFT);
        await(() -> !game.isDown(WALK), "left shift released");

        final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                                                    .getDefaultScreenDevice()
                                                    .getDefaultConfiguration()
                                                    .getBounds();
        final int centerX = screen.x + screen.width / 2;
        final int centerY = screen.y + screen.height / 2;
        robot.mouseMove(centerX, centerY);
        await(game::isInside, "cursor inside");
        final double startX = game.pointerX;
        final double startY = game.pointerY;
        // The robot moves in screen coordinates: the pointer moves by as many logical pixels times the measured ratio
        // (1 under Xvfb, 2 on a Retina screen of macOS with this window).
        final double endX = startX + MOVE_X * game.logicalPerUnitX;
        final double endY = startY + MOVE_Y * game.logicalPerUnitY;
        robot.mouseMove(centerX + MOVE_X, centerY + MOVE_Y);
        await(() -> isNear(game.pointerX, endX) && isNear(game.pointerY, endY),
              "cursor moved to " + endX + ", " + endY + " from " + startX + ", " + startY);

        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        await(() -> game.isDown(FIRE), "left button pressed");
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        await(() -> !game.isDown(FIRE), "left button released");
        robot.mousePress(InputEvent.BUTTON3_DOWN_MASK);
        await(() -> game.isDown(AIM), "right button pressed");
        robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);
        await(() -> !game.isDown(AIM), "right button released");

        robot.keyPress(KeyEvent.VK_SPACE);
        await(() -> game.isDown(JUMP), "space held");
        game.steal.set(true);
        await(() -> !game.focused.get(), "focus lost");
        await(() -> !game.isDown(JUMP), "space released by the focus loss");
    }

    /**
     * Tells whether a pointer position is its expected value, within {@link #TOLERANCE}.
     *
     * @param actual The position.
     * @param expected The expected position.
     * @return {@code true} if near.
     */
    private static boolean isNear(double actual, double expected)
    {
        return Math.abs(actual - expected) < TOLERANCE;
    }

    /**
     * Game of the test: its input state, the adapter, and what the robot thread reads of the state after each step.
     */
    private static final class Game
    {
        /** Input state, on the loop thread. */
        private final InputState state = new InputState(BINDINGS);
        /** Whether each action is down after the last step, by action id. */
        private final boolean[] down = new boolean[BINDINGS.getActions().size()];
        /** Whether the window has the focus. */
        private final AtomicBoolean focused = new AtomicBoolean();
        /** Request to give the focus to another window, from the robot thread. */
        private final AtomicBoolean steal = new AtomicBoolean();
        /** Game loop. */
        private final GameLoop loop;
        /** Adapter. */
        private final GlfwInput input;
        /** Mouse x after the last step, in logical-frame pixels. */
        private volatile double pointerX;
        /** Mouse y after the last step, in logical-frame pixels. */
        private volatile double pointerY;
        /** Whether the mouse is inside the frame after the last step. */
        private volatile boolean inside;
        /** Whether the ratios below are measured, on the loop thread. */
        private boolean measured;
        /** Logical-frame pixels per horizontal screen coordinate, measured at the first step. */
        private volatile double logicalPerUnitX;
        /** Logical-frame pixels per vertical screen coordinate, measured at the first step. */
        private volatile double logicalPerUnitY;
        /** What the W key prints under the layout of the system, read at the first step. */
        private volatile String character;
        /** Steps published to the robot thread. */
        private final AtomicInteger steps = new AtomicInteger();

        /**
         * Wires the game on a platform.
         *
         * @param platform The platform, not started.
         */
        Game(LwjglPlatform platform)
        {
            loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step -> update(), (alpha, delta) ->
            {
                // Nothing drawn.
            });
            input = new GlfwInput(platform, loop.getInbox());
            input.attach(state);
            platform.addFocusListener(focused::set);
        }

        /**
         * Advances the state and publishes it; gives the focus to another window when asked, on the loop thread
         * where GLFW runs.
         */
        private void update()
        {
            if (!measured)
            {
                measure();
                character = input.getKeyCharacter(Key.W);
                measured = true;
            }
            state.advance();
            final List<Action> actions = BINDINGS.getActions();
            for (int i = 0; i < actions.size(); i++)
            {
                final Action action = actions.get(i);
                down[action.id()] = state.isDown(action);
            }
            pointerX = state.getPointerX(GlfwListener.MOUSE);
            pointerY = state.getPointerY(GlfwListener.MOUSE);
            inside = state.isPointerInside(GlfwListener.MOUSE);
            if (steal.getAndSet(false))
            {
                GLFW.glfwDefaultWindowHints();
                final long other = GLFW.glfwCreateWindow(OTHER_SIZE, OTHER_SIZE, "", MemoryUtil.NULL, MemoryUtil.NULL);
                GLFW.glfwFocusWindow(other);
            }
            steps.incrementAndGet();
        }

        /**
         * Measures the logical-frame pixels per screen coordinate of the window of the current context, on the loop
         * thread: the device pixels per screen coordinate (framebuffer over window size, as the platform measures
         * them) over the {@code FIT} scale of the logical frame in the framebuffer.
         */
        private void measure()
        {
            final long window = GLFW.glfwGetCurrentContext();
            final int[] width = new int[1];
            final int[] height = new int[1];
            final int[] pixelsWidth = new int[1];
            final int[] pixelsHeight = new int[1];
            GLFW.glfwGetWindowSize(window, width, height);
            GLFW.glfwGetFramebufferSize(window, pixelsWidth, pixelsHeight);
            final double fit = Math.min(pixelsWidth[0] / (double) GlfwInputFixtures.WIDTH,
                                        pixelsHeight[0] / (double) GlfwInputFixtures.HEIGHT);
            logicalPerUnitX = pixelsWidth[0] / (double) width[0] / fit;
            logicalPerUnitY = pixelsHeight[0] / (double) height[0] / fit;
        }

        /**
         * Tells whether an action was down after the last step.
         *
         * @param action The action.
         * @return {@code true} if down.
         */
        boolean isDown(Action action)
        {
            return steps.get() > 0 && down[action.id()];
        }

        /**
         * Tells whether the mouse was inside the frame after the last step.
         *
         * @return {@code true} if inside.
         */
        boolean isInside()
        {
            return inside;
        }
    }
}
