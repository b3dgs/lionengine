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
package com.b3dgs.lionengine.examples.traits;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link HeroDefinitionExample}: a platformer hero and a spark created from object definition files, with
 * the standard factories of the six standard registry ids (REQ-RT-007, REQ-DEF-002, REQ-STD-007, ADR-0032, ADR-0134,
 * ADR-0137).
 *
 * <p>
 * The game registers the standard trait types, then the standard factory of each id, {@code Transformable.FACTORY}
 * for {@code lionengine:transformable} and so on, in a {@link TraitFactoryRegistry}; it reads each file once and
 * creates the objects from the definition. The systems are the ones of {@link Landing}, with {@code LifetimeSystem}
 * for the spark. The hero is created with the {@code Jumpable} of its file but this world has no pad: it falls and
 * lands. Meters, Y up, seconds.
 * </p>
 *
 * @since 11.0.0
 */
public final class DefinedHero
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Definition file of the hero, as it would be stored under {@code resources}. */
    public static final String HERO = """
        {
          "format": "lionengine.object",
          "version": 1,
          "comment": "A platformer hero: 0.5 m box, falls at 10 m/s2, jumps at 5 m/s with a variable height.",
          "traits": {
            "lionengine:transformable": {"x": 1.5, "y": 3.0, "width": 0.5, "height": 0.5},
            "lionengine:movable": {"maxSpeed": 12.0},
            "lionengine:gravity": {"acceleration": -10.0, "terminalVelocity": 10.0},
            "lionengine:jumpable": {"impulse": 5.0, "variableHeight": true},
            "lionengine:collidable": {"width": 0.5, "height": 0.5, "layer": 1, "mask": -1}
          }
        }""";
    /** Definition file of a spark: a point that lives a quarter of a second. */
    public static final String SPARK = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "lionengine:transformable": {"x": 4.0, "y": 3.0},
            "lionengine:lifetime": {"duration": 0.25}
          }
        }""";
    /** Resource key of the hero file, reported in errors. */
    public static final String HERO_SOURCE = "objects/hero.json";
    /** Resource key of the spark file, reported in errors. */
    public static final String SPARK_SOURCE = "objects/spark.json";

    /** The world. */
    private final World world = new World(new WorldConfig(4, 1));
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
    /** The lifetimes. */
    private final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
    /** The hero. */
    private final long heroId;
    /** The spark. */
    private final long sparkId;

    /**
     * Creates the world, the registry of the standard factories, the hero and the spark from their files, the systems,
     * and flushes.
     */
    public DefinedHero()
    {
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register("lionengine:transformable", transformables, Transformable.FACTORY);
        registry.register("lionengine:movable", movables, Movable.FACTORY);
        registry.register("lionengine:gravity", gravities, Gravity.FACTORY);
        registry.register("lionengine:jumpable", jumpables, Jumpable.FACTORY);
        registry.register("lionengine:collidable", collidables, Collidable.FACTORY);
        registry.register("lionengine:lifetime", lifetimes, Lifetime.FACTORY);
        heroId = ObjectDefinition.read(new JsonReader().read(HERO, HERO_SOURCE), registry).create();
        sparkId = ObjectDefinition.read(new JsonReader().read(SPARK, SPARK_SOURCE), registry).create();
        DefinedHeroSystems.add(world, transformables, movables, gravities, collidables, jumpables, lifetimes);
        world.flush();
    }

    /**
     * Plays one step with the constant step.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the hero position.
     *
     * @return The hero transformable.
     */
    public Transformable getHero()
    {
        return transformables.get(heroId);
    }

    /**
     * Returns the hero jump data, as read from its file.
     *
     * @return The hero jumpable.
     */
    public Jumpable getHeroJumpable()
    {
        return jumpables.get(heroId);
    }

    /**
     * Returns the hero collision box, as read from its file.
     *
     * @return The hero collidable.
     */
    public Collidable getHeroCollidable()
    {
        return collidables.get(heroId);
    }

    /**
     * Tells whether the spark is alive.
     *
     * @return {@code true} until its lifetime expires and the flush removes it.
     */
    public boolean isSparkAlive()
    {
        return world.isAlive(sparkId);
    }
}
