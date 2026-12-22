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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.composition.ViewFrame;
import com.b3dgs.lionengine.composition.WorldScene;
import com.b3dgs.lionengine.composition.WorldSceneBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.tilemap.TiledObject;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The platformer demonstrator (ADR-0151, REQ-SCENE-001, REQ-MAP-005, REQ-MAP-008): a hero runs, jumps onto a crate and
 * stops against a wall in a level read from Tiled files, followed by the camera, over a sky and a ridge of hills, with
 * a jump sound and a looping music; everything wired by {@code composition} ({@link GameWiring}, {@link WorldScene}).
 *
 * <p>
 * Usage: {@link #create(Platform, RenderBackend, Resources, LoopConfig, Clock, Log)} with
 * {@link #createResources()}; the input adapters and the audio backend are created with {@link #getInbox()}, the
 * input adapter attached to {@link #getInput()}, the audio backend given to {@link #attachAudio(AudioBackend)}; then
 * {@link #start()}, and {@link #close()} once the loop has stopped. Keys: A and D or the arrows to run, the space bar,
 * W or up to jump, escape to quit, read at the end of each step by the {@link LoopHook} of the wiring, whatever the
 * scene. The game owns its level, images and sounds and releases them on close; the platform, the render
 * backend and the audio backend belong to the launcher.
 * </p>
 */
public final class PlatformGameExample
{
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height, in pixels. */
    public static final int HEIGHT = 180;
    /** View width, in meters: 16 pixels per meter, one tile per meter. */
    public static final double VIEW_WIDTH = 20.0;
    /** The object type of the start of the hero in the level. */
    public static final String START_OBJECT = "player";

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 256;
    /** Size of the hero sprite, in pixels. */
    private static final int SPRITE = 16;
    /** Pivot of the hero sprite, its center, in pixels. */
    private static final float PIVOT = 8.0F;
    /** Half the height of the hero sprite, in meters. */
    private static final double SPRITE_HALF = 0.5;

    /**
     * Creates the resources of the example: its packaged level, images and sounds.
     *
     * @return The resources.
     */
    public static Resources createResources()
    {
        return HillsFiles.createResources();
    }

    /**
     * Creates the game: the wiring, the level, the world and the camera; the hero stands at the start of the level.
     *
     * @param platform The platform, configured with a frame of {@link #WIDTH} by {@link #HEIGHT} and not started.
     * @param backend The render backend of the platform.
     * @param resources The resources, from {@link #createResources()}.
     * @param config The loop configuration.
     * @param clock The time source of the loop.
     * @param log The log.
     * @return The game, not started.
     */
    public static PlatformGameExample create(Platform platform,
                                             RenderBackend backend,
                                             Resources resources,
                                             LoopConfig config,
                                             Clock clock,
                                             Log log)
    {
        final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, config, clock, log);
        return new PlatformGameExample(wiring,
                                       new HillsAssets(resources, backend.getTextureStore()),
                                       new HillsSounds(resources));
    }

    /** The loop wiring. */
    private final GameWiring wiring;
    /** The level and images. */
    private final HillsAssets assets;
    /** The sounds. */
    private final HillsSounds sounds;
    /** The input state of the player. */
    private final InputState input = new InputState(HillsControl.BINDINGS);
    /** The world of the hero. */
    private final HillsHero hero;
    /** The camera. */
    private final HillsCamera camera;

    /**
     * Creates the game.
     *
     * @param wiring The loop wiring.
     * @param assets The level and images.
     * @param sounds The sounds.
     */
    private PlatformGameExample(GameWiring wiring, HillsAssets assets, HillsSounds sounds)
    {
        this.wiring = wiring;
        this.assets = assets;
        this.sounds = sounds;
        final TiledObject start = assets.getLevel().getObjects(START_OBJECT).get(0);
        hero = new HillsHero(input, start.x(), start.y());
        camera = new HillsCamera(hero, assets.getLevel().map());
        wiring.addInput(input);
        wiring.setLoopHook(HillsControl.createQuit(input, wiring));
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
     * Attaches the audio backend: the music plays from the start, the jumps sound, and the audio pauses in the
     * background.
     *
     * @param backend The audio backend, created with {@link #getInbox()}.
     */
    public void attachAudio(AudioBackend backend)
    {
        wiring.attachAudio(sounds.attach(backend));
    }

    /**
     * Starts the game: the level scene enters at the first frame. Returns when the loop stops, or at once, as the
     * platform documents.
     */
    public void start()
    {
        final WorldSceneBuilder builder = WorldScene.builder(wiring.getCommands(),
                                                             hero.getWorld(),
                                                             camera.getViews())
                                                    .tileMap(assets.getLevel().map(), hero.getCollision())
                                                    .background(assets.createSky())
                                                    .background(assets.createRidge())
                                                    .music(sounds.getAudio(), sounds.getMusic())
                                                    .onStep(stepSeconds -> react())
                                                    .layers(this::renderHero);
        wiring.start(builder.build());
    }

    /**
     * Stops the loop at the end of the current frame.
     */
    public void stop()
    {
        wiring.stop();
    }

    /**
     * Leaves the scene and releases the level, images and sounds; once the loop has stopped.
     */
    public void close()
    {
        wiring.close();
        sounds.release();
        assets.release();
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return camera.getCamera();
    }

    /**
     * Returns the state of the hero.
     *
     * @return The state at the last step.
     */
    public State getState()
    {
        final Transformable transformable = hero.getTransformable();
        return new State(transformable.getX(),
                         transformable.getY() - HillsHero.HEIGHT / 2.0,
                         hero.isGrounded(),
                         hero.getJumps(),
                         hero.getLandings());
    }

    /**
     * Counts the jumps and landings of the step, and plays the jump sound on a take-off.
     */
    private void react()
    {
        if (hero.react())
        {
            sounds.playJump();
        }
    }

    /**
     * Draws the hero in a view, interpolated between its last two steps, facing its run.
     *
     * @param commands The command buffer.
     * @param frame The frame of the view.
     */
    private void renderHero(CommandBuffer commands, ViewFrame frame)
    {
        final Transformable transformable = hero.getTransformable();
        final double alpha = frame.getAlpha();
        final double x = transformable.getX(alpha);
        final double y = transformable.getY(alpha);
        final double center = y - HillsHero.HEIGHT / 2.0 + SPRITE_HALF;
        final ViewTransform transform = frame.getTransform();
        final int facing = hero.getFacing();
        assets.getHero()
              .draw(commands, 0, 0, SPRITE, SPRITE)
              .position((float) transform.toScreenX(x), (float) transform.toScreenY(center))
              .pivot(PIVOT, PIVOT)
              .scale((float) facing, 1.0F);
    }

    /**
     * The state of the hero.
     *
     * @param x The horizontal center, in meters.
     * @param bottom The bottom of the collision box, in meters.
     * @param grounded {@code true} if standing on a floor.
     * @param jumps The jumps since the start.
     * @param landings The landings since the start, the first one at the start included.
     */
    public record State(double x, double bottom, boolean grounded, int jumps, int landings)
    {
        // Value type of the example.
    }
}
