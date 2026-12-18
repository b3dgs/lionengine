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
package com.b3dgs.lionengine.composition;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.physics.Box;

/**
 * The progress of a character through the checkpoints and the exits of a level (REQ-EDIT-014, ADR-0428): the farthest
 * checkpoint crossed, where the character comes back after a loss, and the exit it enters.
 *
 * <p>
 * Built from a level and the entry the character arrived by, with no checkpoint kept. At each step the game gives it
 * the box of its character ({@link #update(Box)}), which overlaps an area when the two overlap strictly
 * ({@link Box#overlaps(Box)}: touching is not overlapping):
 * </p>
 * <ul>
 * <li><b>a checkpoint reached</b> ({@link #getReached()}): of the checkpoints the box overlaps, the one of the greatest
 * order, when it is greater than the order kept ({@link #NO_ORDER} at the start); it is kept from then. A checkpoint
 * of a lower or equal order crossed later changes nothing, so walking back keeps the farthest;</li>
 * <li><b>an exit entered</b> ({@link #getExit()}): the first exit in the order of the level (its layers from the
 * bottom, the exits of each layer in order) the box overlaps, at each update while it does. The tracker does nothing
 * else: the game, or the streaming of the levels, performs the exit to its level and its entry with its
 * transition.</li>
 * </ul>
 *
 * <p>
 * The restart point ({@link #getRestartX()}, {@link #getRestartY()}) is the restart point of the checkpoint kept, else
 * the point of the entry the character arrived by. The order kept can be read ({@link #getOrder()}) and set
 * ({@link #setOrder(int)}, a game restoring its save).
 * </p>
 *
 * <p>
 * Units: meters, Y up, as the level. Not thread-safe: used on the runtime thread; it allocates nothing per update and
 * owns nothing to close.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelProgress
{
    /** The order kept before any checkpoint is reached. */
    public static final int NO_ORDER = -1;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The entry the character arrived by. */
    private final LevelEntry entry;
    /** The checkpoints, in the order of the level. */
    private final LevelCheckpoint[] checkpoints;
    /** The areas of the checkpoints. */
    private final Box[] checkpointAreas;
    /** The exits, in the order of the level. */
    private final LevelExit[] exits;
    /** The areas of the exits. */
    private final Box[] exitAreas;
    /** The checkpoint kept, {@code null} for none. */
    private LevelCheckpoint kept;
    /** The checkpoint reached by the last update, {@code null} for none. */
    private LevelCheckpoint reached;
    /** The exit entered at the last update, {@code null} for none. */
    private LevelExit exit;

    /**
     * Creates the progress of a character that arrived by an entry of a level, no checkpoint kept.
     *
     * @param level The level (never {@code null}).
     * @param entry The name of the entry the character arrived by, an entry of the level.
     * @throws IllegalArgumentException If an argument is {@code null}, or the level has no entry of the name.
     */
    public LevelProgress(Level level, String entry)
    {
        if (level == null || entry == null)
        {
            throw new IllegalArgumentException("Level and entry must not be null");
        }
        final List<LevelEntry> entries = new ArrayList<>();
        final List<LevelCheckpoint> foundCheckpoints = new ArrayList<>();
        final List<LevelExit> foundExits = new ArrayList<>();
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                entries.addAll(objects.entries());
                foundCheckpoints.addAll(objects.checkpoints());
                foundExits.addAll(objects.exits());
            }
        }
        this.entry = findEntry(entries, entry);
        checkpoints = foundCheckpoints.toArray(new LevelCheckpoint[0]);
        exits = foundExits.toArray(new LevelExit[0]);
        checkpointAreas = new Box[checkpoints.length];
        for (int i = 0; i < checkpoints.length; i++)
        {
            checkpointAreas[i] = toBox(checkpoints[i].area());
        }
        exitAreas = new Box[exits.length];
        for (int i = 0; i < exits.length; i++)
        {
            exitAreas[i] = toBox(exits[i].area());
        }
    }

    /**
     * Finds an entry by its name.
     *
     * @param entries The entries of the level.
     * @param name The name.
     * @return The entry.
     * @throws IllegalArgumentException If no entry has the name.
     */
    private static LevelEntry findEntry(List<LevelEntry> entries, String name)
    {
        LevelEntry found = null;
        for (int i = 0; i < entries.size() && found == null; i++)
        {
            if (entries.get(i).name().equals(name))
            {
                found = entries.get(i);
            }
        }
        if (found == null)
        {
            throw new IllegalArgumentException("Level has no entry " + name);
        }
        return found;
    }

    /**
     * Returns the box of an area.
     *
     * @param area The area.
     * @return The box, centered on the area.
     */
    private static Box toBox(LevelArea area)
    {
        return new Box(area.x() + area.width() * HALF, area.y() + area.height() * HALF, area.width(), area.height());
    }

    /**
     * Updates the progress with the box of the character: keeps the checkpoint reached, finds the exit entered.
     *
     * @param box The box of the character, in meters (never {@code null}); finite by the invariants of a box.
     * @throws IllegalArgumentException If the box is {@code null}.
     */
    public void update(Box box)
    {
        if (box == null)
        {
            throw new IllegalArgumentException("Box must not be null");
        }
        reached = findReached(box);
        if (reached != null)
        {
            kept = reached;
        }
        exit = null;
        for (int i = 0; i < exits.length && exit == null; i++)
        {
            if (exitAreas[i].overlaps(box))
            {
                exit = exits[i];
            }
        }
    }

    /**
     * Finds the checkpoint of the greatest order the box overlaps, farther than the one kept.
     *
     * @param box The box of the character.
     * @return The checkpoint, {@code null} for none.
     */
    private LevelCheckpoint findReached(Box box)
    {
        LevelCheckpoint found = null;
        final int order = getOrder();
        for (int i = 0; i < checkpoints.length; i++)
        {
            final int current = checkpoints[i].order();
            final boolean farther = current > order && (found == null || current > found.order());
            if (farther && checkpointAreas[i].overlaps(box))
            {
                found = checkpoints[i];
            }
        }
        return found;
    }

    /**
     * Returns the checkpoint reached by the last update.
     *
     * @return The checkpoint, kept from then; {@code null} if the last update reached none.
     */
    public LevelCheckpoint getReached()
    {
        return reached;
    }

    /**
     * Returns the exit entered at the last update.
     *
     * @return The first exit of the level the box overlaps, {@code null} for none.
     */
    public LevelExit getExit()
    {
        return exit;
    }

    /**
     * Returns the checkpoint kept.
     *
     * @return The farthest checkpoint reached, or of the order set, {@code null} for none.
     */
    public LevelCheckpoint getCheckpoint()
    {
        return kept;
    }

    /**
     * Returns the order kept.
     *
     * @return The order of the checkpoint kept, {@link #NO_ORDER} for none.
     */
    public int getOrder()
    {
        return kept == null ? NO_ORDER : kept.order();
    }

    /**
     * Sets the order kept, as a game restoring its save: the checkpoint of that order is kept.
     *
     * @param order The order of a checkpoint of the level, or {@link #NO_ORDER} to keep none.
     * @throws IllegalArgumentException If the level has no checkpoint of the order.
     */
    public void setOrder(int order)
    {
        LevelCheckpoint found = null;
        for (int i = 0; i < checkpoints.length && found == null; i++)
        {
            if (checkpoints[i].order() == order)
            {
                found = checkpoints[i];
            }
        }
        if (found == null && order != NO_ORDER)
        {
            throw new IllegalArgumentException("Level has no checkpoint of order " + order);
        }
        kept = found;
        reached = null;
    }

    /**
     * Returns the entry the character arrived by.
     *
     * @return The entry.
     */
    public LevelEntry getEntry()
    {
        return entry;
    }

    /**
     * Returns the horizontal position of the restart point.
     *
     * @return The restart point of the checkpoint kept, else the point of the entry, in meters.
     */
    public double getRestartX()
    {
        return kept == null ? entry.x() : kept.restartX();
    }

    /**
     * Returns the vertical position of the restart point.
     *
     * @return The restart point of the checkpoint kept, else the point of the entry, in meters, Y up.
     */
    public double getRestartY()
    {
        return kept == null ? entry.y() : kept.restartY();
    }
}
