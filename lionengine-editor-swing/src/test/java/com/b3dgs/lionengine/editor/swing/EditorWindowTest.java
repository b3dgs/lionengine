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
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.swing.JLabel;
import javax.swing.UIManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;

/**
 * Test the {@link EditorWindow} in a real window (tag {@code platform}, desktop-editor.md, "The window", ADR-0363):
 * opened on a folder, a file opened, changed, undone, redone and saved through the menus, the files checked on the disk
 * when the window regains the focus, the theme switched, and the editor's state written when it closes.
 */
@Tag("platform")
final class EditorWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** The precision of the drag read. */
    private static final double PRECISION = 0.0;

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

    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The window opened. */
    private EditorWindow window;

    /**
     * Requires a display.
     */
    @BeforeEach
    void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the window of the editor");
    }

    /**
     * Closes the window, its changes discarded, and installs the light theme again.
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
        onEdt(() -> Boolean.valueOf(Themes.install(EditorState.LIGHT)));
    }

    /**
     * Opens the window.
     *
     * @param project The folder of the project.
     * @param state The file of the editor's state.
     * @throws Exception If the window cannot be opened.
     */
    private void open(Path project, File state) throws Exception
    {
        window = onEdt(() -> EditorWindow.open(Projects.engine(), List.of(project.toFile()), state, frame -> dialogs));
    }

    /**
     * Test the work of a user from end to end: the window opened on a folder, a file opened, changed, undone and saved
     * through the menus, the theme kept in the editor's state written when the window closes.
     *
     * @param temp The project and the folder of the editor's state.
     * @throws Exception If the window fails.
     */
    @Test
    void testWindow(@TempDir Path temp) throws Exception
    {
        final Path project = temp.resolve("project");
        final File dust = Projects.copyExamples(project);
        final File state = temp.resolve("user").resolve(EditorState.FILE).toFile();
        open(project, state);
        final EditorShell shell = window.getShell();
        final EditorMenus menus = window.getMenus();

        assertTrue(onEdt(() -> Boolean.valueOf(window.getFrame().isShowing())).booleanValue());
        assertEquals(EditorWindow.TITLE + " - project", onEdt(() -> window.getFrame().getTitle()));
        assertTrue(onEdt(() -> Boolean.valueOf(shell.getLayout().getProject().getTree().open(dust))).booleanValue());
        onEdt(() -> shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG)));
        assertEquals("*dust", onEdt(() -> shell.getTabs().getTitle(dust)));

        onEdt(() ->
        {
            menus.getItem(EditorMenus.UNDO).doClick();
            return null;
        });
        assertEquals("dust", onEdt(() -> shell.getTabs().getTitle(dust)));
        onEdt(() ->
        {
            menus.getItem(EditorMenus.REDO).doClick();
            menus.getItem(EditorMenus.SAVE).doClick();
            menus.getItem(EditorState.DARK).doClick();
            return null;
        });

        assertEquals(Projects.NEW_DRAG, Projects.readDrag(project), PRECISION);
        assertEquals(FlatMacDarkLaf.class, onEdt(() -> UIManager.getLookAndFeel().getClass()));
        onEdt(() ->
        {
            menus.getItem(EditorMenus.QUIT).doClick();
            return null;
        });
        assertFalse(onEdt(() -> Boolean.valueOf(window.getFrame().isDisplayable())).booleanValue());
        window = null;
        assertEquals(EditorState.DARK, EditorState.read(state).getTheme());
        assertEquals(List.of(), dialogs.getCalls());
    }

    /**
     * Test the component of an inspector an extension registers, given to the window by name: shown in place of the
     * generated components of the particle file.
     *
     * @param temp The project and the folder of the editor's state.
     * @throws Exception If the window fails.
     */
    @Test
    void testCustomInspector(@TempDir Path temp) throws Exception
    {
        final Path project = temp.resolve("project");
        final File dust = Projects.copyExamples(project);
        final File state = temp.resolve("user").resolve(EditorState.FILE).toFile();
        final EditorRegistry registry = EditorLauncher.createRegistry(new ViewPictures());
        registry.addInspector(registry.getSchema("lionengine.particles"), "particles-whole");

        window = onEdt(() -> EditorWindow.open(registry,
                                               List.of(project.toFile()),
                                               state,
                                               frame -> dialogs,
                                               Map.of("particles-whole", (model, row) -> new JLabel("custom"))));
        final EditorShell shell = window.getShell();
        onEdt(() -> Boolean.valueOf(shell.getLayout().getProject().getTree().open(dust)));

        assertTrue(onEdt(() -> EditorShellTest.getLabels(shell.getTabs().getContent(dust))).contains("custom"));
    }

    /**
     * Test the files checked on the disk when the window regains the focus, and the question on closing with a changed
     * document, cancelled.
     *
     * @param temp The project and the folder of the editor's state.
     * @throws Exception If the window fails.
     */
    @Test
    void testFocusAndClose(@TempDir Path temp) throws Exception
    {
        final Path project = temp.resolve("project");
        final File dust = Projects.copyExamples(project);
        final File state = temp.resolve(EditorState.FILE).toFile();
        Files.writeString(state.toPath(), "{", StandardCharsets.UTF_8);
        open(project, state);
        final EditorShell shell = window.getShell();
        onEdt(() ->
        {
            shell.openFile(dust);
            return null;
        });
        final String text = Files.readString(dust.toPath(), StandardCharsets.UTF_8);
        Files.writeString(dust.toPath(), text.replace("\"drag\": 4", "\"drag\": 5"), StandardCharsets.UTF_8);

        onEdt(() ->
        {
            final WindowEvent focus = new WindowEvent(window.getFrame(), WindowEvent.WINDOW_GAINED_FOCUS);
            for (final WindowFocusListener listener : window.getFrame().getWindowFocusListeners())
            {
                listener.windowGainedFocus(focus);
            }
            return null;
        });
        assertEquals(Long.valueOf(5L),
                     onEdt(() -> Long.valueOf(shell.getWorkspace().getDocument(dust).getRoot().get("drag").asLong())));

        onEdt(() -> shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG)));
        assertFalse(onEdt(() -> Boolean.valueOf(window.close())).booleanValue());
        assertTrue(onEdt(() -> Boolean.valueOf(window.getFrame().isDisplayable())).booleanValue());
        onEdt(() ->
        {
            window.getFrame().dispatchEvent(new WindowEvent(window.getFrame(), WindowEvent.WINDOW_CLOSING));
            return null;
        });
        assertTrue(dialogs.getCalls().get(0).startsWith("error "));
        assertEquals(List.of("save " + EditorShell.CHANGED_DOCUMENTS, "save " + EditorShell.CHANGED_DOCUMENTS),
                     dialogs.getCalls().subList(1, dialogs.getCalls().size()));
        assertTrue(onEdt(() -> Boolean.valueOf(window.getFrame().isDisplayable())).booleanValue());
    }
}
