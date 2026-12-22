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
package com.b3dgs.lionengine.showcase.meadow.app;

import java.util.List;
import java.util.function.Supplier;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.SessionConfig;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;

/**
 * The session of the desktop editor attached to Fox Hop on the desktop (editor-attachment.md decision 12, ADR-0406):
 * over UDP on {@code 127.0.0.1}, port {@value SessionProtocol#DEFAULT_PORT}, the pairing code in the notice line of
 * the in-game editor and the log. Created by the launcher of a development build only, so a packaged game, which never
 * is one, never loads it: its image holds no class of {@code edit-session} (decision 13). Desktop only: left out of the
 * sources of the Android build. Runtime thread only.
 */
final class DesktopAttach implements EditorAttach
{
    /** The message logged when the session cannot start. */
    static final String NOT_STARTED = "The session of the desktop editor is not started: ";
    /** What Fox Hop tells of itself. */
    static final SessionConfig CONFIG = new SessionConfig(GAME_ID, GAME_VERSION, NAME);

    /**
     * Opens the transport of the session on the desktop.
     *
     * @return The UDP transport on {@code 127.0.0.1}.
     */
    static List<Transport> openDesktop()
    {
        return List.of(SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT));
    }

    /** The transports of the session, opened at the start. */
    private final Supplier<List<Transport>> ways;
    /** The time of the network. */
    private final NetworkTime time;
    /** The log. */
    private final Log log;
    /** The session, {@code null} until started or when it could not start. */
    private GameSession session;

    /**
     * Creates the session over UDP on {@code 127.0.0.1}.
     *
     * @param time The time of the network, the clock of the game.
     * @param log The log of the game.
     */
    DesktopAttach(NetworkTime time, Log log)
    {
        this(DesktopAttach::openDesktop, time, log);
    }

    /**
     * Creates the session over other transports, for the tests.
     *
     * @param ways Opens the transports of the session.
     * @param time The time of the network.
     * @param log The log of the game.
     */
    DesktopAttach(Supplier<List<Transport>> ways, NetworkTime time, Log log)
    {
        this.ways = ways;
        this.time = time;
        this.log = log;
    }

    /**
     * Returns the session.
     *
     * @return The session, {@code null} until started or when it could not start.
     */
    GameSession getSession()
    {
        return session;
    }

    @Override
    public void start(LiveEditor editor)
    {
        final GameSession created = new GameSession(editor, CONFIG, time, log);
        try
        {
            created.start(ways.get());
            session = created;
        }
        catch (final NetworkException exception)
        {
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

    @Override
    public void close()
    {
        if (session != null)
        {
            session.close();
            session = null;
        }
    }
}
