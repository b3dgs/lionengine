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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.UpdateCallback;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.CollisionSystem;

/**
 * The ready-made scene content: a {@link Scene} holding a {@link World}, its {@link Views}, an optional
 * {@link TileMap} with its collision hand-over, optional background {@link ParallaxLayer}s and an optional music
 * (REQ-SCENE-001, REQ-MAP-005, REQ-MAP-008, ADR-0031 section 3, ADR-0040, ADR-0151).
 *
 * <p>
 * Configured with {@link #builder(CommandBuffer, World, Views)}; the game adds its own objects and systems to the
 * world, and gives two optional hooks: a step hook ({@link WorldSceneBuilder#onStep(UpdateCallback)}) and the renderer
 * of its own layers ({@link WorldSceneBuilder#layers(ViewRenderer)}).
 * </p>
 *
 * <p>
 * Step ({@link #update(double)}, after the input states advanced, {@link GameWiring}): each camera captures its
 * position ({@link Camera#capture()}), the world updates (its systems in their slots, then the flush), the step hook
 * runs, each camera updates with the step (its follow target sampled there), then each background layer advances
 * ({@link ParallaxLayer#advance(double)}). The step hook therefore sees the world after the flush and may change the
 * follow target before the cameras sample it.
 * </p>
 *
 * <p>
 * Frame ({@link #render(double, double)}): for each view, in the order of {@link Views}, its viewport, the background
 * layers in the order they were added ({@link ParallaxLayer#render(CommandBuffer, double, double, int, int)} with the
 * whole-pixel position of the camera as scroll), the tile map
 * ({@link TileMap#render(CommandBuffer, int, int, int, int)} with the whole-pixel rectangle of the camera,
 * REQ-MAP-005), then the game's layers; then the viewport is reset to the whole frame. Entries are presented by
 * ascending layer, then in this order. The render reads state only (REQ-LOOP-006). The tile map is drawn from the
 * camera's pixels: it is placed at the origin and the camera has as many pixels per meter as a tile has pixels per tile
 * size ({@link TileMap#setPlacement(double, double, double)}).
 * </p>
 *
 * <p>
 * Lifecycle: {@link #enter()} hands the tile map to the collision system, if both are given, as its shape query and its
 * one-way platform query ({@link CollisionSystem#setShapeQuery(ShapeQuery)},
 * {@link CollisionSystem#setPlatformQuery(ShapeQuery)}, ADR-0083, ADR-0090), then plays the music
 * ({@link Audio#play(LongSound)}); {@link #exit()} stops the music and removes the queries it set, if still set.
 * </p>
 *
 * <p>
 * Ownership: the game owns the world, the cameras, the tile map, the collision system, the images of the layers, the
 * audio system and the music, and releases them; this scene holds references only and {@link #dispose()} releases
 * nothing. The game prepares and sets the looping of its music.
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018), but for its creation, before the loop starts. A step and a frame allocate
 * nothing of their own; a frame allocates the one view transform per view of the camera (ADR-0091, ADR-0149).
 * </p>
 *
 * @since 11.0.0
 */
public final class WorldScene implements Scene
{
    /**
     * Starts the configuration of a scene.
     *
     * @param commands The command buffer of the frame, the one of {@link GameWiring#getCommands()} (never
     *            {@code null}).
     * @param world The world of the scene (never {@code null}).
     * @param views The views of the scene (never {@code null}).
     * @return The builder.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static WorldSceneBuilder builder(CommandBuffer commands, World world, Views views)
    {
        return new WorldSceneBuilder(commands, world, views);
    }

    /** The command buffer of the frame. */
    private final CommandBuffer commands;
    /** The world. */
    private final World world;
    /** The views. */
    private final Views views;
    /** The tile map, {@code null} if none. */
    private final TileMap map;
    /** The collision system given the tile map, {@code null} if none. */
    private final CollisionSystem collision;
    /** The one-way platform query of the tile map, {@code null} without collision hand-over. */
    private final ShapeQuery platforms;
    /** The background layers, in render order. */
    private final ParallaxLayer[] background;
    /** The audio system of the music, {@code null} if no music. */
    private final Audio audio;
    /** The music, {@code null} if none. */
    private final LongSound music;
    /** The step hook of the game. */
    private final UpdateCallback step;
    /** The renderer of the game's layers. */
    private final ViewRenderer layers;
    /** The renderer of one view. */
    private final ViewRenderer viewRenderer;
    /** The voice of the music, {@link AudioBackend#NO_VOICE} when not playing. */
    private int voice = AudioBackend.NO_VOICE;

    /**
     * Creates the scene from its builder.
     *
     * @param builder The builder, checked.
     */
    WorldScene(WorldSceneBuilder builder)
    {
        super();

        commands = builder.getCommands();
        world = builder.getWorld();
        views = builder.getViews();
        map = builder.getMap();
        collision = builder.getCollision();
        background = builder.getBackground();
        audio = builder.getAudio();
        music = builder.getMusic();
        step = builder.getStep();
        layers = builder.getLayers();
        platforms = createPlatforms(map, collision);
        final TileMap tiles = map;
        final ParallaxLayer[] backdrop = background;
        final ViewRenderer game = layers;
        viewRenderer = (buffer, frame) -> renderView(buffer, frame, backdrop, tiles, game);
    }

    /**
     * Creates the platform query of the tile map when it is handed to a collision system.
     *
     * @param map The tile map, {@code null} if none.
     * @param collision The collision system, {@code null} if none.
     * @return The query, {@code null} without hand-over.
     */
    private static ShapeQuery createPlatforms(TileMap map, CollisionSystem collision)
    {
        if (collision == null)
        {
            return null;
        }
        return map::queryPlatforms;
    }

    /**
     * Renders one view: the background layers, the tile map, then the game's layers.
     *
     * @param buffer The command buffer, its viewport set to the view.
     * @param frame The frame of the view.
     * @param backdrop The background layers.
     * @param map The tile map, {@code null} if none.
     * @param game The renderer of the game's layers.
     */
    private static void renderView(CommandBuffer buffer,
                                   ViewFrame frame,
                                   ParallaxLayer[] backdrop,
                                   TileMap map,
                                   ViewRenderer game)
    {
        final int x = frame.getPixelX();
        final int y = frame.getPixelY();
        final int width = frame.getWidth();
        final int height = frame.getHeight();
        for (final ParallaxLayer layer : backdrop)
        {
            layer.render(buffer, x, y, width, height);
        }
        if (map != null)
        {
            map.render(buffer, x, y, width, height);
        }
        game.render(buffer, frame);
    }

    /**
     * Returns the world of the scene.
     *
     * @return The world (never {@code null}).
     */
    public World getWorld()
    {
        return world;
    }

    /**
     * Returns the views of the scene.
     *
     * @return The views (never {@code null}).
     */
    public Views getViews()
    {
        return views;
    }

    /**
     * Returns the voice of the music.
     *
     * @return The voice playing the music since {@link #enter()}, {@link AudioBackend#NO_VOICE} without music, before
     *         the entry, after the exit, or when no voice was free.
     */
    public int getMusicVoice()
    {
        return voice;
    }

    /**
     * Hands the tile map to the collision system, if both are given, then plays the music, if any.
     */
    @Override
    public void enter()
    {
        if (collision != null)
        {
            collision.setShapeQuery(map);
            collision.setPlatformQuery(platforms);
        }
        if (music != null)
        {
            voice = audio.play(music);
        }
    }

    /**
     * Runs one step: the cameras capture, the world updates, the step hook runs, the cameras update, the background
     * advances.
     *
     * @param stepSeconds The constant step duration in seconds.
     */
    @Override
    public void update(double stepSeconds)
    {
        final int count = views.getCount();
        for (int i = 0; i < count; i++)
        {
            views.get(i).getCamera().capture();
        }
        world.update(stepSeconds);
        step.update(stepSeconds);
        for (int i = 0; i < count; i++)
        {
            views.get(i).getCamera().update(stepSeconds);
        }
        for (final ParallaxLayer layer : background)
        {
            layer.advance(stepSeconds);
        }
    }

    /**
     * Renders every view: background, tile map, game layers; the viewport is reset to the whole frame afterwards.
     *
     * @param alpha The presentation factor in {@code [0, 1)}.
     * @param unscaledDeltaSeconds The real time since the previous render; not used: the background advances with the
     *            steps.
     */
    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        views.render(commands, alpha, viewRenderer);
    }

    /**
     * Stops the music, then removes the tile map from the collision system if it is still its query.
     */
    @Override
    public void exit()
    {
        if (voice != AudioBackend.NO_VOICE)
        {
            audio.stop(voice);
            voice = AudioBackend.NO_VOICE;
        }
        if (collision != null)
        {
            if (collision.getShapeQuery() == map)
            {
                collision.setShapeQuery(null);
            }
            if (collision.getPlatformQuery() == platforms)
            {
                collision.setPlatformQuery(null);
            }
        }
    }

    /**
     * Releases nothing: the game owns everything the scene holds.
     */
    @Override
    public void dispose()
    {
        // The world, the views, the map, the layers and the music belong to the game.
    }
}
