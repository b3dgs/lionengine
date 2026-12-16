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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.SessionConfig;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.resources.file.FileStorageProvider;

/**
 * A game reading a copy of the examples, with its in-game editor and the session of the desktop editor (ADR-0404).
 */
final class SessionGame implements AutoCloseable
{
    /** The key of the dust. */
    static final ResourceKey DUST = new ResourceKey(Projects.DUST);
    /** The configuration of the game. */
    static final SessionConfig CONFIG = new SessionConfig("test:game", 2, "Test Game");
    /** The highest drag the game takes. */
    static final long MAX_DRAG = 100L;
    /** The step of the clock, in nanoseconds. */
    static final long STEP = 1_000_000L;

    /** The clock. */
    final long[] now = new long[1];
    /** The time of the network. */
    final NetworkTime time = () -> now[0];
    /** The inbox of the game. */
    final Queue inbox = new Queue();
    /** The in-game editor. */
    final LiveEditor editor;
    /** The session. */
    final GameSession session;

    /**
     * Creates the game over a copy of the examples, its particle file opened.
     *
     * @param folder The folder of the copy.
     * @param registry The registry giving the edit format of the particles.
     * @throws IOException If the copy fails.
     */
    SessionGame(Path folder, EditorRegistry registry) throws IOException
    {
        Files.createDirectories(folder);
        Projects.copyExamples(folder);
        final EditFormat particles = registry.getEditFormat(ParticleLoader.FORMAT);
        final EditFormat strict = new EditFormat(ParticleLoader.FORMAT, particles.schema(), (root, resources, key) ->
        {
            if (root.asObject().get("drag").asLong() > MAX_DRAG)
            {
                throw new DefinitionException("Drag too high", "drag", "drag");
            }
        });
        editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                inbox,
                                new Resources(new FileProvider(folder.toFile())),
                                List.of(strict),
                                new SaveStore(new FileStorageProvider(folder.resolve("save").toFile())),
                                new Log());
        editor.register(ParticleLoader.FORMAT, document ->
        {
            // The game follows the particle files.
        });
        editor.getDocument(DUST);
        session = new GameSession(editor, CONFIG, time, new Log());
    }

    /**
     * Starts the session.
     *
     * @param transport The transport.
     */
    void start(Transport transport)
    {
        session.start(List.of(transport));
    }

    /**
     * Runs one turn of the game.
     */
    void turn()
    {
        now[0] += STEP;
        inbox.deliverAll();
        session.update();
    }

    /**
     * Returns the drag of the game.
     *
     * @return The drag.
     */
    long getDrag()
    {
        return editor.getDocument(DUST).getRoot().get("drag").asLong();
    }

    @Override
    public void close()
    {
        session.close();
        editor.close();
    }

    /**
     * An inbox delivering in order.
     */
    static final class Queue implements Inbox
    {
        /** The events. */
        private final Deque<InboxEvent> events = new ArrayDeque<>();

        @Override
        public boolean post(InboxEvent event)
        {
            return events.add(event);
        }

        @Override
        public void deliverAll()
        {
            while (!events.isEmpty())
            {
                events.poll().deliver();
            }
        }

        @Override
        public long getDroppedCount()
        {
            return 0L;
        }
    }
}
