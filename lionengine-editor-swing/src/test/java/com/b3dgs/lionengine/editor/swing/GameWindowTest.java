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

import java.awt.BorderLayout;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.Transport;

/**
 * Test the window attached to a game over UDP on this computer, its timer updating the attachment on the event thread:
 * the menu Game, the status bar, a value changed in the window followed by the game (ADR-0404). Needs a display.
 */
@Tag("platform")
final class GameWindowTest
{
    /** The time a task of the event thread may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** The longest wait of the game, in milliseconds. */
    private static final long WAIT = 10_000L;
    /** Pause between two polls, in nanoseconds. */
    private static final long PAUSE = 2_000_000L;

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

    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The window opened. */
    private EditorWindow window;
    /** The game. */
    private SessionGame game;

    /**
     * Requires a display.
     */
    @BeforeEach
    void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the window of the editor");
    }

    /**
     * Closes the window, its changes discarded, and the game.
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
        if (game != null)
        {
            game.close();
        }
    }

    /**
     * Runs the game on this thread until a condition read on the event thread holds.
     *
     * @param condition The condition.
     * @return The condition at the end.
     * @throws Exception If the event thread fails.
     */
    private boolean await(BooleanSupplier condition) throws Exception
    {
        final long end = System.currentTimeMillis() + WAIT;
        boolean done = false;
        while (!done && System.currentTimeMillis() < end)
        {
            game.turn();
            done = onEdt(() -> Boolean.valueOf(condition.getAsBoolean())).booleanValue();
            LockSupport.parkNanos(PAUSE);
        }
        return done;
    }

    /**
     * The window attached from its menu, its status bar, a value changed in the window followed by the game.
     *
     * @param temp The project, the game and the editor's state.
     * @throws Exception If the window fails.
     */
    @Test
    void testAttachedWindow(@TempDir Path temp) throws Exception
    {
        final Path project = temp.resolve("project");
        final File dust = Projects.copyExamples(project);
        final File state = temp.resolve("user").resolve(EditorState.FILE).toFile();
        window = onEdt(() -> EditorWindow.open(Projects.engine(), List.of(project.toFile()), state, frame -> dialogs));
        game = new SessionGame(temp.resolve("game"), window.getShell().getWorkspace().getRegistry());
        game.now[0] = System.nanoTime();
        final Transport transport = SessionWay.UDP.openGame(SessionWay.LOOPBACK, 0);
        game.start(transport);
        dialogs.setAttach(new GameAddress(SessionWay.LOOPBACK,
                                          transport.getLocalAddress().getPort(),
                                          SessionWay.UDP,
                                          game.session.getCode()));
        final GameControls controls = window.getShell().getGame();
        assertEquals(BorderLayout.SOUTH, onEdt(() ->
        {
            final BorderLayout layout = (BorderLayout) window.getFrame().getContentPane().getLayout();
            return layout.getConstraints(controls.getStatus());
        }));

        onEdt(() ->
        {
            window.getMenus().getItem(EditorMenus.ATTACH).doClick();
            return null;
        });
        assertTrue(await(controls::isAttached), dialogs.getCalls().toString());
        assertTrue(onEdt(() -> Boolean.valueOf(window.getMenus().getItem(EditorMenus.PAUSE).isEnabled()))
                                                                                                         .booleanValue());
        assertTrue(onEdt(() -> controls.getStatus().getText()).startsWith(GameControls.ATTACHED));

        onEdt(() -> window.getShell().getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG)));
        final long end = System.currentTimeMillis() + WAIT;
        while (game.getDrag() != Projects.NEW_DRAG && System.currentTimeMillis() < end)
        {
            game.turn();
            LockSupport.parkNanos(PAUSE);
        }
        assertEquals(Projects.NEW_DRAG, game.getDrag());
    }
}
