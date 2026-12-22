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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.Transport;

/**
 * The editor side of the session (ADR-0402): connects to the session of a running game with its pairing code, tells a
 * {@link LinkListener} what the game sends, sends the groups of the editor and the controls of the simulation.
 *
 * <p>
 * {@link #connect(SessionWay, NetAddress, String, String)} opens a transport of the way and joins; the game answers
 * with its {@link SessionHello} and the journal of its run, then each group its in-game editor applies. A group the
 * editor applies to a document of the game is sent with {@link #send(JournalGroup)}, which numbers it; the game answers
 * {@link LinkListener#onApplied} or {@link LinkListener#onRefused} with that number. {@link #pause()},
 * {@link #resume()}, {@link #step()} and {@link #setSlowdown(int)} control the world of the game, which answers with
 * its state.
 * </p>
 *
 * <p>
 * <b>Thread.</b> One thread, the editor's: {@link #update()} regularly (every few milliseconds) polls the transport,
 * calls the listener and sends what is due; nothing blocks and no thread is started. {@link #close()} leaves the
 * session; a closed link connects again with a new transport. The link holds one transport at most: it closes the one
 * of a connection refused or ended, and the one of a connection whose values are invalid (ADR-0468).
 * </p>
 *
 * @since 11.0.0
 */
public final class EditorLink implements AutoCloseable
{
    /** The listener. */
    private final LinkListener listener;
    /** The time of the network. */
    private final NetworkTime time;
    /** The texts sent. */
    private final TextSender sender = new TextSender();
    /** The texts received. */
    private final TextReceiver receiver = new TextReceiver();
    /** The client, {@code null} before the first connection. */
    private NetworkClient client;
    /** The hello of the game, {@code null} until received. */
    private SessionHello hello;
    /** The groups numbered. */
    private int numbers;

    /**
     * Creates a link, not connected.
     *
     * @param listener The listener (never {@code null}).
     * @param time The time of the network (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public EditorLink(LinkListener listener, NetworkTime time)
    {
        if (listener == null || time == null)
        {
            throw new IllegalArgumentException("Listener and time must not be null");
        }
        this.listener = listener;
        this.time = time;
    }

    /**
     * Connects to a game on a way, through a transport the link opens.
     *
     * @param way The way (never {@code null}).
     * @param game The address of the game's session: {@code 127.0.0.1} on the same computer or through USB, the address
     *            of the device over Wi-Fi; port {@value SessionProtocol#DEFAULT_PORT} by default (never {@code null}).
     * @param code The pairing code the game shows (never {@code null}).
     * @param editorName The name of the editor the game shows, a valid player name of {@code network}.
     * @throws IllegalArgumentException If a value is invalid.
     * @throws IllegalStateException If connecting or connected.
     * @throws com.b3dgs.lionengine.network.NetworkException If the transport cannot be opened.
     */
    public void connect(SessionWay way, NetAddress game, String code, String editorName)
    {
        if (way == null)
        {
            throw new IllegalArgumentException("Way must not be null");
        }
        checkIdle();
        final ClientConfig config = SessionProtocol.clientConfig(game, editorName, code);
        join(way.openEditor(), config);
    }

    /**
     * Connects to a game through a transport.
     *
     * @param transport The transport, open (never {@code null}); the link's from this call, unless it is already
     *            connecting or connected: closed if a value is invalid, when the game refuses the editor, when the
     *            session ends and with the link.
     * @param game The address of the game's session (never {@code null}).
     * @param code The pairing code the game shows (never {@code null}).
     * @param editorName The name of the editor the game shows, a valid player name of {@code network}.
     * @throws IllegalArgumentException If a value is invalid.
     * @throws IllegalStateException If connecting or connected; the transport is then left to the caller.
     */
    public void connect(Transport transport, NetAddress game, String code, String editorName)
    {
        if (transport == null)
        {
            throw new IllegalArgumentException("Transport must not be null");
        }
        checkIdle();
        ClientConfig config = null;
        try
        {
            config = SessionProtocol.clientConfig(game, editorName, code);
        }
        finally
        {
            if (config == null)
            {
                transport.close();
            }
        }
        join(transport, config);
    }

    /**
     * Connects a new client, the client of the link once it sent its request.
     *
     * @param transport The transport, open; closed if the client cannot be created or cannot connect.
     * @param config The configuration of the client.
     */
    private void join(Transport transport, ClientConfig config)
    {
        boolean joining = false;
        try
        {
            final NetworkClient created = createClient(transport, config);
            created.connect();
            client = created;
            hello = null;
            joining = true;
        }
        finally
        {
            if (!joining)
            {
                transport.close();
            }
        }
    }

    /**
     * Creates a client that tells the listener of the link what the game sends.
     *
     * @param transport The transport, open.
     * @param config The configuration of the client.
     * @return The client, not connected.
     */
    private NetworkClient createClient(Transport transport, ClientConfig config)
    {
        final NetworkClient created = new NetworkClient(config, transport, time);
        created.addConnectionListener(new Connection());
        created.addMessageListener(SessionMessages.PART, (id, part) -> receive(part));
        created.addMessageListener(SessionMessages.RECEIVED, (id, transfer) -> sender.received());
        created.addMessageListener(SessionMessages.APPLIED,
                                   (id, applied) -> listener.onApplied(applied.number(),
                                                                     applied.key(),
                                                                     applied.revision(),
                                                                     applied.hash()));
        created.addMessageListener(SessionMessages.REFUSED,
                                   (id, refused) -> listener.onRefused(refused.number(),
                                                                     refused.key(),
                                                                     refused.message()));
        created.addMessageListener(SessionMessages.STATE,
                                   (id, state) -> listener.onState(state.paused(), state.slowdown()));
        return created;
    }

    /**
     * Polls the transport, calls the listener, sends what is due; closes the transport of a session refused or ended.
     * Nothing happens when not connected.
     */
    public void update()
    {
        // The listener told of the end may connect again: the client that ended is closed, not the one that follows it.
        final NetworkClient current = client;
        if (current != null && current.getState() != ConnectionState.DISCONNECTED)
        {
            current.update();
            if (current.getState() == ConnectionState.DISCONNECTED)
            {
                current.close();
            }
        }
        if (isConnected())
        {
            sender.flush(part -> client.send(SessionMessages.PART, part));
        }
    }

    /**
     * Sends a group the editor applied to a document of the game.
     *
     * @param group The group: the key of the document, its revision and hash before the group, the operations (never
     *            {@code null}).
     * @return The number of the group, from 1, which the answer of the game carries.
     * @throws IllegalArgumentException If {@code null}, or its text is over 16 MiB, the longest text of the session.
     * @throws IllegalStateException If the game is not attached.
     */
    public int send(JournalGroup group)
    {
        if (group == null)
        {
            throw new IllegalArgumentException("Group must not be null");
        }
        checkAttached();
        if (!sender.add(Part.GROUP, numbers + 1, Groups.toBytes(group)))
        {
            throw new IllegalArgumentException("Group over " + SessionProtocol.MAX_TEXT_SIZE + " bytes");
        }
        numbers++;
        return numbers;
    }

    /**
     * Pauses the world of the game.
     *
     * @throws IllegalStateException If the game is not attached.
     */
    public void pause()
    {
        control(SessionMessages.Control.PAUSE, 0);
    }

    /**
     * Resumes the world of the game.
     *
     * @throws IllegalStateException If the game is not attached.
     */
    public void resume()
    {
        control(SessionMessages.Control.RESUME, 0);
    }

    /**
     * Runs one step of the paused world of the game.
     *
     * @throws IllegalStateException If the game is not attached.
     */
    public void step()
    {
        control(SessionMessages.Control.STEP, 0);
    }

    /**
     * Sets the slowdown of the world of the game.
     *
     * @param slowdown The slowdown: 1 (normal speed), 2 (half) or 4 (quarter).
     * @throws IllegalArgumentException If another value.
     * @throws IllegalStateException If the game is not attached.
     */
    public void setSlowdown(int slowdown)
    {
        if (!LiveEditor.isSlowdown(slowdown))
        {
            throw new IllegalArgumentException("Invalid slowdown: " + slowdown);
        }
        control(SessionMessages.Control.SLOW, slowdown);
    }

    /**
     * Returns the state of the connection.
     *
     * @return The state, {@link ConnectionState#DISCONNECTED} before the first connection.
     */
    public ConnectionState getState()
    {
        ConnectionState state = ConnectionState.DISCONNECTED;
        if (client != null)
        {
            state = client.getState();
        }
        return state;
    }

    /**
     * Tells whether the game is attached: connected, its hello received.
     *
     * @return {@code true} if attached.
     */
    public boolean isAttached()
    {
        return isConnected() && hello != null;
    }

    /**
     * Returns the hello of the game.
     *
     * @return The hello of this session, {@code null} until received.
     */
    public SessionHello getHello()
    {
        return hello;
    }

    /**
     * Returns the parts of texts the game has not received yet.
     *
     * @return The parts queued or in flight.
     */
    public int getPending()
    {
        return sender.getPending();
    }

    /**
     * Leaves the session and closes the transport. Idempotent.
     */
    @Override
    public void close()
    {
        if (client != null)
        {
            client.close();
        }
    }

    /**
     * Tells whether the client is connected.
     *
     * @return {@code true} if connected.
     */
    private boolean isConnected()
    {
        return client != null && client.getState() == ConnectionState.CONNECTED;
    }

    /**
     * Checks that no session is running.
     *
     * @throws IllegalStateException If connecting or connected.
     */
    private void checkIdle()
    {
        if (getState() != ConnectionState.DISCONNECTED)
        {
            throw new IllegalStateException("Link connecting or connected");
        }
    }

    /**
     * Checks that the game is attached.
     *
     * @throws IllegalStateException If not.
     */
    private void checkAttached()
    {
        if (!isAttached())
        {
            throw new IllegalStateException("Game not attached");
        }
    }

    /**
     * Sends a control.
     *
     * @param command The command.
     * @param slowdown The slowdown, {@code 0} for another command.
     * @throws IllegalStateException If the game is not attached.
     */
    private void control(int command, int slowdown)
    {
        checkAttached();
        client.send(SessionMessages.CONTROL, new SessionMessages.Control(command, slowdown));
    }

    /**
     * Receives a part from the game.
     *
     * @param part The part.
     */
    private void receive(Part part)
    {
        client.send(SessionMessages.RECEIVED, Integer.valueOf(part.transfer()));
        if (!receiver.receive(part, this::text))
        {
            listener.onInvalid("Part out of order: transfer " + part.transfer() + ", part " + part.index());
        }
    }

    /**
     * Reads a text of the game and tells the listener.
     *
     * @param kind The kind of the text.
     * @param number Unused: the game numbers no text.
     * @param text The UTF-8 bytes of the text.
     */
    private void text(int kind, int number, byte[] text)
    {
        try
        {
            switch (kind)
            {
                case Part.HELLO ->
                {
                    hello = SessionHello.read(text);
                    listener.onHello(hello);
                }
                case Part.JOURNAL -> listener.onJournal(Journal.read(text, Groups.SOURCE_JOURNAL));
                default -> listener.onGroup(Groups.read(text));
            }
        }
        catch (final DefinitionException | IllegalArgumentException exception)
        {
            listener.onInvalid(Groups.reason(exception));
        }
    }

    /**
     * Tells the listener of the end of the session.
     */
    private final class Connection implements ConnectionListener
    {
        /**
         * Creates the listener.
         */
        Connection()
        {
            super();
        }

        @Override
        public void onRejected(RejectReason reason, String text)
        {
            clear();
            listener.onEnded(reason, null, text);
        }

        @Override
        public void onDisconnected(DisconnectReason reason, String text)
        {
            clear();
            listener.onEnded(null, reason, text);
        }

        /**
         * Forgets what the ended session exchanged.
         */
        private void clear()
        {
            hello = null;
            sender.clear();
            receiver.clear();
        }
    }
}
