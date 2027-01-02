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
package com.b3dgs.lionengine.showcase.demos.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoFixture;

/**
 * Tests the demos of the movements.
 */
final class MovementsTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-9;

    /** The demo played. */
    private final DemoFixture fixture = new DemoFixture();

    /**
     * Creates the test.
     */
    MovementsTest()
    {
        super();
    }

    /**
     * Releases the demo.
     */
    @AfterEach
    void close()
    {
        fixture.close();
    }

    /**
     * Jumps and tells how high the runner goes.
     *
     * @param course The course.
     * @return The height reached over the start, in meters.
     */
    private double jump(Course course)
    {
        final double start = course.getRunner().getY();
        double top = start;
        fixture.press(Key.SPACE);
        for (int i = 0; i < 40; i++)
        {
            fixture.step();
            top = Math.max(top, course.getRunner().getY());
        }
        fixture.release(Key.SPACE);
        return top - start;
    }

    /**
     * Test the platforms: the runner lands, runs up the slope, jumps higher on the moon and pushes the crates.
     */
    @Test
    void testPlatforms()
    {
        final PlatformsDemo demo = fixture.open(PlatformsDemo::new);
        final Course course = demo.getCourse();
        fixture.press(Key.RIGHT);
        fixture.step();
        fixture.release(Key.RIGHT);
        fixture.play(1.0);
        final double floor = course.getRunner().getY();

        assertTrue(course.isGrounded());

        final double earth = jump(course);
        fixture.play(1.0);

        assertTrue(earth > 1.0 && course.isGrounded(), "Jump of " + earth);

        fixture.tap(DemoControls.SECOND);

        assertTrue(course.isMoon());
        assertTrue(jump(course) > earth + 0.5);

        fixture.tap(DemoControls.SECOND);
        fixture.press(Key.RIGHT);
        final double crate = course.getCrate(0).getX();
        double top = 0.0;
        for (int i = 0; i < 300; i++)
        {
            fixture.step();
            top = Math.max(top, course.getRunner().getY());
        }

        assertTrue(top > floor + 0.9, "Slope up to " + top);
        assertTrue(course.getCrate(0).getX() > crate + 0.5);
    }

    /**
     * Test the lift and the plank: they go between their ends for ever.
     */
    @Test
    void testLifts()
    {
        final Course course = fixture.open(PlatformsDemo::new).getCourse();
        double low = Double.MAX_VALUE;
        double high = 0.0;
        for (int i = 0; i < 1_200; i++)
        {
            fixture.step();
            low = Math.min(low, course.getLift().getY());
            high = Math.max(high, course.getLift().getY());

            assertTrue(course.getPlank().getX() > 8.9 && course.getPlank().getX() < 13.6);
        }

        assertEquals(1.2, low, 0.05);
        assertEquals(4.85, high, 0.05);
    }

    /**
     * Test the bodies: dropped, they pile up and fall asleep, and a blast wakes them.
     */
    @Test
    void testBodies()
    {
        final Pile pile = new Pile();
        for (int i = 0; i < 20; i++)
        {
            pile.drop(4.0 + i % 5 * 2.5);
            for (int step = 0; step < 15; step++)
            {
                pile.update(DemoFixture.STEP);
            }
        }

        assertEquals(20, pile.getCount());

        for (int i = 0; i < 1_200; i++)
        {
            pile.update(DemoFixture.STEP);
        }
        final int asleep = pile.getSleeping();

        assertTrue(asleep > 10, "Asleep " + asleep);

        pile.blast(9.0, 1.0);
        pile.update(DemoFixture.STEP);

        assertTrue(pile.getSleeping() < asleep);
    }

    /**
     * Test the ropes: the bridge holds its two halves until it is cut, and is whole again with the other action.
     */
    @Test
    void testRopes()
    {
        final RopesDemo demo = fixture.open(RopesDemo::new);
        fixture.play(2.0);
        final int joints = demo.getWorkshop().getJoints();
        final double gap = demo.getWorkshop().getGap();

        assertTrue(gap < 0.7, "Gap " + gap);

        fixture.tap(DemoControls.SECOND);
        final Workshop cut = demo.getWorkshop();
        fixture.play(2.0);

        assertTrue(cut.isCut());
        assertEquals(joints - 1, cut.getJoints());
        assertTrue(cut.getGap() > 1.0, "Gap " + cut.getGap());

        fixture.tap(DemoControls.SECOND);

        assertFalse(demo.getWorkshop().isCut());
        assertEquals(joints, demo.getWorkshop().getJoints());
    }

    /**
     * Test the ways: the walkers come near the goal, around the walls, and never into one.
     */
    @Test
    void testPaths()
    {
        final Maze maze = new Maze();
        final Herd herd = new Herd(maze);
        final double before = measure(maze, herd);
        for (int i = 0; i < 900; i++)
        {
            herd.update(DemoFixture.STEP);
        }

        assertTrue(measure(maze, herd) < before / 2.0, before + " then " + measure(maze, herd));

        int walled = 0;
        for (int i = 0; i < Herd.COUNT; i++)
        {
            final int x = (int) herd.getPlace(i).getX();
            final int y = (int) herd.getPlace(i).getY();
            walled += maze.isPassable(x, y) ? 0 : 1;
        }

        assertTrue(walled < 3, "In a wall: " + walled);
    }

    /**
     * Returns how far the walkers are from the goal.
     *
     * @param maze The walls.
     * @param herd The walkers.
     * @return The mean distance, in cells.
     */
    private static double measure(Maze maze, Herd herd)
    {
        double sum = 0.0;
        for (int i = 0; i < Herd.COUNT; i++)
        {
            sum += Math.hypot(herd.getPlace(i).getX() - maze.getGoal() % Maze.WIDTH,
                              herd.getPlace(i).getY() - maze.getGoal() / Maze.WIDTH);
        }
        return sum / Herd.COUNT;
    }

    /**
     * Test the walls: a goal in a wall is refused, and one computation answers for each goal.
     */
    @Test
    void testMaze()
    {
        final Maze maze = new Maze();
        int walls = 0;
        for (int cell = 0; cell < Maze.WIDTH * Maze.HEIGHT; cell++)
        {
            final int x = cell % Maze.WIDTH;
            final int y = cell / Maze.WIDTH;
            if (!maze.isPassable(x, y))
            {
                walls++;

                assertFalse(maze.setGoal(x, y));
            }
        }

        assertTrue(walls > 50);
        assertFalse(maze.isPassable(-1, 0));
        assertFalse(maze.setGoal(maze.getGoal() % Maze.WIDTH, maze.getGoal() / Maze.WIDTH));
    }

    /**
     * Test the school: the fish keep their speed, stay out of the rocks, and flee a danger.
     */
    @Test
    void testSchool()
    {
        final School school = new School();
        school.getSwim().setHand(20.0, 5.0);
        for (int i = 0; i < 600; i++)
        {
            school.update(DemoFixture.STEP);
        }
        final double near = away(school);
        int inside = 0;
        for (int i = 0; i < School.COUNT; i++)
        {
            for (int rock = 0; rock < School.getRocks(); rock++)
            {
                final double x = school.getPlace(i).getX() - School.getRockX(rock);
                final double y = school.getPlace(i).getY() - School.getRockY(rock);
                inside += Math.hypot(x, y) < School.ROCK * 0.8 ? 1 : 0;
            }
        }

        assertTrue(inside < School.COUNT / 20, "In a rock: " + inside);

        school.getSwim().changeHand();

        assertTrue(school.getSwim().isFeared());

        for (int i = 0; i < 300; i++)
        {
            school.update(DemoFixture.STEP);
        }

        assertTrue(away(school) > near, near + " then " + away(school));
    }

    /**
     * Returns how far the fish are from the food.
     *
     * @param school The fish.
     * @return The mean distance, in meters.
     */
    private static double away(School school)
    {
        double sum = 0.0;
        for (int i = 0; i < School.COUNT; i++)
        {
            sum += Math.hypot(school.getPlace(i).getX() - 20.0, school.getPlace(i).getY() - 5.0);
        }
        return sum / School.COUNT;
    }

    /**
     * Test the sight: no ray goes through a wall, and a lamp sees less than an eye all around.
     */
    @Test
    void testSight()
    {
        final Gallery gallery = new Gallery();
        gallery.update(DemoFixture.STEP, 13.0, 7.0, 0.0, false);

        assertEquals(Gallery.RAY_COUNT + 1, gallery.getRays());

        for (int ray = 0; ray < gallery.getRays(); ray++)
        {
            final double x = gallery.getEndX(ray);
            final double y = gallery.getEndY(ray);

            assertTrue(x > -0.01 && x < Gallery.WIDTH + 0.01 && y > -0.01 && y < Gallery.HEIGHT + 0.01);

            for (int part = 1; part < 20; part++)
            {
                final double px = 13.0 + (x - 13.0) * part / 20.0;
                final double py = 7.0 + (y - 7.0) * part / 20.0;
                for (final double[] box : Gallery.BOXES)
                {
                    assertFalse(Math.abs(px - box[0]) < box[2] / 2.0 - 0.01
                                && Math.abs(py - box[1]) < box[3] / 2.0 - 0.01,
                                "Ray " + ray);
                }
            }
        }

        final int around = gallery.getSeen();
        gallery.update(DemoFixture.STEP, 13.0, 7.0, 0.0, true);

        assertTrue(gallery.getSeen() <= around);
        assertEquals(61, gallery.getRays());
        assertEquals(13.0, gallery.getEyeX(), DELTA);
        assertFalse(Gallery.isFree(5.0, 10.0));
        assertTrue(Gallery.isFree(13.0, 7.0));
    }
}
