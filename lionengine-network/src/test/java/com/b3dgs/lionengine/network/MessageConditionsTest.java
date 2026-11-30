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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the game messages and the chat of a server and three clients under the conditions of the integration test of
 * the feature page (latency 0.1 s, jitter 0.02 s, loss 0.1, duplication 0.05, reordering 0.05), three fixed seeds:
 * every reliable message arrives once and in order both ways (sent to one player, to everyone, relayed to everyone but
 * its sender, fragmented or not), every unreliable message that arrives is newer than the last one of its type, and
 * every peer shows the same chat in the same order (REQ-NET-010, REQ-NET-011, ADR-0039 sections 7 and 8, ADR-0109).
 */
final class MessageConditionsTest
{
    /** Steps given to the clients to join, 5 s. */
    private static final int JOIN_STEPS = 300;
    /** Steps of sending, 10 s. */
    private static final int ACTION_STEPS = 600;
    /** Steps that deliver every reliable message, 10 s. */
    private static final int SETTLE_STEPS = 600;
    /** Steps between two texts of a client. */
    private static final int TEXT_STEPS = 3;
    /** Steps between two texts of the server to one player. */
    private static final int ONE_STEPS = 10;
    /** Steps between two texts of the server to everyone. */
    private static final int ALL_STEPS = 7;
    /** Steps between two large messages of the server to everyone, fragmented. */
    private static final int BLOB_STEPS = 60;
    /** Length of the first large message. */
    private static final int BLOB = 5000;
    /** Steps between two chat messages of a client, 1.5 s, under the rate limit. */
    private static final int CHAT_STEPS = 90;
    /** Names of the clients. */
    private static final List<String> NAMES = List.of("Ann", "Bob", "Cid");

    /** Server of the test. */
    private NetworkServer server;
    /** Messages expected by each player, by id, in the order the server sent them. */
    private final Map<Integer, List<String>> expected = new HashMap<>();
    /** Texts received by the server, by sender id. */
    private final Map<Integer, List<String>> serverTexts = new HashMap<>();
    /** Texts sent by each client, by id. */
    private final Map<Integer, List<String>> sentTexts = new HashMap<>();
    /** Reliable messages received by each client, by id. */
    private final Map<Integer, List<String>> received = new HashMap<>();
    /** Last position received by each peer from each sender, by receiver and sender, {@code -1} before any. */
    private final Map<String, Integer> lastPositions = new HashMap<>();
    /** Positions received. */
    private int positions;
    /** Chat of each peer, by id, {@code 0} for the server. */
    private final Map<Integer, List<String>> chats = new HashMap<>();

    /**
     * Records the reception of a position: it must be newer than the last one from its sender.
     *
     * @param receiverId The receiver, {@code 0} for the server.
     * @param senderId The sender.
     * @param step The step carried by the position.
     */
    private void position(int receiverId, int senderId, int step)
    {
        final String key = receiverId + ">" + senderId;
        final int last = lastPositions.getOrDefault(key, Integer.valueOf(-1)).intValue();
        assertTrue(step > last, () -> key + " received " + step + " after " + last);
        lastPositions.put(key, Integer.valueOf(step));
        positions++;
    }

    /**
     * Sends a text to one player and records it as expected.
     *
     * @param playerId The player id.
     * @param text The text.
     */
    private void sendTo(int playerId, String text)
    {
        server.send(playerId, TestMessages.TEXT, text);
        expected.get(Integer.valueOf(playerId)).add(text);
    }

    /**
     * Sends a message to every player but one and records it as expected.
     *
     * @param <T> The message type.
     * @param exceptId The player excluded, {@code 0} for none.
     * @param type The type.
     * @param message The message.
     * @param recorded The message as recorded by a client.
     */
    private <T> void sendToOthers(int exceptId, MessageType<T> type, T message, String recorded)
    {
        server.sendToAllExcept(exceptId, type, message);
        for (final Map.Entry<Integer, List<String>> entry : expected.entrySet())
        {
            if (entry.getKey().intValue() != exceptId)
            {
                entry.getValue().add(recorded);
            }
        }
    }

    /**
     * Joins a client that records what it receives.
     *
     * @param rig The rig.
     * @param name The player name.
     * @return The client.
     */
    private NetworkClient join(SessionRig rig, String name)
    {
        final NetworkClient client = rig.client(rig.clientConfig(name).withMessageTypes(TestMessages.all()));
        final List<String> texts = new ArrayList<>();
        final List<String> chat = new ArrayList<>();
        client.addMessageListener(TestMessages.TEXT, (sender, text) -> texts.add(text));
        client.addMessageListener(TestMessages.BLOB, (sender, bytes) -> texts.add("blob " + bytes.length));
        client.addMessageListener(TestMessages.POSITION,
                                  (sender, position) -> position(client.getPlayerId(),
                                                                 position.getY(),
                                                                 position.getX()));
        client.addChatListener(message -> chat.add(message.getSenderId() + ": " + message.getText()));
        client.connect();
        rig.run(JOIN_STEPS);
        final Integer id = Integer.valueOf(client.getPlayerId());
        received.put(id, texts);
        chats.put(id, chat);
        expected.put(id, new ArrayList<>());
        serverTexts.put(id, new ArrayList<>());
        sentTexts.put(id, new ArrayList<>());
        return client;
    }

    /**
     * Registers the listeners of the server: it records and relays the texts of the players, and records positions
     * and chat.
     */
    private void listenServer()
    {
        server.addMessageListener(TestMessages.TEXT, (sender, text) ->
        {
            serverTexts.get(Integer.valueOf(sender)).add(text);
            sendToOthers(sender, TestMessages.TEXT, text, text);
        });
        server.addMessageListener(TestMessages.POSITION,
                                  (sender, position) -> position(PlayerInfo.SERVER_ID, sender, position.getX()));
        final List<String> chat = new ArrayList<>();
        server.addChatListener(message -> chat.add(message.getSenderId() + ": " + message.getText()));
        chats.put(Integer.valueOf(PlayerInfo.SERVER_ID), chat);
    }

    /**
     * Sends what the clients send in a step.
     *
     * @param clients The clients.
     * @param step The step.
     */
    private void sendClients(List<NetworkClient> clients, int step)
    {
        for (final NetworkClient client : clients)
        {
            final int id = client.getPlayerId();
            client.send(TestMessages.POSITION, new TestMessages.Position(step, id));
            if ((step + id) % TEXT_STEPS == 0)
            {
                final String text = client.getConfig().getPlayerName() + "-" + step;
                client.send(TestMessages.TEXT, text);
                sentTexts.get(Integer.valueOf(id)).add(text);
            }
            if ((step + id * 30) % CHAT_STEPS == 0)
            {
                client.sendChat(ChatMessage.EVERYONE, "chat " + step);
            }
        }
    }

    /**
     * Sends what the server sends in a step.
     *
     * @param clients The clients.
     * @param step The step.
     */
    private void sendServer(List<NetworkClient> clients, int step)
    {
        server.sendToAll(TestMessages.POSITION, new TestMessages.Position(step, PlayerInfo.SERVER_ID));
        if (step % ONE_STEPS == 0)
        {
            sendTo(clients.get(step / ONE_STEPS % clients.size()).getPlayerId(), "one-" + step);
        }
        if (step % ALL_STEPS == 0)
        {
            sendToOthers(PlayerInfo.SERVER_ID, TestMessages.TEXT, "all-" + step, "all-" + step);
        }
        if (step % BLOB_STEPS == 0)
        {
            final int length = BLOB + step;
            sendToOthers(PlayerInfo.SERVER_ID, TestMessages.BLOB, TestMessages.bytes(length), "blob " + length);
        }
        if (step % (CHAT_STEPS * 2) == 0)
        {
            server.sendChat(ChatMessage.EVERYONE, "server " + step);
        }
    }

    /**
     * Under loss, jitter, duplication and reordering, every reliable message arrives once and in order, unreliable
     * messages never go back in time, and every peer shows the same chat.
     *
     * @param seed The seed of the conditions.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        31L, 32L, 33L
    })
    void testDelivery(long seed)
    {
        final NetworkConditions conditions = new NetworkConditions(0.1, 0.02, 0.1, 0.05, 0.05, seed);
        try (SessionRig rig = new SessionRig(SessionRig.serverConfig().withMessageTypes(TestMessages.all()),
                                             conditions))
        {
            server = rig.getServer();
            listenServer();
            final List<NetworkClient> clients = new ArrayList<>();
            for (final String name : NAMES)
            {
                clients.add(join(rig, name));
            }
            for (int step = 0; step < ACTION_STEPS; step++)
            {
                server.setTick(step);
                sendClients(clients, step);
                sendServer(clients, step);
                rig.step();
            }
            rig.run(SETTLE_STEPS);

            assertEquals(NAMES.size(), server.getConnectionCount());
            for (final NetworkClient client : clients)
            {
                final Integer id = Integer.valueOf(client.getPlayerId());
                assertEquals(sentTexts.get(id), serverTexts.get(id));
                assertEquals(expected.get(id), received.get(id));
                assertEquals(chats.get(Integer.valueOf(PlayerInfo.SERVER_ID)), chats.get(id));
            }
            assertTrue(chats.get(Integer.valueOf(PlayerInfo.SERVER_ID)).size() > NAMES.size() * 5);
            assertTrue(positions > ACTION_STEPS * NAMES.size(), () -> "Positions received: " + positions);
        }
    }
}
