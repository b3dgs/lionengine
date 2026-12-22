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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Trait of a jelly, the hunter of the puffers: its index, which gives its color and how the computer hunts with it,
 * the track of its mode on {@link HunterMachine#MODES}, the time it waits in the house before it leaves, and the tile
 * for which the computer last chose its wish. Reset state: index {@code 0}, at home, released at once, no choice
 * made.
 *
 * <p>
 * The track starts at the next update of the jellies after {@link #restart(HunterMode)}, in the mode given. A mode
 * asked from outside ({@link #ask(HunterMode)}: a sea star, the end of its power, a new phase, a jelly eaten) is a
 * request of the state machine, applied at the next update of the jellies; {@link #getMode()} tells it at once, so
 * that the rules read the mode the jelly is about to have.
 * </p>
 *
 * @since 11.0.0
 */
public final class Hunter
{
    /** Trait type. */
    static final TraitType<Hunter> TYPE = new TraitType<>()
    {
        @Override
        public Hunter create()
        {
            return new Hunter();
        }

        @Override
        public void reset(Hunter trait)
        {
            trait.index = 0;
            trait.restart(HunterMode.HOME);
            trait.release = 0.0;
        }
    };

    /** The track of the mode. */
    private final StateTrack<HunterMode> track = new StateTrack<>();
    /** Index, from {@code 0}. */
    private int index;
    /** The mode the track starts in. */
    private HunterMode initial = HunterMode.HOME;
    /** Time it waits in the house before it leaves, in seconds. */
    private double release;
    /** Tile for which the wish was chosen, {@link Maze#NONE} to choose again. */
    private int decided = Maze.NONE;

    /**
     * Creates the trait in its reset state.
     */
    Hunter()
    {
        super();
    }

    /**
     * Starts the jelly again in a mode, as for a new life: its track starts at the next update of the jellies, a
     * request not yet entered forgotten; the wish will be chosen again.
     *
     * @param mode The mode.
     */
    void restart(HunterMode mode)
    {
        track.clear();
        initial = mode;
        decided = Maze.NONE;
    }

    /**
     * Asks for a mode from outside the jellies: a request of {@link HunterMachine#MODES}, applied at the next update
     * of the jellies; before its track started, the mode it starts in.
     *
     * @param mode The mode.
     * @throws IllegalStateException If the mode does not follow the current one.
     */
    void ask(HunterMode mode)
    {
        if (track.isStarted())
        {
            HunterMachine.MODES.request(track, mode);
        }
        else
        {
            initial = mode;
        }
    }

    /**
     * Returns the index.
     *
     * @return The index, from {@code 0}: its color and how the computer hunts with it.
     */
    public int getIndex()
    {
        return index;
    }

    /**
     * Sets the index.
     *
     * @param index The index, from {@code 0}.
     */
    void setIndex(int index)
    {
        this.index = index;
    }

    /**
     * Returns the mode of the jelly, or the mode it is about to have: the mode asked and not yet entered first.
     *
     * @return The mode.
     */
    public HunterMode getMode()
    {
        final HunterMode mode;
        if (!track.isStarted())
        {
            mode = initial;
        }
        else if (track.getRequest() != null)
        {
            mode = track.getRequest();
        }
        else
        {
            mode = track.getState();
        }
        return mode;
    }

    /**
     * Returns the track of the mode.
     *
     * @return The track, started by the jellies at their first update after a restart.
     */
    StateTrack<HunterMode> getTrack()
    {
        return track;
    }

    /**
     * Returns the mode the track starts in.
     *
     * @return The mode.
     */
    HunterMode getInitial()
    {
        return initial;
    }

    /**
     * Returns the time it waits in the house before it leaves.
     *
     * @return The time, in seconds, from the start of its wait.
     */
    double getRelease()
    {
        return release;
    }

    /**
     * Sets the time it waits in the house before it leaves.
     *
     * @param release The time, in seconds, from the start of its wait.
     */
    void setRelease(double release)
    {
        this.release = release;
    }

    /**
     * Returns the tile for which the wish was chosen.
     *
     * @return The tile, {@link Maze#NONE} to choose again.
     */
    int getDecided()
    {
        return decided;
    }

    /**
     * Sets the tile for which the wish was chosen.
     *
     * @param decided The tile, {@link Maze#NONE} to choose again.
     */
    void setDecided(int decided)
    {
        this.decided = decided;
    }
}
