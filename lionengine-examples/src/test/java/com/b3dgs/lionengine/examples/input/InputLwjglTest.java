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
package com.b3dgs.lionengine.examples.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.AWTException;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Plays {@link InputLwjgl} in a real GLFW window drawn with OpenGL, with an AWT robot (platform test, REQ-DOC-001,
 * REQ-IN-002, REQ-IN-004, ADR-0129): the game runs on the test thread, the robot on another one.
 */
final class InputLwjglTest
{
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Pause between two checks, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Delay of the robot after each action, in milliseconds. */
    private static final int ROBOT_DELAY = 10;
    /** Log line of the jump. */
    private static final String JUMP = "Hero jumps: 1";
    /** Log line of the shot. */
    private static final String SHOT = "Hero shots: 1";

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
     * In a real window: space pressed by the robot makes the hero jump once, and a click at the center of the screen,
     * where the platform centers the window, fires at the center of the logical frame; the robot then stops the loop.
     *
     * @throws AWTException If the robot cannot be created.
     * @throws InterruptedException If interrupted.
     */
    @Tag("platform")
    @Tag("lwjgl")
    @DisabledOnOs(value = OS.MAC,
                  disabledReason = "The AWT robot and a GLFW window cannot share a JVM on macOS: "
                                   + "GLFW hangs once AWT started (ADR-0167)")
    @Test
    void testWindow() throws AWTException, InterruptedException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the robot");
        final List<String> lines = new CopyOnWriteArrayList<>();
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);
        final InputLwjgl.Game game;
        try
        {
            game = InputLwjgl.create(log);
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final AtomicBoolean focused = new AtomicBoolean();
        game.platform().addFocusListener(focused::set);
        final Robot robot = new Robot();
        robot.setAutoDelay(ROBOT_DELAY);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread player = new Thread(() ->
        {
            try
            {
                play(robot, focused, lines);
            }
            catch (final AssertionError | RuntimeException exception)
            {
                failure.set(exception);
            }
            finally
            {
                game.wiring().getLoop().stop();
            }
        }, "robot");
        player.start();
        game.run();
        player.join();

        assertNull(failure.get(), () -> failure.get() + " " + lines);
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertEquals(List.of(JUMP, SHOT, "Hero aim in pixels: 160 120"), lines);
        assertTrue(game.input().isAttached());
    }

    /**
     * Plays the game with the robot: a jump, then a shot at the center of the screen.
     *
     * @param robot The robot.
     * @param focused Whether the window has the focus.
     * @param lines The log lines of the game.
     */
    private static void play(Robot robot, AtomicBoolean focused, List<String> lines)
    {
        await(focused::get, "focus");
        robot.keyPress(KeyEvent.VK_SPACE);
        robot.keyRelease(KeyEvent.VK_SPACE);
        await(() -> lines.contains(JUMP), JUMP);
        final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                                                    .getDefaultScreenDevice()
                                                    .getDefaultConfiguration()
                                                    .getBounds();
        robot.mouseMove(screen.x + screen.width / 2, screen.y + screen.height / 2);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        await(() -> lines.contains(SHOT), SHOT);
    }
}
