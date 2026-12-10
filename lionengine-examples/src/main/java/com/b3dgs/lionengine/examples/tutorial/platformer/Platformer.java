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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.composition.WorldScene;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The platform game: the level, its images and sounds, the input of the player, and the scene that plays them, wired
 * to the game loop by {@code composition} ({@link GameWiring}, {@link WorldScene}).
 *
 * <p>
 * Usage: {@link #create(Platform, RenderBackend, Resources, LoopConfig, Clock, Log)} with {@link #createResources()};
 * the input adapter and the audio backend are created with {@link #getInbox()}, the input adapter attached to
 * {@link #getInput()}, the audio backend given to {@link #attachAudio(AudioBackend)}; then {@link #start()}, and
 * {@link #close()} once the loop has stopped. The game owns its level, images and sounds and releases them on close;
 * the platform, the render backend and the audio backend belong to the launcher ({@link PlatformerDesktop}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Platformer
{
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 640;
    /** Logical frame height, in pixels. */
    public static final int HEIGHT = 360;
    /** Folder of the level, the images and the sounds in the class path: the package of the game. */
    public static final String FOLDER = "com/b3dgs/lionengine/examples/tutorial/platformer";

    /** Initial capacity of the command buffer: the background, the tiles, the objects and the texts. */
    private static final int COMMANDS = 512;

    // #region platformer-resources
    /**
     * Returns the resources of the game: the files packaged next to the classes, in the folder {@link #FOLDER} of the
     * class path.
     *
     * @return The resources.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(Platformer.class.getClassLoader(), FOLDER));
    }
    // #endregion platformer-resources

    /**
     * Creates the game: the wiring of the loop, the level, the images and the sounds; the fox stands at the start.
     *
     * @param platform The platform, its logical frame of {@link #WIDTH} by {@link #HEIGHT}, not started.
     * @param backend The render backend of the platform, attached by the wiring.
     * @param resources The resources, from {@link #createResources()}.
     * @param config The loop configuration.
     * @param clock The time source of the loop.
     * @param log The log.
     * @return The game, not started.
     */
    public static Platformer create(Platform platform,
                                    RenderBackend backend,
                                    Resources resources,
                                    LoopConfig config,
                                    Clock clock,
                                    Log log)
    {
        final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, config, clock, log);
        return new Platformer(wiring, resources, backend);
    }

    /** The loop wiring. */
    private final GameWiring wiring;
    /** The level and the images. */
    private final PlatformerAssets assets;
    /** The sounds. */
    private final PlatformerSounds sounds;
    /** The input state of the player. */
    private final InputState input = FoxControl.createInput();
    /** The level being played. */
    private final Level level;
    /** The drawing of the level. */
    private final LevelView view;

    /**
     * Creates the game.
     *
     * @param wiring The loop wiring.
     * @param resources The resources.
     * @param backend The render backend.
     */
    private Platformer(GameWiring wiring, Resources resources, RenderBackend backend)
    {
        this.wiring = wiring;
        assets = new PlatformerAssets(resources, backend.getTextureStore());
        sounds = new PlatformerSounds(resources);
        level = new Level(assets.getLevel(), input, sounds);
        view = new LevelView(assets, level);
        wiring.addInput(input);
    }

    /**
     * Returns the inbox of the loop, for the input adapter and the audio backend.
     *
     * @return The inbox.
     */
    public Inbox getInbox()
    {
        return wiring.getInbox();
    }

    /**
     * Returns the input state of the player, to attach the input adapter to.
     *
     * @return The input state.
     */
    public InputState getInput()
    {
        return input;
    }

    /**
     * Attaches the audio backend: the sounds are heard, and the audio pauses while the window is in the background.
     *
     * @param backend The audio backend, opened on {@link #getInbox()}.
     */
    public void attachAudio(AudioBackend backend)
    {
        wiring.attachAudio(sounds.attach(backend));
    }

    // #region scene-wiring
    /**
     * Builds the scene of the level and starts the loop with it. At each step the scene captures the camera, updates
     * the world (the control, the hedgehogs, the jump, the gravity, the movement and the collision with the tiles),
     * plays the rules of the level, then lets the camera follow; at each frame it draws the two background layers,
     * the tile map, then the objects of the level. Returns when the loop stops, or at once, as the platform documents.
     */
    public void start()
    {
        final WorldScene scene = WorldScene.builder(wiring.getCommands(),
                                                    level.getWorld().getWorld(),
                                                    level.getCamera().getViews())
                                           .tileMap(assets.getLevel().map(), level.getWorld().getCollision())
                                           .background(assets.createSky())
                                           .background(assets.createHills())
                                           .onStep(level::update)
                                           .layers(view::render)
                                           .build();
        wiring.start(scene);
    }
    // #endregion scene-wiring

    /**
     * Stops the loop at the end of the current frame.
     */
    public void stop()
    {
        wiring.getLoop().stop();
    }

    /**
     * Leaves the scene and releases the level, the images and the sounds; once the loop has stopped.
     */
    public void close()
    {
        wiring.close();
        sounds.release();
        assets.release();
    }

    /**
     * Returns the level being played.
     *
     * @return The level.
     */
    public Level getLevel()
    {
        return level;
    }
}
