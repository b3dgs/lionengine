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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JSpinner;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Test the inspector in a window (desktop-editor.md, "Widgets by kind" and "Tests", tag {@code platform}): an arrow of
 * a spinner of the look and feel pressed, held and released is one undo step, under the light theme and again after the
 * dark theme replaced the arrows.
 */
@Tag("platform")
final class InspectorWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** The key of the count. */
    private static final String COUNT = "/count";

    /**
     * Runs a task on the Swing event thread and waits for its result.
     *
     * @param <T> The type of the result.
     * @param task The task.
     * @return The result.
     * @throws Exception If the task failed or did not end in time.
     */
    private static <T> T onEdt(Callable<T> task) throws Exception
    {
        final FutureTask<T> future = new FutureTask<>(task);
        EventQueue.invokeLater(future);
        return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Sends a mouse event of the primary button at the center of a component.
     *
     * @param component The component.
     * @param id The event id.
     */
    private static void mouse(Component component, int id)
    {
        final int x = component.getWidth() / 2;
        final int y = component.getHeight() / 2;
        component.dispatchEvent(new MouseEvent(component,
                                               id,
                                               System.currentTimeMillis(),
                                               InputEvent.BUTTON1_DOWN_MASK,
                                               x,
                                               y,
                                               1,
                                               false,
                                               MouseEvent.BUTTON1));
    }

    /**
     * Returns the first arrow of a spinner.
     *
     * @param spinner The spinner.
     * @return The arrow button of the look and feel.
     */
    private static JButton arrow(JSpinner spinner)
    {
        JButton arrow = null;
        for (final Component child : spinner.getComponents())
        {
            if (arrow == null && child instanceof final JButton button)
            {
                arrow = button;
            }
        }
        return arrow;
    }

    /** The window. */
    private JFrame frame;

    /**
     * Requires a display.
     */
    @BeforeEach
    void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the window of the inspector");
    }

    /**
     * Closes the window and installs the light theme again.
     *
     * @throws Exception If the event thread fails.
     */
    @AfterEach
    void close() throws Exception
    {
        onEdt(() ->
        {
            if (frame != null)
            {
                frame.dispose();
            }
            return Boolean.valueOf(Themes.install(EditorState.LIGHT));
        });
    }

    /**
     * Holds an arrow of the spinner of the count, its value changed twice, then releases it.
     *
     * @param panel The inspector.
     * @return Whether the gesture was held while pressed.
     * @throws Exception If the event thread fails.
     */
    private static boolean hold(InspectorPanel panel) throws Exception
    {
        return onEdt(() ->
        {
            final JSpinner count = KindsFile.get(panel, COUNT, JSpinner.class);
            final JButton arrow = arrow(count);
            mouse(arrow, MouseEvent.MOUSE_PRESSED);
            final boolean held = panel.isHeld();
            count.setValue(Long.valueOf(((Long) count.getValue()).longValue() + 1L));
            count.setValue(Long.valueOf(((Long) count.getValue()).longValue() + 1L));
            mouse(arrow, MouseEvent.MOUSE_RELEASED);
            return Boolean.valueOf(held);
        }).booleanValue() && !onEdt(() -> Boolean.valueOf(panel.isHeld())).booleanValue();
    }

    /**
     * Test a spinner arrow held in a window: one undo step, under both themes.
     *
     * @param temp The folder of the file.
     * @throws Exception If the file cannot be written or the event thread fails.
     */
    @Test
    void testArrowHeld(@TempDir Path temp) throws Exception
    {
        final Workspace workspace = KindsFile.open(temp, KindsFile.registry(), KindsFile.TEXT);
        final File file = KindsFile.file(temp);
        final InspectorPanel panel = onEdt(() ->
        {
            Themes.install(EditorState.LIGHT);
            final InspectorPanel inspector = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of());
            frame = new JFrame("Inspector");
            frame.add(inspector.getComponent());
            frame.pack();
            frame.setVisible(true);
            return inspector;
        });

        assertTrue(hold(panel));
        assertTrue(workspace.getDocument(file).getRoot().get("count").asLong() >= 6L);
        onEdt(() -> workspace.undo(file));
        assertEquals(4L, workspace.getDocument(file).getRoot().get("count").asLong());
        assertFalse(workspace.getDocument(file).canUndo());

        onEdt(() ->
        {
            Themes.install(EditorState.DARK);
            SwingUtilities.updateComponentTreeUI(frame);
            return null;
        });

        assertTrue(hold(panel));
        onEdt(() -> workspace.undo(file));
        assertFalse(workspace.getDocument(file).canUndo());
    }
}
