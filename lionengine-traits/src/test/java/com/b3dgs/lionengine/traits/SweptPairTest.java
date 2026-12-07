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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.RayHit;

/**
 * Tests of the pairs of the swept objects of {@link CollisionSystem}: a shot crossing a target in one step reported
 * (enter, then exit) for each pair of shapes, objects moving together, shapes apart at the end after overlapping at the
 * start, layers and masks, the ray cast against the end shapes only, and a random scene against a sampled reference
 * (REQ-STD-005, REQ-STD-014, REQ-STD-015, ADR-0082, ADR-0210).
 */
final class SweptPairTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The speed of a shot, in meters per second: 10 m per step. */
    private static final double SHOT_SPEED = 600.0;
    /** Samples of the reference along a step. */
    private static final int SAMPLES = 20_000;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The collision system. */
    private final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
    /** The events. */
    private final RecordingCollisionListener events = new RecordingCollisionListener();

    /**
     * Creates the test: capture, movement and collision.
     */
    SweptPairTest()
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(collision, CollisionSystem.SLOT);
        collision.addListener(events);
    }

    /**
     * Creates an object.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param size The size of the box or the diameter of the circle, in meters.
     * @param circle {@code true} for a circle.
     * @param swept {@code true} for a swept object.
     * @return The object.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private long add(double x, double y, double velocityX, double size, boolean circle, boolean swept)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setVelocity(velocityX, 0.0);
        final Collidable collidable = collidables.add(id);
        if (circle)
        {
            collidable.setRadius(size / 2.0);
        }
        else
        {
            collidable.setSize(size, size);
        }
        collidable.setSwept(swept);
        world.flush();
        return id;
    }

    /**
     * A swept shot at 10 m per step crossing a target in one step reports an enter at that step and an exit at the next
     * one, for each pair of shapes; a shot that is not swept reports nothing.
     *
     * @param shotCircle {@code true} for a round shot.
     * @param targetCircle {@code true} for a round target.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, false", "false, true", "true, false", "true, true"
    })
    void testShotCrossesTarget(boolean shotCircle, boolean targetCircle)
    {
        final long shot = add(0.0, 0.0, SHOT_SPEED, 0.2, shotCircle, true);
        final long target = add(15.0, 0.0, 0.0, 0.5, targetCircle, false);
        final long plain = add(0.0, 5.0, SHOT_SPEED, 0.2, shotCircle, false);
        final long other = add(15.0, 5.0, 0.0, 0.5, targetCircle, false);

        world.update(STEP);
        assertEquals(List.of(), events.take());

        world.update(STEP);
        assertEquals(List.of("enter " + shot + " " + target), events.take());
        assertEquals(1, collision.getPairCount());

        world.update(STEP);
        assertEquals(List.of("exit " + shot + " " + target), events.take());

        world.update(STEP);
        assertEquals(List.of(), events.take());
        assertTrue(plain > shot && other > target);
    }

    /**
     * A shot passing beside a target, by its corner or tangent to it, or sliding along it, is not a pair.
     *
     * @param shotCircle {@code true} for a round shot.
     * @param targetCircle {@code true} for a round target.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, false", "false, true", "true, false", "true, true"
    })
    void testShotGrazesTarget(boolean shotCircle, boolean targetCircle)
    {
        add(0.0, 0.375, SHOT_SPEED, 0.25, shotCircle, true);
        add(15.0, 0.0, 0.0, 0.5, targetCircle, false);

        for (int i = 0; i < 4; i++)
        {
            world.update(STEP);
            assertEquals(List.of(), events.take());
        }
    }

    /**
     * Two swept objects moving together side by side are not a pair, though their path boxes overlap; a swept target
     * running away from a slower swept shot is not met; a swept shot catching up with a moving target meets it.
     */
    @Test
    void testRelativeMotion()
    {
        add(0.0, 0.0, SHOT_SPEED, 0.5, false, true);
        add(1.0, 0.0, SHOT_SPEED, 0.5, true, true);
        add(0.0, 10.0, SHOT_SPEED / 2.0, 0.2, false, true);
        add(5.0, 10.0, SHOT_SPEED, 0.5, false, true);
        final long chaser = add(0.0, 20.0, SHOT_SPEED, 0.2, false, true);
        final long runner = add(5.0, 20.0, SHOT_SPEED / 4.0, 0.5, false, false);

        world.update(STEP);

        assertEquals(List.of("enter " + chaser + " " + runner), events.take());
    }

    /**
     * Shapes overlapping at the previous positions and apart at the end are an exit, as for the objects that are not
     * swept; a mask leaving out the layer of a target is not a pair.
     */
    @Test
    void testOverlapAtStartAndMask()
    {
        final long shot = add(15.0, 0.0, 0.0, 0.2, false, true);
        final long target = add(15.0, 0.0, 0.0, 0.5, true, false);
        final long ghost = add(0.0, 5.0, SHOT_SPEED, 0.2, false, true);
        collidables.get(ghost).setMask(2);
        add(15.0, 5.0, 0.0, 0.5, false, false);

        world.update(STEP);
        assertEquals(List.of("enter " + shot + " " + target), events.take());

        movables.get(shot).setVelocity(SHOT_SPEED, 0.0);
        world.update(STEP);
        assertEquals(List.of("exit " + shot + " " + target), events.take());

        world.update(STEP);
        assertEquals(List.of(), events.take());
    }

    /**
     * The ray cast meets the shape of a swept object at the end of the step, not its path.
     */
    @Test
    void testCastMeetsEndShape()
    {
        final long shot = add(0.0, 0.0, SHOT_SPEED, 0.2, false, true);

        world.update(STEP);

        final RayHit hit = new RayHit();
        assertEquals(CollisionSystem.NO_OBJECT,
                     collision.castRay(5.0, -1.0, 0.0, 2.0, Collidable.ALL_LAYERS, hit));
        assertEquals(shot, collision.castRay(10.0, -1.0, 0.0, 2.0, Collidable.ALL_LAYERS, hit));
    }

    /**
     * On a random scene of fast swept and slow objects, boxes and circles, the pairs of each step are those of a
     * reference sampling each step: the shapes overlapping at the end or, with a swept object, apart at the start and
     * overlapping at a sample of the step.
     */
    @Test
    void testAgainstSampling()
    {
        final RandomSource random = new RandomSource(0x5357_4550L);
        final int count = 60;
        final long[] ids = new long[count];
        for (int i = 0; i < count; i++)
        {
            final boolean swept = i % 2 == 0;
            final double speed = swept ? 300.0 : 30.0;
            ids[i] = add(random.nextDouble() * 20.0,
                         random.nextDouble() * 20.0,
                         (random.nextDouble() * 2.0 - 1.0) * speed,
                         0.2 + random.nextDouble() * 0.8,
                         random.nextInt(2) == 0,
                         swept);
            movables.get(ids[i]).setVelocity(movables.get(ids[i]).getVelocityX(),
                                             (random.nextDouble() * 2.0 - 1.0) * speed);
        }
        int crossed = 0;
        for (int step = 0; step < 20; step++)
        {
            world.update(STEP);
            final List<String> expected = new ArrayList<>();
            for (int a = 0; a < count; a++)
            {
                for (int b = a + 1; b < count; b++)
                {
                    final boolean end = overlaps(ids[a], ids[b], 1.0);
                    final boolean cross = !end && (a % 2 == 0 || b % 2 == 0) && crosses(ids[a], ids[b]);
                    if (end || cross)
                    {
                        expected.add(ids[a] + " " + ids[b]);
                    }
                    crossed += cross ? 1 : 0;
                }
            }
            final List<String> actual = new ArrayList<>();
            for (int i = 0; i < collision.getPairCount(); i++)
            {
                actual.add(collision.getObjectA(i) + " " + collision.getObjectB(i));
            }
            assertEquals(expected, actual, "step " + step);
        }
        assertTrue(crossed > 0, "No crossing");
    }

    /**
     * Tells whether two objects apart at the start of the step overlap at a sample of it.
     *
     * @param a The first object.
     * @param b The second object.
     * @return {@code true} if they cross.
     */
    private boolean crosses(long a, long b)
    {
        boolean crosses = false;
        if (!overlaps(a, b, 0.0))
        {
            for (int i = 1; i < SAMPLES && !crosses; i++)
            {
                crosses = overlaps(a, b, (double) i / SAMPLES);
            }
        }
        return crosses;
    }

    /**
     * Tells whether the shapes of two objects overlap at a fraction of the step, their positions interpolated.
     *
     * @param a The first object.
     * @param b The second object.
     * @param t The fraction of the step, {@code 1} for the end positions.
     * @return {@code true} if the shapes overlap.
     */
    private boolean overlaps(long a, long b, double t)
    {
        final Collidable ca = collidables.get(a);
        final Collidable cb = collidables.get(b);
        final double xa = at(a, t, true);
        final double ya = at(a, t, false);
        final double xb = at(b, t, true);
        final double yb = at(b, t, false);
        final boolean overlaps;
        if (ca.isCircle() && cb.isCircle())
        {
            overlaps = Circle.overlaps(xa, ya, ca.getRadius(), xb, yb, cb.getRadius());
        }
        else if (ca.isCircle() || cb.isCircle())
        {
            final Box box = new Box();
            if (ca.isCircle())
            {
                box.set(xb, yb, cb.getWidth(), cb.getHeight());
                overlaps = Circle.overlaps(xa, ya, ca.getRadius(), box);
            }
            else
            {
                box.set(xa, ya, ca.getWidth(), ca.getHeight());
                overlaps = Circle.overlaps(xb, yb, cb.getRadius(), box);
            }
        }
        else
        {
            final Box first = new Box();
            first.set(xa, ya, ca.getWidth(), ca.getHeight());
            final Box second = new Box();
            second.set(xb, yb, cb.getWidth(), cb.getHeight());
            overlaps = first.overlaps(second);
        }
        return overlaps;
    }

    /**
     * Returns the center of an object at a fraction of the step.
     *
     * @param id The object.
     * @param t The fraction, {@code 1} for the end position exactly.
     * @param horizontal {@code true} for X.
     * @return The coordinate, in meters.
     */
    private double at(long id, double t, boolean horizontal)
    {
        final Transformable transformable = transformables.get(id);
        final double previous = horizontal ? transformable.getPreviousX() : transformable.getPreviousY();
        final double end = horizontal ? transformable.getX() : transformable.getY();
        return t >= 1.0 ? end : previous + t * (end - previous);
    }
}
