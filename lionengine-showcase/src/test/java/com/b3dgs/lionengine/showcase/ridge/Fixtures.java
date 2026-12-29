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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The data of the game loaded headless, as the assets load it, and the matches of the tests of the rules.
 */
public final class Fixtures implements AutoCloseable
{
    /** A step of the rules, in seconds. */
    public static final double STEP = 1.0 / 60.0;
    /** Height of a flat ground, in meters. */
    static final double FLAT = 5.0;
    /** A seed whose first crew plays first. */
    private static final long FLAT_SEED = 11L;
    /** Rows of rock under a flat ground. */
    static final int FLAT_ROCK = 4;
    /** Horizontal places of the carts on a flat ground, in meters. */
    private static final double[] PLACES =
    {
        2.0, 8.0, 14.0, 20.0, 26.0, 32.0
    };

    /** The resources of the game. */
    private final Resources resources = PackagedResources.create(RidgeData.class);
    /** The sheets. */
    private final SheetGroup group = new SheetGroup(new ImageCache(resources, new RecordingBackend().getTextureStore()));
    /** The data. */
    private final RidgeData data = new RidgeData(resources, group);
    /** The command given at each step. */
    private final Command command = new Command();

    /**
     * Loads the data.
     */
    public Fixtures()
    {
        super();
    }

    /**
     * Returns the data.
     *
     * @return The data.
     */
    public RidgeData getData()
    {
        return data;
    }

    /**
     * Returns the command given at each step.
     *
     * @return The command, asking nothing at first.
     */
    public Command getCommand()
    {
        return command;
    }

    /**
     * Starts a match between two persons, both played by the command.
     *
     * @param seed The seed.
     * @param landscape The landscape.
     * @return The match.
     */
    public Match start(long seed, Landscape landscape)
    {
        return start(seed, landscape, Seat.PLAYER, Seat.PLAYER, Skill.NORMAL, Skill.NORMAL);
    }

    /**
     * Starts a match.
     *
     * @param seed The seed.
     * @param landscape The landscape.
     * @param first Who plays the first crew.
     * @param second Who plays the second crew.
     * @param skills The skill of the computer of each crew.
     * @return The match.
     */
    Match start(long seed, Landscape landscape, Seat first, Seat second, Skill... skills)
    {
        final Match match = new Match(data);
        match.start(seed, landscape, new Seats(new Seat[]
        {
            first, second
        }, skills));
        return match;
    }

    /**
     * Starts a match on a flat ground of soil of {@link #FLAT} meters, the carts 6 m apart from 2 m, without wind, and
     * plays it until its first cart aims.
     *
     * @return The match.
     */
    Match startFlat()
    {
        return startFlat(Seat.PLAYER, Skill.NORMAL);
    }

    /**
     * Starts a match on the ground of {@link #startFlat()}, the second crew played by the command.
     *
     * @param first Who plays the first crew.
     * @param skill The skill of the computer.
     * @return The match, its first cart about to aim.
     */
    Match startFlat(Seat first, Skill skill)
    {
        final Match match = start(FLAT_SEED, Landscape.FIELDS, first, Seat.PLAYER, skill, skill);
        level(match, 0, Tuning.COLUMNS, FLAT);
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            match.getCart(i).put(PLACES[i], FLAT);
        }
        play(match, Phase.AIM);
        setWind(match, 0);
        return match;
    }

    /**
     * Levels a part of the ground of a match.
     *
     * @param match The match.
     * @param first The first column.
     * @param last The last column, excluded.
     * @param height The height of the soil, in meters.
     */
    static void level(Match match, int first, int last, double height)
    {
        final TileMap map = match.getMap();
        final int rows = (int) Math.round(height / Tuning.TILE);
        for (int column = first; column < last; column++)
        {
            for (int row = 0; row < Tuning.ROWS; row++)
            {
                if (row >= rows)
                {
                    map.clear(column, row);
                }
                else
                {
                    map.set(column, row, row < FLAT_ROCK ? Ground.ROCK : Ground.SOIL);
                }
            }
        }
        map.autoTile();
    }

    /**
     * Sets the wind of a match.
     *
     * @param match The match.
     * @param level The level.
     */
    public static void setWind(Match match, int level)
    {
        match.getField().getSite().wind().setLevel(level);
    }

    /**
     * Returns the ground of a match.
     *
     * @param match The match.
     * @return The ground.
     */
    static Ground ground(Match match)
    {
        return match.getField().getSite().ground();
    }

    /**
     * Plays one step with the command.
     *
     * @param match The match.
     */
    public void step(Match match)
    {
        match.update(STEP, command);
    }

    /**
     * Plays steps with the command.
     *
     * @param match The match.
     * @param steps The number of steps.
     */
    public void play(Match match, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            step(match);
        }
    }

    /**
     * Plays a match with the command until a phase, 60 s at most.
     *
     * @param match The match.
     * @param phase The phase.
     */
    public void play(Match match, Phase phase)
    {
        int steps = 0;
        while (match.getPhase() != phase && steps < 3600)
        {
            step(match);
            steps++;
        }
        if (match.getPhase() != phase)
        {
            throw new IllegalStateException("Phase not reached: " + phase + ", still " + match.getPhase());
        }
    }

    /**
     * Shoots with the cart that plays, in one step.
     *
     * @param match The match, aiming.
     * @param crop The crop.
     * @param angle The angle, in degrees.
     * @param power The power.
     */
    public void shoot(Match match, Crop crop, double angle, double power)
    {
        command.setCrop(crop);
        command.shoot(angle, power);
        step(match);
        command.clear();
    }

    /**
     * Plays a match step by step until an event.
     *
     * @param match The match.
     * @param kind The kind of the event.
     * @return The index of the event in the step just played, {@code -1} if it did not happen in 30 s.
     */
    public int await(Match match, EventKind kind)
    {
        int found = find(match, kind);
        for (int i = 0; i < 1800 && found < 0; i++)
        {
            step(match);
            found = find(match, kind);
        }
        return found;
    }

    /**
     * Tells an event as the only one of the step, for the tests of what shows or sounds it.
     *
     * @param match The match.
     * @param kind The kind.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @param value The value.
     * @param crop The crop, {@code null} for none.
     * @param cart The cart, {@link Events#NO_CART} for none.
     */
    public static void tell(Match match, EventKind kind, double x, double y, double value, Crop crop, int cart)
    {
        match.getEvents().clear();
        match.getEvents().add(kind, x, y, value, crop, cart);
    }

    /**
     * Finds an event of the last step.
     *
     * @param match The match.
     * @param kind The kind.
     * @return The index of the first one, {@code -1} for none.
     */
    public static int find(Match match, EventKind kind)
    {
        final Events events = match.getEvents();
        int found = -1;
        for (int i = events.getCount() - 1; i >= 0; i--)
        {
            if (events.getKind(i) == kind)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Counts the events of a kind of the last step.
     *
     * @param match The match.
     * @param kind The kind.
     * @return The count.
     */
    static int count(Match match, EventKind kind)
    {
        int count = 0;
        for (int i = 0; i < match.getEvents().getCount(); i++)
        {
            count += match.getEvents().getKind(i) == kind ? 1 : 0;
        }
        return count;
    }

    /**
     * Counts the cells of ground of a match.
     *
     * @param match The match.
     * @return The count.
     */
    static int countCells(Match match)
    {
        int count = 0;
        for (int row = 0; row < Tuning.ROWS; row++)
        {
            for (int column = 0; column < Tuning.COLUMNS; column++)
            {
                count += match.getMap().isEmpty(column, row) ? 0 : 1;
            }
        }
        return count;
    }

    /**
     * Returns a number made of the ground of a match.
     *
     * @param match The match.
     * @return The hash of the cells.
     */
    static long hashCells(Match match)
    {
        long hash = 17L;
        for (int row = 0; row < Tuning.ROWS; row++)
        {
            for (int column = 0; column < Tuning.COLUMNS; column++)
            {
                hash = hash * 31L + match.getMap().get(column, row);
            }
        }
        return hash;
    }

    /**
     * Returns a number made of what moves in a match: the phase, the clock, the water, the carts and what flies.
     *
     * @param match The match.
     * @return The hash of their bits.
     */
    static long hash(Match match)
    {
        long hash = match.getPhase().ordinal() * 31L + match.getTurn();
        hash = hash * 31L + match.getWind();
        hash = hash * 31L + Double.doubleToLongBits(match.getClock());
        hash = hash * 31L + Double.doubleToLongBits(match.getWater());
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            hash = hash * 31L + cart.getHealth();
            hash = hash * 31L + Double.doubleToLongBits(cart.getX());
            hash = hash * 31L + Double.doubleToLongBits(cart.getY());
        }
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            hash = hash * 31L + Double.doubleToLongBits(match.getFlying(i).getX());
            hash = hash * 31L + Double.doubleToLongBits(match.getFlying(i).getY());
        }
        return hash;
    }

    @Override
    public void close()
    {
        data.close();
        group.release();
    }
}
