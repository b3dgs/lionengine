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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveListener;
import com.b3dgs.lionengine.network.Authenticator;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The game side of the session of the desktop editor (ADR-0335 decision 4, ADR-0402, REQ-EDIT-005): created by the game
 * over its {@link LiveEditor} in a development build only, off until {@link #start(List)}.
 *
 * <p>
 * <b>Start.</b> {@link #start(List)} takes the transports the game opened (UDP on {@code 127.0.0.1} on a computer; on a
 * device UDP on every interface and TCP on {@code 127.0.0.1} for {@code adb forward}, port {@value
 * SessionProtocol#DEFAULT_PORT} by default) and serves the session on them, closed by {@link #stop()}. It draws a
 * pairing code of {@value SessionProtocol#CODE_LENGTH} digits from {@link SecureRandom}, shows it in the notice line of
 * the in-game editor ({@code Attach: <code> (port <port>)}) and logs it at the level {@code INFO}. An editor joins with
 * that code, compared in constant time; a wrong one is refused with {@value SessionProtocol#WRONG_CODE}, and after
 * five wrong codes the game draws and shows a new one. One editor at a time:
 * another one is refused as the server is full. The notice shows {@code Attached: <editor>} while an editor is
 * attached.
 * </p>
 *
 * <p>
 * <b>Attached.</b> The game sends its {@link SessionHello}, then the journal of the run. Each group the in-game editor
 * applies (its interface, an undo, a redo) is sent to the editor; each group of the editor is posted to the in-game
 * editor ({@link LiveEditor#postRemote(JournalGroup)}), applied at the start of the next turn and answered as applied
 * (the new revision and hash of the game's document) or refused (the message of the refusal), never sent back. The
 * controls of the editor pause, resume, step and slow the world of the game; the state of the simulation is sent after
 * each control and each change made in the game.
 * </p>
 *
 * <p>
 * <b>Thread.</b> Runtime thread only: {@link #update()} once per step polls the transports, posts what arrived and
 * sends what is due; nothing blocks and no thread is started. {@link #close()} before closing the in-game editor.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameSession implements AutoCloseable
{
    /** Notice of the code, followed by the code. */
    public static final String NOTICE_ATTACH = "Attach: ";
    /** Notice of an attached editor, followed by its name. */
    public static final String NOTICE_ATTACHED = "Attached: ";

    /** No player attached. */
    private static final int NONE = -1;
    /** Radix of the digits of a code. */
    private static final int DIGITS = 10;
    /** Message of a refused group the inbox did not take. */
    private static final String NOT_POSTED = "Group not posted: the game's inbox is full or its editor closed";
    /** Message of the log about the session itself, before what it tells. */
    private static final String SESSION = "Edit session:";
    /** Prefix of the log lines. */
    private static final String PREFIX = SESSION + ' ';

    /** The in-game editor. */
    private final LiveEditor editor;
    /** The configuration. */
    private final SessionConfig config;
    /** The time of the network. */
    private final NetworkTime time;
    /** The log. */
    private final Log log;
    /** The texts sent. */
    private final TextSender sender = new TextSender();
    /** The texts received. */
    private final TextReceiver receiver = new TextReceiver();
    /** The groups of the editor posted and not yet answered, in order: player id and number. */
    private final Deque<int[]> posted = new ArrayDeque<>();
    /** The listener of the in-game editor. */
    private final EditorEvents editorEvents = new EditorEvents();
    /** The listener of the players of the server. */
    private final Players players = new Players();
    /** The check of the pairing code. */
    private final Codes codes = new Codes();
    /** The server, {@code null} when stopped. */
    private NetworkServer server;
    /** The code, empty when stopped. */
    private String code = "";
    /** The wrong codes of the current code. */
    private int wrongCodes;
    /** The id of the attached editor, {@link #NONE} if none. */
    private int player = NONE;
    /** The port shown. */
    private int port;
    /** The pause last sent. */
    private boolean sentPaused;
    /** The slowdown last sent. */
    private int sentSlowdown;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a session, stopped.
     *
     * @param editor The in-game editor of the game, of the development profile (never {@code null}): the one of a
     *            player takes no remote group.
     * @param config What the game tells of itself (never {@code null}).
     * @param time The time of the network, the clock of the game (never {@code null}).
     * @param log The log of the code and of the attachments (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the editor is of the player profile.
     */
    public GameSession(LiveEditor editor, SessionConfig config, NetworkTime time, Log log)
    {
        if (editor == null || config == null || time == null || log == null)
        {
            throw new IllegalArgumentException("Editor, configuration, time and log must not be null");
        }
        if (editor.getProfile() == EditProfile.PLAYER)
        {
            throw new IllegalArgumentException("The editor of a player takes no remote group");
        }
        this.editor = editor;
        this.config = config;
        this.time = time;
        this.log = log;
    }

    /**
     * Starts the session on transports: draws a code and shows it. Runtime thread.
     *
     * @param transports The transports the game opened, the first one giving the port shown (never {@code null}, not
     *            empty); closed by {@link #stop()}, and at once when they cannot serve the session.
     * @throws IllegalArgumentException If the list is {@code null} or empty, or {@code network} refuses a transport
     *             ({@code null} or already used); the transports are then closed.
     * @throws IllegalStateException If started, closed, or the in-game editor is closed; the transports are then left
     *             to the caller.
     */
    public void start(List<Transport> transports)
    {
        if (transports == null || transports.isEmpty())
        {
            throw new IllegalArgumentException("Transports must not be empty");
        }
        if (closed || server != null || editor.isClosed())
        {
            throw new IllegalStateException("Session started or closed");
        }
        server = createServer(transports);
        server.setAuthenticator(codes);
        server.addPlayerListener(players);
        server.addMessageListener(SessionMessages.PART, (id, part) -> receive(part));
        server.addMessageListener(SessionMessages.RECEIVED, (id, transfer) -> sender.received());
        server.addMessageListener(SessionMessages.CONTROL, (id, control) -> control(control));
        editor.addListener(editorEvents);
        port = transports.get(0).getLocalAddress().getPort();
        drawCode();
    }

    /**
     * Creates the server on the transports, all closed if one is refused.
     *
     * @param transports The transports, at least one.
     * @return The server.
     */
    private NetworkServer createServer(List<Transport> transports)
    {
        boolean ready = false;
        try
        {
            final NetworkServer created = openServer(transports);
            ready = true;
            return created;
        }
        finally
        {
            for (int i = 0; !ready && i < transports.size(); i++)
            {
                close(transports.get(i));
            }
        }
    }

    /**
     * Opens the server on the transports, which stay open if one is refused.
     *
     * @param transports The transports, at least one.
     * @return The server.
     */
    private NetworkServer openServer(List<Transport> transports)
    {
        final NetworkServer created = new NetworkServer(SessionProtocol.serverConfig(config.name()),
                                                        transports.get(0),
                                                        time);
        for (int i = 1; i < transports.size(); i++)
        {
            created.addTransport(transports.get(i));
        }
        return created;
    }

    /**
     * Closes a transport.
     *
     * @param transport The transport, {@code null} to do nothing.
     */
    private static void close(Transport transport)
    {
        if (transport != null)
        {
            transport.close();
        }
    }

    /**
     * Returns the pairing code.
     *
     * @return The {@value SessionProtocol#CODE_LENGTH} digits, empty when stopped.
     */
    public String getCode()
    {
        return code;
    }

    /**
     * Tells whether the session is started.
     *
     * @return {@code true} between {@link #start(List)} and {@link #stop()}.
     */
    public boolean isStarted()
    {
        return server != null;
    }

    /**
     * Tells whether an editor is attached.
     *
     * @return {@code true} while an editor is attached.
     */
    public boolean isAttached()
    {
        return player != NONE;
    }

    /**
     * Polls the transports, posts the groups and controls received, sends what is due. Once per step, runtime thread;
     * nothing happens while stopped.
     */
    public void update()
    {
        if (server != null)
        {
            server.update();
        }
        if (server != null && player != NONE)
        {
            if (editor.isPaused() != sentPaused || editor.getSlowdown() != sentSlowdown)
            {
                sendState();
            }
            sender.flush(part -> server.send(player, SessionMessages.PART, part));
        }
    }

    /**
     * Stops the session: the editor attached leaves, the transports are closed, the notice cleared. Idempotent.
     */
    public void stop()
    {
        if (server != null)
        {
            final NetworkServer stopped = server;
            server = null;
            editor.removeListener(editorEvents);
            stopped.close();
            detach();
            posted.clear();
            code = "";
            editor.setNotice("");
            log.log(LogLevel.INFO, PREFIX + "stopped");
        }
    }

    /**
     * Stops the session for good. Idempotent.
     */
    @Override
    public void close()
    {
        stop();
        closed = true;
    }

    /**
     * Draws a new code, shows and logs it.
     */
    private void drawCode()
    {
        final StringBuilder digits = new StringBuilder(SessionProtocol.CODE_LENGTH);
        for (int i = 0; i < SessionProtocol.CODE_LENGTH; i++)
        {
            digits.append((char) ('0' + codes.nextDigit()));
        }
        code = digits.toString();
        wrongCodes = 0;
        showCode();
        log.log(LogLevel.INFO, SESSION, editor.getNotice());
    }

    /**
     * Shows the code in the notice line of the in-game editor.
     */
    private void showCode()
    {
        editor.setNotice(NOTICE_ATTACH + code + " (port " + port + ")");
    }

    /**
     * Forgets the attached editor.
     */
    private void detach()
    {
        player = NONE;
        sender.clear();
        receiver.clear();
    }

    /**
     * Sends the state of the simulation.
     */
    private void sendState()
    {
        sentPaused = editor.isPaused();
        sentSlowdown = editor.getSlowdown();
        server.send(player, SessionMessages.STATE, SessionMessages.createState(sentPaused, sentSlowdown));
    }

    /**
     * Receives a part from the editor.
     *
     * @param part The part.
     */
    private void receive(Part part)
    {
        server.send(player, SessionMessages.RECEIVED, Integer.valueOf(part.transfer()));
        if (!receiver.receive(part, this::text))
        {
            log.log(LogLevel.WARNING, PREFIX + "part out of order, transfer", part.transfer());
            server.kick(player, "Invalid part");
        }
    }

    /**
     * Posts a text of the editor: a group.
     *
     * @param kind The kind of the text.
     * @param number The number of the group.
     * @param text The UTF-8 bytes of the text.
     */
    private void text(int kind, int number, byte[] text)
    {
        if (kind == Part.GROUP)
        {
            String key = "";
            String refusal = null;
            try
            {
                final JournalGroup group = Groups.read(text);
                key = group.getDocument();
                if (editor.postRemote(group))
                {
                    posted.add(new int[]
                    {
                        player, number
                    });
                }
                else
                {
                    refusal = NOT_POSTED;
                }
            }
            catch (final DefinitionException | IllegalArgumentException exception)
            {
                refusal = Groups.reason(exception);
            }
            if (refusal != null)
            {
                refuse(number, key, refusal);
            }
        }
        else
        {
            log.log(LogLevel.WARNING, PREFIX + "text ignored, kind", kind);
        }
    }

    /**
     * Sends the refusal of a group of the editor.
     *
     * @param number The number of the group.
     * @param key The key of its document.
     * @param message The message.
     */
    private void refuse(int number, String key, String message)
    {
        server.send(player, SessionMessages.REFUSED, SessionMessages.createRefused(number, key, message));
    }

    /**
     * Applies a control of the editor, then sends the state.
     *
     * @param control The control.
     */
    private void control(SessionMessages.Control control)
    {
        switch (control.command())
        {
            case SessionMessages.Control.PAUSE -> editor.pause();
            case SessionMessages.Control.RESUME -> editor.resume();
            case SessionMessages.Control.STEP -> editor.step();
            case SessionMessages.Control.SLOW -> slowdown(control.slowdown());
            default -> log.log(LogLevel.WARNING, PREFIX + "unknown control", control.command());
        }
        sendState();
    }

    /**
     * Sets the slowdown asked by the editor.
     *
     * @param slowdown The slowdown.
     */
    private void slowdown(int slowdown)
    {
        if (LiveEditor.isSlowdown(slowdown))
        {
            editor.setSlowdown(slowdown);
        }
        else
        {
            log.log(LogLevel.WARNING, PREFIX + "invalid slowdown", slowdown);
        }
    }

    /**
     * Sends the hello and the journal of the run.
     */
    void sendHello()
    {
        final List<JournalGroup> journal = editor.getJournalGroups();
        sentPaused = editor.isPaused();
        sentSlowdown = editor.getSlowdown();
        sender.add(Part.HELLO, 0, SessionHello.describe(editor, config, journal).toBytes());
        if (!sender.add(Part.JOURNAL, 0, Groups.toBytes(journal)))
        {
            log.log(LogLevel.WARNING, PREFIX + "journal of the run over 16 MiB not sent, groups", journal.size());
        }
    }

    /**
     * Takes the editor's group answered first.
     *
     * @return The number of the group if it is of the attached editor, {@code 0} otherwise.
     */
    int takePosted()
    {
        final int[] first = posted.poll();
        int number = 0;
        if (first != null && first[0] == player && player != NONE)
        {
            number = first[1];
        }
        return number;
    }

    /**
     * Listens to the in-game editor: the groups applied go to the attached editor, a remote one answered.
     */
    private final class EditorEvents implements LiveListener
    {
        /**
         * Creates the listener.
         */
        EditorEvents()
        {
            super();
        }

        @Override
        public void onApplied(EditDocument document, JournalGroup group, boolean remote)
        {
            if (remote)
            {
                final int number = takePosted();
                if (number != 0)
                {
                    server.send(player,
                                SessionMessages.APPLIED,
                                SessionMessages.createApplied(number,
                                                              group.getDocument(),
                                                              document.getRevision(),
                                                              document.getHash()));
                }
            }
            else if (player != NONE)
            {
                sender.add(Part.GROUP, 0, Groups.toBytes(group));
            }
        }

        @Override
        public void onRefused(ResourceKey key, JournalGroup group, RuntimeException refusal)
        {
            final int number = takePosted();
            if (number != 0)
            {
                refuse(number, key.path(), refusal.getMessage());
            }
        }
    }

    /**
     * Listens to the players of the server: the attached editor.
     */
    private final class Players implements PlayerListener
    {
        /**
         * Creates the listener.
         */
        Players()
        {
            super();
        }

        @Override
        public void onPlayerJoined(PlayerInfo info)
        {
            player = info.getId();
            editor.setNotice(NOTICE_ATTACHED + info.getName());
            log.log(LogLevel.INFO, PREFIX + "Attached:", info.getName());
            sendHello();
        }

        @Override
        public void onPlayerLeft(PlayerInfo info, DisconnectReason reason, String text)
        {
            if (info.getId() == player)
            {
                detach();
                log.log(LogLevel.INFO, PREFIX + "editor left,", reason.name());
                if (server != null)
                {
                    showCode();
                }
            }
        }
    }

    /**
     * Checks the pairing code typed by an editor.
     */
    private final class Codes implements Authenticator
    {
        /** The source of the codes. */
        private final SecureRandom random = new SecureRandom();

        /**
         * Creates the listener.
         */
        Codes()
        {
            super();
        }

        /**
         * Draws a digit of a code.
         *
         * @return The digit, in {@code [0, 9]}.
         */
        int nextDigit()
        {
            return random.nextInt(DIGITS);
        }

        @Override
        public String authenticate(NetAddress address, String playerName, NetReader data)
        {
            final byte[] typed = new byte[data.getRemaining()];
            for (int i = 0; i < typed.length; i++)
            {
                typed[i] = data.readByte();
            }
            String refusal = null;
            if (MessageDigest.isEqual(code.getBytes(StandardCharsets.US_ASCII), typed))
            {
                wrongCodes = 0;
            }
            else
            {
                refusal = SessionProtocol.WRONG_CODE;
                wrongCodes++;
                log.log(LogLevel.WARNING, PREFIX + "wrong pairing code from " + address);
                if (wrongCodes >= SessionProtocol.MAX_WRONG_CODES)
                {
                    drawCode();
                }
            }
            return refusal;
        }
    }
}
