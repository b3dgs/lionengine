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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Tests of the swept objects of {@link CollisionSystem} against the tiles: a fast shot stopped by a thin wall at steps of
 * 1/30, 1/60 and 1/120 s, the four sides, a corner landing then sliding into a wall (two contacts), the platforms met
 * only from above, an object overlapping a tile at the start resolved by the two passes, and landing, walking and
 * jumping equal to the two passes for small displacements (REQ-STD-010, REQ-STD-012, REQ-STD-015, ADR-0083, ADR-0132,
 * ADR-0210).
 */
final class SweptCollisionTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step of the single-rate tests, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Size of the object boxes, in meters. */
    private static final double SIZE = 0.5;
    /** Half of {@link #SIZE}. */
    private static final double HALF = SIZE / 2.0;
    /** Top of the floor, in meters. */
    private static final double FLOOR = 1.0;
    /** The speed of a shot, in meters per second: 10 m per step of 1/60 s. */
    private static final double SHOT_SPEED = 600.0;
    /** The size of a shot, in meters. */
    private static final double SHOT_SIZE = 0.2;
    /** The left side of the thin wall, in meters. */
    private static final double WALL = 27.0;
    /** The thickness of the thin wall, in meters. */
    private static final double WALL_WIDTH = 0.1;
    /** Tolerance of the comparison with the two passes, in meters or meters per second. */
    private static final double TOLERANCE = 1e-12;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The grid: a floor of 16 tiles on row 0, a wall at column 10 on rows 1 and 2, a ceiling at row 6. */
    private final TileGrid grid = new TileGrid(16, 8).fill(0, 0, 16, 1).fill(10, 1, 1, 2).fill(3, 6, 4, 1);
    /** The contacts reported, as {@code "object side x y"}. */
    private final List<String> contacts = new ArrayList<>();

    /**
     * Creates the test.
     */
    SweptCollisionTest()
    {
        super();
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision with the tiles, the contacts recorded.
     *
     * @param tiles The solid shapes, {@code null} for none.
     * @param platforms The platforms, {@code null} for none.
     * @return The collision system.
     */
    private CollisionSystem pipeline(ShapeQuery tiles, ShapeQuery platforms)
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              tiles);
        collision.setPlatformQuery(platforms);
        collision.addTileContactListener((object, side, shape) -> contacts.add(object
                                                                               + " "
                                                                               + side
                                                                               + " "
                                                                               + shape.getX()
                                                                               + " "
                                                                               + shape.getY()));
        world.addSystem(collision, CollisionSystem.SLOT);
        return collision;
    }

    /**
     * Creates a moving object, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @param size The size of the box, in meters.
     * @param swept {@code true} for a swept object.
     * @return The object.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private long mover(double x, double y, double velocityX, double velocityY, double size, boolean swept)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setVelocity(velocityX, velocityY);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(size, size);
        collidable.setSwept(swept);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * Creates a falling jumper of {@link #SIZE}, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @param swept {@code true} for a swept object.
     * @return The object.
     */
    private long jumper(double x, double y, double velocityX, double velocityY, boolean swept)
    {
        final long id = mover(x, y, velocityX, velocityY, SIZE, swept);
        gravities.add(id).setAcceleration(GRAVITY);
        world.flush();
        return id;
    }

    /**
     * Runs steps.
     *
     * @param steps The steps.
     * @param stepSeconds The step, in seconds.
     */
    private void run(int steps, double stepSeconds)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(stepSeconds);
        }
    }

    /**
     * Returns the thin wall: 0.1 m thick, from {@link #WALL}, 10 m high.
     *
     * @return The wall query.
     */
    private static ShapeQuery wall()
    {
        final Box box = new Box();
        box.set(WALL + WALL_WIDTH / 2.0, 0.0, WALL_WIDTH, 10.0);
        return new BoxListQuery(box);
    }

    /**
     * A swept shot at 600 m/s, 10 m per step, is stopped by a wall of 0.1 m, touching it, its velocity zeroed, the
     * contact reported once; a shot that is not swept goes through it; the same at every step duration.
     *
     * @param updatesPerSecond The step rate.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testShotStoppedByThinWall(int updatesPerSecond)
    {
        pipeline(wall(), null);
        final long shot = mover(0.0, 2.0, SHOT_SPEED, 0.0, SHOT_SIZE, true);
        final long plain = mover(0.0, 4.0, SHOT_SPEED, 0.0, SHOT_SIZE, false);

        run(updatesPerSecond, 1.0 / updatesPerSecond);

        double stop = WALL - SHOT_SIZE / 2.0;
        while (stop + SHOT_SIZE * 0.5 > WALL)
        {
            stop = Math.nextDown(stop);
        }
        assertEquals(stop, transformables.get(shot).getX());
        assertTrue(transformables.get(shot).getX() + SHOT_SIZE / 2.0 <= WALL);
        assertEquals(2.0, transformables.get(shot).getY());
        assertEquals(0.0, movables.get(shot).getVelocityX());
        assertEquals(SHOT_SPEED, transformables.get(plain).getX(), 1e-9);
        assertEquals(List.of(shot + " RIGHT " + (WALL + WALL_WIDTH / 2.0) + " 0.0"), contacts);
    }

    /**
     * A swept shot moving left is stopped by the right side of the wall, its contact reported as its left side.
     */
    @Test
    void testShotFromTheRight()
    {
        pipeline(wall(), null);
        final long shot = mover(50.0, 2.0, -SHOT_SPEED, 0.0, SHOT_SIZE, true);

        run(4, STEP);

        assertEquals(WALL + WALL_WIDTH + SHOT_SIZE / 2.0, transformables.get(shot).getX(), 1e-12);
        assertTrue(transformables.get(shot).getX() - SHOT_SIZE / 2.0 >= WALL + WALL_WIDTH);
        assertEquals(0.0, movables.get(shot).getVelocityX());
        assertEquals(1, contacts.size());
        assertTrue(contacts.get(0).startsWith(shot + " LEFT "), contacts::toString);
    }

    /**
     * A fast fall lands on the floor, grounded, its vertical velocity zeroed; a fast jump stops under the ceiling.
     */
    @Test
    void testFloorAndCeiling()
    {
        pipeline(grid, null);
        final long faller = mover(1.5, 5.0, 0.0, -240.0, SIZE, true);
        final long jumper = mover(4.5, 2.0, 0.0, 240.0, SIZE, true);

        run(1, STEP);

        assertEquals(FLOOR + HALF, transformables.get(faller).getY());
        assertEquals(0.0, movables.get(faller).getVelocityY());
        assertTrue(jumpables.get(faller).isGrounded());
        assertEquals(6.0 - HALF, transformables.get(jumper).getY());
        assertEquals(0.0, movables.get(jumper).getVelocityY());
        assertFalse(jumpables.get(jumper).isGrounded());
        assertEquals(List.of(faller + " FLOOR 1.5 0.5", jumper + " CEILING 4.5 6.5"), contacts);
    }

    /**
     * A fast object moving down and right lands on the floor, then slides into the wall: two contacts, the floor first,
     * both velocity components zeroed, grounded.
     */
    @Test
    void testCornerTwoContacts()
    {
        pipeline(grid, null);
        final long id = mover(8.0, 2.0, 120.0, -120.0, SIZE, true);

        run(1, STEP);

        assertEquals(10.0 - HALF, transformables.get(id).getX());
        assertEquals(FLOOR + HALF, transformables.get(id).getY());
        assertEquals(0.0, movables.get(id).getVelocityX());
        assertEquals(0.0, movables.get(id).getVelocityY());
        assertTrue(jumpables.get(id).isGrounded());
        assertEquals(List.of(id + " FLOOR 9.5 0.5", id + " RIGHT 10.5 1.5"), contacts);
    }

    /**
     * A fast object moving down and right lands on the top of the wall at its corner: a contact below, then it slides on
     * the wall top to its target.
     */
    @Test
    void testCornerLands()
    {
        pipeline(grid, null);
        final long id = mover(9.75, 3.25, 60.0, -15.0, SIZE, true);

        run(1, STEP);

        assertEquals(3.0 + HALF, transformables.get(id).getY());
        assertEquals(10.75, transformables.get(id).getX());
        assertEquals(List.of(id + " FLOOR 10.5 2.5"), contacts);
    }

    /**
     * A fast fall lands on a platform from above; a fast jump goes through it from below and walks through it.
     */
    @Test
    void testPlatforms()
    {
        final TileGrid platforms = new TileGrid(16, 8).fill(2, 3, 11, 1);
        pipeline(grid, platforms);
        final long faller = mover(8.5, 7.0, 0.0, -240.0, SIZE, true);
        final long jumper = mover(6.5, 1.5, 0.0, 240.0, SIZE, true);
        final long walker = mover(1.0, 3.5, 240.0, 0.0, SIZE, true);

        run(1, STEP);

        assertEquals(4.0 + HALF, transformables.get(faller).getY());
        assertTrue(jumpables.get(faller).isGrounded());
        assertEquals(5.5, transformables.get(jumper).getY(), 1e-12);
        assertEquals(5.0, transformables.get(walker).getX(), 1e-12);
        assertEquals(List.of(faller + " FLOOR 8.5 3.5"), contacts);
    }

    /**
     * Only platforms: a swept object lands on one; without shapes nothing is swept.
     */
    @Test
    void testPlatformsOnly()
    {
        final TileGrid platforms = new TileGrid(16, 8).fill(2, 3, 11, 1);
        pipeline(null, platforms);
        final long faller = mover(4.5, 7.0, 0.0, -240.0, SIZE, true);

        run(2, STEP);

        assertEquals(4.0 + HALF, transformables.get(faller).getY());
        assertEquals(1, contacts.size());
    }

    /**
     * A swept object overlapping a solid tile at its previous position is resolved by the two passes: pushed up out of
     * the floor.
     */
    @Test
    void testOverlappingAtStart()
    {
        pipeline(grid, null);
        final long id = mover(1.5, FLOOR + HALF - 0.1, 0.0, -1.0, SIZE, true);

        run(1, STEP);

        assertEquals(FLOOR + HALF, transformables.get(id).getY());
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * A swept object meeting nothing keeps its moved position; one without displacement is not grounded.
     */
    @Test
    void testFreeAndStill()
    {
        pipeline(grid, null);
        final long free = mover(1.5, 4.0, 0.3, 0.7, SIZE, true);
        final long still = mover(2.5, FLOOR + HALF, 0.0, 0.0, SIZE, true);

        run(1, STEP);

        assertEquals(1.5 + 0.3 * STEP, transformables.get(free).getX());
        assertEquals(4.0 + 0.7 * STEP, transformables.get(free).getY());
        assertFalse(jumpables.get(still).isGrounded());
        assertTrue(contacts.isEmpty());
    }

    /**
     * Landing, walking into the wall and jumping into the ceiling at small displacements give the same positions,
     * velocities, grounded flags and contacts with the sweep as with the two passes, at every step of each scenario.
     *
     * @param updatesPerSecond The step rate.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testSmallDisplacementsEqualPasses(int updatesPerSecond)
    {
        pipeline(grid, new TileGrid(16, 8).fill(12, 3, 3, 1));
        final double[][] starts =
        {
            {
                5.0, 3.0, 3.0, 0.0
            },
            {
                4.0, 1.5, 0.5, 10.0
            },
            {
                8.25, 4.0, 2.0, 2.0
            },
            {
                14.5, 6.0, -0.5, 0.0
            },
            {
                13.5, 1.5, -0.5, 8.0
            }
        };
        final long[] swept = new long[starts.length];
        final long[] plain = new long[starts.length];
        for (int i = 0; i < starts.length; i++)
        {
            swept[i] = jumper(starts[i][0], starts[i][1], starts[i][2], starts[i][3], true);
            plain[i] = jumper(starts[i][0], starts[i][1], starts[i][2], starts[i][3], false);
        }
        for (int step = 0; step < updatesPerSecond * 3; step++)
        {
            contacts.clear();
            world.update(1.0 / updatesPerSecond);
            for (int i = 0; i < starts.length; i++)
            {
                assertEquals(getContacts(plain[i]), getContacts(swept[i]), contacts::toString);
                assertSame(swept[i], plain[i], step);
            }
        }
    }

    /**
     * Returns the contacts of an object.
     *
     * @param id The object.
     * @return The contacts recorded for it, without its ID, sorted (the passes report X then Y, the sweep in the order
     *         met).
     */
    private List<String> getContacts(long id)
    {
        final List<String> found = new ArrayList<>();
        final String prefix = id + " ";
        for (final String contact : contacts)
        {
            if (contact.startsWith(prefix))
            {
                found.add(contact.substring(prefix.length()));
            }
        }
        found.sort(null);
        return found;
    }

    /**
     * Checks that two objects are in the same state.
     *
     * @param swept The swept object.
     * @param plain The object resolved by the two passes.
     * @param step The step, for the message.
     */
    private void assertSame(long swept, long plain, int step)
    {
        final String message = "step " + step + ", objects " + swept + " and " + plain;
        assertEquals(transformables.get(plain).getX(), transformables.get(swept).getX(), TOLERANCE, message);
        assertEquals(transformables.get(plain).getY(), transformables.get(swept).getY(), TOLERANCE, message);
        assertEquals(movables.get(plain).getVelocityX(), movables.get(swept).getVelocityX(), TOLERANCE, message);
        assertEquals(movables.get(plain).getVelocityY(), movables.get(swept).getVelocityY(), TOLERANCE, message);
        assertEquals(jumpables.get(plain).isGrounded(), jumpables.get(swept).isGrounded(), message);
    }
}
