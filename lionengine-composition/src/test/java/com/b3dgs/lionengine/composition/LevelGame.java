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
package com.b3dgs.lionengine.composition;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A game of the tests of {@link LevelObjects}: a world with positions and collision boxes, its trait factories, its
 * object kinds and the object files of its levels, in memory.
 */
final class LevelGame
{
    /** The source of the level files of the tests. */
    static final String SOURCE = "levels/test.json";
    /** An object file with a position and a box. */
    static final ResourceKey CRATE = new ResourceKey("objects/crate.json");
    /** An object file with a box and no position. */
    static final ResourceKey BALL = new ResourceKey("objects/ball.json");
    /** An object file that names an unknown trait. */
    static final ResourceKey BROKEN = new ResourceKey("objects/broken.json");
    /** The coin kind. */
    static final String COIN = "game:coin";
    /** The kind of a factory without schema. */
    static final String FREE = "game:free";
    /** The kind of every kind of parameter. */
    static final String RICH = "game:rich";
    /** The width of the crate in its file, in meters. */
    static final double CRATE_WIDTH = 1.5;

    /** The schema of the coin. */
    private static final Schema COIN_SCHEMA = new Schema();
    /** The points of a coin. */
    private static final Parameter<Integer> POINTS = COIN_SCHEMA.integer("points")
                                                                .description("Points.")
                                                                .min(1)
                                                                .defaultValue(Integer.valueOf(1));
    /** A point. */
    private static final Schema POINT = new Schema();
    /** The schema of every kind of parameter. */
    private static final Schema RICH_SCHEMA = new Schema();

    static
    {
        POINT.real("x").description("Coordinate.").required();
        RICH_SCHEMA.text("label").description("Label.").required();
        RICH_SCHEMA.object("goal", POINT).description("Goal.").defaultValue(null);
        RICH_SCHEMA.object("checkpoints", POINT).list().description("Checkpoints.").defaultValue(List.of());
        RICH_SCHEMA.object("scores", POINT).map(Parameter.Type.TEXT).description("Scores.").defaultValue(null);
        RICH_SCHEMA.union("bonus", RICH_SCHEMA.real("bonus").form(), RICH_SCHEMA.object("bonus", POINT).form())
                   .description("Bonus.")
                   .optional();
        final Parameter<String> weather = RICH_SCHEMA.text("weather").description("Weather.").required();
        final Parameter<Boolean> night = RICH_SCHEMA.bool("night").description("Night.").required();
        RICH_SCHEMA.alternatives("sky")
                   .description("Sky.")
                   .alternative(weather.getName(), weather)
                   .alternative(night.getName(), night)
                   .optional();
        COIN_SCHEMA.close();
        POINT.close();
        RICH_SCHEMA.close();
    }

    /**
     * Reads the root of a JSON text of the tests.
     *
     * @param text The text.
     * @return The root, located in {@link #SOURCE}.
     */
    static JsonValue json(String text)
    {
        return new JsonReader().read(text, SOURCE);
    }

    /**
     * Writes a level of one object layer of objects.
     *
     * @param objects The objects of the layer, a JSON list of objects without its brackets.
     * @return The text of the level, its object of index {@code i} on the line {@code 4 + i}.
     */
    static String level(String... objects)
    {
        final StringBuilder text = new StringBuilder(128);
        text.append("{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 4, \"height\": 2,\n");
        text.append("\"layers\": [{\"name\": \"ground\", \"tileset\": \"tiles.json\",");
        text.append(" \"rows\": [\". . . .\", \". . . .\"]},\n");
        text.append(" {\"name\": \"things\", \"objects\": [");
        for (int i = 0; i < objects.length; i++)
        {
            if (i > 0)
            {
                text.append(',');
            }
            text.append('\n').append(objects[i]);
        }
        return text.append("]}]}").toString();
    }

    /** The provider of the object files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** The resources of the object files. */
    private final Resources resources = new Resources(provider);
    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The collision boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The trait factories. */
    private final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
    /** The object kinds. */
    private final Registry<LevelObjectKind> kinds = new Registry<>();
    /** The points of each coin the coin factory read, in order. */
    private final List<Integer> coins = new ArrayList<>();
    /** The coins created, in order. */
    private final List<Long> created = new ArrayList<>();

    /**
     * Creates the game.
     */
    LevelGame()
    {
        super();

        traits.register("lionengine:transformable", transformables, Transformable.FACTORY);
        traits.register("lionengine:collidable", collidables, Collidable.FACTORY);
        kinds.register(COIN, COIN_SCHEMA, this::readCoin);
        kinds.register(FREE, values -> (x, y) -> World.NO_OBJECT);
        kinds.register(RICH, RICH_SCHEMA, values -> (x, y) -> World.NO_OBJECT);
        put(CRATE,
            "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": {"
                   + "\"lionengine:transformable\": {\"x\": -3.0, \"y\": 1.0, \"width\": 1.5, \"height\": 1.0},"
                   + "\"lionengine:collidable\": {\"width\": 1.5, \"height\": 1.0}}}");
        put(BALL,
            "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": {"
                  + "\"lionengine:collidable\": {\"radius\": 0.5}}}");
        put(BROKEN,
            "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": {\"lionengine:movable\": {}}}");
    }

    /**
     * Stores an object file.
     *
     * @param key The key of the file.
     * @param text The text of the file.
     */
    void put(ResourceKey key, String text)
    {
        provider.put(key, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads a level of the tests with the check of the builder.
     *
     * @param text The text of the level.
     * @return The level.
     */
    Level read(String text)
    {
        return LevelReader.read(json(text), null, getCheck());
    }

    /**
     * Reads the values of a coin and returns the kind that creates it.
     *
     * @param values The values of the coin.
     * @return The kind.
     */
    private LevelObjectKind readCoin(Configuration values)
    {
        final Integer points = Integer.valueOf(POINTS.readInt(values));
        return (x, y) ->
        {
            final long id = world.create();
            transformables.add(id).setPosition(x, y);
            coins.add(points);
            created.add(Long.valueOf(id));
            return id;
        };
    }

    /**
     * Returns the check of the builder over the registries of the game.
     *
     * @return The check.
     */
    ValuesCheck getCheck()
    {
        return LevelObjects.check(resources, traits, kinds);
    }

    /**
     * Creates the builder over the registries of the game.
     *
     * @return The builder.
     */
    LevelObjects createBuilder()
    {
        return new LevelObjects(resources, traits, kinds, world);
    }

    /**
     * Returns the provider of the object files.
     *
     * @return The provider.
     */
    FakeResourceProvider getProvider()
    {
        return provider;
    }

    /**
     * Returns the resources of the object files.
     *
     * @return The resources.
     */
    Resources getResources()
    {
        return resources;
    }

    /**
     * Returns the world.
     *
     * @return The world.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Returns the positions.
     *
     * @return The storage of the positions.
     */
    TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the collision boxes.
     *
     * @return The storage of the boxes.
     */
    TraitStorage<Collidable> getCollidables()
    {
        return collidables;
    }

    /**
     * Returns the trait factories.
     *
     * @return The registry.
     */
    TraitFactoryRegistry getTraits()
    {
        return traits;
    }

    /**
     * Returns the object kinds.
     *
     * @return The registry.
     */
    Registry<LevelObjectKind> getKinds()
    {
        return kinds;
    }

    /**
     * Returns the points of the coins read by the factory.
     *
     * @return The points, in order.
     */
    List<Integer> getCoins()
    {
        return coins;
    }

    /**
     * Returns the coins created by their kind.
     *
     * @return The IDs, in order.
     */
    List<Long> getCreated()
    {
        return created;
    }
}
