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
import java.util.List;

import com.b3dgs.lionengine.edit.session.SessionHello;

/**
 * What a {@link GameAttachment} tells the window (ADR-0403). Every method does nothing by default; all are called on
 * the thread that updates the attachment, the Swing event thread of the desktop editor.
 *
 * @since 11.0.0
 */
public interface AttachmentListener
{
    /**
     * The game is attached.
     *
     * @param hello What the game runs (never {@code null}).
     */
    default void onAttached(SessionHello hello)
    {
        // Nothing by default.
    }

    /**
     * The documents of the game are linked to the files of the project, the journal of its run replayed on them.
     *
     * @param different The files whose document differs from the game's after the replay (never {@code null}).
     * @param leftOut The keys of the documents of the game with no file in the project (never {@code null}).
     */
    default void onLinked(List<File> different, List<String> leftOut)
    {
        // Nothing by default.
    }

    /**
     * A group of the game was not applied to the window: its key has no file, the replay rule skipped it, or the
     * document refused it.
     *
     * @param key The key of its document.
     * @param reason Why (never {@code null}).
     */
    default void onSkipped(String key, String reason)
    {
        // Nothing by default.
    }

    /**
     * A group of the window was refused by the game.
     *
     * @param file The file of its document.
     * @param message The message of the refusal.
     * @param undone {@code true} if the window undid the group, {@code false} when later changes of the document kept
     *            it.
     */
    default void onRefused(File file, String message, boolean undone)
    {
        // Nothing by default.
    }

    /**
     * The state of the simulation of the game.
     *
     * @param paused {@code true} if its world is paused.
     * @param slowdown Its slowdown: 1, 2 or 4.
     */
    default void onState(boolean paused, int slowdown)
    {
        // Nothing by default.
    }

    /**
     * The attachment ended, or the game refused it.
     *
     * @param reason Why: the reason of the refusal or of the end, and its text (never {@code null}).
     */
    default void onEnded(String reason)
    {
        // Nothing by default.
    }
}
