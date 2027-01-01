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
package com.b3dgs.lionengine.showcase.android;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.SessionConfig;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.showcase.meadow.app.EditorAttach;

/**
 * The session of the desktop editor attached to Fox Hop on a device, in an application built with the Gradle property
 * {@code showcase.develop=true} (editor-attachment.md, "Ways and binding" and "Release builds", ADR-0407): over UDP on
 * every interface (a computer of the same network) and TCP on {@code 127.0.0.1} of the device (a computer over USB,
 * after {@code adb forward tcp:19890 tcp:19890}), port {@value SessionProtocol#DEFAULT_PORT}. The source folder of a
 * development build only; the standard folder holds a class of the same name that starts none.
 */
final class EditorSessions implements EditorAttach
{
    /** The message logged when the session cannot start. */
    static final String NOT_STARTED = "The session of the desktop editor is not started: ";
    /** What Fox Hop tells of itself. */
    static final SessionConfig CONFIG = new SessionConfig(GAME_ID, GAME_VERSION, NAME);
    /** The longest wait for the session to close, in milliseconds. */
    private static final long CLOSE_MILLISECONDS = 1000L;

    /**
     * Returns the session of a development build.
     *
     * @param time The time of the network, the clock of the game.
     * @param log The log of the game.
     * @return The session, started with the in-game editor.
     */
    static EditorAttach create(Clock time, Log log)
    {
        return new EditorSessions(time, log);
    }

    /** The time of the network. */
    private final Clock time;
    /** The log. */
    private final Log log;
    /** The session, {@code null} until started or when it could not start. */
    private GameSession session;

    /**
     * Creates the session, started with the in-game editor.
     *
     * @param time The time of the network.
     * @param log The log of the game.
     */
    private EditorSessions(Clock time, Log log)
    {
        this.time = time;
        this.log = log;
    }

    @Override
    public void start(LiveEditor editor)
    {
        final List<Transport> transports = new ArrayList<>();
        final GameSession created = new GameSession(editor, CONFIG, time, log);
        try
        {
            transports.add(SessionWay.UDP.openGame(SessionWay.EVERY_INTERFACE, SessionProtocol.DEFAULT_PORT));
            transports.add(SessionWay.TCP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT));
            created.start(transports);
            session = created;
        }
        catch (final NetworkException exception)
        {
            for (final Transport transport : transports)
            {
                transport.close();
            }
            created.close();
            log.log(LogLevel.WARNING, NOT_STARTED + exception.getMessage());
        }
    }

    @Override
    public void update()
    {
        if (session != null)
        {
            session.update();
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The game is closed on the main thread when its activity is destroyed, where Android refuses the network: an
     * editor still attached is told the end on a thread of its own, waited for, since the loop no longer runs.
     * </p>
     */
    @Override
    public void close()
    {
        if (session != null)
        {
            final Thread closing = new Thread(session::close, "editor-session-close");
            session = null;
            closing.start();
            try
            {
                closing.join(CLOSE_MILLISECONDS);
            }
            catch (final InterruptedException exception)
            {
                log.log(LogLevel.WARNING, "The end of the session of the desktop editor was not waited for", exception);
                Thread.currentThread().interrupt();
            }
        }
    }
}
