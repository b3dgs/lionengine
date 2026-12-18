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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.composition.LevelObjectKind;
import com.b3dgs.lionengine.composition.LevelObjects;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The objects of the levels of {@link LevelSceneExample}: the object kinds of the game, the builder of the objects of a
 * level and the check of their values, over the trait factories of the world (ADR-0383).
 *
 * <p>
 * The game registers one object kind, {@value #RUNNER}: a runner whose position in the level is the middle of its
 * feet, and which runs to the right at the {@code speed} of its values until a solid tile stops it. The crates of the
 * level are object files, created by the builder.
 * </p>
 */
final class LevelSceneObjects
{
    /** The registry id of the runner. */
    static final String RUNNER = "examples:runner";
    /** The width of the runner, in meters. */
    static final double WIDTH = 0.75;
    /** The height of the runner, in meters. */
    static final double HEIGHT = 0.875;
    /** The gravity of the runner, in meters per second squared. */
    static final double GRAVITY = -30.0;
    /** The default speed of a runner, in meters per second. */
    static final double DEFAULT_SPEED = 6.0;

    /** The schema of the values of a runner. */
    private static final Schema SCHEMA = new Schema();
    /** The speed of a runner. */
    private static final Parameter<Double> SPEED = SCHEMA.real("speed")
                                                         .description("Speed of the run to the right.")
                                                         .unit(Unit.METERS_PER_SECOND)
                                                         .min(0.0)
                                                         .defaultValue(Double.valueOf(DEFAULT_SPEED));

    static
    {
        SCHEMA.close();
    }

    /** The world of the objects. */
    private final LevelSceneWorld world;
    /** The object kinds of the game. */
    private final Registry<LevelObjectKind> kinds = new Registry<>();
    /** The builder of the objects of a level. */
    private final LevelObjects builder;
    /** The check of the values of the objects of a level. */
    private final ValuesCheck check;
    /** The runner created last, {@link World#NO_OBJECT} before. */
    private long lastRunner = World.NO_OBJECT;

    /**
     * Creates the objects of the game.
     *
     * @param world The world of the objects.
     * @param resources The resources of the object files.
     */
    LevelSceneObjects(LevelSceneWorld world, Resources resources)
    {
        super();

        this.world = world;
        kinds.register(RUNNER, SCHEMA, this::readRunner);
        builder = new LevelObjects(resources, world.getTraits(), kinds, world.getWorld());
        check = LevelObjects.check(resources, world.getTraits(), kinds);
    }

    /**
     * Returns the check of the values of the objects of a level, for its reader.
     *
     * @return The check.
     */
    ValuesCheck getCheck()
    {
        return check;
    }

    /**
     * Returns the builder of the objects of a level, for a change of level.
     *
     * @return The builder.
     */
    LevelObjects getBuilder()
    {
        return builder;
    }

    /**
     * Creates the objects of a level.
     *
     * @param level The level.
     * @return The IDs of its objects, in its order.
     */
    long[] build(Level level)
    {
        return builder.build(level);
    }

    /**
     * Returns the runner.
     *
     * @return The ID of the runner created last.
     */
    long getRunner()
    {
        return lastRunner;
    }

    /**
     * Reads the values of a runner: the factory of {@value #RUNNER}, creating nothing.
     *
     * @param values The values of the runner in the level.
     * @return The kind creating the runner.
     */
    private LevelObjectKind readRunner(Configuration values)
    {
        final double speed = SPEED.readDouble(values);
        return (x, y) -> createRunner(x, y, speed);
    }

    /**
     * Creates a runner.
     *
     * @param x The middle of its feet, in meters.
     * @param y The bottom of its feet, in meters, Y up.
     * @param speed Its speed, in meters per second.
     * @return The ID of the runner, pending.
     */
    private long createRunner(double x, double y, double speed)
    {
        final World objects = world.getWorld();
        lastRunner = objects.create();
        final double center = y + HEIGHT / 2.0;
        final Transformable transformable = world.getTransformables().add(lastRunner);
        transformable.setSize(WIDTH, HEIGHT);
        transformable.setPosition(x, center);
        transformable.setPreviousPosition(x, center);
        world.getMovables().add(lastRunner).setVelocity(speed, 0.0);
        world.getGravities().add(lastRunner).setAcceleration(GRAVITY);
        world.getCollidables().add(lastRunner).setSize(WIDTH, HEIGHT);
        return lastRunner;
    }
}
