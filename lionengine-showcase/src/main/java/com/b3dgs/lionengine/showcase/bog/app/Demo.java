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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.showcase.bog.DemoBattle;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.MapChoice;
import com.b3dgs.lionengine.showcase.bog.Match;

/**
 * The demo of the menu (ADR-0272, "Demo", ADR-0287 decisions 10 and 11, ADR-0314): a random battle, two computer
 * players of the level of the option {@code COMPUTER}, the side of each faction drawn and a random map made from the
 * seed of the match, the fog {@code OFF}, two large armies facing each other in the middle of the map sent against each
 * other at once ({@link DemoBattle}), the camera led by a {@link Director}; any key, click or touch goes back to the
 * menu. The next battle starts when one is over (a side lost its army, or the battle lasted its longest), or
 * {@value #NEXT} s after the end of a match.
 */
final class Demo
{
    /** Time from the end of a match to the next, in seconds. */
    static final double NEXT = 10.0;

    /**
     * Creates the demo, off.
     *
     * @return The demo.
     */
    static Demo create()
    {
        return new Demo();
    }

    /** The random source of the draws, seeded by each match. */
    private final RandomSource random = new RandomSource(0L);
    /** The camera. */
    private final Director director = new Director();
    /** The battle. */
    private final DemoBattle battle = new DemoBattle();
    /** {@code true} while the scene of a match shows a demo. */
    private boolean on;
    /** The faction of side 1 drawn. */
    private Faction first = Faction.GOBLINS;

    /**
     * Creates the demo, off.
     */
    private Demo()
    {
        super();
    }

    /**
     * Turns the demo on or off, for the next match.
     *
     * @param demo {@code true} for a demo, {@code false} for a match against the computer.
     */
    void setOn(boolean demo)
    {
        on = demo;
    }

    /**
     * Tells whether the scene of a match shows a demo.
     *
     * @return {@code true} in a demo.
     */
    boolean isOn()
    {
        return on;
    }

    /**
     * Draws a match: the faction of side 1 (the other faction plays side 2) and its map, a random map made from the
     * seed of the match.
     *
     * @param seed The seed of the match.
     * @return The map: {@link MapChoice#RANDOM}.
     */
    MapChoice draw(long seed)
    {
        random.reseed(seed);
        first = random.nextBoolean() ? Faction.GOBLINS : Faction.SKELETONS;
        director.reset();
        return MapChoice.RANDOM;
    }

    /**
     * Creates a match: the computer player of the level of the settings on side 2, and on side 1 in a demo; the fog of
     * the settings, off in a demo; the battle set up in a demo.
     *
     * @param level The map.
     * @param first The faction of side 1.
     * @param seed The seed of the match.
     * @param settings The settings.
     * @return The match.
     */
    Match open(Level level, Faction first, long seed, Settings settings)
    {
        final Match match = new Match(level, first, first.getOther(), seed, on ? Fog.OFF : settings.getFog());
        match.getRivals().add(Match.COMPUTER, settings.getComputer());
        if (on)
        {
            match.getRivals().add(Match.PLAYER, settings.getComputer());
            battle.setup(match, seed);
        }
        return match;
    }

    /**
     * Runs a step of the battle of a demo: tells whether the next battle starts.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} once the battle is over.
     */
    boolean isOver(Match match, double stepSeconds)
    {
        return on && battle.update(match, stepSeconds);
    }

    /**
     * Returns the battle.
     *
     * @return The battle of the demo shown.
     */
    DemoBattle getBattle()
    {
        return battle;
    }

    /**
     * Returns the faction of side 1 drawn.
     *
     * @return The faction.
     */
    Faction getFirst()
    {
        return first;
    }

    /**
     * Gives the camera of the scene its lookup: the point of the director.
     *
     * @param camera The camera.
     */
    void attach(Camera camera)
    {
        camera.getFollow().setLookup(director);
    }

    /**
     * Prepares the camera of a new match: no follow until the director chose its point, its smoothing set.
     *
     * @param camera The camera.
     */
    static void prepare(Camera camera)
    {
        camera.getFollow().stop();
        camera.getFollow().setTimeConstant(Director.SMOOTHING);
    }

    /**
     * Leads the camera of a demo at a step: the director hears the step and chooses its point, the camera follows it
     * once chosen.
     *
     * @param match The match.
     * @param camera The camera.
     * @param stepSeconds The step, in seconds.
     */
    void follow(Match match, Camera camera, double stepSeconds)
    {
        director.hear(match.getEvents());
        director.update(match, stepSeconds);
        final CameraFollow follow = camera.getFollow();
        if (!follow.isActive() && director.isChosen())
        {
            follow.start(Director.KEY);
        }
    }

    /**
     * Returns the camera.
     *
     * @return The director.
     */
    Director getDirector()
    {
        return director;
    }
}
