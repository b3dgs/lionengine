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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A skirmish of the balance test (real-time-strategy.md, "Sides, units and buildings"; ADR-0286): two armies of equal
 * value in gold and wood, placed in two blocks of rows of 4 units in an open field of grass, close combat in front,
 * each block 8 to 11 m from the middle and shifted up to 3 m across, each position shaken up to 0.45 m, all by the
 * seed; each army is sent to the other's front by an attack-move; the army left standing wins. The west block is the
 * goblins' for an even seed and the skeletons' for an odd one, so that no faction keeps a side of the field.
 */
final class Skirmish implements AutoCloseable
{
    /** Steps of the longest skirmish: three minutes. */
    static final int MOST = 60 * 180;
    /** The middle of the field. */
    private static final double MIDDLE = Level.SIZE / 2.0;
    /** Least distance from the middle to the front of a block, in meters. */
    private static final double FRONT = 8.0;
    /** Largest further distance from the middle to the front of a block, in meters. */
    private static final double FARTHER = 3.0;
    /** Largest shift of a block across the field, in meters. */
    private static final double SHIFT = 3.0;
    /** Units in a row of a block. */
    private static final int ROW = 4;
    /** Space between two units of a block, in meters. */
    private static final double SPACE = 1.0;
    /** Largest shake of a position, in meters. */
    private static final double SHAKE = 0.45;

    /** The fixtures. */
    private final Fixtures fixtures = new Fixtures();
    /** The open field. */
    private final Level field;

    /**
     * Creates the open field: grass everywhere, the town halls in two corners, no mine.
     */
    Skirmish()
    {
        final List<TileMap> maps = new ArrayList<>();
        for (int layer = 0; layer < Level.NAMES.size(); layer++)
        {
            final TileMap model = fixtures.getMaps().getCrossing().getMap(layer);
            final TileMap map = new TileMap(fixtures.getGroup(), model.getTileset().getId(), Level.SIZE, Level.SIZE);
            if (layer == Level.GROUND_LAYER)
            {
                for (int cell = 0; cell < Level.SIZE * Level.SIZE; cell++)
                {
                    map.set(cell % Level.SIZE, cell / Level.SIZE, Level.GRASS);
                }
            }
            maps.add(map);
        }
        field = new Level(maps, new int[]
        {
            2, 2, Level.SIZE - 5, Level.SIZE - 5
        }, List.of());
    }

    /**
     * Opens a match on the open field: the town halls at {@code (2, 2)} and {@code (59, 59)} with their workers, no
     * mine.
     *
     * @param fog The fog.
     * @return The match, to close.
     */
    Match open(Fog fog)
    {
        return new Match(field, Faction.GOBLINS, Faction.SKELETONS, 1L, fog);
    }

    /**
     * Returns the open field.
     *
     * @return The field.
     */
    Level getField()
    {
        return field;
    }

    /**
     * Returns the fixtures of the field.
     *
     * @return The fixtures.
     */
    Fixtures getFixtures()
    {
        return fixtures;
    }

    /**
     * Plays a skirmish.
     *
     * @param goblins The army of the goblins: kinds and counts, close combat first.
     * @param skeletons The army of the skeletons.
     * @param seed The seed.
     * @return The side that won ({@code 1} the goblins, {@code 2} the skeletons), {@code 0} when both stand after
     *         {@link #MOST} steps.
     */
    int play(Kind[] goblins, Kind[] skeletons, long seed)
    {
        final Match match = new Match(field, Faction.GOBLINS, Faction.SKELETONS, seed);
        try
        {
            final RandomSource random = new RandomSource(seed);
            final boolean west = seed % 2 == 0;
            final double[] blocks = new double[Side.COUNT * 2];
            final long[] first = place(match, goblins, 1, west, random, blocks);
            final long[] second = place(match, skeletons, 2, !west, random, blocks);
            match.update(Fixtures.STEP);
            match.give(new Order(OrderType.ATTACK_MOVE, 1, first, blocks[2], blocks[3]));
            match.give(new Order(OrderType.ATTACK_MOVE, 2, second, blocks[0], blocks[1]));
            int winner = 0;
            for (int step = 0; step < MOST && winner == 0; step++)
            {
                match.update(Fixtures.STEP);
                winner = winner(match);
            }
            return winner;
        }
        finally
        {
            match.close();
        }
    }

    /**
     * Places an army in its block, close combat in front.
     *
     * @param match The match.
     * @param army The kinds of the units.
     * @param side Its side.
     * @param west Whether it stands west of the middle.
     * @param random The random source of the shakes.
     * @param blocks The front middle of each block, written: {@code x, y} by side.
     * @return The ids of its units.
     */
    private static long[] place(Match match, Kind[] army, int side, boolean west, RandomSource random, double[] blocks)
    {
        final long[] ids = new long[army.length];
        final double rows = Math.ceil(army.length / (double) ROW);
        final double front = FRONT + random.nextDouble() * FARTHER;
        final double middle = MIDDLE + (random.nextDouble() * 2.0 - 1.0) * SHIFT;
        blocks[(side - 1) * 2] = west ? MIDDLE - front : MIDDLE + front;
        blocks[(side - 1) * 2 + 1] = middle;
        for (int i = 0; i < army.length; i++)
        {
            final double depth = front + (i % ROW) * SPACE + shake(random);
            final double across = (i / ROW - (rows - 1) / 2.0) * SPACE + shake(random);
            final double x = west ? MIDDLE - depth : MIDDLE + depth;
            ids[i] = match.addUnit(army[i], side, x, middle + across);
        }
        return ids;
    }

    /**
     * Returns a shake of a position.
     *
     * @param random The random source.
     * @return The shake, from {@code -SHAKE} to {@code SHAKE}, in meters.
     */
    private static double shake(RandomSource random)
    {
        return (random.nextDouble() * 2.0 - 1.0) * SHAKE;
    }

    /**
     * Returns the side whose soldiers all died, if one.
     *
     * @param match The match.
     * @return The side left standing, {@code -1} when neither, {@code 0} while both fight.
     */
    private static int winner(Match match)
    {
        final int[] alive = new int[Side.COUNT];
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = board.getUnit(units.getId(i));
            if (!unit.getKind().isWorker() && !unit.isDead())
            {
                alive[unit.getSide() - 1]++;
            }
        }
        final int winner;
        if (alive[0] > 0 && alive[1] > 0)
        {
            winner = 0;
        }
        else
        {
            winner = alive[0] > 0 ? 1 : 2;
        }
        return alive[0] == 0 && alive[1] == 0 ? -1 : winner;
    }

    /**
     * Returns an army of a value: as many units of each kind as the value of its part pays, the nearest whole number.
     *
     * @param melee The close combat kind.
     * @param meleeValue The gold and wood of the close combat part.
     * @param distant The distant kind.
     * @param distantValue The gold and wood of the distant part.
     * @return The kinds of the units, close combat first.
     */
    static Kind[] army(Kind melee, int meleeValue, Kind distant, int distantValue)
    {
        final int close = (int) Math.round(meleeValue / (double) (melee.getGold() + melee.getWood()));
        final int far = (int) Math.round(distantValue / (double) (distant.getGold() + distant.getWood()));
        final Kind[] army = new Kind[close + far];
        for (int i = 0; i < army.length; i++)
        {
            army[i] = i < close ? melee : distant;
        }
        return army;
    }

    @Override
    public void close()
    {
        fixtures.close();
    }
}
