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
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the chat of the sessions: the relay to everyone and to one player, the messages of the server, the filter, the
 * rate limit, the checks of the arguments, the order with the player events and the messages that break the protocol
 * (REQ-NET-010, ADR-0109).
 */
final class ChatTest
{
    /** Steps that deliver everything over a loopback network. */
    private static final int SETTLE = 3;
    /** One second, in nanoseconds. */
    private static final long SECOND = 1_000_000_000L;
    /** Steps of ten seconds. */
    private static final int TEN_SECONDS = 600;
    /** Steps of one second. */
    private static final int ONE_SECOND = 60;
    /** Server tick of the tests. */
    private static final int TICK = 42;
    /** Target that no player has. */
    private static final int MISSING = 99;
    /** A text over the limit. */
    private static final String TOO_LONG = "x".repeat(ChatMessage.MAX_LENGTH + 1);
    /** Texts that are not valid. */
    private static final List<String> INVALID = List.of("", "a\nb", "a\u007fb", "\ud800", "a\udc00b", TOO_LONG);
    /** Burst of the rate limit. */
    private static final int BURST = Protocol.CHAT_BURST;

    /**
     * Records the chat events and the player events as text, in their order of delivery.
     */
    private static final class ChatLog implements ChatListener, PlayerListener
    {
        /** Events, in order. */
        private final List<String> events = new ArrayList<>();

        @Override
        public void onChat(ChatMessage message)
        {
            events.add(line(message.getSenderId(),
                            message.getSenderName(),
                            message.getTargetId(),
                            message.getTick(),
                            message.getText()));
        }

        @Override
        public void onChatLimited(int targetId, String text)
        {
            events.add("limited " + targetId + " " + text);
        }

        @Override
        public void onPlayerJoined(PlayerInfo player)
        {
            events.add("joined " + player.getId() + " " + player.getName());
        }

        @Override
        public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
        {
            events.add("left " + player.getId() + " " + reason);
        }
    }

    /**
     * Writes a message.
     */
    @FunctionalInterface
    private interface Content
    {
        /**
         * Writes the content.
         *
         * @param writer The writer.
         */
        void write(NetWriter writer);
    }

    /**
     * Returns the text of a chat event.
     *
     * @param sender The sender id.
     * @param name The sender name.
     * @param target The target.
     * @param tick The tick.
     * @param text The text.
     * @return The line.
     */
    private static String line(int sender, String name, int target, int tick, String text)
    {
        return sender + " " + name + ">" + target + "@" + tick + " " + text;
    }

    /**
     * Writes a message.
     *
     * @param content The content.
     * @return The writer.
     */
    private static NetWriter message(Content content)
    {
        final NetWriter writer = new NetWriter(SessionMessages.MAX_SIZE);
        content.write(writer);
        return writer;
    }

    /**
     * Writes a chat request field by field.
     *
     * @param writer The writer.
     * @param target The target.
     * @param text The text.
     */
    private static void request(NetWriter writer, int target, String text)
    {
        writer.writeByte((byte) SessionMessages.CHAT_REQUEST);
        writer.writeVarInt(target);
        writer.writeString(text, TOO_LONG.length());
    }

    /**
     * Writes a relayed message field by field.
     *
     * @param writer The writer.
     * @param sender The sender id.
     * @param name The sender name.
     * @param target The target.
     * @param text The text.
     */
    private static void relayed(NetWriter writer, int sender, String name, int target, String text)
    {
        writer.writeByte((byte) SessionMessages.CHAT);
        writer.writeVarInt(sender);
        writer.writeString(name, Protocol.MAX_TEXT);
        writer.writeVarInt(target);
        writer.writeString(text, TOO_LONG.length());
        writer.writeSignedVarInt(0);
    }

    /**
     * Writes a notice field by field.
     *
     * @param writer The writer.
     * @param target The target.
     * @param text The text.
     */
    private static void notice(NetWriter writer, int target, String text)
    {
        writer.writeByte((byte) SessionMessages.CHAT_LIMITED);
        writer.writeVarInt(target);
        writer.writeString(text, TOO_LONG.length());
    }

    /** Rig. */
    private SessionRig rig;
    /** Chat of the server. */
    private final ChatLog server = new ChatLog();

    /**
     * Creates the rig.
     */
    @BeforeEach
    void before()
    {
        rig = new SessionRig();
        rig.getServer().addChatListener(server);
        rig.getServer().setTick(TICK);
    }

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        rig.close();
    }

    /**
     * Joins a client that records its chat, and delivers the player lists.
     *
     * @param name The player name.
     * @param log The log.
     * @return The client.
     */
    private NetworkClient join(String name, ChatLog log)
    {
        final NetworkClient client = rig.join(name, new EventLog());
        client.addChatListener(log);
        rig.run(SETTLE);
        return client;
    }

    /**
     * Sends messages to everyone.
     *
     * @param client The sender.
     * @param first The number of the first text.
     * @param count The number of messages.
     */
    private static void sendMany(NetworkClient client, int first, int count)
    {
        for (int i = first; i < first + count; i++)
        {
            client.sendChat(ChatMessage.EVERYONE, "m" + i);
        }
    }

    /**
     * Returns the lines of messages to everyone.
     *
     * @param sender The sender id.
     * @param name The sender name.
     * @param first The number of the first text.
     * @param count The number of messages.
     * @return The lines.
     */
    private static List<String> lines(int sender, String name, int first, int count)
    {
        final List<String> lines = new ArrayList<>();
        for (int i = first; i < first + count; i++)
        {
            lines.add(line(sender, name, ChatMessage.EVERYONE, TICK, "m" + i));
        }
        return lines;
    }

    /**
     * A message to everyone reaches every client, the sender included, and the server listener, with the sender, its
     * name, the target, the text and the tick of the relay.
     */
    @Test
    void testToEveryone()
    {
        final ChatLog annLog = new ChatLog();
        final ChatLog bobLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        join("Bob", bobLog);

        ann.sendChat(ChatMessage.EVERYONE, "hello");
        rig.getServer().setTick(TICK + 1);
        rig.run(SETTLE);

        final String expected = line(ann.getPlayerId(), "Ann", ChatMessage.EVERYONE, TICK + 1, "hello");
        assertEquals(List.of(expected), annLog.events);
        assertEquals(List.of(expected), bobLog.events);
        assertEquals(List.of(expected), server.events);
    }

    /**
     * The tick of a message is the one set when the server relays it, {@code 0} when never set.
     */
    @Test
    void testTick()
    {
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);

        rig.getServer().setTick(0);
        ann.sendChat(ChatMessage.EVERYONE, "a");
        rig.run(SETTLE);
        rig.getServer().setTick(-1);
        ann.sendChat(ChatMessage.EVERYONE, "b");
        rig.run(SETTLE);

        final int id = ann.getPlayerId();
        assertEquals(List.of(line(id, "Ann", 0, 0, "a"), line(id, "Ann", 0, -1, "b")), annLog.events);
    }

    /**
     * A message to one player reaches that player and its sender, and the server listener, not a third client.
     */
    @Test
    void testPrivate()
    {
        final ChatLog annLog = new ChatLog();
        final ChatLog bobLog = new ChatLog();
        final ChatLog catLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final NetworkClient bob = join("Bob", bobLog);
        join("Cat", catLog);

        ann.sendChat(bob.getPlayerId(), "psst");
        rig.run(SETTLE);

        final String expected = line(ann.getPlayerId(), "Ann", bob.getPlayerId(), TICK, "psst");
        assertEquals(List.of(expected), annLog.events);
        assertEquals(List.of(expected), bobLog.events);
        assertEquals(List.of(expected), server.events);
        assertTrue(catLog.events.isEmpty());

        ann.sendChat(ann.getPlayerId(), "self");
        rig.run(SETTLE);

        assertEquals(2, annLog.events.size());
        assertEquals(1, bobLog.events.size());
        assertTrue(catLog.events.isEmpty());
    }

    /**
     * The server sends to everyone and to one player, as sender 0 under its current name, delivered to its own
     * listeners during the call, neither filtered nor limited.
     */
    @Test
    void testServerChat()
    {
        final ChatLog annLog = new ChatLog();
        final ChatLog bobLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        join("Bob", bobLog);
        final List<String> filtered = new ArrayList<>();
        rig.getServer().setChatFilter(message ->
        {
            filtered.add(message.getText());
            return null;
        });

        rig.getServer().sendChat(ChatMessage.EVERYONE, "hello");

        final String all = line(PlayerInfo.SERVER_ID, SessionRig.SERVER_NAME, 0, TICK, "hello");
        assertEquals(List.of(all), server.events);
        rig.run(SETTLE);
        assertEquals(List.of(all), annLog.events);
        assertEquals(List.of(all), bobLog.events);

        rig.getServer().setServerName("Renamed");
        for (int i = 0; i < BURST * 2; i++)
        {
            rig.getServer().sendChat(ann.getPlayerId(), "to Ann " + i);
        }
        rig.run(SETTLE);

        final String last = line(PlayerInfo.SERVER_ID, "Renamed", ann.getPlayerId(), TICK, "to Ann " + (BURST * 2 - 1));
        assertEquals(1 + BURST * 2, server.events.size());
        assertEquals(last, server.events.get(BURST * 2));
        assertEquals(1 + BURST * 2, annLog.events.size());
        assertEquals(last, annLog.events.get(BURST * 2));
        assertEquals(1, bobLog.events.size());
        assertTrue(filtered.isEmpty());
    }

    /**
     * The server refuses an invalid text, a target that is not everyone nor a connected player, and a closed state;
     * the longest text and a surrogate pair are valid.
     */
    @Test
    void testServerChatChecks()
    {
        final ChatLog annLog = new ChatLog();
        join("Ann", annLog);
        final NetworkServer chat = rig.getServer();

        for (final String text : INVALID)
        {
            assertThrows(IllegalArgumentException.class, () -> chat.sendChat(ChatMessage.EVERYONE, text), text);
        }
        assertThrows(IllegalArgumentException.class, () -> chat.sendChat(ChatMessage.EVERYONE, null));
        assertThrows(IllegalArgumentException.class, () -> chat.sendChat(MISSING, "x"));
        assertThrows(IllegalArgumentException.class, () -> chat.sendChat(-1, "x"));
        assertTrue(server.events.isEmpty());

        chat.sendChat(ChatMessage.EVERYONE, "x".repeat(ChatMessage.MAX_LENGTH));
        chat.sendChat(ChatMessage.EVERYONE, "😀");
        rig.run(SETTLE);

        assertEquals(2, server.events.size());
        assertEquals(2, annLog.events.size());

        chat.close();

        assertThrows(IllegalStateException.class, () -> chat.sendChat(ChatMessage.EVERYONE, "x"));
    }

    /**
     * A filter that returns the same text, another text or {@code null}: the message is relayed unchanged, relayed
     * changed, or dropped without a notice.
     */
    @Test
    void testFilter()
    {
        final ChatLog annLog = new ChatLog();
        final ChatLog bobLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        join("Bob", bobLog);
        rig.getServer().setChatFilter(message ->
        {
            final String text = message.getText();
            final String result;
            if ("drop".equals(text))
            {
                result = null;
            }
            else
            {
                result = text.toUpperCase();
            }
            return result;
        });

        ann.sendChat(ChatMessage.EVERYONE, "SAME");
        ann.sendChat(ChatMessage.EVERYONE, "drop");
        ann.sendChat(ChatMessage.EVERYONE, "shout");
        rig.run(SETTLE);

        final int id = ann.getPlayerId();
        final List<String> expected = List.of(line(id, "Ann", 0, TICK, "SAME"), line(id, "Ann", 0, TICK, "SHOUT"));
        assertEquals(expected, annLog.events);
        assertEquals(expected, bobLog.events);
        assertEquals(expected, server.events);

        rig.getServer().setChatFilter(null);
        ann.sendChat(ChatMessage.EVERYONE, "drop");
        rig.run(SETTLE);

        assertEquals(3, annLog.events.size());
    }

    /**
     * The filter sees the sender with its current name after a rename, the target and the current tick; a private
     * message to a missing player and a message over the rate limit never reach it.
     */
    @Test
    void testFilterSeesCurrentState()
    {
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final NetworkClient bob = join("Bob", new ChatLog());
        final List<String> seen = new ArrayList<>();
        rig.getServer().setChatFilter(message ->
        {
            seen.add(message.toString());
            return message.getText();
        });

        ann.requestName("Annie");
        rig.run(SETTLE);
        rig.getServer().setTick(7);
        ann.sendChat(bob.getPlayerId(), "hi");
        ann.sendChat(MISSING, "nobody");
        rig.run(SETTLE);

        final int id = ann.getPlayerId();
        assertEquals(List.of("Annie (" + id + ") to " + bob.getPlayerId() + " at 7: hi"), seen);
        assertEquals(List.of(line(id, "Annie", bob.getPlayerId(), 7, "hi")), annLog.events);

        seen.clear();
        sendMany(ann, 0, BURST + 1);
        rig.run(SETTLE);

        assertEquals(BURST - 2, seen.size());
    }

    /**
     * A filter that returns an invalid text makes {@code update()} throw {@link IllegalStateException}.
     */
    @Test
    void testFilterInvalidText()
    {
        final NetworkClient ann = join("Ann", new ChatLog());
        final String[] result = new String[1];
        rig.getServer().setChatFilter(message -> result[0]);

        for (final String text : INVALID)
        {
            result[0] = text;
            ann.sendChat(ChatMessage.EVERYONE, "x");
            assertThrows(IllegalStateException.class, () -> rig.run(SETTLE), text);
            rig.getTime().advance(SECOND * 2L);
        }

        assertTrue(server.events.isEmpty());
    }

    /**
     * A message to a player who left, or who never existed, is dropped silently: no relay, no notice, no filter call.
     */
    @Test
    void testTargetLeft()
    {
        final ChatLog annLog = new ChatLog();
        final ChatLog catLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final NetworkClient bob = join("Bob", new ChatLog());
        join("Cat", catLog);
        final int bobId = bob.getPlayerId();
        final int[] calls = new int[1];
        rig.getServer().setChatFilter(message ->
        {
            calls[0]++;
            return message.getText();
        });
        rig.close(bob);
        rig.run(SETTLE);

        ann.sendChat(bobId, "gone");
        ann.sendChat(MISSING, "never");
        rig.run(SETTLE);

        assertTrue(annLog.events.isEmpty());
        assertTrue(catLog.events.isEmpty());
        assertTrue(server.events.isEmpty());
        assertEquals(0, calls[0]);
    }

    /**
     * Five messages in one step are relayed, the sixth is limited: its sender alone is told, with its target and its
     * text; the bucket of another player is not touched.
     */
    @Test
    void testRateBurst()
    {
        final ChatLog annLog = new ChatLog();
        final ChatLog bobLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final NetworkClient bob = join("Bob", bobLog);

        sendMany(ann, 0, BURST + 1);
        rig.run(SETTLE);

        final List<String> expected = lines(ann.getPlayerId(), "Ann", 0, BURST);
        assertEquals(expected, bobLog.events);
        assertEquals(expected, server.events);
        final List<String> own = new ArrayList<>(expected);
        own.add("limited 0 m" + BURST);
        assertEquals(own, annLog.events);

        bob.sendChat(ann.getPlayerId(), "mine");
        rig.run(SETTLE);

        assertEquals(BURST + 1, server.events.size());
        assertEquals(BURST + 2, annLog.events.size());
    }

    /**
     * A limited private message reports its target and text; a limited message is not filtered nor relayed.
     */
    @Test
    void testRateLimitedPrivate()
    {
        final ChatLog annLog = new ChatLog();
        final ChatLog bobLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final NetworkClient bob = join("Bob", bobLog);

        sendMany(ann, 0, BURST);
        ann.sendChat(bob.getPlayerId(), "late");
        rig.run(SETTLE);

        assertEquals("limited " + bob.getPlayerId() + " late", annLog.events.get(BURST));
        assertEquals(BURST, bobLog.events.size());
    }

    /**
     * After one second one more message passes, and the next one is limited.
     */
    @Test
    void testRateRefill()
    {
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        sendMany(ann, 0, BURST + 1);
        rig.run(SETTLE);
        annLog.events.clear();

        rig.run(ONE_SECOND);
        sendMany(ann, BURST + 1, 2);
        rig.run(SETTLE);

        assertEquals(List.of(line(ann.getPlayerId(), "Ann", 0, TICK, "m" + (BURST + 1)), "limited 0 m" + (BURST + 2)),
                     annLog.events);
    }

    /**
     * After a long idle time the bucket holds the burst only: five messages pass, the others are limited.
     */
    @Test
    void testRateCapacity()
    {
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        sendMany(ann, 0, BURST);
        rig.run(SETTLE);
        annLog.events.clear();

        rig.run(TEN_SECONDS);
        sendMany(ann, BURST, BURST + 2);
        rig.run(SETTLE);

        final List<String> expected = lines(ann.getPlayerId(), "Ann", BURST, BURST);
        expected.add("limited 0 m" + (BURST * 2));
        expected.add("limited 0 m" + (BURST * 2 + 1));
        assertEquals(expected, annLog.events);
    }

    /**
     * After a burst of five, messages spaced by exactly one second all pass, and one spaced by one nanosecond less is
     * limited.
     */
    @Test
    void testRateSpaced()
    {
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final long cycle = SECOND - SETTLE * SessionRig.STEP;
        sendMany(ann, 0, BURST);
        rig.run(SETTLE);
        for (int i = BURST; i < BURST + 3; i++)
        {
            rig.getTime().advance(cycle);
            sendMany(ann, i, 1);
            rig.run(SETTLE);
        }

        assertEquals(lines(ann.getPlayerId(), "Ann", 0, BURST + 3), annLog.events);

        rig.getTime().advance(cycle - 1L);
        sendMany(ann, BURST + 3, 1);
        rig.run(SETTLE);

        assertEquals("limited 0 m" + (BURST + 3), annLog.events.get(BURST + 3));
    }

    /**
     * A client refuses an invalid target or text, and a client not connected or closed refuses to send.
     */
    @Test
    void testClientChecks()
    {
        final NetworkClient ann = join("Ann", new ChatLog());

        for (final String text : INVALID)
        {
            assertThrows(IllegalArgumentException.class, () -> ann.sendChat(ChatMessage.EVERYONE, text), text);
        }
        assertThrows(IllegalArgumentException.class, () -> ann.sendChat(ChatMessage.EVERYONE, null));
        assertThrows(IllegalArgumentException.class, () -> ann.sendChat(-1, "x"));
        ann.sendChat(MISSING, "x".repeat(ChatMessage.MAX_LENGTH));
        ann.sendChat(ChatMessage.EVERYONE, "😀");
        rig.run(SETTLE);

        assertEquals(1, server.events.size());

        final NetworkClient idle = rig.client(rig.clientConfig("Idle"));

        assertThrows(IllegalStateException.class, () -> idle.sendChat(ChatMessage.EVERYONE, "x"));
        assertThrows(IllegalStateException.class, () -> idle.sendChat(-1, ""));

        rig.close(ann);

        assertThrows(IllegalStateException.class, () -> ann.sendChat(ChatMessage.EVERYONE, "x"));
    }

    /**
     * Checks the registration of chat listeners.
     *
     * @param add The registration.
     * @param remove The unregistration.
     */
    private static void checkRegistration(Consumer<ChatListener> add, Consumer<ChatListener> remove)
    {
        final ChatListener listener = new ChatLog();

        assertThrows(IllegalArgumentException.class, () -> add.accept(null));
        assertThrows(IllegalArgumentException.class, () -> remove.accept(null));
        assertThrows(IllegalArgumentException.class, () -> remove.accept(listener));

        add.accept(listener);

        assertThrows(IllegalArgumentException.class, () -> add.accept(listener));

        remove.accept(listener);

        assertThrows(IllegalArgumentException.class, () -> remove.accept(listener));

        add.accept(listener);
    }

    /**
     * The notice of the rate limit does nothing by default, so that a listener of the messages alone is a lambda.
     */
    @Test
    void testDefaultNotice()
    {
        final List<String> received = new ArrayList<>();
        final ChatListener listener = message -> received.add(message.getText());

        listener.onChatLimited(ChatMessage.EVERYONE, "dropped");

        assertTrue(received.isEmpty());
    }

    /**
     * The chat listeners of the server refuse {@code null}, a second registration and an unknown listener.
     */
    @Test
    void testServerListenerRegistration()
    {
        checkRegistration(rig.getServer()::addChatListener, rig.getServer()::removeChatListener);
    }

    /**
     * The chat listeners of a client refuse {@code null}, a second registration and an unknown listener.
     */
    @Test
    void testClientListenerRegistration()
    {
        final NetworkClient idle = rig.client(rig.clientConfig("Idle"));

        checkRegistration(idle::addChatListener, idle::removeChatListener);
    }

    /**
     * A listener removed during a delivery still receives that event and not the next; one added during a delivery
     * receives the next event and not that one (ADR-0018).
     */
    @Test
    void testListenerChangeDuringDelivery()
    {
        final ChatLog late = new ChatLog();
        final ChatLog removed = new ChatLog();
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final boolean[] done = new boolean[1];
        ann.addChatListener(removed);
        ann.addChatListener(message ->
        {
            if (!done[0])
            {
                done[0] = true;
                ann.removeChatListener(removed);
                ann.addChatListener(late);
            }
        });

        ann.sendChat(ChatMessage.EVERYONE, "one");
        rig.run(SETTLE);

        assertEquals(1, removed.events.size());
        assertTrue(late.events.isEmpty());

        ann.sendChat(ChatMessage.EVERYONE, "two");
        rig.run(SETTLE);

        assertEquals(1, removed.events.size());
        assertEquals(1, late.events.size());
        assertEquals(2, annLog.events.size());
    }

    /**
     * A message of a player who just joined reaches another client after that player joined event.
     */
    @Test
    void testOrderWithPlayerEvents()
    {
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        ann.addPlayerListener(annLog);
        final NetworkClient bob = rig.join("Bob", new EventLog());

        bob.sendChat(ChatMessage.EVERYONE, "hi");
        rig.run(SETTLE);
        rig.close(bob);
        rig.run(SETTLE);

        final int id = bob.getPlayerId();
        assertEquals(List.of("joined " + id + " Bob",
                             line(id, "Bob", 0, TICK, "hi"),
                             "left " + id + " QUIT"),
                     annLog.events);
    }

    /**
     * A client that sends an invalid chat request, or a message of the server, is ended with
     * {@link DisconnectReason#PROTOCOL_ERROR} and reported left to the others.
     */
    @Test
    void testServerProtocolErrors()
    {
        final List<Content> invalid = List.of(w -> request(w, 0, ""),
                                              w -> request(w, 0, "a\nb"),
                                              w -> request(w, 0, "a\u007fb"),
                                              w -> request(w, -1, "x"),
                                              w -> request(w, 0, TOO_LONG),
                                              w ->
                                              {
                                                  request(w, 0, "x");
                                                  w.writeByte((byte) 0);
                                              },
                                              w -> w.writeByte((byte) SessionMessages.CHAT_REQUEST),
                                              w -> relayed(w, 0, "Test server", 0, "x"),
                                              w -> notice(w, 0, "x"));
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        ann.addPlayerListener(annLog);

        for (int i = 0; i < invalid.size(); i++)
        {
            final EventLog log = new EventLog();
            final NetworkClient peer = rig.join("P" + i, log);
            rig.run(SETTLE);
            final int id = peer.getPlayerId();
            annLog.events.clear();

            ByteChannels.sendReliable(peer, message(invalid.get(i)));
            rig.run(SETTLE);

            assertEquals("DISCONNECTED PROTOCOL_ERROR", log.last(), () -> "Case " + log.getEvents());
            assertEquals(List.of("left " + id + " PROTOCOL_ERROR"), annLog.events);
            assertEquals(1, rig.getServer().getConnectionCount());
        }
        assertTrue(server.events.isEmpty());
    }

    /**
     * A client that receives a chat message or a notice that breaks the protocol, or a chat request, leaves with
     * {@link DisconnectReason#PROTOCOL_ERROR}.
     */
    @Test
    void testClientProtocolErrors()
    {
        final List<Content> invalid = List.of(w -> relayed(w, MISSING, "Bob", 0, "x"),
                                              w -> relayed(w, 2, "Bob", 3, "x"),
                                              w -> relayed(w, 2, "", 0, "x"),
                                              w -> relayed(w, 2, " Bob", 0, "x"),
                                              w -> relayed(w, 2, "x".repeat(ServerConfig.MAX_NAME_LENGTH + 1), 0, "x"),
                                              w -> relayed(w, 2, "Bob", 0, ""),
                                              w -> relayed(w, 2, "Bob", 0, "a\nb"),
                                              w -> relayed(w, 2, "Bob", 0, TOO_LONG),
                                              w -> relayed(w, 2, "Bob", -1, "x"),
                                              w ->
                                              {
                                                  relayed(w, 2, "Bob", 0, "x");
                                                  w.writeByte((byte) 0);
                                              },
                                              w -> w.writeByte((byte) SessionMessages.CHAT),
                                              w -> request(w, 0, "x"),
                                              w -> notice(w, 0, ""),
                                              w -> notice(w, 0, "a\nb"),
                                              w -> notice(w, -1, "x"),
                                              w ->
                                              {
                                                  notice(w, 0, "x");
                                                  w.writeByte((byte) 0);
                                              },
                                              w -> w.writeByte((byte) SessionMessages.CHAT_LIMITED));

        for (int i = 0; i < invalid.size(); i++)
        {
            try (SessionRig own = new SessionRig())
            {
                final EventLog log = new EventLog();
                final NetworkClient ann = own.join("Ann", log);
                final ChatLog annLog = new ChatLog();
                ann.addChatListener(annLog);
                own.join("Bob", new EventLog());
                own.run(SETTLE);

                ByteChannels.sendReliable(own.getServer(), ann.getPlayerId(), message(invalid.get(i)));
                own.run(SETTLE);

                assertEquals("DISCONNECTED PROTOCOL_ERROR", log.last(), "Case " + i);
                assertTrue(annLog.events.isEmpty(), "Case " + i);
            }
        }
    }

    /**
     * A client accepts a message of the server, one of another player to everyone, one sent by itself to a player, and
     * a notice, as raw session messages.
     */
    @Test
    void testClientValidMessages()
    {
        final ChatLog annLog = new ChatLog();
        final NetworkClient ann = join("Ann", annLog);
        final NetworkClient bob = join("Bob", new ChatLog());
        final int annId = ann.getPlayerId();
        final int bobId = bob.getPlayerId();

        ByteChannels.sendReliable(rig.getServer(), annId, message(w -> relayed(w, 0, "Test server", 0, "x")));
        ByteChannels.sendReliable(rig.getServer(), annId, message(w -> relayed(w, bobId, "Bob", annId, "y")));
        ByteChannels.sendReliable(rig.getServer(), annId, message(w -> relayed(w, annId, "Ann", bobId, "z")));
        ByteChannels.sendReliable(rig.getServer(), annId, message(w -> notice(w, bobId, "w")));
        rig.run(SETTLE);

        assertEquals(List.of(line(0, "Test server", 0, 0, "x"),
                             line(bobId, "Bob", annId, 0, "y"),
                             line(annId, "Ann", bobId, 0, "z"),
                             "limited " + bobId + " w"),
                     annLog.events);
        assertEquals(ConnectionState.CONNECTED, ann.getState());
    }
}
