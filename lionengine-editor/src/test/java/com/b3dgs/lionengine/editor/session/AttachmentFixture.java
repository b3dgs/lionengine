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
package com.b3dgs.lionengine.editor.session;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.SessionConfig;
import com.b3dgs.lionengine.edit.session.SessionHello;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.resources.file.FileStorageProvider;

/**
 * A game with its in-game editor and session over a loopback network, and a workspace of the same files attached to it
 * (ADR-0403).
 */
final class AttachmentFixture implements AutoCloseable
{
    /** The examples of the editor. */
    static final Path EXAMPLES = Path.of("../lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples/editor");
    /** The key of the dust. */
    static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** The key of a file the project lacks. */
    static final ResourceKey SMOKE = new ResourceKey("particles/smoke.json");
    /** The drag pointer. */
    static final String DRAG = "/drag";
    /** The drag of the files. */
    static final long OLD_DRAG = 4L;
    /** The highest drag the game takes. */
    static final long MAX_DRAG = 100L;
    /** The configuration of the game. */
    static final SessionConfig CONFIG = new SessionConfig("test:game", 2, "Test Game");
    /** The name of the editor. */
    static final String EDITOR = "Desktop Editor";
    /** The step of the clock, in nanoseconds. */
    static final long STEP = 1_000_000L;

    /**
     * Returns a group replacing the drag.
     *
     * @param drag The drag.
     * @return The group.
     */
    static OperationGroup drag(long drag)
    {
        return new OperationGroup(List.of(Operation.replace(DRAG, drag)), "drag");
    }

    /**
     * Copies the examples into a folder.
     *
     * @param folder The folder.
     * @throws IOException If a copy fails.
     */
    static void copy(Path folder) throws IOException
    {
        try (var paths = Files.walk(EXAMPLES))
        {
            for (final Path path : paths.toList())
            {
                final Path target = folder.resolve(EXAMPLES.relativize(path).toString());
                if (Files.isDirectory(path))
                {
                    Files.createDirectories(target);
                }
                else
                {
                    Files.copy(path, target);
                }
            }
        }
    }

    /** The clock. */
    final long[] now = new long[1];
    /** The time of the network. */
    final NetworkTime time = () -> now[0];
    /** The inbox of the game. */
    final Queue inbox = new Queue();
    /** The drags reloaded by the game. */
    final List<Long> reloads = new ArrayList<>();
    /** The network. */
    final LoopbackNetwork network = new LoopbackNetwork();
    /** The events of the attachment. */
    final Events events = new Events();
    /** The project folder. */
    final Path project;
    /** The game folder. */
    final Path game;
    /** The in-game editor. */
    final LiveEditor editor;
    /** The session of the game. */
    final GameSession session;
    /** The workspace. */
    final Workspace workspace;
    /** The attachment. */
    final GameAttachment attachment;
    /** The dust file of the project. */
    final File dust;

    /**
     * Creates the fixture.
     *
     * @param temp The temporary folder.
     * @throws IOException If a copy fails.
     */
    AttachmentFixture(Path temp) throws IOException
    {
        project = temp.resolve("project");
        game = temp.resolve("game");
        copy(project);
        copy(game);
        Files.copy(game.resolve(DUST.path()), game.resolve(SMOKE.path()));
        dust = project.resolve(DUST.path()).toFile();
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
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
                                new Resources(new FileProvider(game.toFile())),
                                List.of(strict),
                                new SaveStore(new FileStorageProvider(temp.resolve("save").toFile())),
                                new Log());
        editor.register(ParticleLoader.FORMAT,
                        document -> reloads.add(Long.valueOf(document.getRoot().get("drag").asLong())));
        session = new GameSession(editor, CONFIG, time, new Log());
        workspace = new Workspace(registry, List.of(project.toFile()));
        attachment = new GameAttachment(workspace, events, time);
    }

    /**
     * Starts the session and attaches the workspace.
     */
    void attach()
    {
        final Transport transport = network.open(SessionProtocol.DEFAULT_PORT);
        session.start(List.of(transport));
        attachment.connect(network.open(0), transport.getLocalAddress(), session.getCode(), EDITOR);
        pump();
    }

    /**
     * Runs the game, its session and the attachment.
     */
    void pump()
    {
        for (int i = 0; i < 20; i++)
        {
            now[0] += STEP;
            inbox.deliverAll();
            session.update();
            attachment.update();
        }
    }

    /**
     * Returns the drag of the game.
     *
     * @return The drag.
     */
    long gameDrag()
    {
        return editor.getDocument(DUST).getRoot().get("drag").asLong();
    }

    /**
     * Returns the drag of the window.
     *
     * @return The drag.
     */
    long windowDrag()
    {
        return workspace.getDocument(dust).getRoot().get("drag").asLong();
    }

    @Override
    public void close()
    {
        attachment.close();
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

    /**
     * Records what the attachment tells.
     */
    static final class Events implements AttachmentListener
    {
        /** The lines. */
        final List<String> lines = new ArrayList<>();
        /** The hello. */
        SessionHello hello;
        /** The different files. */
        List<File> different;
        /** The keys left out. */
        List<String> leftOut;

        @Override
        public void attached(SessionHello received)
        {
            hello = received;
            lines.add("attached " + received.gameId());
        }

        @Override
        public void linked(List<File> files, List<String> keys)
        {
            different = files;
            leftOut = keys;
            lines.add("linked " + files.size() + " " + keys);
        }

        @Override
        public void skipped(String key, String reason)
        {
            lines.add("skipped " + key + ": " + reason);
        }

        @Override
        public void refused(File file, String message, boolean undone)
        {
            lines.add("refused " + file.getName() + " " + undone);
        }

        @Override
        public void state(boolean paused, int slowdown)
        {
            lines.add("state " + paused + " " + slowdown);
        }

        @Override
        public void ended(String reason)
        {
            lines.add("ended " + reason);
        }
    }
}
