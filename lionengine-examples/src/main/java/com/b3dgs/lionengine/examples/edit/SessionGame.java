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
package com.b3dgs.lionengine.examples.edit;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The game of {@link EditSessionExample}: a loop on a simulated clock, its in-game editor with a reloader of the
 * particle files, and the session of the desktop editor updated once per step, started on a loopback network; also the
 * game of {@link com.b3dgs.lionengine.examples.editor.GameAttachmentExample}.
 *
 * @since 11.0.0
 */
public final class SessionGame implements AutoCloseable
{
    /** The clock. */
    private final SimulatedClock clock = new SimulatedClock();
    /** The loopback network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The loop. */
    private final GameLoop loop;
    /** The in-game editor. */
    private final LiveEditor editor;
    /** The session. */
    private final GameSession session;
    /** The transport of the session. */
    private final Transport transport;

    /**
     * Creates the game and starts its session.
     *
     * @param storage The writable storage of the game.
     * @param log The log.
     * @param reloads The rates the reloader saw, as events.
     */
    public SessionGame(ResourceProvider storage, Log log, List<String> reloads)
    {
        final GameSession[] updated = new GameSession[1];
        loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step -> updated[0].update(), (alpha, elapsed) ->
        {
            // Nothing drawn.
        });
        editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                loop.getInbox(),
                                LiveEditExample.resources(),
                                List.of(LiveEditExample.PARTICLES),
                                new SaveStore(storage),
                                log);
        editor.register(ParticleLoader.FORMAT,
                        document -> reloads.add("reloaded " + document.getRoot().get("rate").asLong()));
        editor.getDocument(LiveEditExample.DUST);
        session = new GameSession(editor, EditSessionExample.CONFIG, clock::nanoTime, log);
        updated[0] = session;
        transport = network.open(SessionProtocol.DEFAULT_PORT);
        session.start(List.of(transport));
        loop.iterate();
    }

    /**
     * Runs one step of the game.
     */
    public void step()
    {
        clock.advance(LoopConfig.DEFAULT.stepNanos());
        loop.iterate();
    }

    /**
     * Opens a transport for the editor on the same loopback network.
     *
     * @return The transport.
     */
    public Transport openEditor()
    {
        return network.open(0);
    }

    /**
     * Returns the address of the session.
     *
     * @return The address.
     */
    public NetAddress getAddress()
    {
        return transport.getLocalAddress();
    }

    /**
     * Returns the time of the clock of the game.
     *
     * @return The time, in nanoseconds.
     */
    public long nanoTime()
    {
        return clock.nanoTime();
    }

    /**
     * Returns the pairing code.
     *
     * @return The code.
     */
    public String getCode()
    {
        return session.getCode();
    }

    /**
     * Returns the notice line of the in-game editor.
     *
     * @return The notice.
     */
    public String getNotice()
    {
        return editor.getNotice();
    }

    @Override
    public void close()
    {
        session.close();
        editor.close();
    }
}
