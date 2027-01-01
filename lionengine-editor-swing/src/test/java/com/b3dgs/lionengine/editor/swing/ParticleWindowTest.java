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
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.swing.JFrame;
import javax.swing.JSpinner;
import javax.swing.WindowConstants;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.PlatformRequirement;

/**
 * Test the tab of a particle file in a window (desktop-editor.md "The particle editor", ADR-0366): the shell opens the
 * dust file of the examples, the view of its preview is iterated by the timer of the shell while its tab is shown, its
 * particles drawn in the frame; a change of the rate in the inspector reaches the emitter; closing the views stops the
 * timer.
 */
@Tag("platform")
final class ParticleWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Steps the view shown must run. */
    private static final long STEPS = 30L;
    /** Rate after the change in the inspector, in particles per second. */
    private static final double NEW_RATE = 32.0;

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
     * Waits until a condition, read on the Swing event thread, holds.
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

    /** The shell. */
    private EditorShell shell;
    /** The window. */
    private JFrame frame;

    /**
     * Requires a display.
     */
    @BeforeEach
    void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the particle tab");
    }

    /**
     * Closes the views and the window.
     *
     * @throws Exception If the window cannot be closed.
     */
    @AfterEach
    void close() throws Exception
    {
        onEdt(() ->
        {
            if (frame != null)
            {
                shell.closeViews();
                frame.dispose();
            }
            return Boolean.TRUE;
        });
    }

    /**
     * Test the particle tab in a window.
     *
     * @param temp The copy of the project.
     * @throws Exception If the event thread fails or times out.
     */
    @Test
    void testParticleTab(@TempDir Path temp) throws Exception
    {
        final File dust = Projects.copyExamples(temp);
        final ParticleTab tab = onEdt(() ->
        {
            shell = new EditorShell(Projects.engine(), new EditorState(), new FakeDialogs());
            shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
            shell.openProject(List.of(temp.toFile()));
            shell.openFile(dust);
            frame = new JFrame("particles");
            frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            frame.add(shell.getLayout().getComponent());
            frame.setSize(1280, 720);
            frame.setVisible(true);
            return ParticleTab.of(shell.getTabs().getContent(dust));
        });

        assertTrue(await(() -> Boolean.valueOf(tab.getView().getView().getSteps() >= STEPS)));
        assertTrue(await(() -> Boolean.valueOf(tab.getPreview().getEmitter().getCount() > 0)));
        onEdt(() ->
        {
            ((JSpinner) KindsFile.find(tab.getComponent(), "/rate")).setValue(Double.valueOf(NEW_RATE));
            return Boolean.TRUE;
        });
        assertEquals(NEW_RATE,
                     onEdt(() -> Double.valueOf(tab.getPreview().getEmitter().getDefinition().getRate())).doubleValue());
        assertTrue(onEdt(() ->
        {
            shell.closeViews();
            return Boolean.valueOf(!shell.getViews().isRunning());
        }).booleanValue());
    }
}
