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
package com.b3dgs.lionengine.showcase.ridge.app.replay;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Keeps the last match played to its end, in the saves of the game when it has some, else until the game ends.
 *
 * @since 11.0.0
 */
public final class Shelf
{
    /** The file of the last match. */
    public static final ResourceKey FILE = new ResourceKey("ridge/last-match.replay");

    /** Where to tell what cannot be kept nor read. */
    private final Log log;
    /** The saves, {@code null} without. */
    private SaveStore saves;
    /** The last match, {@code null} without. */
    private Replay last;

    /**
     * Creates the shelf, empty.
     *
     * @param log Where to tell what cannot be kept nor read.
     */
    public Shelf(Log log)
    {
        super();

        this.log = log;
    }

    /**
     * Gives the saves, and reads the last match they hold. A file that is damaged, or of another version of the game,
     * is told and left out: the next match replaces it.
     *
     * @param store The saves.
     */
    public void open(SaveStore store)
    {
        saves = store;
        if (store.list(FILE.path().substring(0, FILE.path().indexOf('/'))).contains(FILE))
        {
            try
            {
                last = store.read(FILE, (key, data) -> check(Replay.decode(data)));
            }
            catch (final IllegalArgumentException | ResourceException exception)
            {
                log.log(LogLevel.WARNING, "The last match cannot be read", exception);
            }
        }
    }

    /**
     * Refuses a replay that cannot be played.
     *
     * @param replay The replay.
     * @return The replay.
     * @throws IllegalArgumentException If it is not a match of this version of the game.
     */
    private static Replay check(Replay replay)
    {
        new Reel(replay);
        return replay;
    }

    /**
     * Keeps a match, in place of the one before.
     *
     * @param tape The match recorded.
     */
    public void keep(Tape tape)
    {
        final Replay replay = tape.toReplay();
        if (replay != null)
        {
            last = replay;
            write(replay);
        }
    }

    /**
     * Writes a match in the saves.
     *
     * @param replay The match.
     */
    private void write(Replay replay)
    {
        if (saves != null)
        {
            try
            {
                saves.write(FILE, replay.encode());
            }
            catch (final IllegalArgumentException | ResourceException exception)
            {
                log.log(LogLevel.WARNING, "The last match cannot be kept", exception);
            }
        }
    }

    /**
     * Tells whether there is a match to watch.
     *
     * @return {@code true} if there is.
     */
    public boolean hasLast()
    {
        return last != null;
    }

    /**
     * Opens the last match, at its first step.
     *
     * @return The match.
     * @throws IllegalStateException If there is none.
     */
    public Reel openLast()
    {
        if (last == null)
        {
            throw new IllegalStateException("No match kept");
        }
        return new Reel(last);
    }
}
