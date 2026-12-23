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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;

/**
 * Tests of the exact bound of the step of {@link CollisionSystem} from a slope onto a solid tile: a mover standing on
 * a slope steps onto a tile whose top is at most {@code k * (width / 2 + move) + 1e-6} m above its bottom and is
 * stopped by a higher one, {@code k} being the steepness of the slope, {@code max(1, |gradient|)}, on slopes of 1 for
 * 2, 1 for 1 and 2 for 1, uphill and downhill, for two box widths and two steps, swept or not (REQ-STD-018).
 */
final class SlopeStepBoundTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The walking speed, in meters per second. */
    private static final double SPEED = 2.0;
    /** The tolerance of the bound, in meters. */
    private static final double TOLERANCE = 1.0E-6;
    /** The distance of a tile top to the bound, in meters: far under the tolerance of the bound. */
    private static final double MARGIN = 1.0E-9;
    /** The precision of a position, in meters: far under the margin. */
    private static final double PRECISION = 1.0E-12;
    /** The height of the boxes, in meters. */
    private static final double HEIGHT = 1.0;
    /** Half a size. */
    private static final double HALF = 0.5;
    /** The X of the center of the slope, in meters. */
    private static final double SLOPE_X = 10.5;
    /** The Y of the center of the slope, in meters. */
    private static final double SLOPE_Y = 1.5;
    /** The X where the mover stands, in meters. */
    private static final double START = 10.25;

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
    /** The collision system. */
    private CollisionSystem collision;

    /**
     * Creates the test.
     */
    SlopeStepBoundTest()
    {
        super();
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision.
     */
    @BeforeEach
    void prepare()
    {
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        collision = new CollisionSystem(world);
        world.addSystem(collision);
    }

    /**
     * Creates a mover standing on a slope, alone, grounded by a first step without horizontal move.
     *
     * @param slope The slope.
     * @param width The width of its box, in meters.
     * @param swept {@code true} for a swept mover.
     * @param step The step, in seconds.
     * @return The object.
     */
    private long stand(Slope slope, double width, boolean swept, double step)
    {
        final double y = slope.getSurfaceY(START) + HEIGHT * HALF;
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(START, y);
        transformable.setPreviousPosition(START, y);
        transformable.setSize(width, HEIGHT);
        movables.add(id);
        gravities.add(id).setAcceleration(GRAVITY);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, HEIGHT);
        collidable.setSwept(swept);
        jumpables.add(id);
        world.flush();
        collision.setTiles(new ComposedTiles(new BoxListQuery(), null, new SlopeListQuery(slope), null));
        world.update(step);
        assertTrue(jumpables.get(id).isGrounded(), "Not standing on the slope");
        return id;
    }

    /**
     * Returns the bottom of the box of an object.
     *
     * @param id The object.
     * @return The bottom, in meters.
     */
    private double bottom(long id)
    {
        return transformables.get(id).getY() - HEIGHT * HALF;
    }

    /**
     * A solid tile the box of the mover enters half its move further does not stop it when its top is at the bound,
     * less a nanometer: the mover keeps its move and its velocity, and stands on the tile. The same tile a nanometer
     * above the bound stops it: the mover touches its side, without horizontal velocity, still grounded on its slope.
     *
     * @param left The left height of the slope, a fraction of its side.
     * @param right The right height of the slope, a fraction of its side.
     * @param steepness The steepness of the slope, {@code max(1, |gradient|)}.
     * @param width The width of the box, in meters.
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 0.5, 1.0, 0.5, 60", "0.0, 0.5, 1.0, 1.5, 30", "0.0, 1.0, 1.0, 0.5, 60", "0.0, 1.0, 1.0, 1.5, 30",
        "1.0, 0.0, 1.0, 0.5, 30", "0.0, 2.0, 2.0, 0.5, 60", "0.0, 2.0, 2.0, 1.5, 30", "1.0, -1.0, 2.0, 0.5, 60"
    })
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    void testBound(double left, double right, double steepness, double width, int rate)
    {
        final Slope slope = new Slope(SLOPE_X, SLOPE_Y, 1.0, 1.0, left, right);
        for (final int side : new int[] {1, -1})
        {
            for (final boolean swept : new boolean[] {false, true})
            {
                checkBound(slope, steepness, width, side * SPEED, swept, 1.0 / rate);
            }
        }
    }

    /**
     * Checks a tile just under the bound, then one just above it, each with a new mover.
     *
     * @param slope The slope.
     * @param steepness The steepness of the slope.
     * @param width The width of the box, in meters.
     * @param velocity The horizontal velocity, in meters per second.
     * @param swept {@code true} for a swept mover.
     * @param step The step, in seconds.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void checkBound(Slope slope, double steepness, double width, double velocity, boolean swept, double step)
    {
        final String at = "velocity " + velocity + ", swept " + swept;
        final double move = velocity * step;
        final double bound = steepness * (width * HALF + Math.abs(move)) + TOLERANCE;

        final long over = stand(slope, width, swept, step);
        final double under = bottom(over) + bound - MARGIN;
        walk(over, slope, under, velocity, step);

        assertEquals(START + move, transformables.get(over).getX(), PRECISION, () -> "Stopped, " + at);
        assertEquals(velocity, movables.get(over).getVelocityX(), () -> "Stopped, " + at);
        assertEquals(under, bottom(over), PRECISION, () -> "Not on the tile, " + at);
        assertTrue(jumpables.get(over).isGrounded(), () -> "Not grounded, " + at);
        remove(over);

        final long stopped = stand(slope, width, swept, step);
        walk(stopped, slope, bottom(stopped) + bound + MARGIN, velocity, step);

        final double x = transformables.get(stopped).getX();
        assertEquals(START + move * HALF, x, PRECISION, () -> "Not against the tile, " + at);
        assertEquals(0.0, movables.get(stopped).getVelocityX(), () -> "Not stopped, " + at);
        assertEquals(slope.getSurfaceY(x), bottom(stopped), PRECISION, () -> "Not on the slope, " + at);
        assertTrue(jumpables.get(stopped).isGrounded(), () -> "Not grounded, " + at);
        remove(stopped);
    }

    /**
     * Walks an object for one step toward a solid tile of 1 m, at half its move from its box.
     *
     * @param id The object.
     * @param slope The slope it stands on.
     * @param top The top of the tile, in meters.
     * @param velocity The horizontal velocity, in meters per second.
     * @param step The step, in seconds.
     */
    private void walk(long id, Slope slope, double top, double velocity, double step)
    {
        final double reach = (collidables.get(id).getWidth() + 1.0) * HALF;
        final double x = START + Math.signum(velocity) * reach + velocity * step * HALF;
        final Box tile = new Box();
        tile.setBounds(x - HALF, 0.0, x + HALF, top);
        collision.setTiles(new ComposedTiles(new BoxListQuery(tile), null, new SlopeListQuery(slope), null));
        movables.get(id).setVelocity(velocity, 0.0);
        world.update(step);
    }

    /**
     * Removes an object.
     *
     * @param id The object.
     */
    private void remove(long id)
    {
        world.remove(id);
        world.flush();
    }
}
