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
package com.b3dgs.lionengine.examples.ecs;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitInitializer;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;

/**
 * Creates objects from an object definition file: bombs with a {@link Fuse} and a {@link Spot} (REQ-RT-007,
 * REQ-DEF-001, REQ-DEF-002, ADR-0032, ADR-0117, ADR-0134).
 *
 * <p>
 * Steps: register the trait types in the world, then a {@link TraitFactory} per registry id in a
 * {@link TraitFactoryRegistry} ({@link #FUSE_ID}, {@link #SPOT_ID}); read the file once with {@link JsonReader} and
 * {@link ObjectDefinition#read(com.b3dgs.lionengine.JsonValue, TraitFactoryRegistry)}; then
 * {@link ObjectDefinition#create()} gives a pending object whose traits, initialized from the file, appear with it at
 * the next flush. Creating from a read definition allocates nothing. A parameter the factory does not read, such as
 * the typo {@code "setps"}, fails with a {@link DefinitionException} giving the file, line, column, JSON path, id and
 * parameter. When the file changes while objects live (an editor between two steps), the file is read again and
 * {@link ObjectDefinition#replaceTrait(long, String)} gives a living object the trait of one registry id from the new
 * definition at the next flush, its other traits staying the same instances ({@link #LONGER}). Headless;
 * {@link #run(Log)} logs the result.
 * </p>
 *
 * @since 11.0.0
 */
public final class ObjectDefinitionExample
{
    /** Registry id of the fuse. */
    public static final String FUSE_ID = "example:fuse";
    /** Registry id of the spot. */
    public static final String SPOT_ID = "example:spot";
    /** Definition file of a bomb, as it would be stored under {@code resources}. */
    public static final String BOMB = """
        {
          "format": "lionengine.object",
          "version": 1,
          "comment": "A bomb: its fuse burns for steps, its spot is in meters.",
          "traits": {
            "example:fuse": {"steps": 3},
            "example:spot": {"x": 2.5}
          }
        }""";
    /** The same file with a typo in a parameter name. */
    public static final String TYPO = BOMB.replace("\"steps\"", "\"setps\"");
    /** The same file after a change of the fuse: it burns for five steps. */
    public static final String LONGER = BOMB.replace("\"steps\": 3", "\"steps\": 5");
    /** Resource key of the file, reported in errors. */
    public static final String SOURCE = "objects/bomb.json";
    /** Bombs created by {@link #run(Log)}. */
    public static final int BOMBS = 3;
    /** The spot trait type: a new or removed spot is at the origin. */
    public static final TraitType<Spot> SPOT = new TraitType<>()
    {
        @Override
        public Spot create()
        {
            return new Spot();
        }

        @Override
        public void reset(Spot trait)
        {
            trait.set(0.0, 0.0);
        }
    };

    /** Parameter of the fuse: the steps before the explosion, from 1, required. */
    private static final String STEPS = "steps";
    /** Parameter of the spot: the horizontal position in meters, 0 by default. */
    private static final String X = "x";
    /** Parameter of the spot: the vertical position in meters, 0 by default. */
    private static final String Y = "y";

    /**
     * Private constructor.
     */
    private ObjectDefinitionExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the trait factory registry of a world, as a game does at startup.
     *
     * @param world The world.
     * @param fuses The fuse storage of the world.
     * @param spots The spot storage of the world.
     * @return The registry with the fuse and spot factories.
     */
    public static TraitFactoryRegistry createRegistry(World world, TraitStorage<Fuse> fuses, TraitStorage<Spot> spots)
    {
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        register(registry, fuses, spots);
        return registry;
    }

    /**
     * Registers the fuse and spot factories, the registration code shared by the game and its editor launcher
     * ({@link BombEditor}).
     *
     * @param registry The trait factory registry.
     * @param fuses The fuse storage of the world of the registry.
     * @param spots The spot storage of the world of the registry.
     */
    public static void register(TraitFactoryRegistry registry, TraitStorage<Fuse> fuses, TraitStorage<Spot> spots)
    {
        registry.register(FUSE_ID, fuses, ObjectDefinitionExample::readFuse);
        registry.register(SPOT_ID, spots, ObjectDefinitionExample::readSpot);
    }

    /**
     * Reads a bomb definition.
     *
     * @param registry The trait factories.
     * @param text The file content.
     * @return The definition.
     * @throws DefinitionException If the file is not a valid object definition.
     */
    public static ObjectDefinition read(TraitFactoryRegistry registry, String text)
    {
        return ObjectDefinition.read(new JsonReader().read(text, SOURCE), registry);
    }

    /**
     * Runs the example: creates three bombs from the definition, gives the first the fuse of the changed file, then
     * reads the file with a typo.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the steps.
     * @return The bombs alive after the flush.
     */
    public static int run(Log log)
    {
        final World world = new World();
        final TraitStorage<Fuse> fuses = world.register(TraitExample.FUSE);
        final TraitStorage<Spot> spots = world.register(SPOT);
        final TraitFactoryRegistry registry = createRegistry(world, fuses, spots);
        final ObjectDefinition bomb = read(registry, BOMB);

        final long[] bombs = new long[BOMBS];
        for (int i = 0; i < BOMBS; i++)
        {
            bombs[i] = bomb.create();
        }
        log.log(LogLevel.INFO, "Bombs alive before the flush:", world.getObjectCount());
        world.flush();
        log.log(LogLevel.INFO, "Bombs alive after the flush:", world.getObjectCount());
        log.log(LogLevel.INFO, "Fuse steps of the first bomb:", fuses.get(bombs[0]).getStepsLeft());

        read(registry, LONGER).replaceTrait(bombs[0], FUSE_ID);
        world.flush();
        log.log(LogLevel.INFO, "Fuse steps after the file changed:", fuses.get(bombs[0]).getStepsLeft());

        try
        {
            read(registry, TYPO);
        }
        catch (final DefinitionException exception)
        {
            log.log(LogLevel.INFO, "Typo refused:", exception);
        }
        return world.getObjectCount();
    }

    /**
     * Factory of {@link #FUSE_ID}: {@code steps} required, from 1.
     *
     * @param parameters The parameters.
     * @return The initializer of the fuses.
     * @throws DefinitionException If the steps are missing, not an integer or below 1.
     */
    private static TraitInitializer<Fuse> readFuse(Configuration parameters)
    {
        final int steps = parameters.getInt(STEPS);
        if (steps < 1)
        {
            throw parameters.createError(STEPS, "Steps must be positive");
        }
        return fuse -> fuse.setStepsLeft(steps);
    }

    /**
     * Factory of {@link #SPOT_ID}: {@code x} and {@code y} in meters, 0 by default.
     *
     * @param parameters The parameters.
     * @return The initializer of the spots.
     * @throws DefinitionException If a coordinate is not a number.
     */
    private static TraitInitializer<Spot> readSpot(Configuration parameters)
    {
        final double x = parameters.getDouble(X, 0.0);
        final double y = parameters.getDouble(Y, 0.0);
        return spot -> spot.set(x, y);
    }
}
