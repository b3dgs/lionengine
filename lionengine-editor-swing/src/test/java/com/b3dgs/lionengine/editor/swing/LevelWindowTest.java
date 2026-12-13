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

import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.swing.JButton;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.editor.view.LevelMarker;

/**
 * Test the tab of a level file in a window (level-format.md "The level tab", ADR-0389): the window opens the meadow
 * level of the examples, the view of its preview is iterated by the timer of the shell while its tab is shown; a drag
 * painting a row with the tile picked in the palette is one group, undone as one; a layer added from its button; the
 * hills imported from the menu of the window and the level written opened (ADR-0391).
 */
@Tag("platform")
final class LevelWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Steps the view shown must run. */
    private static final long STEPS = 30L;
    /** The tile painted. */
    private static final int TILE = 4;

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

    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The questions of the tabs. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The window opened. */
    private EditorWindow window;

    /**
     * Requires a display.
     */
    @BeforeEach
    void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the level tab");
    }

    /**
     * Closes the window, its changes discarded.
     *
     * @throws Exception If the window cannot be closed.
     */
    @AfterEach
    void close() throws Exception
    {
        if (window != null)
        {
            dialogs.setSave(Answer.DISCARD);
            onEdt(() -> Boolean.valueOf(window.close()));
        }
    }

    /**
     * Test the level tab in a window.
     *
     * @param temp The copy of the project and the folder of the editor's state.
     * @throws Exception If the event thread fails or times out.
     */
    @Test
    void testLevelTab(@TempDir Path temp) throws Exception
    {
        final Path project = temp.resolve("project");
        final File level = LevelFiles.copyMeadow(project);
        final File state = temp.resolve("user").resolve(EditorState.FILE).toFile();
        final LevelTab tab = onEdt(() ->
        {
            window = EditorWindow.open(LevelFiles.registry(), List.of(), state, frame -> dialogs);
            window.getShell().setInspectorDialogs(component -> questions);
            window.getShell().openProject(List.of(project.toFile()));
            window.getShell().openFile(level);
            return LevelTab.of(window.getShell().getTabs().getContent(level));
        });

        assertTrue(await(() -> Boolean.valueOf(tab.getView().getView().getSteps() >= STEPS)));
        assertTrue(onEdt(() -> Boolean.valueOf(tab.getView().isShowing())).booleanValue());
        assertEquals("4 4 4 . . . 5h .", onEdt(() ->
        {
            tab.getLayers().select(0);
            tab.getPalette().select(TILE, 0);
            final Point first = LevelTabTest.center(tab, 0, 1);
            final Point last = LevelTabTest.center(tab, 2, 1);
            tab.getCanvas().press(first.x, first.y);
            tab.getCanvas().drag(last.x, last.y);
            tab.getCanvas().release(last.x, last.y);
            return LevelTabTest.row(window.getShell().getWorkspace().getDocument(level).getRoot(), 0, 1);
        }));
        assertEquals(". . . . . . 5h .", onEdt(() ->
        {
            window.getShell().undo();
            return LevelTabTest.row(window.getShell().getWorkspace().getDocument(level).getRoot(), 0, 1);
        }));
        assertEquals(List.of("ground", "notes", "things"), onEdt(() ->
        {
            questions.setText("notes");
            ((JButton) KindsFile.find(tab.getComponent(), LayerList.NAME_ADD_OBJECTS)).doClick();
            return LevelTabTest.names(window.getShell().getWorkspace().getDocument(level).getRoot());
        }));
        dialogs.setSave(Answer.DISCARD);
        assertTrue(onEdt(() -> Boolean.valueOf(window.close())).booleanValue());
        assertFalse(onEdt(() -> Boolean.valueOf(window.getShell().getViews().isRunning())).booleanValue());
    }

    /**
     * Test the import of the hills from the menu of a window: the report shown, the level written opened in its tab,
     * its view running, with the runner the import table names.
     *
     * @param temp The project and the folder of the editor's state.
     * @throws Exception If the event thread fails or times out.
     */
    @Test
    void testImport(@TempDir Path temp) throws Exception
    {
        final Path project = temp.resolve("project");
        final File map = LevelFiles.copyHills(project);
        final File state = temp.resolve("user").resolve(EditorState.FILE).toFile();
        final File level = Projects.getFile(project, LevelFiles.HILLS_LEVEL);
        dialogs.setImport(map, project.toFile());
        dialogs.setTexts("1.0");
        final LevelTab tab = onEdt(() ->
        {
            window = EditorWindow.open(LevelFiles.hillsRegistry(), List.of(), state, frame -> dialogs);
            window.getShell().setInspectorDialogs(component -> questions);
            window.getShell().openProject(List.of(project.toFile()));
            window.getMenus().getItem(EditorMenus.IMPORT).doClick(0);
            return LevelTab.of(window.getShell().getTabs().getContent(level));
        });

        assertTrue(tab != null && level.isFile(), dialogs.getCalls()::toString);
        assertTrue(await(() -> Boolean.valueOf(tab.getView().getView().getSteps() >= STEPS)));
        final List<LevelMarker> markers = onEdt(() -> tab.getPreview().getMarkers());
        assertEquals(1, markers.size());
        assertEquals(LevelFiles.RUNNER, markers.get(0).object().id());
        assertTrue(dialogs.getCalls().stream().anyMatch(call -> call.startsWith("report Imported")));
    }
}
