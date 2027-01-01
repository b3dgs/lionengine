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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;
import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Foot;

/**
 * Tests that each object of the maps is told from what touches it, and kept once.
 */
final class GroundObjectsTest
{
    /** The low grass. */
    private static final int GRASS = GroundWorld.GENTLE_UP;
    /** The foot of an object. */
    private static final int FOOT = GroundWorld.FLOWER_FOOT;
    /** What is over it. */
    private static final int STEM = GroundWorld.FLOWER;
    /** The foot of another one. */
    private static final int BUSH = GroundWorld.BUSH;
    /** An empty place. */
    private static final int NONE = GroundWorld.NONE;

    /** The data folder. */
    @TempDir
    private Path folder;
    /** Splits and compares the things. */
    private GroundParting parting;

    /**
     * Create the test.
     */
    GroundObjectsTest()
    {
        super();
    }

    /**
     * Learn the tiles.
     * 
     * @throws IOException If a file cannot be written.
     */
    @BeforeEach
    void learn() throws IOException
    {
        GroundWorld.write(folder);
        parting = new GroundParting(GroundWorld.learn(new GroundLibrary(),
                                                      GroundWorld.open(folder, GroundWorld.LEVEL),
                                                      GroundWorld.GROUNDS)
                                               .pairs());
    }

    /**
     * Create a thing on a floor.
     * 
     * @param rows Its rows, from the one over the floor.
     * @return The thing.
     */
    private static GroundThing create(int[]... rows)
    {
        final List<Cell> cells = new ArrayList<>();
        for (int y = 0; y < rows.length; y++)
        {
            for (int x = 0; x < rows[y].length; x++)
            {
                if (rows[y][x] != NONE)
                {
                    cells.add(new Cell(x, y + 1, rows[y][x], 0));
                }
            }
        }
        return new GroundThing(cells,
                               IntStream.range(0, rows[0].length)
                                        .filter(x -> rows[0][x] != NONE)
                                        .mapToObj(x -> new Foot(x, 0, 2, 2))
                                        .toList());
    }

    /**
     * Get the objects of things.
     * 
     * @param things The things.
     * @return The objects.
     */
    private static List<GroundThing> getObjects(GroundThing... things)
    {
        final GroundObjects objects = new GroundObjects();
        objects.learn(List.of(things).stream().map(one -> new GroundThings.Placed(one, 5, 5, List.of())).toList());
        return objects.getObjects();
    }

    /**
     * Create a stem.
     * 
     * @param high Its rows.
     * @return The thing.
     */
    private static GroundThing createStem(int high)
    {
        return create(Collections.nCopies(high, new int[]
        {
            STEM
        }).toArray(int[][]::new));
    }

    /**
     * Test that objects joined by the grass between them are each found alone, with what is only beside them.
     */
    @Test
    void testGrass()
    {
        final GroundThing strip = create(new int[]
        {
            GRASS, GRASS, FOOT, GRASS, GRASS, BUSH, BUSH + 1, GRASS
        }, new int[]
        {
            NONE, NONE, STEM, NONE, NONE, STEM, NONE, NONE
        });

        assertEquals(List.of(create(new int[]
        {
            FOOT
        }, new int[]
        {
            STEM
        }), create(new int[]
        {
            BUSH, BUSH + 1
        }, new int[]
        {
            STEM, NONE
        })), getObjects(strip).stream().sorted((one, other) -> one.cells().size() - other.cells().size()).toList());
    }

    /**
     * Test that an object that touches a ground elsewhere than under it is left out, and low grass alone is kept.
     */
    @Test
    void testTouching()
    {
        final GroundThing stem = create(new int[]
        {
            FOOT
        }, new int[]
        {
            STEM
        });
        final GroundObjects objects = new GroundObjects();
        objects.learn(List.of(new GroundThings.Placed(stem, 5, 5, List.of(stem.cells().getLast()))));

        assertTrue(objects.getObjects().isEmpty());
        final GroundThing grass = create(new int[]
        {
            GRASS, GRASS
        });
        assertEquals(List.of(grass), getObjects(grass));
    }

    /**
     * Test that the same tree a row higher is the same one, but not a small thing nor another one.
     */
    @Test
    void testAlike()
    {
        assertTrue(parting.isAlike(createStem(7), createStem(8)));
        assertFalse(parting.isAlike(createStem(2), createStem(3)));
        assertFalse(parting.isAlike(createStem(2), create(new int[]
        {
            BUSH
        }, new int[]
        {
            BUSH
        })));
    }

    /**
     * Test that a thing made of two others side by side is left out, whatever joins them, and that one of its own stays.
     */
    @Test
    void testMade()
    {
        final GroundThing stem = create(new int[]
        {
            FOOT
        }, new int[]
        {
            STEM
        });
        final GroundThing bush = create(new int[]
        {
            FOOT
        }, new int[]
        {
            BUSH
        });
        final GroundThing both = create(new int[]
        {
            GRASS, FOOT
        }, new int[]
        {
            STEM, BUSH
        });

        assertTrue(parting.split(both, List.of(stem, bush)).isEmpty());
        assertEquals(List.of(both), parting.split(both, List.of(stem)));
        assertEquals(List.of(stem), parting.split(stem, List.of(create(new int[]
        {
            FOOT
        }))), "The foot of an object is not taken from it");
    }
}
