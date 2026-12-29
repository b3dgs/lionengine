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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.lwjgl.DisplayRobot;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Plays {@link InputLwjgl} in a real GLFW window drawn with OpenGL, with an AWT robot (platform test, REQ-DOC-001,
 * REQ-IN-002, REQ-IN-004, ADR-0129): the game runs on the test thread, the robot on another one.
 */
final class InputLwjglTest
{
    /** Aim logged at the center of the window, without its row. */
    private static final String AIM = "Hero aim in pixels: 160 ";
    /** Rows of the frame. */
    private static final int HEIGHT = InputLwjgl.HEIGHT;
    /** Largest distance between the center of the screen and the one of the window, in pixels. */
    private static final double MENU_BAR = 50.0;
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Pause between two checks, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(1L);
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
     * @throws IOException If the robot cannot be started.
     * @throws InterruptedException If interrupted.
     */
    @Tag("platform")
    @Tag("lwjgl")
    @Test
    void testWindow() throws IOException, InterruptedException
    {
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
        final DisplayRobot robot = DisplayRobot.start();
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
        robot.close();

        assertNull(failure.get(), () -> failure.get() + " " + lines);
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertEquals(List.of(JUMP, SHOT), lines.subList(0, 2));
        assertEquals(3, lines.size(), lines::toString);
        final String aim = lines.get(2);
        assertTrue(aim.startsWith(AIM), aim);
        // The window is centered in the work area, which a menu bar moves from the center of the screen
        assertEquals(HEIGHT / 2.0, Integer.parseInt(aim.substring(AIM.length())), MENU_BAR, aim);
        assertTrue(game.input().isAttached());
    }

    /**
     * Plays the game with the robot: a jump, then a shot at the center of the screen.
     *
     * @param robot The robot.
     * @param focused Whether the window has the focus.
     * @param lines The log lines of the game.
     */
    private static void play(DisplayRobot robot, AtomicBoolean focused, List<String> lines)
    {
        await(focused::get, "focus");
        robot.keyPress(KeyEvent.VK_SPACE);
        robot.keyRelease(KeyEvent.VK_SPACE);
        await(() -> lines.contains(JUMP), JUMP);
        robot.mouseMove(robot.getCenterX(), robot.getCenterY());
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        await(() -> lines.contains(SHOT), SHOT);
    }
}
