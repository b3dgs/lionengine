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

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.composition.level.LevelObjects;
import com.b3dgs.lionengine.composition.view.ViewFrame;
import com.b3dgs.lionengine.composition.view.WorldScene;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A scene built from a level file of the engine (REQ-EDIT-008, ADR-0333, ADR-0383, ADR-0481): the hills of
 * {@link PlatformGameExample} as a level ({@value #LEVEL_PATH}), its tile map created by {@code level} and its objects
 * built by {@link LevelObjects} of {@code composition}, run by {@link WorldScene}.
 *
 * <p>
 * The level names its tileset file and four objects: a runner of the registry id {@code examples:runner},
 * an object kind the game registers with the schema of its values, and three crates of the object file
 * {@code composition/level/crate.json}, one with a lighter gravity in its values. The game reads the level with the
 * check of the builder, so that a wrong value is refused where the level file writes it; it creates the tile map of
 * the level, then builds the objects: the crate file names no position, so the builder adds one at the position of
 * each crate. The runner runs to the right until the crate tiles stop it; the crates fall onto the ground, the crate
 * tiles and the ledge. The camera follows the runner over a fixed sky.
 * </p>
 *
 * <p>
 * Usage: {@link #create(Platform, RenderBackend, Resources, LoopConfig, Clock, Log)} with {@link #createResources()},
 * then {@link #start()}, and {@link #close()} once the loop has stopped. The game owns its level and images and
 * releases them on close; the platform and the render backend belong to the launcher.
 * </p>
 */
public final class LevelSceneExample
{
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height, in pixels. */
    public static final int HEIGHT = 180;
    /** View width, in meters: 16 pixels per meter, one tile per meter. */
    public static final double VIEW_WIDTH = 20.0;
    /** The path of the level file, in the resources of the example. */
    public static final String LEVEL_PATH = "composition/level/hills.json";
    /** The key of the level file. */
    public static final ResourceKey LEVEL = new ResourceKey(LEVEL_PATH);

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 256;
    /** Size of a sprite, in pixels. */
    private static final int SPRITE = 16;
    /** Pivot of a sprite, its center, in pixels. */
    private static final float PIVOT = 8.0F;
    /** Horizontal offset of the crate in the image of the tiles, in pixels. */
    private static final int CRATE = 32;
    /** Half the height of the sprite of the runner, in meters. */
    private static final double SPRITE_HALF = 0.5;

    /**
     * Creates the resources of the example: its packaged level, tileset, object file and images.
     *
     * @return The resources.
     */
    public static Resources createResources()
    {
        return HillsFiles.createResources();
    }

    /**
     * Creates the game: the wiring, the world, the level read and its objects built, and the camera.
     *
     * @param platform The platform, configured with a frame of {@link #WIDTH} by {@link #HEIGHT} and not started.
     * @param backend The render backend of the platform.
     * @param resources The resources, from {@link #createResources()}.
     * @param config The loop configuration.
     * @param clock The time source of the loop.
     * @param log The log.
     * @return The game, not started.
     */
    public static LevelSceneExample create(Platform platform,
                                           RenderBackend backend,
                                           Resources resources,
                                           LoopConfig config,
                                           Clock clock,
                                           Log log)
    {
        final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, config, clock, log);
        final LevelSceneWorld world = new LevelSceneWorld();
        final LevelSceneObjects objects = new LevelSceneObjects(world, resources);
        return new LevelSceneExample(wiring,
                                     world,
                                     objects,
                                     new LevelSceneAssets(resources, backend.getTextureStore(), objects.getCheck()));
    }

    /** The loop wiring. */
    private final GameWiring wiring;
    /** The world. */
    private final LevelSceneWorld world;
    /** The objects of the level. */
    private final LevelSceneObjects objects;
    /** The level and images. */
    private final LevelSceneAssets assets;
    /** The IDs of the objects of the level, in its order. */
    private final long[] ids;
    /** The view. */
    private final LevelSceneView view;
    /** The scene, {@code null} before the start. */
    private WorldScene scene;

    /**
     * Creates the game and builds the objects of its level.
     *
     * @param wiring The loop wiring.
     * @param world The world.
     * @param objects The objects of the level.
     * @param assets The level and images.
     */
    private LevelSceneExample(GameWiring wiring,
                              LevelSceneWorld world,
                              LevelSceneObjects objects,
                              LevelSceneAssets assets)
    {
        this.wiring = wiring;
        this.world = world;
        this.objects = objects;
        this.assets = assets;
        ids = objects.build(assets.getLevel());
        view = new LevelSceneView(world, objects.getRunner(), assets.getMap());
    }

    /**
     * Returns the inbox of the loop.
     *
     * @return The inbox.
     */
    public Inbox getInbox()
    {
        return wiring.getInbox();
    }

    /**
     * Starts the game: the level scene enters at the first frame. Returns when the loop stops, or at once, as the
     * platform documents. The scene draws every tile layer of the level, the objects over its ground, which stops them.
     */
    public void start()
    {
        scene = WorldScene.builder(wiring.getCommands(), world.getWorld(), view.getViews())
                          .level(assets.getMaps(), LevelSceneAssets.GROUND, world.getCollision())
                          .background(assets.createSky())
                          .layers(this::renderObjects)
                          .build();
        wiring.start(scene);
    }

    /**
     * Shows the tiles of the level as its file has them, whatever the play changed in them, while the scene plays: new
     * maps of the same level take the place of those of the scene, which are then closed. A game goes to another level
     * the same way, with the maps of the new one.
     *
     * @throws IllegalStateException If the game was not started.
     */
    public void restoreTiles()
    {
        if (scene == null)
        {
            throw new IllegalStateException("Game not started");
        }
        final LevelMaps old = assets.reloadMaps();
        scene.setLevel(assets.getMaps(), LevelSceneAssets.GROUND);
        old.getLayers().close();
    }

    /**
     * Returns the tile map that stops the objects, which the play may change.
     *
     * @return The map the scene shows now.
     */
    public TileMap getGround()
    {
        return assets.getMap();
    }

    /**
     * Stops the loop at the end of the current frame.
     */
    public void stop()
    {
        wiring.stop();
    }

    /**
     * Leaves the scene and releases the level and images; once the loop has stopped.
     */
    public void close()
    {
        wiring.close();
        assets.release();
    }

    /**
     * Returns the level.
     *
     * @return The level read.
     */
    public Level getLevel()
    {
        return assets.getLevel();
    }

    /**
     * Returns the objects of the level.
     *
     * @return The IDs of the objects the builder created, in the order of the level; a copy.
     */
    public long[] getObjects()
    {
        return ids.clone();
    }

    /**
     * Returns the position of an object of the level.
     *
     * @param id An object of the level, from {@link #getObjects()}.
     * @return Its position, at the last step.
     */
    public Transformable getPosition(long id)
    {
        return world.getTransformables().get(id);
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return view.getCamera();
    }

    /**
     * Draws the objects of the level in a view, interpolated between their last two steps: the runner, its sprite on
     * its feet, and the crates.
     *
     * @param commands The command buffer.
     * @param frame The frame of the view.
     */
    private void renderObjects(CommandBuffer commands, ViewFrame frame)
    {
        final CameraView cameraView = frame.getCameraView();
        final double alpha = frame.getAlpha();
        for (final long id : ids)
        {
            final Transformable transformable = world.getTransformables().get(id);
            final double x = transformable.getX(alpha);
            final double y = transformable.getY(alpha);
            final boolean runner = id == objects.getRunner();
            final Image image;
            final int left;
            final double center;
            if (runner)
            {
                image = assets.getRunner();
                left = 0;
                center = y - LevelSceneObjects.HEIGHT / 2.0 + SPRITE_HALF;
            }
            else
            {
                image = assets.getTiles();
                left = CRATE;
                center = y;
            }
            image.draw(commands, left, 0, SPRITE, SPRITE)
                 .position((float) cameraView.toScreenX(x), (float) cameraView.toScreenY(center))
                 .pivot(PIVOT, PIVOT);
        }
    }
}
