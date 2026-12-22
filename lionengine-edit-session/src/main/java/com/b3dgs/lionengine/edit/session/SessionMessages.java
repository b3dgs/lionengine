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

import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageType;

/**
 * The message types of the session, all reliable and ordered, in the order of the content hash (ADR-0402).
 */
final class SessionMessages
{
    /** The longest key of a document, in characters. */
    static final int MAX_KEY = 1024;
    /** The longest hash, in characters. */
    static final int MAX_HASH = 128;
    /** The longest message of a refusal, in characters. */
    static final int MAX_MESSAGE = 1024;

    /** A part of a text, both ways. */
    static final MessageType<Part> PART = new MessageType<>("edit-session:part", Delivery.RELIABLE, SessionCodecs.PART);
    /** A part received, both ways: the number of its transfer. */
    static final MessageType<Integer> RECEIVED = new MessageType<>("edit-session:received",
                                                                   Delivery.RELIABLE,
                                                                   SessionCodecs.NUMBER);
    /** A group of the editor applied by the game. */
    static final MessageType<Applied> APPLIED = new MessageType<>("edit-session:applied",
                                                                  Delivery.RELIABLE,
                                                                  SessionCodecs.APPLIED);
    /** A group of the editor refused by the game. */
    static final MessageType<Refused> REFUSED = new MessageType<>("edit-session:refused",
                                                                  Delivery.RELIABLE,
                                                                  SessionCodecs.REFUSED);
    /** A control of the simulation, editor to game. */
    static final MessageType<Control> CONTROL = new MessageType<>("edit-session:control",
                                                                  Delivery.RELIABLE,
                                                                  SessionCodecs.CONTROL);
    /** The state of the simulation, game to editor. */
    static final MessageType<State> STATE = new MessageType<>("edit-session:state",
                                                              Delivery.RELIABLE,
                                                              SessionCodecs.STATE);
    /** The types, in their order. */
    static final MessageType<?>[] TYPES =
    {
        PART, RECEIVED, APPLIED, REFUSED, CONTROL, STATE
    };

    /**
     * Cuts a text to a length.
     *
     * @param text The text.
     * @param max The longest length.
     * @return The text, or its beginning.
     */
    static String cut(String text, int max)
    {
        final String value;
        if (text == null)
        {
            value = "";
        }
        else if (text.length() > max)
        {
            value = text.substring(0, max);
        }
        else
        {
            value = text;
        }
        return value;
    }

    /**
     * Creates the answer of a group applied, its texts cut to their limits.
     *
     * @param number The number of the group of the editor.
     * @param key The key of its document.
     * @param revision The revision of the game's document after it.
     * @param hash The hash of the game's document after it.
     * @return The message.
     */
    static Applied createApplied(int number, String key, int revision, String hash)
    {
        return new Applied(number, cut(key, MAX_KEY), revision, cut(hash, MAX_HASH));
    }

    /**
     * Creates the refusal of a group, its texts cut to their limits.
     *
     * @param number The number of the group of the editor.
     * @param key The key of its document.
     * @param message The message of the refusal.
     * @return The message.
     */
    static Refused createRefused(int number, String key, String message)
    {
        return new Refused(number, cut(key, MAX_KEY), cut(message, MAX_MESSAGE));
    }

    /**
     * Creates a state.
     *
     * @param paused {@code true} if the world is paused.
     * @param slowdown The slowdown.
     * @return The message.
     */
    static State createState(boolean paused, int slowdown)
    {
        return new State(paused, slowdown);
    }

    /**
     * Private constructor.
     */
    private SessionMessages()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A group of the editor applied by the game.
     *
     * @param number The number of the group of the editor.
     * @param key The key of its document.
     * @param revision The revision of the game's document after it.
     * @param hash The hash of the game's document after it.
     */
    record Applied(int number, String key, int revision, String hash)
    {
        // Message of the session.
    }

    /**
     * A group of the editor refused by the game.
     *
     * @param number The number of the group of the editor.
     * @param key The key of its document.
     * @param message The message of the refusal.
     */
    record Refused(int number, String key, String message)
    {
        // Message of the session.
    }

    /**
     * A control of the simulation.
     *
     * @param command The command: {@link #PAUSE}, {@link #RESUME}, {@link #STEP} or {@link #SLOW}.
     * @param slowdown The slowdown of {@link #SLOW}, {@code 0} otherwise.
     */
    record Control(int command, int slowdown)
    {
        /** Pauses the world. */
        static final int PAUSE = 0;
        /** Resumes the world. */
        static final int RESUME = 1;
        /** Runs one step of the paused world. */
        static final int STEP = 2;
        /** Sets the slowdown. */
        static final int SLOW = 3;
    }

    /**
     * The state of the simulation.
     *
     * @param paused {@code true} if the world is paused.
     * @param slowdown The slowdown: 1, 2 or 4.
     */
    record State(boolean paused, int slowdown)
    {
        // Message of the session.
    }
}
