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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.Transport;

/**
 * Tests of the texts of the session in parts, of the hello read back, and of what the game does with messages an
 * editor should not send (ADR-0402).
 */
final class SessionProtocolTest
{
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
     * A text is cut into parts of at most {@value SessionProtocol#PART_SIZE} bytes, sent at most
     * {@value SessionProtocol#WINDOW} ahead of those received, and reassembled.
     */
    @Test
    void testParts()
    {
        final TextSender sender = new TextSender();
        final byte[] text = new byte[SessionProtocol.PART_SIZE * (SessionProtocol.WINDOW + 2) + 1];
        text[text.length - 1] = 1;
        assertTrue(sender.add(Part.JOURNAL, 0, text));
        assertTrue(sender.add(Part.GROUP, 2, new byte[0]));
        final List<Part> sent = new ArrayList<>();
        sender.flush(sent::add);
        assertEquals(SessionProtocol.WINDOW, sent.size());
        assertEquals(SessionProtocol.WINDOW + 4, sender.getPending());
        for (int i = 0; i < 4; i++)
        {
            sender.received();
        }
        sender.flush(sent::add);
        assertEquals(SessionProtocol.WINDOW + 4, sent.size());

        final TextReceiver receiver = new TextReceiver();
        final List<byte[]> texts = new ArrayList<>();
        final List<Integer> numbers = new ArrayList<>();
        for (final Part part : sent)
        {
            assertTrue(receiver.receive(part, (kind, number, bytes) ->
            {
                texts.add(bytes);
                numbers.add(Integer.valueOf(number));
            }));
        }
        assertEquals(2, texts.size());
        assertEquals(text.length, texts.get(0).length);
        assertEquals(1, texts.get(0)[text.length - 1]);
        assertEquals(0, texts.get(1).length);
        assertEquals(List.of(Integer.valueOf(0), Integer.valueOf(2)), numbers);
        sender.clear();
        sender.received();
        assertEquals(0, sender.getPending());
        assertFalse(sender.add(Part.GROUP, 1, new byte[SessionProtocol.MAX_TEXT_SIZE + 1]));
    }

    /**
     * A part of an unknown kind, of no part, out of order or of another transfer is refused and drops the text.
     */
    @Test
    void testInvalidParts()
    {
        final TextReceiver receiver = new TextReceiver();
        final List<byte[]> texts = new ArrayList<>();
        final TextReceiver.TextInput input = (kind, number, bytes) -> texts.add(bytes);
        final byte[] bytes = new byte[1];
        assertFalse(receiver.receive(new Part(1, Part.LAST_KIND + 1, 0, 0, 1, bytes), input));
        assertFalse(receiver.receive(new Part(1, -1, 0, 0, 1, bytes), input));
        assertFalse(receiver.receive(new Part(1, Part.GROUP, 0, 0, 0, bytes), input));
        assertFalse(receiver.receive(new Part(1, Part.GROUP, 0, 0, TextReceiver.MAX_PARTS + 1, bytes), input));
        assertFalse(receiver.receive(new Part(1, Part.GROUP, 0, 1, 2, bytes), input));
        assertFalse(receiver.receive(new Part(1, Part.GROUP, 0, 2, 2, bytes), input));
        assertTrue(receiver.receive(new Part(1, Part.GROUP, 0, 0, 2, bytes), input));
        assertFalse(receiver.receive(new Part(2, Part.GROUP, 0, 1, 2, bytes), input));
        assertTrue(receiver.receive(new Part(3, Part.GROUP, 0, 0, 2, bytes), input));
        assertFalse(receiver.receive(new Part(3, Part.GROUP, 0, 0, 2, bytes), input));
        assertTrue(texts.isEmpty());
    }

    /**
     * A hello is read back from its text; a text that is not a hello is refused.
     */
    @Test
    void testHello()
    {
        final SessionHello hello = new SessionHello("a:b",
                                                    2,
                                                    List.of("x"),
                                                    List.of(new SessionDocument("k.json", "x", "h0", "h1", 1)),
                                                    true,
                                                    LiveEditor.QUARTER);
        assertEquals(hello, SessionHello.read(hello.toBytes()));
        final byte[] format = SessionFixture.bytes("{\"format\": \"x\"}");
        final byte[] empty = SessionFixture.bytes("{}");
        final byte[] array = SessionFixture.bytes("[]");
        final byte[] groups = Groups.toBytes(List.of());
        assertThrows(DefinitionException.class, () -> SessionHello.read(format));
        final DefinitionException missing = assertThrows(DefinitionException.class, () -> SessionHello.read(empty));
        assertEquals("session hello", missing.getSource());
        assertEquals(1, missing.getLine());
        assertThrows(DefinitionException.class, () -> SessionHello.read(array));
        assertThrows(DefinitionException.class, () -> Groups.read(groups));
        assertThrows(IllegalArgumentException.class,
                     () -> new SessionHello(null, 1, List.of(), List.of(), false, 1));
        assertThrows(IllegalArgumentException.class, () -> new SessionDocument("k", "f", "b", "h", -1));
        assertThrows(IllegalArgumentException.class, () -> new SessionDocument(null, "f", "b", "h", 0));
        assertThrows(IllegalArgumentException.class, () -> new SessionConfig("", 1, "N"));
        assertThrows(IllegalArgumentException.class, () -> new SessionConfig("a:b", -1, "N"));
        assertThrows(IllegalArgumentException.class, () -> SessionProtocol.clientConfig(null, "E", null));
        assertEquals("ab", SessionMessages.cut("abc", 2));
        assertEquals("", SessionMessages.cut(null, 2));
    }

    /**
     * The game refuses a text that is not a group, answers a group text it cannot read with a refusal, ignores an
     * unknown control and an invalid slowdown, and drops an editor that sends a part out of order.
     */
    @Test
    void testRawEditor()
    {
        final Transport game = fixture.start();
        final List<String> refused = new ArrayList<>();
        final List<String> states = new ArrayList<>();
        try (NetworkClient raw = new NetworkClient(SessionProtocol.clientConfig(game.getLocalAddress(),
                                                                                SessionFixture.EDITOR,
                                                                                fixture.session.getCode()),
                                                   fixture.network.open(0),
                                                   fixture.time))
        {
            raw.addMessageListener(SessionMessages.REFUSED, (id, message) -> refused.add(message.message()));
            raw.addMessageListener(SessionMessages.STATE,
                                   (id, state) -> states.add(state.paused() + " " + state.slowdown()));
            raw.connect();
            pump(raw);
            assertTrue(fixture.session.isAttached());

            raw.send(SessionMessages.PART, new Part(1, Part.HELLO, 0, 0, 1, new byte[0]));
            raw.send(SessionMessages.PART, new Part(2, Part.GROUP, 7, 0, 1, SessionFixture.bytes("{}")));
            raw.send(SessionMessages.CONTROL, new SessionMessages.Control(9, 0));
            raw.send(SessionMessages.CONTROL, new SessionMessages.Control(SessionMessages.Control.SLOW, 3));
            pump(raw);
            assertEquals(1, refused.size());
            assertEquals(List.of("false 1", "false 1"), states);

            raw.send(SessionMessages.PART, new Part(3, Part.GROUP, 8, 1, 2, new byte[0]));
            pump(raw);
            assertFalse(fixture.session.isAttached());
            assertEquals(ConnectionState.DISCONNECTED, raw.getState());
        }
    }

    /**
     * An editor of another version of the protocol is refused for its version, before its code is read (ADR-0468).
     */
    @Test
    void testOtherVersion()
    {
        final Transport game = fixture.start();
        final List<RejectReason> refused = new ArrayList<>();
        final ClientConfig config = new ClientConfig(game.getLocalAddress(),
                                                     SessionFixture.EDITOR,
                                                     SessionProtocol.GAME_ID,
                                                     SessionProtocol.VERSION - 1);
        try (NetworkClient raw = new NetworkClient(config.withMessageTypes(SessionMessages.TYPES),
                                                   fixture.network.open(0),
                                                   fixture.time))
        {
            raw.addConnectionListener(new ConnectionListener()
            {
                @Override
                public void onRejected(RejectReason reason, String text)
                {
                    refused.add(reason);
                }
            });
            raw.connect();
            pump(raw);

            assertEquals(List.of(RejectReason.GAME_MISMATCH), refused);
            assertFalse(fixture.session.isAttached());
        }
    }

    /**
     * A group the full inbox of the game does not take is refused at once.
     */
    @Test
    void testInboxFull()
    {
        fixture.attach();
        final JournalGroup group = fixture.dust(SessionFixture.rate(1L));
        fixture.editor.close();
        assertEquals(1, fixture.link.send(group));
        fixture.pump(20, fixture.link);
        assertTrue(fixture.events.lines.get(2).startsWith("refused 1 particles/dust.json: Group not posted"),
                   fixture.events.lines.toString());
    }

    /**
     * Updates the game and a raw client.
     *
     * @param raw The client.
     */
    private void pump(NetworkClient raw)
    {
        for (int i = 0; i < 20; i++)
        {
            fixture.now[0] += SessionFixture.STEP;
            fixture.inbox.deliverAll();
            fixture.session.update();
            raw.update();
        }
    }

    /**
     * A part equals another of the same values and bytes; its text names its values and the count of its bytes.
     */
    @Test
    void testPartValues()
    {
        final Part part = new Part(1, Part.GROUP, 2, 0, 1, new byte[]
        {
            1, 2
        });
        final Part same = new Part(1, Part.GROUP, 2, 0, 1, new byte[]
        {
            1, 2
        });
        final Part other = new Part(1, Part.GROUP, 2, 0, 1, new byte[]
        {
            1, 3
        });

        assertEquals(part, same);
        assertEquals(part.hashCode(), same.hashCode());
        assertNotEquals(part, other);
        assertNotEquals(part, new Part(2, Part.GROUP, 2, 0, 1, part.bytes()));
        final Object text = "part";
        assertNotEquals(text, part);
        assertEquals("Part[transfer=1, kind=2, number=2, index=0, count=1, bytes=2]", part.toString());
    }
}
