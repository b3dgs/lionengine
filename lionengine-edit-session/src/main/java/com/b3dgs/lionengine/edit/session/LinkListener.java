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

import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.RejectReason;

/**
 * What an {@link EditorLink} tells the editor of the game it is attached to (ADR-0402). Every method does nothing by
 * default; all are called during {@link EditorLink#update()}, on the thread of the editor that updates the link.
 *
 * <p>
 * <b>Order.</b> The groups of the game come in the order it applied them ({@link #onJournal}, {@link #onGroup}).
 * Nothing orders its answers with them, nor two answers: an answer carries the number of its group, one refused before
 * it is tried is answered at once, and the groups travel in parts, a few at a time, which an answer or a state does not
 * wait for. {@link #onApplied(int, String, int, String)} may so give a revision and a hash that follow groups not told
 * yet: compare them once the groups up to that revision came.
 * </p>
 *
 * @since 11.0.0
 */
public interface LinkListener
{
    /**
     * The game is attached and told what it runs; the first call of a session.
     *
     * @param hello The game, its formats, its documents and the state of its simulation (never {@code null}).
     */
    default void onHello(SessionHello hello)
    {
        // Nothing by default.
    }

    /**
     * The journal of the run of the game so far, after the hello.
     *
     * @param journal Every group applied in the game since its in-game editor was created, in order (never
     *            {@code null}).
     */
    default void onJournal(Journal journal)
    {
        // Nothing by default.
    }

    /**
     * A group applied in the game by its in-game editor (an edit, an undo, a redo); never a group of the editor.
     *
     * @param group The group, with the revision and hash of the game's document before it (never {@code null}).
     */
    default void onGroup(JournalGroup group)
    {
        // Nothing by default.
    }

    /**
     * A group of the editor was applied in the game.
     *
     * @param number The number {@link EditorLink#send(JournalGroup)} returned.
     * @param key The key of its document.
     * @param revision The revision of the game's document after it.
     * @param hash The hash of the game's document after it.
     */
    default void onApplied(int number, String key, int revision, String hash)
    {
        // Nothing by default.
    }

    /**
     * A group of the editor was refused by the game, which changed nothing.
     *
     * @param number The number {@link EditorLink#send(JournalGroup)} returned.
     * @param key The key of its document, empty if its text could not be read.
     * @param message Why: the check of its format, the replay rule, a format with no reloader.
     */
    default void onRefused(int number, String key, String message)
    {
        // Nothing by default.
    }

    /**
     * The state of the simulation of the game, after each change.
     *
     * @param paused {@code true} if the world is paused.
     * @param slowdown The slowdown of the world: 1, 2 or 4.
     */
    default void onState(boolean paused, int slowdown)
    {
        // Nothing by default.
    }

    /**
     * A text of the game could not be read; the session goes on.
     *
     * @param message Why (never {@code null}).
     */
    default void onInvalid(String message)
    {
        // Nothing by default.
    }

    /**
     * The session ended, or the game refused the editor.
     *
     * @param rejection Why the game refused the editor ({@link RejectReason#AUTH_FAILED} for a wrong code,
     *            {@link RejectReason#SERVER_FULL} while another editor is attached), {@code null} if it had joined.
     * @param reason Why the session ended once joined ({@link DisconnectReason#QUIT} when the editor left,
     *            {@link DisconnectReason#SERVER_SHUTDOWN} when the game stopped its session,
     *            {@link DisconnectReason#TIMEOUT}), {@code null} for a refusal.
     * @param text The text of the refusal ({@value SessionProtocol#WRONG_CODE}), empty if none.
     */
    default void onEnded(RejectReason rejection, DisconnectReason reason, String text)
    {
        // Nothing by default.
    }
}
