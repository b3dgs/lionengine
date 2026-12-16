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
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * A game with its in-game editor and session over a loopback network, and the events an editor link was told.
 */
final class SessionFixture implements AutoCloseable
{
    /** Key of the dust file. */
    static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** Key of the crate file, of a format with no reloader. */
    static final ResourceKey CRATE = new ResourceKey("objects/crate.json");
    /** The format of the dust file. */
    static final String FORMAT = "test.dust";
    /** The format of the crate file. */
    static final String OTHER = "test.crate";
    /** Pointer of the rate. */
    static final String RATE = "/rate";
    /** Rate of the file. */
    static final long OLD_RATE = 8L;
    /** Rate after a change. */
    static final long NEW_RATE = 32L;
    /** The configuration of the game. */
    static final SessionConfig CONFIG = new SessionConfig("test:game", 3, "Test Game");
    /** Name of the editor. */
    static final String EDITOR = "Editor";
    /** Steps of time, in nanoseconds. */
    static final long STEP = 1_000_000L;

    /**
     * Returns the edit format of a test format: the rate must not be negative.
     *
     * @param name The name.
     * @return The format.
     */
    static EditFormat format(String name)
    {
        return new EditFormat(name, null, (root, resources, key) ->
        {
            if (root.asObject().get("rate").asLong() < 0L)
            {
                throw new DefinitionException("Negative rate", "rate", "rate");
            }
        });
    }

    /**
     * Returns the group that replaces the rate.
     *
     * @param rate The rate.
     * @return The group.
     */
    static OperationGroup rate(long rate)
    {
        return new OperationGroup(List.of(Operation.replace(RATE, rate)));
    }

    /** The files of the game. */
    final FakeResourceProvider files = new FakeResourceProvider(false);
    /** The inbox of the game, delivered by {@link #pump(int)}. */
    final InboxSpy inbox = new InboxSpy();
    /** The time of the network. */
    final long[] now = new long[1];
    /** The time. */
    final NetworkTime time = () -> now[0];
    /** The log. */
    final Log log = new Log();
    /** The rates the reloader saw. */
    final List<Long> reloads = new ArrayList<>();
    /** The in-game editor. */
    final LiveEditor editor;
    /** The session. */
    final GameSession session;
    /** The loopback network. */
    final LoopbackNetwork network = new LoopbackNetwork();
    /** The events of the first link. */
    final Events events = new Events();
    /** The first link. */
    final EditorLink link = new EditorLink(events, time);

    /**
     * Creates the game and its session, stopped.
     */
    SessionFixture()
    {
        files.put(DUST, bytes("{\"format\": \"test.dust\", \"version\": 1, \"rate\": 8}"));
        files.put(CRATE, bytes("{\"format\": \"test.crate\", \"version\": 1, \"rate\": 1}"));
        editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                inbox,
                                new Resources(files),
                                List.of(format(FORMAT), format(OTHER)),
                                new SaveStore(new FakeResourceProvider(true)),
                                log);
        editor.register(FORMAT, document -> reloads.add(Long.valueOf(document.getRoot().get("rate").asLong())));
        session = new GameSession(editor, CONFIG, time, log);
    }

    /**
     * Returns the UTF-8 bytes of a text.
     *
     * @param text The text.
     * @return The bytes.
     */
    static byte[] bytes(String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Starts the session on a loopback transport.
     *
     * @return The transport of the game.
     */
    Transport start()
    {
        final Transport transport = network.open(SessionProtocol.DEFAULT_PORT);
        session.start(List.of(transport));
        return transport;
    }

    /**
     * Connects a link to the session.
     *
     * @param connected The link.
     * @param game The transport of the game.
     * @param code The code typed.
     */
    void connect(EditorLink connected, Transport game, String code)
    {
        connected.connect(network.open(0), game.getLocalAddress(), code, EDITOR);
    }

    /**
     * Updates the game, the inbox and the links a number of times, the time moving one step each time.
     *
     * @param times The updates.
     * @param links The links.
     */
    void pump(int times, EditorLink... links)
    {
        for (int i = 0; i < times; i++)
        {
            now[0] += STEP;
            inbox.deliverAll();
            session.update();
            for (final EditorLink each : links)
            {
                each.update();
            }
        }
    }

    /**
     * Starts the session and attaches the first link.
     *
     * @return The transport of the game.
     */
    Transport attach()
    {
        final Transport transport = start();
        connect(link, transport, session.getCode());
        pump(20, link);
        return transport;
    }

    /**
     * Returns the group of the dust file on its current hash in the game.
     *
     * @param group The operations.
     * @return The group.
     */
    JournalGroup dust(OperationGroup group)
    {
        return new JournalGroup(DUST.path(), 0, editor.getDocument(DUST).getHash(), group);
    }

    @Override
    public void close()
    {
        link.close();
        session.close();
        editor.close();
    }

    /**
     * The events told to a link, as texts.
     */
    static final class Events implements LinkListener
    {
        /** The events. */
        final List<String> lines = new ArrayList<>();
        /** The hello. */
        SessionHello hello;
        /** The journal. */
        Journal journal;
        /** The groups. */
        final List<JournalGroup> groups = new ArrayList<>();

        /**
         * Creates the events.
         */
        Events()
        {
            super();
        }

        @Override
        public void hello(SessionHello received)
        {
            hello = received;
            lines.add("hello " + received.gameId());
        }

        @Override
        public void journal(Journal received)
        {
            journal = received;
            lines.add("journal " + received.size());
        }

        @Override
        public void group(JournalGroup group)
        {
            groups.add(group);
            lines.add("group " + group.getDocument());
        }

        @Override
        public void applied(int number, String key, int revision, String hash)
        {
            lines.add("applied " + number + " " + key + " " + revision);
        }

        @Override
        public void refused(int number, String key, String message)
        {
            lines.add("refused " + number + " " + key + ": " + message);
        }

        @Override
        public void state(boolean paused, int slowdown)
        {
            lines.add("state " + paused + " " + slowdown);
        }

        @Override
        public void invalid(String message)
        {
            lines.add("invalid " + message);
        }

        @Override
        public void ended(RejectReason rejection, DisconnectReason reason, String text)
        {
            lines.add("ended " + rejection + " " + reason + " " + text);
        }
    }
}
