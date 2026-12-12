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
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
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

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the tab of an object file in a window (object-editors.md "The object definition editor", ADR-0375): the window
 * opens the hero object of the examples, the view of its preview is iterated by the timer of the shell while its tab is
 * shown; a trait added from the button of the list and removed, each undone as one group; the sprite chosen kept in the
 * state file written when the window closes and drawn again when the window is opened again.
 */
@Tag("platform")
final class ObjectWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Steps the view shown must run. */
    private static final long STEPS = 30L;
    /** The depth trait. */
    private static final String DEPTH = "lionengine:depth";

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
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the object tab");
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
     * Opens the window over the project, then the hero object in its tab.
     *
     * @param project The folder of the project.
     * @param state The file of the editor's state.
     * @param hero The hero object file.
     * @return The tab of the hero object.
     * @throws Exception If the event thread fails or times out.
     */
    private ObjectTab open(Path project, File state, File hero) throws Exception
    {
        return onEdt(() ->
        {
            window = EditorWindow.open(Projects.engine(), List.of(), state, frame -> dialogs);
            window.getShell().setInspectorDialogs(component -> questions);
            window.getShell().openProject(List.of(project.toFile()));
            window.getShell().openFile(hero);
            return ObjectTab.of(window.getShell().getTabs().getContent(hero));
        });
    }

    /**
     * Test the object tab in a window, then the sprite chosen kept after the window is opened again.
     *
     * @param temp The copy of the project and the folder of the editor's state.
     * @throws Exception If the event thread fails or times out.
     */
    @Test
    void testObjectTab(@TempDir Path temp) throws Exception
    {
        final Path project = temp.resolve("project");
        Projects.copyExamples(project);
        final File hero = Projects.getFile(project, "objects/hero.json");
        final File state = temp.resolve("user").resolve(EditorState.FILE).toFile();
        final ObjectTab tab = open(project, state, hero);

        assertTrue(await(() -> Boolean.valueOf(tab.getView().getView().getSteps() >= STEPS)));
        assertTrue(onEdt(() -> Boolean.valueOf(tab.getView().isShowing())).booleanValue());
        assertTrue(onEdt(() ->
        {
            questions.setAnswers(DEPTH);
            ((JButton) KindsFile.find(tab.getComponent(), TraitList.NAME_ADD)).doClick();
            return Boolean.valueOf(traits(hero).contains(DEPTH));
        }).booleanValue());
        assertFalse(onEdt(() ->
        {
            window.getShell().undo();
            return Boolean.valueOf(traits(hero).contains(DEPTH));
        }).booleanValue());
        assertEquals(List.of("lionengine:transformable"), onEdt(() ->
        {
            tab.getTraits().getList().setSelectedValue("lionengine:collidable", false);
            ((JButton) KindsFile.find(tab.getComponent(), TraitList.NAME_REMOVE)).doClick();
            return traits(hero);
        }));
        final ObjectSprite walk = new ObjectSprite(new ResourceKey("hero.json"), "walk");
        assertEquals(walk, onEdt(() ->
        {
            questions.setAnswers("hero.json", "walk");
            ((JButton) KindsFile.find(tab.getComponent(), ObjectControls.NAME_CHOOSE)).doClick();
            return tab.getPreview().getObjectSprite();
        }));
        dialogs.setSave(Answer.DISCARD);
        assertTrue(onEdt(() -> Boolean.valueOf(window.close())).booleanValue());
        assertFalse(onEdt(() -> Boolean.valueOf(window.getShell().getViews().isRunning())).booleanValue());

        final ObjectTab again = open(project, state, hero);
        assertEquals(walk, onEdt(() -> again.getPreview().getObjectSprite()));
        assertTrue(await(() -> Boolean.valueOf(again.getView().getView().getSteps() >= STEPS)));
    }

    /**
     * Returns the trait ids of the hero object in its document.
     *
     * @param hero The hero object file.
     * @return The ids, in the order of the file.
     */
    private List<String> traits(File hero)
    {
        final JsonObject traits = window.getShell().getWorkspace().getDocument(hero).getRoot().get("traits").asObject();
        final List<String> ids = new ArrayList<>();
        for (int i = 0; i < traits.size(); i++)
        {
            ids.add(traits.getKey(i));
        }
        return ids;
    }
}
