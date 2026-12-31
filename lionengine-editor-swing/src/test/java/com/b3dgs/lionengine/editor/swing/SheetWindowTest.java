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
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.swing.JFrame;
import javax.swing.WindowConstants;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.PlatformRequirement;

/**
 * Test the tab of a sprite sheet file in a window (object-editors.md, "The sheet tab", ADR-0374): the shell
 * opens the hero sheet of the examples, the view of its preview is iterated by the timer of the shell while its tab is
 * shown; a click on a cell posted to the view appends it to the frames of the walk, a click with the menu shortcut key
 * of the toolkit removes it, each undone as one group; closing the views stops the timer.
 */
@Tag("platform")
final class SheetWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Steps the view shown must run. */
    private static final long STEPS = 30L;
    /** The cell clicked. */
    private static final int CELL = 6;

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

    /**
     * Posts a click of the first button in the center of a cell of the view of a tab.
     *
     * @param tab The tab.
     * @param modifiers The extended modifiers of the click, besides the button.
     */
    private static void click(SheetTab tab, int modifiers)
    {
        final Rectangle cell = tab.getOverlay().getCellBounds(tab.getView(), CELL);
        tab.getView().dispatchEvent(new MouseEvent(tab.getView(),
                                                   MouseEvent.MOUSE_CLICKED,
                                                   System.currentTimeMillis(),
                                                   InputEvent.BUTTON1_DOWN_MASK | modifiers,
                                                   cell.x + cell.width / 2,
                                                   cell.y + cell.height / 2,
                                                   1,
                                                   false,
                                                   MouseEvent.BUTTON1));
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
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the sheet tab");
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
     * Test the sheet tab in a window.
     *
     * @param temp The copy of the project.
     * @throws Exception If the event thread fails or times out.
     */
    @Test
    void testSheetTab(@TempDir Path temp) throws Exception
    {
        Projects.copyExamples(temp);
        final File hero = Projects.getFile(temp, "hero.json");
        final SheetTab tab = onEdt(() ->
        {
            shell = new EditorShell(Projects.engine(), new EditorState(), new FakeDialogs());
            shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
            shell.openProject(List.of(temp.toFile()));
            shell.openFile(hero);
            frame = new JFrame("sheet");
            frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            frame.add(shell.getLayout().getComponent());
            frame.setSize(1280, 720);
            frame.setVisible(true);
            return SheetTab.of(shell.getTabs().getContent(hero));
        });

        assertTrue(await(() -> Boolean.valueOf(tab.getView().getView().getSteps() >= STEPS)));
        assertTrue(onEdt(() -> Boolean.valueOf(tab.getView().isShowing())).booleanValue());
        assertEquals(5, onEdt(() ->
        {
            click(tab, 0);
            return Integer.valueOf(frames(hero).size());
        }).intValue());
        assertEquals(4, onEdt(() ->
        {
            click(tab, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
            return Integer.valueOf(frames(hero).size());
        }).intValue());
        assertEquals(5, onEdt(() ->
        {
            shell.undo();
            return Integer.valueOf(tab.getPreview().getSheet().getAnimation("walk").getFrameCount());
        }).intValue());
        assertTrue(onEdt(() ->
        {
            shell.closeViews();
            return Boolean.valueOf(!shell.getViews().isRunning());
        }).booleanValue());
    }

    /**
     * Returns the frames of the walk in the document.
     *
     * @param hero The hero sheet file.
     * @return The frames.
     */
    private List<JsonValue> frames(File hero)
    {
        final JsonValue frames = shell.getWorkspace()
                                      .getDocument(hero)
                                      .getRoot()
                                      .get("animations")
                                      .asObject()
                                      .get("walk")
                                      .asObject()
                                      .get("frames");
        final List<JsonValue> values = new ArrayList<>();
        for (int i = 0; i < frames.asArray().size(); i++)
        {
            values.add(frames.asArray().get(i));
        }
        return values;
    }
}
