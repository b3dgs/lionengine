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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test {@link Round}: the start, the pearls and the sea stars, the scared jellies eaten in chain, the catches, the
 * levels, the end of a game, the reverse mode, and the systems of the jellies and of the puffer of the computer
 * (ADR-0112).
 */
final class RoundTest
{
    /** Update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Seed of the games. */
    private static final long SEED = 3L;

    /**
     * Creates the settings of a game.
     *
     * @param reverse {@code true} for the reverse mode.
     * @param players The number of players.
     * @param hunters The number of jellies.
     * @return The settings.
     */
    private static Settings settings(boolean reverse, int players, int hunters)
    {
        final Settings settings = new Settings();
        if (reverse)
        {
            settings.cycleSide(1);
        }
        if (players == 2)
        {
            settings.cyclePlayers(1);
        }
        while (settings.getHunters() != hunters)
        {
            settings.cycleHunters(1);
        }
        return settings;
    }

    /**
     * Starts a game and waits for the end of the ready message.
     *
     * @param settings The settings.
     * @return The round, playing.
     */
    private static Round play(Settings settings)
    {
        final Round round = new Round();
        round.start(settings, SEED);
        assertEquals(RoundState.READY, round.getState());
        steps(round, Tuning.READY_TIME + STEP);
        assertEquals(RoundState.PLAYING, round.getState());
        return round;
    }

    /**
     * Runs steps.
     *
     * @param round The round.
     * @param seconds The time to run, in seconds.
     * @return The events of all the steps.
     */
    private static int steps(Round round, double seconds)
    {
        int events = 0;
        for (int i = 0; i < Math.round(seconds / STEP); i++)
        {
            round.update(STEP);
            events |= round.getEvents();
        }
        return events;
    }

    /**
     * Returns the first puffer.
     *
     * @param round The round.
     * @return The puffer.
     */
    private static long eater(Round round)
    {
        return round.getCast().getEaterQuery().getId(0);
    }

    /**
     * Returns a jelly.
     *
     * @param round The round.
     * @param index The index of the jelly.
     * @return The jelly.
     */
    private static long hunter(Round round, int index)
    {
        final Cast cast = round.getCast();
        long found = World.NO_OBJECT;
        for (int i = 0; i < cast.getHunterQuery().getCount(); i++)
        {
            final long id = cast.getHunterQuery().getId(i);
            if (cast.getHunters().get(id).getIndex() == index)
            {
                found = id;
            }
        }
        return found;
    }

    /**
     * Places an actor still on a tile.
     *
     * @param round The round.
     * @param id The actor.
     * @param tile The tile.
     */
    private static void place(Round round, long id, int tile)
    {
        final Walker walker = round.getCast().getWalkers().get(id);
        walker.place(tile, Direction.NONE);
        walker.setHouse(false);
        final Transformable transformable = round.getCast().getTransformables().get(id);
        transformable.setPosition(walker.getX(), walker.getY());
    }

    /**
     * Counts the pearls left.
     *
     * @param round The round.
     * @return The pearls.
     */
    private static int count(Round round)
    {
        int count = 0;
        for (final boolean pearl : round.getPearls())
        {
            count += pearl ? 1 : 0;
        }
        return count;
    }

    /**
     * A game starts on the first maze with every pearl, the lives of the settings, the start event, then plays.
     */
    @Test
    void testStart()
    {
        final Round round = new Round();
        round.start(new Settings(), SEED);
        round.update(STEP);

        assertEquals(Round.EVENT_START, round.getEvents() & Round.EVENT_START);
        assertEquals("CORAL", round.getMaze().getName());
        assertEquals(1, round.getLevel());
        assertEquals(Tuning.DEFAULT_LIVES, round.getLives());
        assertEquals(1.0, round.getLevelFactor(), 0.0);
        assertTrue(round.isScatter());
        assertFalse(round.isReverse());
        assertEquals(1, round.getPlayers());
        assertTrue(count(round) > 150);
        assertEquals(1, round.getCast().getEaterQuery().getCount());
        assertEquals(Tuning.DEFAULT_HUNTERS, round.getCast().getHunterQuery().getCount());
    }

    /**
     * The puffer sent along a corridor eats its pearls, which scores; the time counts.
     */
    @Test
    void testPearls()
    {
        final Round round = play(new Settings());
        final int pearls = count(round);
        round.setIntent(0, Direction.LEFT);
        round.update(STEP);
        round.setIntent(0, Direction.NONE);

        final int events = steps(round, 1.0);

        assertEquals(Round.EVENT_PEARL, events & Round.EVENT_PEARL);
        assertTrue(round.getScore(0) >= Tuning.PEARL_POINTS * 3);
        assertEquals(pearls - round.getScore(0) / Tuning.PEARL_POINTS, count(round));
        assertTrue(round.getTime() > 1.0);
        assertEquals(Direction.LEFT, round.getIntent(0) == Direction.NONE ? Direction.LEFT : Direction.NONE);
    }

    /**
     * A sea star scares the hunting jellies; the puffer eats them in chain, for doubled points, and their eyes go
     * home, then they leave again; the power ends.
     */
    @Test
    void testStarAndGulps()
    {
        final Round round = play(settings(false, 1, 2));
        final long eater = eater(round);
        int star = 0;
        while (!round.getStars()[star])
        {
            star++;
        }
        place(round, eater, star);
        final long first = hunter(round, 0);
        final long second = hunter(round, 1);

        assertEquals(Round.EVENT_STAR, steps(round, STEP) & Round.EVENT_STAR);
        assertTrue(round.getPower() > 0.0);
        assertEquals(HunterMode.SCARED, round.getCast().getHunters().get(first).getMode());

        place(round, first, star);
        assertEquals(Round.EVENT_GULP, steps(round, STEP) & Round.EVENT_GULP);
        assertEquals(HunterMode.RETURNING, round.getCast().getHunters().get(first).getMode());
        assertEquals(Tuning.STAR_POINTS + Tuning.GULP_POINTS, round.getScore(0));
        assertTrue(round.getPopups().getTime(0) > 0.0);
        assertEquals(Tuning.GULP_POINTS, round.getPopups().getPoints(0));
        assertEquals(Maze.getCenterX(star), round.getPopups().getX(0), 0.5);
        assertEquals(Maze.getCenterY(star), round.getPopups().getY(0), 0.5);

        round.getCast().getHunters().get(second).restart(HunterMode.SCARED);
        place(round, second, star);
        steps(round, STEP);
        assertEquals(Tuning.STAR_POINTS + Tuning.GULP_POINTS * 3, round.getScore(0));

        steps(round, Tuning.POWER_TIME);
        assertEquals(0.0, round.getPower(), 0.0);
        assertNotEquals(HunterMode.SCARED, round.getCast().getHunters().get(second).getMode());
        steps(round, 4.0);
        assertNotEquals(HunterMode.RETURNING, round.getCast().getHunters().get(first).getMode());
    }

    /**
     * A hunting jelly catches the puffer: a life is lost, the screen is hit, then everyone starts again; without life
     * left the game is over.
     */
    @Test
    void testCatchAndOver()
    {
        final Settings settings = settings(false, 1, 1);
        settings.cycleLives(-1);
        settings.cycleLives(-1);
        final Round round = play(settings);
        final long eater = eater(round);
        final int tile = round.getCast().getWalkers().get(eater).getTile();
        place(round, hunter(round, 0), tile);

        final int events = steps(round, STEP);

        assertEquals(Round.EVENT_CAUGHT | Round.EVENT_HIT, events & (Round.EVENT_CAUGHT | Round.EVENT_HIT));
        assertEquals(RoundState.CAUGHT, round.getState());
        assertEquals(eater, round.getCaught());
        assertEquals(0, round.getLives());
        assertTrue(round.getClock() > 0.0);

        assertEquals(Round.EVENT_OVER, steps(round, Tuning.CAUGHT_TIME + STEP) & Round.EVENT_OVER);
        assertEquals(RoundState.OVER, round.getState());
        steps(round, 1.0);
        assertEquals(RoundState.OVER, round.getState());
    }

    /**
     * After a catch with lives left, everyone starts again.
     */
    @Test
    void testRestart()
    {
        final Round round = play(settings(false, 1, 1));
        final long eater = eater(round);
        place(round, hunter(round, 0), round.getCast().getWalkers().get(eater).getTile());
        steps(round, STEP);

        steps(round, Tuning.CAUGHT_TIME + STEP);
        assertEquals(RoundState.READY, round.getState());
        assertEquals(World.NO_OBJECT, round.getCaught());
        steps(round, Tuning.RESTART_TIME + STEP);
        assertEquals(RoundState.PLAYING, round.getState());
    }

    /**
     * The last pearl eaten clears the maze; the next level is the next maze, faster.
     */
    @Test
    void testNextLevel()
    {
        final Round round = play(settings(false, 1, 1));
        final long eater = eater(round);
        final int tile = round.getCast().getWalkers().get(eater).getTile() - 1;
        Arrays.fill(round.getPearls(), false);
        Arrays.fill(round.getStars(), false);
        round.getPearls()[tile] = true;
        round.setIntent(0, Direction.LEFT);

        final int events = steps(round, 0.5);

        assertEquals(Round.EVENT_CLEAR, events & Round.EVENT_CLEAR);
        assertEquals(RoundState.CLEARED, round.getState());
        steps(round, Tuning.CLEARED_TIME + STEP);
        assertEquals(2, round.getLevel());
        assertEquals("WRECK", round.getMaze().getName());
        assertTrue(round.getLevelFactor() > 1.0);
        assertTrue(count(round) > 150);
    }

    /**
     * The jellies leave the house one after the other, the scatter phase gives way to the chase, and they come near
     * the puffer.
     */
    @Test
    void testHunters()
    {
        final Round round = play(settings(false, 1, Tuning.MAX_HUNTERS));
        round.getCast().getCollidables().get(eater(round)).setLayer(0);
        steps(round, Tuning.SCATTER_TIME + STEP);
        assertFalse(round.isScatter());
        steps(round, Tuning.RELEASE_GAP * Tuning.MAX_HUNTERS);

        final Cast cast = round.getCast();
        for (int index = 0; index < Tuning.MAX_HUNTERS; index++)
        {
            final HunterMode mode = cast.getHunters().get(hunter(round, index)).getMode();
            assertEquals(HunterMode.ACTIVE, mode, "Jelly " + index);
        }
    }

    /**
     * Two players have their own puffer and their own keys.
     */
    @Test
    void testTwoPlayers()
    {
        final Round round = play(settings(false, 2, 1));
        final Cast cast = round.getCast();
        assertEquals(2, cast.getEaterQuery().getCount());
        round.setIntent(1, Direction.RIGHT);

        steps(round, 0.5);

        assertTrue(round.getScore(1) > 0);
        assertEquals(0, round.getScore(0));
    }

    /**
     * In the reverse mode, a player jelly catching the puffer of the computer scores; catching all its lives clears
     * the level, which gives it its lives back.
     */
    @Test
    void testReverseCatch()
    {
        final Settings settings = settings(true, 1, 1);
        settings.cycleLives(-1);
        settings.cycleLives(-1);
        final Round round = play(settings);
        assertTrue(round.isReverse());
        final long eater = eater(round);
        final long jelly = hunter(round, 0);
        assertEquals(0, round.getCast().getPlayer(jelly));
        final int tile = round.getCast().getWalkers().get(eater).getOccupied();
        place(round, eater, tile);
        place(round, jelly, tile);

        final int events = steps(round, STEP);

        assertEquals(Round.EVENT_CAUGHT, events & (Round.EVENT_CAUGHT | Round.EVENT_HIT));
        assertEquals(Tuning.CATCH_POINTS, round.getScore(0));
        assertEquals(Round.EVENT_CLEAR, steps(round, Tuning.CAUGHT_TIME + STEP) & Round.EVENT_CLEAR);
        steps(round, Tuning.CLEARED_TIME + STEP);
        assertEquals(2, round.getLevel());
        assertEquals(1, round.getLives());
    }

    /**
     * As a spectator, the computer plays the puffer and every jelly: no actor belongs to a player, the puffer moves and
     * eats by itself, a catch scores for nobody and does not hit the screen, whatever the number of players chosen
     * (ADR-0378).
     */
    @Test
    void testSpectator()
    {
        final Settings settings = settings(false, 2, 2);
        settings.cycleSide(-1);
        assertEquals(Side.SPECTATOR, settings.getSide());
        final Round round = play(settings);
        assertTrue(round.isReverse());
        assertTrue(round.isSpectator());
        assertEquals(0, round.getPlayers());
        final long eater = eater(round);
        assertEquals(Cast.COMPUTER, round.getCast().getPlayer(eater));
        for (int i = 0; i < round.getCast().getHunterQuery().getCount(); i++)
        {
            assertEquals(Cast.COMPUTER, round.getCast().getPlayer(round.getCast().getHunterQuery().getId(i)));
        }
        assertEquals(2, round.getCast().getHunterQuery().getCount());
        assertNotEquals(0, steps(round, 2.0) & Round.EVENT_PEARL);

        final long jelly = hunter(round, 0);
        final int tile = round.getCast().getWalkers().get(eater).getOccupied();
        place(round, eater, tile);
        place(round, jelly, tile);
        final int events = steps(round, STEP);

        assertEquals(Round.EVENT_CAUGHT, events & (Round.EVENT_CAUGHT | Round.EVENT_HIT));
        assertEquals(0, round.getScore(0));
        assertEquals(0, round.getScore(1));
    }

    /**
     * In the reverse mode, the puffer of the computer eating a scared player jelly hits the screen; eating the last
     * pearl ends the game.
     */
    @Test
    void testReverseGulpAndEscape()
    {
        final Round round = play(settings(true, 1, 1));
        final long eater = eater(round);
        final long jelly = hunter(round, 0);
        round.getCast().getHunters().get(jelly).restart(HunterMode.SCARED);
        final int tile = round.getCast().getWalkers().get(eater).getOccupied();
        place(round, eater, tile);
        place(round, jelly, tile);
        assertEquals(Round.EVENT_HIT, steps(round, STEP) & Round.EVENT_HIT);

        Arrays.fill(round.getPearls(), false);
        Arrays.fill(round.getStars(), false);
        round.getPearls()[round.getCast().getWalkers().get(eater).getNext()] = true;
        final int events = steps(round, 1.0);

        assertEquals(Round.EVENT_OVER, events & Round.EVENT_OVER);
        assertEquals(RoundState.OVER, round.getState());
    }

    /**
     * The puffer of the computer eats pearls on its own, and turns back from a jelly ahead of it.
     */
    @Test
    void testComputerPuffer()
    {
        final Round round = play(settings(true, 1, 1));
        final int pearls = count(round);
        steps(round, 2.0);
        assertTrue(count(round) < pearls - 5);

        final Walker walker = round.getCast().getWalkers().get(eater(round));
        final Direction heading = walker.getDirection();
        final Maze maze = round.getMaze();
        final int ahead = Maze.step(walker.getNext(), heading);
        if (heading != Direction.NONE && maze.canEnter(ahead, false))
        {
            place(round, hunter(round, 0), ahead);
            round.getCast().getHunters().get(hunter(round, 0)).restart(HunterMode.ACTIVE);
            steps(round, STEP);
            assertEquals(heading.opposite(), walker.getDirection());
        }
    }

    /**
     * A random maze is chosen by the settings.
     */
    @Test
    void testRandomMaze()
    {
        final Settings settings = new Settings();
        settings.cycleMaze(-1);
        final Round round = play(settings);

        assertEquals(MazeLayouts.RANDOM, round.getMaze().getName());
        assertEquals(Difficulty.NORMAL, round.getDifficulty());
    }
}
