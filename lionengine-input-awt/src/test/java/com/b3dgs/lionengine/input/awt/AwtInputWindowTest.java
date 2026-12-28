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
package com.b3dgs.lionengine.input.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.AWTException;
import java.awt.Canvas;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test of the AWT input in a real window of the AWT platform, driven by a {@link Robot} (platform test, REQ-IN-002,
 * REQ-IN-003, REQ-IN-004, ADR-0097, ADR-0098): the native key and mouse events, and the mouse position converted to
 * logical-frame pixels, reach the game loop's update steps.
 */
@Tag(AwtInputFixtures.PLATFORM)
final class AwtInputWindowTest
{
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);
    /**
     * Longest wait for a step to see the pointer at the position of a move while the test looks for the canvas, in
     * nanoseconds: the delivery of one event, with a wide margin.
     */
    private static final long CONFIRM_NANOS = TimeUnit.MILLISECONDS.toNanos(500L);
    /** Delay of the robot after each event, in milliseconds. */
    private static final int ROBOT_DELAY = 20;
    /** Action of the space key. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Action of the left pointer button. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Tolerance of the mouse position, in logical-frame pixels: one device pixel of rounding at scale 1. */
    private static final double POSITION_TOLERANCE = 1.0;
    /**
     * Smallest offset of the robot from the center of the canvas while the test looks for the canvas, in screen
     * pixels: far enough that a pointer already at the center (where the virtual display starts it) cannot pass for
     * the robot's.
     */
    private static final int MARK = 8;
    /** Number of distinct offsets of the robot while the test looks for the canvas, one more pixel each. */
    private static final int OFFSETS = 4;
    /** Tolerance of the position seen while the test looks for the canvas, below one pixel: offsets differ by one. */
    private static final double OFFSET_TOLERANCE = 0.25;
    /** Distance of the robot from the canvas when it leaves it, in screen pixels. */
    private static final int OUTSIDE = 20;

    /**
     * Skips the tests without display.
     */
    @BeforeAll
    static void requireDisplay()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
    }

    /**
     * Waits until a condition holds.
     *
     * @param condition The condition.
     * @param message The failure message.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If an AWT task of the condition fails.
     */
    private static void await(Condition condition, String message)
            throws InterruptedException, InvocationTargetException
    {
        final long end = System.nanoTime() + TIMEOUT;
        while (!condition.holds())
        {
            assertTrue(System.nanoTime() < end, message);
            LockSupport.parkNanos(RETRY_NANOS);
        }
    }

    /**
     * Returns the window of the canvas once shown.
     *
     * @param canvas The canvas.
     * @return The window, {@code null} if not shown yet.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the check fails.
     */
    private static Window window(Canvas canvas) throws InterruptedException, InvocationTargetException
    {
        final AtomicReference<Window> window = new AtomicReference<>();
        EventQueue.invokeAndWait(() ->
        {
            final Container parent = canvas.getParent();
            if (parent instanceof final Window opened && opened.isShowing())
            {
                window.set(opened);
            }
        });
        return window.get();
    }

    /**
     * Returns where the canvas may be on the screen, read on the event thread: for an even call, the location AWT
     * reports; for an odd call, the location of a window placed as {@code AwtWindow} places it
     * ({@code setLocationRelativeTo(null)}: centered on the center point of the screen).
     *
     * <p>
     * {@code AwtWindow} packs the window, which creates it at {@code (0, 0)}, then centers and shows it. Without a
     * window manager (the virtual display of the CI), AWT can keep reporting {@code (0, 0)} for the window and the
     * canvas while the window is shown centered: measured in 3 runs of 25 on {@code xvfb-run}, the AWT bounds staying
     * at {@code (0, 0)} for ten seconds while the canvas was at {@code (480, 392)}. A robot sent to the reported
     * location then misses the canvas, as the single click of the earlier version of this test did on the CI.
     * </p>
     *
     * @param canvas The canvas.
     * @param move The index of the call.
     * @return The location of the top-left corner of the canvas, in screen pixels.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the read fails.
     */
    private static Point origin(Canvas canvas, int move) throws InterruptedException, InvocationTargetException
    {
        final AtomicReference<Point> origin = new AtomicReference<>();
        EventQueue.invokeAndWait(() ->
        {
            if ((move & 1) == 0)
            {
                origin.set(canvas.getLocationOnScreen());
            }
            else
            {
                final Point center = GraphicsEnvironment.getLocalGraphicsEnvironment().getCenterPoint();
                final Container window = canvas.getParent();
                final Point inWindow = canvas.getLocation();
                origin.set(new Point(center.x - window.getWidth() / 2 + inWindow.x,
                                     center.y - window.getHeight() / 2 + inWindow.y));
            }
        });
        return origin.get();
    }

    /**
     * Moves the robot near the center of the canvas, at one of its possible locations, and keeps that location once a
     * step saw the pointer at the position of this move.
     *
     * <p>
     * Each move is {@value #MARK} to {@value #MARK} + 3 pixels right of the center, one pixel more at each call in
     * turn, so that a step that saw an earlier move, delivered late, cannot confirm the location of this one.
     * </p>
     *
     * <p>
     * The step is awaited at most {@link #CONFIRM_NANOS}, so that a wrong location costs a bounded time and the next
     * call tries the other one. {@code Robot.waitForIdle()} is not used: on the virtual display, while AWT reported a
     * stale window location, it blocked from a third of a second to nearly three seconds per call.
     * </p>
     *
     * @param robot The robot.
     * @param canvas The canvas.
     * @param move The index of the call.
     * @param pointer The pointer seen by the last step: horizontal and vertical position, {@code 1} if inside.
     * @param found The location of the canvas on the screen, set once confirmed.
     * @return {@code true} once a step saw the pointer inside, at the position of this move.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If reading the location fails.
     */
    private static boolean findCanvas(Robot robot,
                                      Canvas canvas,
                                      int move,
                                      AtomicReference<double[]> pointer,
                                      AtomicReference<Point> found)
            throws InterruptedException, InvocationTargetException
    {
        final Point origin = origin(canvas, move);
        final int offset = MARK + move % OFFSETS;
        robot.mouseMove(origin.x + canvas.getWidth() / 2 + offset, origin.y + canvas.getHeight() / 2 + MARK);
        final long end = System.nanoTime() + CONFIRM_NANOS;
        boolean confirmed = isAt(pointer.get(), offset);
        while (!confirmed && System.nanoTime() < end)
        {
            LockSupport.parkNanos(RETRY_NANOS);
            confirmed = isAt(pointer.get(), offset);
        }
        if (confirmed)
        {
            found.set(origin);
        }
        return confirmed;
    }

    /**
     * Tells whether a step saw the pointer inside, at the position of a move while the test looks for the canvas.
     *
     * @param seen The pointer seen by the last step: horizontal and vertical position, {@code 1} if inside.
     * @param offset The offset of the move right of the center, in screen pixels.
     * @return {@code true} if the pointer is inside, at the position of the move.
     */
    private static boolean isAt(double[] seen, int offset)
    {
        return seen[2] > 0.0
               && Math.abs(seen[0] - (AwtInputFixtures.WIDTH / 2.0 + offset)) < OFFSET_TOLERANCE
               && Math.abs(seen[1] - (AwtInputFixtures.HEIGHT / 2.0 + MARK)) < OFFSET_TOLERANCE;
    }

    /**
     * Tells whether the canvas has the keyboard focus, asking for it otherwise.
     *
     * @param canvas The canvas.
     * @return {@code true} if it has the focus.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the check fails.
     */
    private static boolean focus(Canvas canvas) throws InterruptedException, InvocationTargetException
    {
        final AtomicBoolean focused = new AtomicBoolean();
        EventQueue.invokeAndWait(() ->
        {
            focused.set(canvas.isFocusOwner());
            if (!focused.get())
            {
                canvas.requestFocus();
            }
        });
        return focused.get();
    }

    /**
     * A mouse click and a key press in the window are each seen by exactly one step; the mouse at the center of the
     * canvas is at the center of the logical frame, inside, and outside once it left the canvas.
     *
     * @throws AWTException If the robot cannot be created.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If an AWT task fails.
     */
    @Test
    void testRobot() throws AWTException, InterruptedException, InvocationTargetException
    {
        final AwtPlatform platform = new AwtPlatform(AwtInputFixtures.WIDTH,
                                                     AwtInputFixtures.HEIGHT,
                                                     AwtInputFixtures.REQUEST,
                                                     AwtInputFixtures.SINK);
        final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                     .bind(FIRE, PointerButton.LEFT)
                                                                     .build());
        final AtomicInteger jumps = new AtomicInteger();
        final AtomicInteger shots = new AtomicInteger();
        final AtomicReference<double[]> pointer = new AtomicReference<>(new double[3]);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            state.advance();
            jumps.addAndGet(state.wasPressed(JUMP) ? 1 : 0);
            shots.addAndGet(state.wasPressed(FIRE) ? 1 : 0);
            pointer.set(new double[]
            {
                state.getPointerX(0), state.getPointerY(0), state.isPointerInside(0) ? 1.0 : 0.0
            });
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        final AwtInput input = new AwtInput(platform, loop.getInbox());
        input.attach(state);
        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        final Thread thread = new Thread(() -> platform.start(loop, loop.getInbox()));
        thread.start();
        try
        {
            await(() -> window(canvas) != null, "Window not shown in time");
            final Robot robot = new Robot();
            robot.setAutoDelay(ROBOT_DELAY);
            final AtomicInteger moves = new AtomicInteger();
            final AtomicReference<Point> origin = new AtomicReference<>();
            await(() -> findCanvas(robot, canvas, moves.getAndIncrement(), pointer, origin),
                  "Canvas not found in time");

            final Point center = new Point(origin.get().x + canvas.getWidth() / 2,
                                           origin.get().y + canvas.getHeight() / 2);
            robot.mouseMove(center.x, center.y);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            await(() -> shots.get() > 0, "Click not seen in time");
            await(() -> pointer.get()[2] > 0.0, "Pointer not inside in time");
            assertEquals(AwtInputFixtures.WIDTH / 2.0, pointer.get()[0], POSITION_TOLERANCE);
            assertEquals(AwtInputFixtures.HEIGHT / 2.0, pointer.get()[1], POSITION_TOLERANCE);

            await(() -> focus(canvas), "Canvas not focused in time");
            robot.keyPress(KeyEvent.VK_SPACE);
            robot.keyRelease(KeyEvent.VK_SPACE);
            await(() -> jumps.get() > 0, "Key not seen in time");
            robot.mouseMove(center.x + canvas.getWidth() / 2 + OUTSIDE, center.y);
            await(() -> pointer.get()[2] < 1.0, "Pointer not outside in time");
            // Before the end: the closed inbox rejects the focus loss of the window that closes, which counts as a drop.
            assertEquals(0L, input.getDroppedCount());
        }
        finally
        {
            final Window window = window(canvas);
            if (window != null)
            {
                EventQueue.invokeAndWait(() -> window.dispatchEvent(new WindowEvent(window,
                                                                                    WindowEvent.WINDOW_CLOSING)));
            }
            thread.join(TimeUnit.NANOSECONDS.toMillis(TIMEOUT));
        }

        assertFalse(thread.isAlive());
        assertEquals(1, shots.get());
        assertEquals(1, jumps.get());
    }

    /**
     * A key held while the window loses the focus to another window is released, with a released edge seen by
     * exactly one step, while the key is still physically down.
     *
     * @throws AWTException If the robot cannot be created.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If an event-thread task failed.
     */
    @Test
    void testFocusLost() throws AWTException, InterruptedException, InvocationTargetException
    {
        final AwtPlatform platform = new AwtPlatform(AwtInputFixtures.WIDTH,
                                                     AwtInputFixtures.HEIGHT,
                                                     AwtInputFixtures.REQUEST,
                                                     AwtInputFixtures.SINK);
        final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        final AtomicInteger down = new AtomicInteger();
        final AtomicInteger released = new AtomicInteger();
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            state.advance();
            down.set(state.isDown(JUMP) ? 1 : 0);
            released.addAndGet(state.wasReleased(JUMP) ? 1 : 0);
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        final AwtInput input = new AwtInput(platform, loop.getInbox());
        input.attach(state);
        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        final Thread thread = new Thread(() -> platform.start(loop, loop.getInbox()));
        thread.start();
        final AtomicReference<Frame> other = new AtomicReference<>();
        final Robot robot = new Robot();
        robot.setAutoDelay(ROBOT_DELAY);
        try
        {
            await(() -> window(canvas) != null, "Window not shown in time");
            await(() -> focus(canvas), "Canvas not focused in time");
            robot.keyPress(KeyEvent.VK_SPACE);
            await(() -> down.get() > 0, "Key not seen in time");

            EventQueue.invokeAndWait(() ->
            {
                final Frame frame = new Frame("other");
                frame.setSize(OUTSIDE, OUTSIDE);
                frame.setVisible(true);
                other.set(frame);
            });
            await(() -> takeFocus(other.get(), canvas), "Focus not lost in time");
            await(() -> released.get() > 0, "Release not seen in time");
            assertEquals(0, down.get());
            robot.keyRelease(KeyEvent.VK_SPACE);
            // Before the end: the closed inbox rejects the focus loss of the window that closes, which counts as a drop.
            assertEquals(0L, input.getDroppedCount());
        }
        finally
        {
            robot.keyRelease(KeyEvent.VK_SPACE);
            final Frame frame = other.get();
            if (frame != null)
            {
                EventQueue.invokeAndWait(frame::dispose);
            }
            final Window window = window(canvas);
            if (window != null)
            {
                EventQueue.invokeAndWait(() -> window.dispatchEvent(new WindowEvent(window,
                                                                                    WindowEvent.WINDOW_CLOSING)));
            }
            thread.join(TimeUnit.NANOSECONDS.toMillis(TIMEOUT));
        }

        assertFalse(thread.isAlive());
        assertEquals(1, released.get());
    }

    /**
     * Gives the focus to another window until the canvas lost it.
     *
     * @param frame The other window.
     * @param canvas The canvas.
     * @return {@code true} once the canvas is no longer the focus owner.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the event-thread task failed.
     */
    private static boolean takeFocus(Frame frame, Canvas canvas) throws InterruptedException, InvocationTargetException
    {
        final AtomicBoolean lost = new AtomicBoolean();
        EventQueue.invokeAndWait(() ->
        {
            lost.set(!canvas.isFocusOwner());
            if (!lost.get())
            {
                frame.toFront();
                frame.requestFocus();
            }
        });
        return lost.get();
    }

    /**
     * Condition checked by {@link #await(Condition, String)}.
     */
    @FunctionalInterface
    private interface Condition
    {
        /**
         * Checks the condition.
         *
         * @return {@code true} if it holds.
         * @throws InterruptedException If interrupted.
         * @throws InvocationTargetException If an AWT task fails.
         */
        boolean holds() throws InterruptedException, InvocationTargetException;
    }
}
