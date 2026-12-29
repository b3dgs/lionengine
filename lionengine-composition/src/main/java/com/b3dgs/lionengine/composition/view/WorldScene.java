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
package com.b3dgs.lionengine.composition.view;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.physics.TileShapes;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.UpdateCallback;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.CollisionSystem;

/**
 * The ready-made scene content: a {@link Scene} holding a {@link World}, its {@link Views}, an optional
 * {@link TileMap} or the maps of a level ({@link LevelMaps}) with their collision hand-over, optional background
 * {@link ParallaxLayer}s and an optional music (REQ-SCENE-001, REQ-MAP-005, REQ-MAP-008, ADR-0031 section 3, ADR-0040,
 * ADR-0151, ADR-0481).
 *
 * <p>
 * Configured with {@link #builder(CommandBuffer, World, Views)}; the game adds its own objects and systems to the
 * world, and gives two optional hooks: a step hook ({@link WorldSceneBuilder#onStep(UpdateCallback)}) and the renderer
 * of its own layers ({@link WorldSceneBuilder#layers(ViewRenderer)}).
 * </p>
 *
 * <p>
 * Step ({@link #update(double)}, after the input states advanced,
 * {@link com.b3dgs.lionengine.composition.GameWiring}): each camera captures its position ({@link Camera#capture()}),
 * the world updates (its systems in their slots, then the flush), the step hook
 * runs, each camera updates with the step (its follow target sampled there), then each background layer advances
 * ({@link ParallaxLayer#update(double)}) and the animated tiles of each tile map ({@link TileMap#update(double)},
 * REQ-MAP-013), which the game does not advance itself. The step hook therefore sees the world after the flush and may
 * change the follow target before the cameras sample it.
 * </p>
 *
 * <p>
 * Frame ({@link #render(double, double)}): for each view, in the order of {@link Views}, its viewport, the background
 * layers in the order they were added ({@link ParallaxLayer#render(CommandBuffer, double, double, int, int)} with the
 * whole-pixel position of the camera as scroll), the tile map
 * ({@link TileMap#render(CommandBuffer, int, int, int, int)} with the whole-pixel rectangle of the camera,
 * REQ-MAP-005), then the game's layers; then the viewport is reset to the whole frame. Of a level, the maps are drawn
 * in the order of its tile layers, from the bottom one to the one named as the ground, then the game's layers, then the
 * maps above the ground, such as a foreground that hides the objects. Entries are presented by ascending render layer
 * ({@link TileMap#setLayer(int)}), then in this order. The render reads state only (REQ-LOOP-006). A tile map is drawn
 * from the camera's pixels, where it is placed ({@link TileMap#setPlacement(double, double, double)}, as
 * {@link com.b3dgs.lionengine.composition.level.LevelChange} does): the camera has as many pixels per meter as a tile
 * has pixels per tile size. The maps of a level whose grid is not square are drawn through their views
 * ({@link LevelMaps#getViews()}, REQ-MAP-028), each cell one tile size wide.
 * </p>
 *
 * <p>
 * Lifecycle: {@link #enter()} hands the tile map to the collision system, if both are given, with all its tiles, solid,
 * one-way, slopes and sided cells ({@link CollisionSystem#setTiles(TileShapes)}, ADR-0083, ADR-0090, ADR-0463), then
 * plays the music ({@link Audio#play(LongSound)}); {@link #exit()} stops it ({@link LongSound#stop()}) and removes the
 * map from the collision system, if it still has it. Of a level, the map is the one of the ground, handed with its
 * marks ({@link CollisionSystem#setMarkQuery(com.b3dgs.lionengine.physics.MarkQuery)}). The ground of a level whose
 * grid is not square is not handed, since the shapes of tiles are those of squares: such a game stops its objects by
 * cell. {@link #setLevel(LevelMaps, String)} replaces the maps between two steps, after a {@link
 * com.b3dgs.lionengine.composition.level.LevelChange} for example.
 * </p>
 *
 * <p>
 * Ownership: the game owns the world, the cameras, the tile map, the collision system, the images of the layers, the
 * audio system and the music, and releases them; this scene holds references only and {@link #exit()} releases
 * nothing. The game prepares and sets the looping of its music.
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018), but for its creation, before the loop starts. A step and a frame allocate
 * nothing of their own.
 * </p>
 *
 * @since 11.0.0
 */
public final class WorldScene implements Scene
{
    /**
     * Starts the configuration of a scene.
     *
     * @param commands The command buffer of the frame, the one of
     *            {@link com.b3dgs.lionengine.composition.GameWiring#getCommands()} (never {@code null}).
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
    /** The tile maps. */
    private final SceneMaps maps;
    /** The background layers, in render order. */
    private final ParallaxLayer[] background;
    /** The audio system of the music, {@code null} if no music. */
    private final Audio audio;
    /** The music, {@code null} if none. */
    private final LongSound music;
    /** The step hook of the game. */
    private final UpdateCallback step;
    /** The renderer of one view. */
    private final ViewRenderer viewRenderer;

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
        maps = builder.createMaps();
        background = builder.getBackground();
        audio = builder.getAudio();
        music = builder.getMusic();
        step = builder.getStep();
        final SceneMaps tiles = maps;
        final ParallaxLayer[] backdrop = background;
        final ViewRenderer game = builder.getLayers();
        viewRenderer = (buffer, frame) -> renderView(buffer, frame, backdrop, tiles, game);
    }

    /**
     * Renders one view: the background layers, the tile maps up to the ground, the game's layers, then the tile maps
     * above.
     *
     * @param buffer The command buffer, its viewport set to the view.
     * @param frame The frame of the view.
     * @param backdrop The background layers.
     * @param tiles The tile maps.
     * @param game The renderer of the game's layers.
     */
    private static void renderView(CommandBuffer buffer,
                                   ViewFrame frame,
                                   ParallaxLayer[] backdrop,
                                   SceneMaps tiles,
                                   ViewRenderer game)
    {
        final int x = frame.getPixelX();
        final int y = frame.getPixelY();
        final int width = frame.getWidth();
        final int height = frame.getHeight();
        final int marginX = frame.getCameraView().getMarginX();
        final int marginY = frame.getCameraView().getMarginY();
        for (final ParallaxLayer layer : backdrop)
        {
            layer.render(buffer, x, y, width, height, marginX, marginY);
        }
        tiles.renderUnder(buffer, frame);
        game.render(buffer, frame);
        tiles.renderOver(buffer, frame);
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
     * Shows the maps of a level in place of the tile map or the level that the scene has: the maps drawn in the order
     * of the level with the game's layers over the ground, and, in a scene that has a collision system
     * ({@link WorldSceneBuilder#level(LevelMaps, String, CollisionSystem)}), the ground and its marks handed to it, now
     * if the scene is in the stack, else when it enters (ADR-0481).
     *
     * <p>
     * Called between two steps or from the step hook, not while the scene renders. The maps replaced are not closed:
     * the game does it, or its {@link com.b3dgs.lionengine.composition.level.LevelChange} over the next steps.
     * </p>
     *
     * @param level The maps of the level (never {@code null}); the game keeps their ownership and closes them once the
     *            scene no longer shows them.
     * @param ground The name of the tile layer that stops the objects, over which they are drawn (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the level has no tile layer of that name;
     *             nothing is changed.
     */
    public void setLevel(LevelMaps level, String ground)
    {
        Checks.notNull(level, "Level maps");
        Checks.notNull(ground, "Ground layer");
        maps.setLevel(level, ground);
    }

    /**
     * Hands the tile map to the collision system, if both are given, then plays the music, if any.
     */
    @Override
    public void enter()
    {
        maps.enter();
        if (music != null)
        {
            audio.play(music);
        }
    }

    /**
     * Runs one step: the cameras capture, the world updates, the step hook runs, the cameras update, the background
     * and the animated tiles of the tile maps advance.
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
            layer.update(stepSeconds);
        }
        maps.update(stepSeconds);
    }

    /**
     * Renders every view: background, tile maps, game layers; the viewport is reset to the whole frame afterwards.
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
     * Stops the music, then removes the tile map from the collision system if it still has it.
     */
    @Override
    public void exit()
    {
        if (music != null)
        {
            music.stop();
        }
        maps.exit();
    }
}
