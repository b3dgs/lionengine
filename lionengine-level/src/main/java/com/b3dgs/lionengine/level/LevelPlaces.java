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
package com.b3dgs.lionengine.level;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The reading of the entries, the checkpoints and the exits of the object layers of one level file (REQ-EDIT-014,
 * ADR-0428): each value read through its parameter of {@link LevelSchema}, the names of the entries and the orders of
 * the checkpoints checked to be unique in the level at their place, and the exits kept with their place for the check
 * of their links once the whole level is read. One instance per read.
 */
final class LevelPlaces
{
    /** Error start: an entry name given twice in a level. */
    static final String ERROR_ENTRY = "Entry name given twice: ";
    /** Error start: a checkpoint order given twice in a level. */
    static final String ERROR_ORDER = "Checkpoint order given twice: ";
    /** Error start: an area whose size is not positive. */
    static final String ERROR_AREA = "Size of an area not positive: ";

    /** The index of the width of an area. */
    private static final int WIDTH = 2;
    /** The index of the height of an area. */
    private static final int HEIGHT = 3;

    /** The names of the entries read. */
    private final Set<String> entryNames = new HashSet<>();
    /** The orders of the checkpoints read. */
    private final Set<Integer> orders = new HashSet<>();
    /** The places of the exits read, in the order of the file. */
    private final List<Configuration> exitPlaces = new ArrayList<>();
    /** The exits read, in the order of the file. */
    private final List<LevelExit> exits = new ArrayList<>();

    /**
     * Creates the reading of one level.
     */
    LevelPlaces()
    {
        super();
    }

    /**
     * Refuses a value given twice in a level.
     *
     * @param added {@code true} if the value was added to the values of the level, {@code false} if it was there.
     * @param error The error start.
     * @param value The value.
     * @throws IllegalArgumentException If the value was there.
     */
    static void checkUnique(boolean added, String error, Object value)
    {
        if (!added)
        {
            throw new IllegalArgumentException(error + value);
        }
    }

    /**
     * Reads an entry.
     *
     * @param entry The configuration of the entry.
     * @return The entry.
     * @throws DefinitionException If a member is missing, of the wrong type or refused.
     */
    static LevelEntry readEntry(Configuration entry)
    {
        final String name = LevelSchema.ENTRY_NAME.read(entry);
        final List<Double> point = LevelSchema.ENTRY_POINT.read(entry);
        return new LevelEntry(name, point.get(0).doubleValue(), point.get(1).doubleValue());
    }

    /**
     * Reads a checkpoint.
     *
     * @param checkpoint The configuration of the checkpoint.
     * @return The checkpoint.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, or the size of its area is not
     *             positive.
     */
    static LevelCheckpoint readCheckpoint(Configuration checkpoint)
    {
        final String name = LevelSchema.CHECKPOINT_NAME.read(checkpoint);
        final List<Double> area = LevelSchema.CHECKPOINT_AREA.read(checkpoint);
        final List<Double> restart = LevelSchema.RESTART.read(checkpoint);
        final int order = LevelSchema.ORDER.readInt(checkpoint);
        return new LevelCheckpoint(name,
                                   readArea(checkpoint, area),
                                   restart.get(0).doubleValue(),
                                   restart.get(1).doubleValue(),
                                   order);
    }

    /**
     * Reads an exit.
     *
     * @param exit The configuration of the exit.
     * @return The exit.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, the size of its area is not
     *             positive, or the key of its level is not valid.
     */
    static LevelExit readExit(Configuration exit)
    {
        final String name = LevelSchema.EXIT_NAME.read(exit);
        final List<Double> area = LevelSchema.EXIT_AREA.read(exit);
        final String levelName = LevelSchema.EXIT_LEVEL.getName();
        final ResourceKey level = LevelErrors.key(exit, levelName, LevelSchema.EXIT_LEVEL.read(exit));
        final String entry = LevelSchema.EXIT_ENTRY.read(exit);
        final Transition transition = Transition.valueOf(LevelSchema.TRANSITION.read(exit));
        return new LevelExit(name, readArea(exit, area), level, entry, transition);
    }

    /**
     * Reads the entries of an object layer.
     *
     * @param layer The configuration of the layer.
     * @return The entries, in the order of the file.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, or a name was given to an
     *             entry of the level before, located at the name.
     */
    List<LevelEntry> readEntries(Configuration layer)
    {
        final List<Configuration> records = LevelSchema.ENTRIES.read(layer);
        final int count = records.size();
        final List<LevelEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = records.get(i);
            final LevelEntry read = readEntry(entry);
            if (!entryNames.add(read.name()))
            {
                throw entry.createError(LevelSchema.ENTRY_NAME.getName(), ERROR_ENTRY + read.name());
            }
            entries.add(read);
        }
        return entries;
    }

    /**
     * Reads the checkpoints of an object layer.
     *
     * @param layer The configuration of the layer.
     * @return The checkpoints, in the order of the file.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, the size of an area is not
     *             positive, or an order was given to a checkpoint of the level before, located at the order.
     */
    List<LevelCheckpoint> readCheckpoints(Configuration layer)
    {
        final List<Configuration> records = LevelSchema.CHECKPOINTS.read(layer);
        final int count = records.size();
        final List<LevelCheckpoint> checkpoints = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration checkpoint = records.get(i);
            final LevelCheckpoint read = readCheckpoint(checkpoint);
            if (!orders.add(Integer.valueOf(read.order())))
            {
                throw checkpoint.createError(LevelSchema.ORDER.getName(), ERROR_ORDER + read.order());
            }
            checkpoints.add(read);
        }
        return checkpoints;
    }

    /**
     * Reads the exits of an object layer, kept with their place for the check of their links.
     *
     * @param layer The configuration of the layer.
     * @return The exits, in the order of the file.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, the size of an area is not
     *             positive, or the key of a level is not valid.
     */
    List<LevelExit> readExits(Configuration layer)
    {
        final List<Configuration> records = LevelSchema.EXITS.read(layer);
        final int count = records.size();
        final List<LevelExit> read = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration exit = records.get(i);
            final LevelExit created = readExit(exit);
            exitPlaces.add(exit);
            exits.add(created);
            read.add(created);
        }
        return read;
    }

    /**
     * Checks the links of the exits read: each target level is read for its entries, once per key, and has the entry
     * of the exit; a target that is the level itself is checked against the entries read.
     *
     * @param links The reading of the entries of the target levels.
     * @throws DefinitionException If a target level cannot be read or has no entry of the name, located at the exit.
     */
    void checkLinks(LevelLinks links)
    {
        final int count = exits.size();
        for (int i = 0; i < count; i++)
        {
            links.check(exitPlaces.get(i), exits.get(i), entryNames);
        }
    }

    /**
     * Reads an area, its size positive.
     *
     * @param holder The configuration of the object holding the area.
     * @param area The numbers of the area, {@code [x, y, width, height]}.
     * @return The area.
     * @throws DefinitionException If the size is not positive, located at the area.
     */
    private static LevelArea readArea(Configuration holder, List<Double> area)
    {
        final double width = area.get(WIDTH).doubleValue();
        final double height = area.get(HEIGHT).doubleValue();
        if (width <= 0.0 || height <= 0.0)
        {
            throw holder.createError(LevelSchema.CHECKPOINT_AREA.getName(), ERROR_AREA + area);
        }
        return new LevelArea(area.get(0).doubleValue(), area.get(1).doubleValue(), width, height);
    }
}
