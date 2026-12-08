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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.World;

/**
 * Test {@link HunterMachine}: the modes of one jelly in a real round, from the house to the hunt, scared by a sea
 * star, eaten, back home and out again; a mode asked from outside is told at once and entered at the next update, and
 * a mode that does not follow the current one is refused (REQ-FSM-001, ADR-0230, ADR-0265).
 */
final class HunterMachineTest
{
    /** Update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Seed of the games. */
    private static final long SEED = 3L;
    /** Steps after which a mode that does not end fails the test. */
    private static final int LIMIT = 60 * 10;

    /** The round. */
    private final Round round = new Round();
    /** The actors. */
    private Cast cast;
    /** The jelly followed, index {@code 1}. */
    private long jelly = World.NO_OBJECT;
    /** Steps spent in the last mode left. */
    private int spent;

    /**
     * Creates the test.
     */
    HunterMachineTest()
    {
        super();
    }

    /**
     * Starts a game of one puffer and two jellies; the puffer cannot be caught until it is put back in its layer.
     */
    private void start()
    {
        final Settings settings = new Settings();
        while (settings.getHunters() != 2)
        {
            settings.cycleHunters(1);
        }
        round.start(settings, SEED);
        cast = round.getCast();
        for (int i = 0; i < cast.getHunterQuery().getCount(); i++)
        {
            final long id = cast.getHunterQuery().getId(i);
            if (cast.getHunters().get(id).getIndex() == 1)
            {
                jelly = id;
            }
        }
        cast.getCollidables().get(eater()).setLayer(0);
    }

    /**
     * Returns the puffer.
     *
     * @return The puffer.
     */
    private long eater()
    {
        return cast.getEaterQuery().getId(0);
    }

    /**
     * Returns the jelly followed.
     *
     * @return The trait of the jelly.
     */
    private Hunter hunter()
    {
        return cast.getHunters().get(jelly);
    }

    /**
     * Returns the track of the jelly followed.
     *
     * @return The track.
     */
    private StateTrack<HunterMode> track()
    {
        return hunter().getTrack();
    }

    /**
     * Plays until the track of the jelly is started and leaves its current mode, and counts the steps spent in it.
     *
     * @return The mode entered.
     */
    private HunterMode next()
    {
        while (!track().isStarted())
        {
            round.update(STEP);
        }
        final HunterMode current = track().getState();
        spent = 0;
        while (track().getState() == current && spent < LIMIT)
        {
            round.update(STEP);
            spent++;
        }
        assertEquals(current, track().getPrevious());
        return track().getState();
    }

    /**
     * Places an actor still on a tile, out of the house.
     *
     * @param id The actor.
     * @param tile The tile.
     */
    private void place(long id, int tile)
    {
        final Walker walker = cast.getWalkers().get(id);
        walker.place(tile, Direction.NONE);
        walker.setHouse(false);
        cast.getTransformables().get(id).setPosition(walker.getX(), walker.getY());
    }

    /**
     * The jelly waits in the house for its release time, counted from its first update, goes out through the door
     * with the right to cross it, then hunts out of the house; a mode that does not follow is refused, nothing
     * changed.
     */
    @Test
    void testHouseToHunt()
    {
        start();
        assertEquals(HunterMode.HOME, hunter().getMode());
        assertFalse(track().isStarted());

        assertEquals(HunterMode.LEAVING, next());
        assertEquals(hunter().getRelease(), spent * STEP, STEP);
        assertEquals(Tuning.RELEASE_GAP * round.getDifficulty().getRelease(), hunter().getRelease(), 0.0);
        assertTrue(cast.getWalkers().get(jelly).isHouse());

        assertEquals(HunterMode.ACTIVE, next());
        assertFalse(cast.getWalkers().get(jelly).isHouse());
        final Hunter active = hunter();
        assertThrows(IllegalStateException.class, () -> active.ask(HunterMode.HOME));
        assertNull(track().getRequest());
        assertEquals(HunterMode.ACTIVE, hunter().getMode());
    }

    /**
     * A sea star scares the hunting jelly: the mode is told at once and entered at the next update; eaten, its eyes
     * go back home through the door, out of reach, then it leaves again and hunts, or flees while the power lasts.
     */
    @Test
    void testScaredEatenAndBack()
    {
        start();
        assertEquals(HunterMode.LEAVING, next());
        assertEquals(HunterMode.ACTIVE, next());
        cast.getCollidables().get(eater()).setLayer(Cast.EATER_LAYER);
        int star = 0;
        while (!round.getStars()[star])
        {
            star++;
        }
        place(eater(), star);

        round.update(STEP);
        assertTrue(round.getPower() > 0.0);
        assertEquals(HunterMode.SCARED, hunter().getMode());
        assertEquals(HunterMode.ACTIVE, track().getState());
        assertEquals(HunterMode.SCARED, track().getRequest());
        round.update(STEP);
        assertEquals(HunterMode.SCARED, track().getState());
        assertEquals(HunterMode.ACTIVE, track().getPrevious());

        place(jelly, cast.getWalkers().get(eater()).getOccupied());
        round.update(STEP);
        assertEquals(HunterMode.RETURNING, hunter().getMode());
        assertEquals(HunterMode.SCARED, track().getState());
        assertEquals(0, cast.getCollidables().get(jelly).getLayer());
        round.update(STEP);
        assertEquals(HunterMode.RETURNING, track().getState());
        assertTrue(cast.getWalkers().get(jelly).isHouse());

        assertEquals(HunterMode.LEAVING, next());
        assertEquals(Cast.HUNTER_LAYER, cast.getCollidables().get(jelly).getLayer());
        final HunterMode out = next();
        assertEquals(round.getPower() > 0.0 ? HunterMode.SCARED : HunterMode.ACTIVE, out);
        assertFalse(cast.getWalkers().get(jelly).isHouse());
    }

    /**
     * A jelly started again in a mode, as for a new life, forgets its track and the mode asked, and starts in the
     * mode given at its next update.
     */
    @Test
    void testRestart()
    {
        start();
        assertEquals(HunterMode.LEAVING, next());

        hunter().restart(HunterMode.ACTIVE);

        assertFalse(track().isStarted());
        assertEquals(HunterMode.ACTIVE, hunter().getMode());
        round.update(STEP);
        assertTrue(track().isStarted());
        assertEquals(HunterMode.ACTIVE, track().getState());
    }
}
