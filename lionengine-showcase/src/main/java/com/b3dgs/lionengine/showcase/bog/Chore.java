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
package com.b3dgs.lionengine.showcase.bog;

/**
 * The work of a unit (ADR-0272, "Economy"), part of its {@link Unit} trait: what it carries, what it works at, the
 * phase of that work and its timer, and what the view shows of it (its action, whether it is hidden in a mine).
 *
 * <p>
 * A worker approaches its target ({@link #APPROACH}), then works beside it ({@link #WORK}: strokes on a tree, hammer
 * strokes on a site) or inside it ({@link #INSIDE}: a mine). The rules write it; the view reads only the load, the
 * action and whether the unit is hidden.
 * </p>
 *
 * @since 11.0.0
 */
public final class Chore
{
    /** Phase: on the way to the target. */
    static final int APPROACH = 0;
    /** Phase: working beside the target. */
    public static final int WORK = 1;
    /** Phase: inside a mine. */
    public static final int INSIDE = 2;
    /** Action shown: none (idle or walking). */
    public static final int NONE = 0;
    /** Action shown: striking a tree. */
    public static final int STRIKE = 1;
    /** Action shown: hammering a site. */
    public static final int BUILD = 2;
    /** No cell. */
    static final int NO_CELL = -1;

    /** What is carried. */
    private Load load = Load.NONE;
    /** How much is carried. */
    private int amount;
    /** The mine or the site worked at, {@link Board#NONE} if none. */
    private long target = Board.NONE;
    /** The tree worked at, {@code y * width + x}, {@link #NO_CELL} if none. */
    private int cell = NO_CELL;
    /** The phase. */
    private int phase;
    /** Time since the last stroke, or inside the mine, in seconds. */
    private double time;
    /** The action shown. */
    private int action;
    /** {@code true} while inside a mine. */
    private boolean hidden;
    /** {@code true} if the worker waits once its load is dropped (the order {@code RETURN}). */
    private boolean returning;
    /** Tries left to reach a tree or a home when a path ends away from it. */
    private int tries;

    /**
     * Creates a chore, nothing carried and no target.
     */
    Chore()
    {
        super();
    }

    /**
     * Takes what the view reads of the chore of a unit of the server, on the client world of a player (ADR-0288).
     *
     * @param carried What it carries.
     * @param carriedAmount How much it carries.
     * @param shownAction The action shown ({@link #NONE}, {@link #STRIKE} or {@link #BUILD}).
     * @param inside {@code true} while it is inside a mine.
     */
    void mirror(Load carried, int carriedAmount, int shownAction, boolean inside)
    {
        load = carried;
        amount = carriedAmount;
        action = shownAction;
        hidden = inside;
    }

    /**
     * Drops everything: nothing carried, no target, the action ended.
     */
    void reset()
    {
        load = Load.NONE;
        amount = 0;
        target = Board.NONE;
        cell = NO_CELL;
        phase = APPROACH;
        time = 0.0;
        action = NONE;
        hidden = false;
        returning = false;
        tries = 0;
    }

    /**
     * Aims at a tree: the worker approaches it.
     *
     * @param tree The cell of the tree.
     * @param attempts The tries left to reach a tree.
     */
    void aimTree(int tree, int attempts)
    {
        cell = tree;
        target = Board.NONE;
        tries = attempts;
        startApproach();
    }

    /**
     * Aims at a mine or a site: the worker approaches it.
     *
     * @param id The mine or the site.
     */
    void aimObject(long id)
    {
        cell = NO_CELL;
        target = id;
        startApproach();
    }

    /**
     * Starts the approach of the target, no action shown.
     */
    void startApproach()
    {
        phase = APPROACH;
        time = 0.0;
        action = NONE;
        hidden = false;
        returning = false;
    }

    /**
     * Starts the work beside or inside the target.
     *
     * @param working The phase, {@link #WORK} or {@link #INSIDE}.
     * @param shown The action shown.
     */
    public void startWork(int working, int shown)
    {
        phase = working;
        time = 0.0;
        action = shown;
        hidden = working == INSIDE;
    }

    /**
     * Adds time to the timer of the work.
     *
     * @param seconds The time, in seconds.
     * @return The time since the last stroke, in seconds.
     */
    double advance(double seconds)
    {
        time += seconds;
        return time;
    }

    /**
     * Takes a stroke from the timer.
     *
     * @param period The time of a stroke, in seconds.
     */
    void countStroke(double period)
    {
        time -= period;
    }

    /**
     * Adds to the load.
     *
     * @param carried What is carried.
     * @param added How much is added.
     */
    public void carry(Load carried, int added)
    {
        load = added > 0 || amount > 0 ? carried : Load.NONE;
        amount += added;
    }

    /**
     * Empties the load.
     */
    public void drop()
    {
        load = Load.NONE;
        amount = 0;
    }

    /**
     * Leaves the mine or the action: shown again, standing.
     */
    void stand()
    {
        hidden = false;
        action = NONE;
    }

    /**
     * Marks the worker to wait once its load is dropped.
     */
    void setReturning()
    {
        returning = true;
    }

    /**
     * Sets the tries left to reach a tree or a home when a path ends away from it.
     *
     * @param attempts The tries.
     */
    void setTries(int attempts)
    {
        tries = attempts;
    }

    /**
     * Uses one try to reach a tree.
     *
     * @return The tries left before.
     */
    int useTry()
    {
        final int left = tries;
        tries = Math.max(0, tries - 1);
        return left;
    }

    /**
     * Returns the tries left to reach a tree or a home.
     *
     * @return The tries.
     */
    int getTries()
    {
        return tries;
    }

    /**
     * Returns what is carried.
     *
     * @return The load.
     */
    public Load getLoad()
    {
        return load;
    }

    /**
     * Returns how much is carried.
     *
     * @return The amount.
     */
    public int getAmount()
    {
        return amount;
    }

    /**
     * Returns the mine or the site worked at.
     *
     * @return The object, {@link Board#NONE} if none.
     */
    long getTarget()
    {
        return target;
    }

    /**
     * Returns the tree worked at.
     *
     * @return The cell, {@link #NO_CELL} if none.
     */
    public int getCell()
    {
        return cell;
    }

    /**
     * Returns the phase.
     *
     * @return {@link #APPROACH}, {@link #WORK} or {@link #INSIDE}.
     */
    int getPhase()
    {
        return phase;
    }

    /**
     * Returns the action shown.
     *
     * @return {@link #NONE}, {@link #STRIKE} or {@link #BUILD}.
     */
    public int getAction()
    {
        return action;
    }

    /**
     * Tells whether the worker is inside a mine.
     *
     * @return {@code true} if hidden.
     */
    public boolean isHidden()
    {
        return hidden;
    }

    /**
     * Tells whether the worker waits once its load is dropped.
     *
     * @return {@code true} after the order {@code RETURN}.
     */
    boolean isReturning()
    {
        return returning;
    }
}
