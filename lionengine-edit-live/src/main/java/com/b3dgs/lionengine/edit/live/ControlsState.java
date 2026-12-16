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
package com.b3dgs.lionengine.edit.live;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What the controls bar of the in-game editor follows: the simulation of the game, the refusals reported and the
 * notice of the session (ADR-0349, ADR-0354, ADR-0401). Runtime thread only.
 */
final class ControlsState
{
    /** Slowdown of a running world: every step. */
    static final int NORMAL = Simulation.NORMAL;
    /** Slowdown of half the speed: every second step. */
    static final int HALF = Simulation.HALF;
    /** Slowdown of a quarter of the speed: every fourth step. */
    static final int QUARTER = Simulation.QUARTER;

    /** Message of a refused change, followed by the key. */
    private static final String REFUSED = "Edit refused: ";

    /** The simulation of the game. */
    private final Simulation simulation = new Simulation();
    /** The log of the refusals. */
    private final Log log;
    /** The last refusal, {@code null} if none. */
    private RuntimeException lastRefusal;
    /** The number of refusals. */
    private int refusals;
    /** The notice line, empty if none. */
    private String notice = "";
    /** The number of notices set. */
    private int notices;

    /**
     * Creates the state.
     *
     * @param log The log of the refusals.
     */
    ControlsState(Log log)
    {
        this.log = log;
    }

    /**
     * Returns the simulation of the game.
     *
     * @return The simulation.
     */
    Simulation getSimulation()
    {
        return simulation;
    }

    /**
     * Reports a refusal: kept as the last one, counted and logged.
     *
     * @param key The key of the file.
     * @param exception The refusal.
     */
    void report(ResourceKey key, RuntimeException exception)
    {
        lastRefusal = exception;
        refusals++;
        log.log(LogLevel.WARNING, REFUSED + key.path(), exception);
    }

    /**
     * Returns the last refusal.
     *
     * @return The refusal, {@code null} if none.
     */
    RuntimeException getLastRefusal()
    {
        return lastRefusal;
    }

    /**
     * Returns the number of refusals.
     *
     * @return The number of refusals.
     */
    int getRefusalCount()
    {
        return refusals;
    }

    /**
     * Sets the notice.
     *
     * @param text The notice.
     */
    void setNotice(String text)
    {
        notice = text;
        notices++;
    }

    /**
     * Returns the notice.
     *
     * @return The notice, empty if none.
     */
    String getNotice()
    {
        return notice;
    }

    /**
     * Returns the number of notices set.
     *
     * @return The number of notices.
     */
    int getNoticeCount()
    {
        return notices;
    }
}
