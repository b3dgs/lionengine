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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.WindowConstants;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.editor.EditorRegistry;

/**
 * Test of views of the engine shown in a window (tag {@code platform}, desktop-editor.md, "Views of the engine",
 * ADR-0364): two views in the tabs of a window, iterated by the timer on the Swing event thread; the view shown runs
 * and shows the frame of its scene, the view of the hidden tab is not iterated.
 */
@Tag("platform")
final class ViewWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Steps the view shown must run. */
    private static final long STEPS = 10L;
    /** Opaque red. */
    private static final int RED = 0xFFFF0000;
    /** Opaque green. */
    private static final int GREEN = 0xFF00FF00;

    /**
     * Runs a task on the Swing event thread and waits for its result.
     *
     * @param <T> The type of the result.
     * @param task The task.
     * @return The result.
     * @throws InterruptedException If interrupted while waiting.
     * @throws ExecutionException If the task failed.
     * @throws TimeoutException If the task did not end in time.
     */
    private static <T> T onEdt(Callable<T> task) throws InterruptedException, ExecutionException, TimeoutException
    {
        final FutureTask<T> future = new FutureTask<>(task);
        EventQueue.invokeLater(future);
        return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Waits until a condition, read on the Swing event thread, holds; each read waits for the events queued before it,
     * the ticks of the timer included.
     *
     * @param condition The condition.
     * @return {@code true} if it held before the timeout.
     * @throws Exception If the event thread fails or times out.
     */
    private static boolean await(Callable<Boolean> condition) throws Exception
    {
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        boolean held = onEdt(condition).booleanValue();
        while (!held && System.nanoTime() < deadline)
        {
            Thread.onSpinWait();
            held = onEdt(condition).booleanValue();
        }
        return held;
    }

    /** The timer of the views. */
    private ViewTimer timer;
    /** The view of the tab shown. */
    private ViewPanel shown;
    /** The view of the hidden tab. */
    private ViewPanel hidden;
    /** The window. */
    private JFrame frame;

    /**
     * Requires a display.
     */
    @BeforeEach
    void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the views of the editor");
    }

    /**
     * Stops the timer, closes the views and the window.
     *
     * @throws Exception If the window cannot be closed.
     */
    @AfterEach
    void close() throws Exception
    {
        onEdt(() ->
        {
            if (timer != null)
            {
                timer.stop();
                shown.close();
                hidden.close();
                frame.dispose();
            }
            return Boolean.TRUE;
        });
    }

    /**
     * Opens the window with its two views, and starts the timer.
     *
     * @return {@code true} when done.
     */
    private Boolean open()
    {
        final EditorRegistry registry = new EditorRegistry();
        shown = new ViewPanel(registry, backend -> new SquareScene(backend, RED, 0, 4), System::nanoTime, new Log());
        hidden = new ViewPanel(registry, backend -> new SquareScene(backend, GREEN, 0, 4), System::nanoTime, new Log());
        final JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("shown", shown);
        tabs.addTab("hidden", hidden);
        frame = new JFrame("views");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.add(tabs);
        frame.setSize(EditorRegistry.DEFAULT_LOGICAL_WIDTH, EditorRegistry.DEFAULT_LOGICAL_HEIGHT);
        frame.setVisible(true);
        timer = new ViewTimer();
        timer.add(shown);
        timer.add(hidden);
        timer.start();
        return Boolean.TRUE;
    }

    /**
     * Test the views in a window: the view shown runs, its frame shows the square at the column of its step, the
     * hidden view runs nothing.
     *
     * @throws Exception If the event thread fails or times out.
     */
    @Test
    void testShown() throws Exception
    {
        onEdt(this::open);
        assertTrue(await(() -> Boolean.valueOf(shown.getView().getSteps() >= STEPS)));
        assertTrue(onEdt(() -> Boolean.valueOf(shown.isShowing())).booleanValue());
        onEdt(() ->
        {
            shown.getView().pause();
            return Boolean.TRUE;
        });

        // The pause applies at the next tick, whose frame shows the square at the column of the last step.
        assertTrue(await(() -> Boolean.valueOf(shown.getFrame().getRGB((int) shown.getView().getSteps(), 4) == RED)));
        assertEquals(0L, onEdt(() -> Long.valueOf(hidden.getView().getSteps())).longValue());
        assertEquals(0xFF000000, onEdt(() -> Integer.valueOf(hidden.getFrame().getRGB(0, 4))).intValue());
    }
}
