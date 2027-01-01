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
package com.b3dgs.lionengine.editor.swing.ground;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests the joins of the columns of a skyline, and how its parts come back.
 */
final class SkylineTest
{
    /** The inside of a cloud. */
    private static final int BODY = 1;
    /** Its top. */
    private static final int FLAT = 3;
    /** A side that goes down, never beside the inside of a cloud. */
    private static final int DOWN = 4;
    /** The columns of a map that are not the same. */
    private static final int PARTS = 8;
    /** The rows of a column. */
    private static final int ROWS = GroundWorld.HEIGHT;

    /** The data folder. */
    @TempDir
    private Path folder;
    /** What the map of the clouds teaches. */
    private GroundSet set;

    /**
     * Create the test.
     */
    SkylineTest()
    {
        super();
    }

    /**
     * Learn the clouds.
     * 
     * @throws IOException If a file cannot be written.
     */
    @BeforeEach
    void learn() throws IOException
    {
        GroundWorld.write(folder);
        set = GroundWorld.learn(new GroundLibrary(),
                                GroundWorld.open(folder, GroundWorld.SKY),
                                GroundWorld.CLOUDS);
    }

    /**
     * Create a column.
     * 
     * @param values Its values, from the bottom; the sky is over them.
     * @return The column.
     */
    private SkylineColumn create(int... values)
    {
        return SkylineColumn.of(set.pairs(), Arrays.copyOf(values, ROWS), new int[ROWS]);
    }

    /**
     * Test that the same picture drawn lower is known again, unless too little of it shows.
     */
    @Test
    void testLook()
    {
        final SkylineColumn high = create(BODY, BODY, FLAT);

        assertTrue(create(BODY, FLAT).isLower(high));
        assertFalse(high.isLower(create(BODY, FLAT)));
        assertFalse(create(FLAT).isLower(high));
        assertFalse(create(FLAT, FLAT).isLower(high));
        for (int i = 0; i < set.skyline().getColumns().size(); i++)
        {
            final int look = set.skyline().getLook(i);
            assertEquals(look, set.skyline().getLook(look));
            assertEquals(look != i, set.skyline().getJoints(i).isEmpty(), "Column " + i);
        }
    }

    /**
     * Test that two columns join at the heights where what shows of them does.
     */
    @Test
    void testLimit()
    {
        final SkylineColumn high = create(BODY, BODY, FLAT);
        final SkylineColumn low = create(BODY, FLAT);

        assertEquals(SkylineJoint.FREE, SkylineJoint.getLimit(set.pairs(), high, low, -1));
        assertEquals(-3, SkylineJoint.getLimit(set.pairs(), high, low, 0), "Only once both are out of the map");
        assertEquals(-1, SkylineJoint.getLimit(set.pairs(), create(DOWN, BODY, FLAT), high, 0), "One row hidden");
    }

    /**
     * Test that a long line shows all that the maps have before the same part comes again.
     */
    @Test
    void testAgain()
    {
        final GroundMap map = new GroundMap(GroundWorld.WIDTH, ROWS, 0);
        for (int x = 0; x < GroundWorld.WIDTH; x++)
        {
            final int part = x % PARTS;
            map.set(x, 1, 1 + part % 2 * 2 + part / 2 % 2, 0);
            map.set(x, 2, 1 + part % 2 * 2 + part / 4, 0);
            map.set(x, 3, 1 + part % 2 * 2, 0);
        }
        final GroundPairs pairs = new GroundPairs(set.pairs().getTiles(),
                                                  List.of(map, new GroundMap(GroundWorld.WIDTH, ROWS, 0)));
        final Skyline skyline = Skyline.learn(pairs, List.of(map));
        final int[] tops = new int[PARTS * 4];
        Arrays.fill(tops, 4);

        for (int seed = 0; seed < 8; seed++)
        {
            final SkylineBrush brush = new SkylineBrush(pairs, skyline, new GroundMap(tops.length, ROWS, 0));
            final GroundMap drawn = brush.draw(0, tops, seed);
            final long shown = IntStream.range(0, tops.length)
                                        .map(x -> drawn.get(x, 1) * ROWS + drawn.get(x, 2))
                                        .distinct()
                                        .count();
            assertTrue(shown >= PARTS * 3 / 4, "Parts shown " + shown + " with seed " + seed);
        }
    }
}
