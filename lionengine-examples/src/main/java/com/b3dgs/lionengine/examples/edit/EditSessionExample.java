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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.session.EditorLink;
import com.b3dgs.lionengine.edit.session.LinkListener;
import com.b3dgs.lionengine.edit.session.SessionConfig;
import com.b3dgs.lionengine.edit.session.SessionHello;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * The desktop editor attached to a running game, both in one process over a loopback network (REQ-EDIT-005, ADR-0335
 * decision 4, ADR-0402).
 *
 * <p>
 * The game of {@link LiveEditExample} creates its {@link com.b3dgs.lionengine.edit.live.LiveEditor} with a reloader of
 * the particle files and, in a development build, a {@link com.b3dgs.lionengine.edit.session.GameSession} over it,
 * started on a transport (UDP on {@code 127.0.0.1} on a computer, here a {@link
 * com.b3dgs.lionengine.network.LoopbackNetwork}); it updates the session once per step. The session shows the pairing
 * code in the notice line of the in-game editor. The editor side, an {@link EditorLink}, joins with that code, receives
 * the hello of the game, then sends a group that changes the rate of the particle file from {@value
 * LiveEditExample#OLD_RATE} to {@value #RATE}, made on the hash the hello gave. The game applies it at the start of its
 * next turn, its reloader sees the new rate, and the link is told the group was applied.
 * </p>
 *
 * @since 11.0.0
 */
public final class EditSessionExample
{
    /** The rate sent by the editor, in particles per second. */
    public static final long RATE = 24L;
    /** The configuration of the game's session. */
    public static final SessionConfig CONFIG = new SessionConfig("example:game", 1, "Example Game");
    /** Name of the editor. */
    public static final String EDITOR = "Desktop Editor";

    /** Steps run at most. */
    private static final int STEPS = 120;
    /** Prefix of a notice event. */
    private static final String NOTICE = "notice ";
    /** Separator of the parts of an event. */
    private static final String SPACE = " ";

    /**
     * Private constructor.
     */
    private EditSessionExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the game and the editor link until the change is applied, or {@value #STEPS} steps.
     *
     * @param storage The writable storage of the game.
     * @param log The log of the game.
     * @return What happened, in order: the notice while waiting, the hello, the reloads, the answer, the notice once
     *         attached.
     */
    public static List<String> run(ResourceProvider storage, Log log)
    {
        final List<String> events = new ArrayList<>();
        final Link listener = new Link(events);
        try (SessionGame game = new SessionGame(storage, log, events))
        {
            events.add(NOTICE + game.getNotice());
            try (EditorLink link = new EditorLink(listener, game.getClock()::nanoTime))
            {
                link.connect(game.openEditor(), game.getAddress(), game.getCode(), EDITOR);
                for (int i = 0; i < STEPS && !listener.done; i++)
                {
                    game.step();
                    link.update();
                    listener.send(link);
                }
                events.add(NOTICE + game.getNotice());
            }
        }
        return events;
    }

    /**
     * The listener of the editor link.
     */
    private static final class Link implements LinkListener
    {
        /** The events. */
        private final List<String> events;
        /** The hello, {@code null} until received. */
        private SessionHello hello;
        /** {@code true} once the group is sent. */
        private boolean sent;
        /** {@code true} once answered. */
        private boolean done;

        /**
         * Creates the listener.
         *
         * @param events The events, filled.
         */
        Link(List<String> events)
        {
            this.events = events;
        }

        /**
         * Sends the change of the rate once the hello arrived, made on the hash it gave.
         *
         * @param link The link.
         */
        void send(EditorLink link)
        {
            if (hello != null && !sent)
            {
                final OperationGroup group = new OperationGroup(List.of(Operation.replace("/rate", RATE)));
                link.send(new JournalGroup(LiveEditExample.DUST.path(), 0, hello.documents().get(0).hash(), group));
                sent = true;
            }
        }

        @Override
        public void hello(SessionHello received)
        {
            hello = received;
            events.add("hello " + received.gameId() + SPACE + received.formats());
        }

        @Override
        public void applied(int number, String key, int revision, String hash)
        {
            events.add("applied " + number + SPACE + key + " revision " + revision);
            done = true;
        }

        @Override
        public void refused(int number, String key, String message)
        {
            events.add("refused " + number + SPACE + key + ": " + message);
            done = true;
        }
    }
}
