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
package com.b3dgs.lionengine.edit.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.Transport;

/**
 * Tests of {@link GameSession} and {@link EditorLink} over a loopback network: the pairing, the hello and the journal,
 * the groups both ways with no echo, the refusals, the controls and the end of the session (ADR-0402, REQ-EDIT-005).
 */
final class GameSessionTest
{
    /** A wrong code. */
    private static final String WRONG = "abcdef";
    /** Length of a long text, over two parts. */
    private static final int LONG = SessionProtocol.PART_SIZE * 2 + 100;

    /** The game and its session. */
    private final SessionFixture fixture = new SessionFixture();

    /**
     * Closes the fixture.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Started, the session shows a code of six digits; an editor with that code is attached and told the hello and the
     * journal; the notice names it.
     */
    @Test
    void testAttach()
    {
        fixture.editor.getDocument(SessionFixture.DUST);
        assertFalse(fixture.session.isStarted());
        assertEquals("", fixture.session.getCode());
        fixture.attach();

        final String code = fixture.session.getCode();
        assertTrue(code.matches("[0-9]{6}"), code);
        assertTrue(fixture.session.isStarted());
        assertTrue(fixture.session.isAttached());
        assertTrue(fixture.link.isAttached());
        assertEquals(SessionFixture.EDITOR, fixture.session.getEditorName());
        assertEquals(GameSession.NOTICE_ATTACHED + SessionFixture.EDITOR, fixture.editor.getNotice());
        assertEquals(List.of("hello test:game", "journal 0"), fixture.events.lines);

        final SessionHello hello = fixture.link.getHello();
        assertEquals(SessionFixture.CONFIG.gameId(), hello.gameId());
        assertEquals(SessionFixture.CONFIG.gameVersion(), hello.gameVersion());
        assertEquals("DEVELOPMENT", hello.profile());
        assertEquals(List.of(SessionFixture.FORMAT), hello.formats());
        assertFalse(hello.paused());
        assertEquals(LiveEditor.NORMAL, hello.slowdown());
        final String hash = fixture.editor.getDocument(SessionFixture.DUST).getHash();
        assertEquals(List.of(new SessionDocument(SessionFixture.DUST.path(), SessionFixture.FORMAT, hash, hash, 0)),
                     hello.documents());
    }

    /**
     * The code is shown in the notice before an editor attaches, and again once it leaves; a stopped session clears it.
     */
    @Test
    void testNoticeAndEnd()
    {
        final Transport game = fixture.start();
        final String notice = GameSession.NOTICE_ATTACH
                              + fixture.session.getCode()
                              + " (port "
                              + game.getLocalAddress().getPort()
                              + ")";
        assertEquals(notice, fixture.editor.getNotice());
        fixture.connect(fixture.link, game, fixture.session.getCode());
        fixture.pump(20, fixture.link);
        fixture.link.close();
        fixture.pump(20, fixture.link);

        assertFalse(fixture.session.isAttached());
        assertEquals(notice, fixture.editor.getNotice());
        assertTrue(fixture.events.lines.get(fixture.events.lines.size() - 1).startsWith("ended null QUIT"));

        final SessionFixture.Events second = new SessionFixture.Events();
        try (EditorLink other = new EditorLink(second, fixture.time))
        {
            fixture.connect(other, game, fixture.session.getCode());
            fixture.pump(20, other);
            assertTrue(other.isAttached());
            fixture.session.stop();
            fixture.pump(20, other);
            assertEquals("ended null SERVER_SHUTDOWN ", second.lines.get(second.lines.size() - 1));
            assertEquals(ConnectionState.DISCONNECTED, other.getState());
        }
        assertEquals("", fixture.editor.getNotice());
        assertEquals("", fixture.session.getCode());
        assertFalse(fixture.session.isStarted());
    }

    /**
     * A wrong code is refused; after five wrong codes the game draws and shows a new one.
     */
    @Test
    void testWrongCode()
    {
        final Transport game = fixture.start();
        final String first = fixture.session.getCode();
        for (int i = 0; i < SessionProtocol.MAX_WRONG_CODES - 1; i++)
        {
            final SessionFixture.Events wrong = new SessionFixture.Events();
            try (EditorLink link = new EditorLink(wrong, fixture.time))
            {
                fixture.connect(link, game, WRONG);
                fixture.pump(20, link);
                assertEquals(List.of("ended AUTH_FAILED null " + SessionProtocol.WRONG_CODE), wrong.lines);
            }
        }
        assertEquals(first, fixture.session.getCode());
        fixture.connect(fixture.link, game, WRONG);
        fixture.pump(20, fixture.link);

        assertNotEquals(first, fixture.session.getCode());
        assertTrue(fixture.editor.getNotice().contains(fixture.session.getCode()), fixture.editor.getNotice());
        assertFalse(fixture.session.isAttached());
    }

    /**
     * A second editor is refused while one is attached.
     */
    @Test
    void testSecondEditor()
    {
        final Transport game = fixture.attach();
        final SessionFixture.Events second = new SessionFixture.Events();
        try (EditorLink other = new EditorLink(second, fixture.time))
        {
            fixture.connect(other, game, fixture.session.getCode());
            fixture.pump(20, fixture.link, other);
            assertEquals(List.of("ended SERVER_FULL null "), second.lines);
        }
        assertTrue(fixture.link.isAttached());
    }

    /**
     * A group of the editor is applied in the game at the start of a turn, the reloader called, answered as applied
     * and never sent back; the journal of the run holds it.
     */
    @Test
    void testGroupFromEditor()
    {
        fixture.attach();
        final JournalGroup group = fixture.dust(SessionFixture.rate(SessionFixture.NEW_RATE));
        assertEquals(1, fixture.link.send(group));
        fixture.pump(20, fixture.link);

        assertEquals(List.of(Long.valueOf(SessionFixture.NEW_RATE)), fixture.reloads);
        assertEquals("applied 1 particles/dust.json 1", fixture.events.lines.get(2));
        assertEquals(3, fixture.events.lines.size());
        assertEquals(1, fixture.editor.getJournalGroups().size());
        assertEquals(0, fixture.link.getPending());
    }

    /**
     * A group the check refuses, a group on a stale base without test, a format with no reloader and a text that is no
     * group are refused with their message.
     */
    @Test
    void testGroupsRefused()
    {
        fixture.attach();
        assertEquals(1, fixture.link.send(fixture.dust(SessionFixture.rate(-1L))));
        assertEquals(2, fixture.link.send(new JournalGroup(SessionFixture.DUST.path(),
                                                           0,
                                                           "sha-256:00",
                                                           SessionFixture.rate(SessionFixture.NEW_RATE))));
        assertEquals(3,
                     fixture.link.send(new JournalGroup(SessionFixture.CRATE.path(),
                                                        0,
                                                        fixture.editor.getDocument(SessionFixture.CRATE).getHash(),
                                                        SessionFixture.rate(2L))));
        fixture.pump(20, fixture.link);

        final List<String> lines = fixture.events.lines;
        assertEquals(5, lines.size(), lines.toString());
        assertTrue(lines.get(2).startsWith("refused 1 particles/dust.json: "), lines.get(2));
        assertTrue(lines.get(2).contains("Negative rate"), lines.get(2));
        assertTrue(lines.get(3).startsWith("refused 2 particles/dust.json: Group not applied: "), lines.get(3));
        assertEquals("refused 3 objects/crate.json: Format not edited by the game: test.crate", lines.get(4));
        assertTrue(fixture.reloads.isEmpty());
        assertEquals(SessionFixture.OLD_RATE,
                     fixture.editor.getDocument(SessionFixture.DUST).getRoot().get("rate").asLong());
    }

    /**
     * A group applied in the game is sent to the editor with its base.
     */
    @Test
    void testGroupFromGame()
    {
        fixture.attach();
        final String base = fixture.editor.getDocument(SessionFixture.DUST).getHash();
        assertTrue(fixture.editor.post(SessionFixture.DUST, SessionFixture.rate(SessionFixture.NEW_RATE)));
        assertTrue(fixture.editor.postUndo(SessionFixture.DUST));
        fixture.pump(20, fixture.link);

        assertEquals(List.of("hello test:game", "journal 0", "group particles/dust.json", "group particles/dust.json"),
                     fixture.events.lines);
        final JournalGroup group = fixture.events.groups.get(0);
        assertEquals(base, group.getBase());
        assertEquals(0, group.getRevision());
        assertEquals(1, fixture.events.groups.get(1).getRevision());
    }

    /**
     * The journal of the run before the attachment is sent; the hello gives the base and the current hash.
     */
    @Test
    void testJournalOnAttach()
    {
        final String base = fixture.editor.getDocument(SessionFixture.DUST).getHash();
        assertTrue(fixture.editor.post(SessionFixture.DUST, SessionFixture.rate(SessionFixture.NEW_RATE)));
        fixture.inbox.deliverAll();
        fixture.attach();

        assertEquals(1, fixture.events.journal.size());
        final SessionDocument document = fixture.events.hello.documents().get(0);
        assertEquals(base, document.base());
        assertEquals(fixture.editor.getDocument(SessionFixture.DUST).getHash(), document.hash());
        assertEquals(1, document.revision());
    }

    /**
     * The controls pause, step, slow and resume the world of the game, each answered by its state; a change made in the
     * game is sent too.
     */
    @Test
    void testControls()
    {
        fixture.attach();
        fixture.link.pause();
        fixture.pump(10, fixture.link);
        assertTrue(fixture.editor.isPaused());
        fixture.link.setSlowdown(LiveEditor.HALF);
        fixture.link.step();
        fixture.pump(10, fixture.link);
        assertEquals(LiveEditor.HALF, fixture.editor.getSlowdown());
        assertTrue(fixture.editor.stepsWorld());
        fixture.link.resume();
        fixture.pump(10, fixture.link);
        assertFalse(fixture.editor.isPaused());
        fixture.editor.setSlowdown(LiveEditor.QUARTER);
        fixture.pump(10, fixture.link);

        assertEquals(List.of("state true 1", "state true 2", "state true 2", "state false 2", "state false 4"),
                     fixture.events.lines.subList(2, fixture.events.lines.size()));
        assertThrows(IllegalArgumentException.class, () -> fixture.link.setSlowdown(3));
    }

    /**
     * A text over two parts travels both ways, in parts, reassembled.
     */
    @Test
    void testLongText()
    {
        fixture.attach();
        final String comment = "x".repeat(LONG);
        final OperationGroup add = new OperationGroup(List.of(Operation.add("/comment", comment)));
        assertEquals(1, fixture.link.send(fixture.dust(add)));
        fixture.pump(40, fixture.link);
        assertEquals(comment, fixture.editor.getDocument(SessionFixture.DUST).getRoot().get("comment").asString());

        final OperationGroup replace = new OperationGroup(List.of(Operation.replace("/comment", comment + "y")));
        assertTrue(fixture.editor.post(SessionFixture.DUST, replace));
        fixture.pump(40, fixture.link);
        assertEquals(1, fixture.events.groups.size());
        final OperationGroup received = fixture.events.groups.get(0).getGroup();
        assertEquals(comment + "y", received.get(received.size() - 1).getValue().asString());
    }

    /**
     * The link refuses to send or control while not attached, and to connect twice; the session to start twice.
     */
    @Test
    void testStates()
    {
        final JournalGroup group = fixture.dust(SessionFixture.rate(1L));
        assertThrows(IllegalStateException.class, () -> fixture.link.send(group));
        assertThrows(IllegalStateException.class, fixture.link::pause);
        assertThrows(IllegalArgumentException.class, () -> fixture.link.send(null));
        assertNull(fixture.link.getHello());
        assertEquals(ConnectionState.DISCONNECTED, fixture.link.getState());
        final Transport game = fixture.start();
        final List<Transport> started = List.of(game);
        final List<Transport> none = List.of();
        assertThrows(IllegalStateException.class, () -> fixture.session.start(started));
        assertThrows(IllegalArgumentException.class, () -> fixture.session.start(none));
        fixture.connect(fixture.link, game, fixture.session.getCode());
        final NetAddress address = game.getLocalAddress();
        assertThrows(IllegalStateException.class, () -> fixture.link.connect(SessionWay.UDP, address, "1", "x"));
        fixture.session.close();
        assertThrows(IllegalStateException.class, () -> fixture.session.start(started));
        assertThrows(IllegalArgumentException.class,
                     () -> new GameSession(null, SessionFixture.CONFIG, fixture.time, fixture.log));
        assertThrows(IllegalArgumentException.class, () -> new EditorLink(null, fixture.time));
    }
}
