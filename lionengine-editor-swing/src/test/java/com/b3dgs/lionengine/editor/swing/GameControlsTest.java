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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.Transport;

/**
 * Test {@link GameControls}, {@link GameAddress} and the menu Game: the window's model attached to a game over a
 * loopback network and over UDP, a value changed in the window followed by the game's document, the different
 * documents, the refusals in the problems panel, the controls and the state in the status bar (ADR-0404).
 */
final class GameControlsTest
{
    /** The longest wait over real sockets, in milliseconds. */
    private static final long WAIT = 5_000L;

    /** The temporary folder. */
    @TempDir Path temp;
    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(Projects.engine(), new EditorState(), dialogs);
    /** The network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The controls. */
    private final GameControls controls = shell.getGame();
    /** The dust of the project. */
    private File dust;
    /** The game. */
    private SessionGame game;

    /**
     * Detaches and closes the game.
     */
    @AfterEach
    void close()
    {
        controls.detach();
        if (game != null)
        {
            game.close();
        }
    }

    /**
     * Opens the project and creates the game.
     *
     * @throws IOException If a copy fails.
     */
    private void open() throws IOException
    {
        final Path project = temp.resolve("project");
        Files.createDirectories(project);
        dust = Projects.copyExamples(project);
        assertTrue(shell.openProject(List.of(project.toFile())));
        game = new SessionGame(temp.resolve("game"), shell.getWorkspace().getRegistry());
        controls.setTime(game.time);
        controls.setPeriod(Integer.MAX_VALUE);
    }

    /**
     * Attaches over the loopback network.
     */
    private void attach()
    {
        final Transport transport = network.open(SessionProtocol.DEFAULT_PORT);
        game.start(transport);
        controls.connect(network.open(0), transport.getLocalAddress(), game.session.getCode());
        pump();
    }

    /**
     * Runs the game and the controls.
     */
    private void pump()
    {
        for (int i = 0; i < 20; i++)
        {
            game.turn();
            controls.poll();
        }
    }

    /**
     * Runs the game and the controls over real sockets until a condition holds.
     *
     * @param condition The condition.
     * @throws InterruptedException If interrupted.
     */
    private void await(BooleanSupplier condition) throws InterruptedException
    {
        final long end = System.currentTimeMillis() + WAIT;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end)
        {
            game.turn();
            controls.poll();
            Thread.sleep(2L);
        }
    }

    /**
     * Returns the drag of the window.
     *
     * @return The drag.
     */
    private long getWindowDrag()
    {
        return shell.getWorkspace().getDocument(dust).getRoot().get("drag").asLong();
    }

    /**
     * The window's model attached: a value changed in the window is followed by the game's document, a change of the
     * game by the window, the state shown in the status bar.
     *
     * @throws IOException If a copy fails.
     */
    @Test
    void testAttachAndFollow() throws IOException
    {
        open();
        assertTrue(controls.canAttach());
        assertEquals(GameControls.NOT_ATTACHED, controls.getStatus().getText());
        attach();

        assertTrue(controls.isAttached(), controls.getStatus().getText() + " " + dialogs.getCalls());
        assertTrue(controls.isActive());
        assertTrue(controls.isPolling());
        assertFalse(controls.canAttach());
        assertEquals(GameControls.ATTACHED + "test:game 2" + GameControls.RUNNING, controls.getStatus().getText());
        assertFalse(dialogs.getCalls().stream().anyMatch(call -> call.startsWith("different")));

        shell.getWorkspace().apply(dust, Projects.drag(9L));
        pump();
        assertEquals(9L, game.getDrag());

        game.editor.post(SessionGame.DUST, Projects.drag(5L));
        pump();
        assertEquals(5L, getWindowDrag());
        assertTrue(shell.getWorkspace().isChanged(dust));
    }

    /**
     * A refused group is undone and shown in the problems panel; a new attach clears it.
     *
     * @throws IOException If a copy fails.
     */
    @Test
    void testRefusedInProblems() throws IOException
    {
        open();
        attach();
        final int before = shell.getProblems().getTable().getRowCount();
        shell.getWorkspace().apply(dust, Projects.drag(SessionGame.MAX_DRAG + 1L));
        pump();

        assertEquals(Projects.OLD_DRAG, getWindowDrag());
        assertEquals(1, controls.getProblems().size());
        assertEquals(before + 1, shell.getProblems().getTable().getRowCount());
        final String message = (String) shell.getProblems().getTable().getValueAt(before, 4);
        assertTrue(message.startsWith(GameControls.REFUSED), message);
        assertTrue(message.endsWith(GameControls.UNDONE), message);
    }

    /**
     * A document that differs is asked about and its project version sent.
     *
     * @throws IOException If a copy fails.
     */
    @Test
    void testDifferent() throws IOException
    {
        open();
        final Path file = dust.toPath();
        Files.writeString(file,
                          Files.readString(file, StandardCharsets.UTF_8).replace("\"drag\": 4", "\"drag\": 7"),
                          StandardCharsets.UTF_8);
        dialogs.setSend(true);
        attach();

        assertTrue(dialogs.getCalls().contains("different 1 []"), dialogs.getCalls().toString());
        pump();
        assertEquals(7L, game.getDrag());

        final javax.swing.JList<File> files = GameDialogs.listDifferent(List.of(dust));
        assertEquals(List.of(dust), files.getSelectedValuesList());
        assertEquals(GameDialogs.LEFT_OUT + "a, b", GameDialogs.getDifferentContent(files, List.of("a", "b"))[2]);
        assertEquals("", GameDialogs.getDifferentContent(files, List.of())[2]);
    }

    /**
     * The document shown that differs is sent from the menu.
     *
     * @throws IOException If a copy fails.
     */
    @Test
    void testSendShown() throws IOException
    {
        open();
        final Path file = dust.toPath();
        Files.writeString(file,
                          Files.readString(file, StandardCharsets.UTF_8).replace("\"drag\": 4", "\"drag\": 8"),
                          StandardCharsets.UTF_8);
        attach();
        shell.openFile(dust);
        final EditorMenus menus = new EditorMenus(shell, 0, false, () ->
        {
            // Not quit.
        }, theme ->
        {
            // No theme.
        });
        assertTrue(controls.isDifferent(dust));
        assertTrue(menus.getItem(EditorMenus.SEND).isEnabled());
        menus.getItem(EditorMenus.SEND).doClick();
        pump();
        assertEquals(8L, game.getDrag());
        assertFalse(controls.isDifferent(dust));
        shell.closeViews();
    }

    /**
     * The controls of the simulation and their state in the status bar and the menu.
     *
     * @throws IOException If a copy fails.
     */
    @Test
    void testControls() throws IOException
    {
        open();
        final EditorMenus menus = new EditorMenus(shell, 0, false, () ->
        {
            // Not quit.
        }, theme ->
        {
            // No theme.
        });
        assertTrue(menus.getItem(EditorMenus.ATTACH).isEnabled());
        assertFalse(menus.getItem(EditorMenus.PAUSE).isEnabled());
        attach();
        menus.update();
        assertFalse(menus.getItem(EditorMenus.ATTACH).isEnabled());
        assertTrue(menus.getItem(EditorMenus.DETACH).isEnabled());

        menus.getItem(EditorMenus.PAUSE).doClick();
        pump();
        assertTrue(game.editor.isPaused());
        assertTrue(controls.isPaused());
        assertEquals(GameControls.ATTACHED + "test:game 2" + GameControls.PAUSED, controls.getStatus().getText());
        menus.update();
        assertTrue(menus.getItem(EditorMenus.STEP).isEnabled());
        menus.getItem(EditorMenus.STEP).doClick();
        menus.getItem(EditorMenus.SLOWDOWN + 2).doClick();
        pump();
        assertEquals(2, game.editor.getSlowdown());
        assertTrue(controls.getStatus().getText().endsWith(GameControls.SLOWDOWN + 2));
        menus.update();
        assertTrue(menus.getItem(EditorMenus.SLOWDOWN + 2).isSelected());
        menus.getItem(EditorMenus.RESUME).doClick();
        pump();
        assertFalse(game.editor.isPaused());

        menus.getItem(EditorMenus.DETACH).doClick();
        assertFalse(controls.isActive());
        assertFalse(controls.isPolling());
        assertEquals(GameControls.NOT_ATTACHED, controls.getStatus().getText());
        controls.pause();
        controls.resume();
        controls.step();
        controls.setSlowdown(1);
        controls.sendShown();
        assertFalse(game.editor.isPaused());
    }

    /**
     * The end of the session is shown and stops the timer; opening a project detaches.
     *
     * @throws IOException If a copy fails.
     */
    @Test
    void testEnded() throws IOException
    {
        open();
        attach();
        game.session.stop();
        pump();

        assertFalse(controls.isActive());
        assertFalse(controls.isPolling());
        assertNull(controls.getAttachment());
        assertTrue(controls.getStatus().getText().startsWith(GameControls.ENDED), controls.getStatus().getText());

        final Transport transport = network.open(0);
        game.start(transport);
        controls.connect(network.open(0), transport.getLocalAddress(), game.session.getCode());
        pump();
        assertTrue(controls.isAttached());
        assertTrue(shell.openProject(List.of(temp.resolve("project").toFile())));
        assertFalse(controls.isActive());
    }

    /**
     * The attach dialog: cancelled, an invalid address, then a game over UDP on this computer.
     *
     * @throws IOException If a copy fails.
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testAttachDialog() throws IOException, InterruptedException
    {
        open();
        controls.setTime(System::nanoTime);
        controls.attach();
        assertTrue(dialogs.getCalls().contains("attach " + SessionProtocol.DEFAULT_PORT + " 0"));
        assertFalse(controls.isActive());

        dialogs.setAttach(new GameAddress("not an address", SessionProtocol.DEFAULT_PORT, SessionWay.UDP, "1"));
        controls.attach();
        assertTrue(dialogs.getCalls().stream().anyMatch(call -> call.startsWith("error")), dialogs.getCalls().toString());
        assertFalse(controls.isActive());

        final Transport transport = SessionWay.UDP.openGame(SessionWay.LOOPBACK, 0);
        game.start(transport);
        final int port = transport.getLocalAddress().getPort();
        dialogs.setAttach(new GameAddress(SessionWay.LOOPBACK, port, SessionWay.UDP, game.session.getCode()));
        controls.attach();
        await(controls::isAttached);
        assertTrue(controls.isAttached());
    }

    /**
     * The search lists the game answering on this computer, then asks the address.
     *
     * @throws IOException If a copy fails.
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testSearch() throws IOException, InterruptedException
    {
        open();
        controls.setTime(System::nanoTime);
        game.start(SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT));
        controls.search();
        assertTrue(controls.isActive());
        assertEquals(GameControls.SEARCHING, controls.getStatus().getText());
        await(() -> !dialogs.getCalls().isEmpty());

        assertEquals(List.of("attach " + SessionProtocol.DEFAULT_PORT + " 1"), dialogs.getCalls());
        assertFalse(controls.isActive());

        final GameDialogs.Fields fields = new GameDialogs.Fields(new GameAddress("10.0.0.1", 1, SessionWay.TCP, "1"));
        final Object[] content = GameDialogs.getAttachContent(fields, dialogs.getFound());
        assertEquals(4, content.length);
        assertTrue(GameDialogs.describe(dialogs.getFound().get(0)).startsWith(SessionGame.CONFIG.name()));
        fields.getGames().setSelectedIndex(0);
        assertEquals(new GameAddress(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT, SessionWay.UDP, "1"),
                     fields.get());
    }

    /**
     * The values of an address are checked.
     */
    @Test
    void testAddress()
    {
        final GameDialogs.Fields fields = new GameDialogs.Fields(GameAddress.DEFAULT);
        assertEquals(GameAddress.DEFAULT, fields.get());
        assertEquals(4, GameDialogs.getAttachContent(fields, List.of()).length);
        assertEquals(SessionWay.LOOPBACK, GameAddress.DEFAULT.host());
        assertThrows(IllegalArgumentException.class, () -> new GameAddress(null, 1, SessionWay.UDP, ""));
        assertThrows(IllegalArgumentException.class, () -> new GameAddress("", 1, null, ""));
        assertThrows(IllegalArgumentException.class, () -> new GameAddress("", 1, SessionWay.UDP, null));
        assertThrows(IllegalArgumentException.class, () -> new GameAddress("", 0, SessionWay.UDP, ""));
        assertThrows(IllegalArgumentException.class,
                     () -> new GameAddress("", GameAddress.MAX_PORT + 1, SessionWay.UDP, ""));
    }
}
