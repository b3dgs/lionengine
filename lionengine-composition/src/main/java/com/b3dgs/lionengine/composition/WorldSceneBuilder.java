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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.UpdateCallback;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.CollisionSystem;

/**
 * The configuration of a {@link WorldScene}, started by {@link WorldScene#builder(CommandBuffer, World, Views)}
 * (ADR-0151).
 *
 * <p>
 * Every part but the command buffer, the world and the views is optional; a part given again replaces the previous
 * one, but the background layers, which add up. {@link #build()} may be called several times, each scene sharing the
 * parts given (a level restarted with a new scene instance, for example). Nothing is copied or loaded: the game owns
 * every part (see {@link WorldScene}). Runtime thread or the thread that creates the platform, before the loop starts.
 * </p>
 *
 * @since 11.0.0
 */
public final class WorldSceneBuilder
{
    /** The name of the tile map argument. */
    private static final String TILE_MAP = "Tile map";
    /** The step hook used when the game gives none. */
    private static final UpdateCallback NO_STEP = stepSeconds ->
    {
        // No game logic beyond the world's systems.
    };
    /** The layer renderer used when the game gives none. */
    private static final ViewRenderer NO_LAYERS = (buffer, frame) ->
    {
        // No layer beyond the background and the tile map.
    };

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param <T> The argument type.
     * @param value The argument.
     * @param name The argument name.
     * @return The argument.
     * @throws IllegalArgumentException If {@code value} is {@code null}.
     */
    private static <T> T checkNotNull(T value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
        return value;
    }

    /** The command buffer of the frame. */
    private final CommandBuffer commands;
    /** The world. */
    private final World world;
    /** The views. */
    private final Views views;
    /** The background layers, in render order. */
    private final List<ParallaxLayer> background = new ArrayList<>();
    /** The tile map, {@code null} if none. */
    private TileMap map;
    /** The maps of the level, {@code null} if none. */
    private LevelMaps level;
    /** The name of the ground layer of the level, {@code null} if none. */
    private String ground;
    /** The collision system given the tile map, {@code null} if none. */
    private CollisionSystem collision;
    /** The audio system of the music, {@code null} if none. */
    private Audio audio;
    /** The music, {@code null} if none. */
    private LongSound music;
    /** The step hook. */
    private UpdateCallback step = NO_STEP;
    /** The renderer of the game's layers. */
    private ViewRenderer layers = NO_LAYERS;

    /**
     * Creates the builder.
     *
     * @param commands The command buffer of the frame.
     * @param world The world.
     * @param views The views.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    WorldSceneBuilder(CommandBuffer commands, World world, Views views)
    {
        super();

        this.commands = checkNotNull(commands, "Commands");
        this.world = checkNotNull(world, "World");
        this.views = checkNotNull(views, "Views");
    }

    /**
     * Checks a collision system.
     *
     * @param collision The collision system.
     * @return The collision system.
     * @throws IllegalArgumentException If {@code collision} is {@code null}.
     * @throws IllegalStateException If its world has not registered the type of
     *             {@link com.b3dgs.lionengine.traits.Movable}.
     */
    private static CollisionSystem checkCollision(CollisionSystem collision)
    {
        if (checkNotNull(collision, "Collision system").getTileQuery() == null)
        {
            throw new IllegalStateException("Movable not registered in the world of the collision system");
        }
        return collision;
    }

    /**
     * Sets the tile map, drawn in each view after the background; no collision hand-over.
     *
     * @param map The tile map, placed at the origin (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If {@code map} is {@code null}.
     */
    public WorldSceneBuilder tileMap(TileMap map)
    {
        this.map = checkNotNull(map, TILE_MAP);
        level = null;
        collision = null;
        return this;
    }

    /**
     * Sets the tile map, drawn in each view after the background, and the collision system it is handed to while the
     * scene is in the stack: its solid tiles push the objects out, its one-way tiles and its slopes carry them and its
     * sided cells stop them by their sides (ADR-0083, ADR-0090, ADR-0463).
     *
     * @param map The tile map, placed at the origin (never {@code null}).
     * @param collision The collision system of the world (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the world of the collision system has not registered the type of
     *             {@link com.b3dgs.lionengine.traits.Movable}: nothing could collide with the map.
     */
    public WorldSceneBuilder tileMap(TileMap map, CollisionSystem collision)
    {
        checkNotNull(map, TILE_MAP);
        this.collision = checkCollision(collision);
        this.map = map;
        level = null;
        return this;
    }

    /**
     * Sets the maps of a level in place of a tile map: one map per tile layer, drawn in the order of the level, the
     * game's layers over the one named as the ground and under those that follow it. The ground and its marks are
     * handed to the collision system while the scene is in the stack, as a map alone is ({@link #tileMap(TileMap,
     * CollisionSystem)}). {@link WorldScene#setLevel(LevelMaps, String)} changes the level later (ADR-0481).
     *
     * @param maps The maps of the level, each drawn where it is placed (never {@code null}).
     * @param groundLayer The name of the tile layer that stops the objects (never {@code null}).
     * @param collision The collision system of the world (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null}, or the level has no tile layer of that name.
     * @throws IllegalStateException If the world of the collision system has not registered the type of
     *             {@link com.b3dgs.lionengine.traits.Movable}: nothing could collide with the ground.
     */
    public WorldSceneBuilder level(LevelMaps maps, String groundLayer, CollisionSystem collision)
    {
        checkNotNull(maps, "Level maps").getLayers().getMap(checkNotNull(groundLayer, "Ground layer"));
        this.collision = checkCollision(collision);
        level = maps;
        ground = groundLayer;
        map = null;
        return this;
    }

    /**
     * Adds a background layer, drawn in each view after the layers added before it and before the tile map, and
     * advanced at each step.
     *
     * @param layer The layer (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If {@code layer} is {@code null} or already added.
     */
    public WorldSceneBuilder background(ParallaxLayer layer)
    {
        checkNotNull(layer, "Background layer");
        for (final ParallaxLayer added : background)
        {
            if (added == layer)
            {
                throw new IllegalArgumentException("Background layer already added");
            }
        }
        background.add(layer);
        return this;
    }

    /**
     * Sets the music, played on {@link WorldScene#enter()} and stopped on {@link WorldScene#exit()}.
     *
     * @param audio The audio system of the game (never {@code null}).
     * @param music The music, prepared and its looping set by the game (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public WorldSceneBuilder music(Audio audio, LongSound music)
    {
        this.audio = checkNotNull(audio, "Audio");
        this.music = checkNotNull(music, "Music");
        return this;
    }

    /**
     * Sets the step hook of the game, called at each step after the world update and before the cameras update: the
     * place to react to the step (sounds, a scene switch, the follow target), the logic that moves objects being
     * systems of the world.
     *
     * @param hook The step hook (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If {@code hook} is {@code null}.
     */
    public WorldSceneBuilder onStep(UpdateCallback hook)
    {
        step = checkNotNull(hook, "Step hook");
        return this;
    }

    /**
     * Sets the renderer of the game's layers (its objects, effects), called in each view after the tile map, or after
     * the ground of a level and before the maps above it.
     *
     * @param renderer The renderer (never {@code null}); it reads state only.
     * @return This builder.
     * @throws IllegalArgumentException If {@code renderer} is {@code null}.
     */
    public WorldSceneBuilder layers(ViewRenderer renderer)
    {
        layers = checkNotNull(renderer, "Layer renderer");
        return this;
    }

    /**
     * Creates a scene with the parts given so far.
     *
     * @return A new scene.
     */
    public WorldScene build()
    {
        return new WorldScene(this);
    }

    /**
     * Returns the command buffer.
     *
     * @return The command buffer.
     */
    CommandBuffer getCommands()
    {
        return commands;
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
     * Returns the views.
     *
     * @return The views.
     */
    Views getViews()
    {
        return views;
    }

    /**
     * Creates the tile maps of a scene, which it may replace without changing those of another scene.
     *
     * @return The maps, new.
     */
    SceneMaps createMaps()
    {
        final SceneMaps maps = new SceneMaps(collision);
        if (level != null)
        {
            maps.setLevel(level, ground);
        }
        else if (map != null)
        {
            maps.setMap(map);
        }
        return maps;
    }

    /**
     * Returns a copy of the background layers.
     *
     * @return The layers, in render order.
     */
    ParallaxLayer[] getBackground()
    {
        return background.toArray(new ParallaxLayer[0]);
    }

    /**
     * Returns the audio system of the music.
     *
     * @return The audio system, {@code null} if no music.
     */
    Audio getAudio()
    {
        return audio;
    }

    /**
     * Returns the music.
     *
     * @return The music, {@code null} if none.
     */
    LongSound getMusic()
    {
        return music;
    }

    /**
     * Returns the step hook.
     *
     * @return The step hook.
     */
    UpdateCallback getStep()
    {
        return step;
    }

    /**
     * Returns the renderer of the game's layers.
     *
     * @return The renderer.
     */
    ViewRenderer getLayers()
    {
        return layers;
    }
}
