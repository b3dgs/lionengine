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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Neon Rally on any platform: the wiring of the loop, the scenes and their shared context (REQ-DOC-001).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input state, then updates the active scene (the menu or a match); each
 * frame clears the render commands, lets the scene add its own, and presents them. The platform, the render backend,
 * the input devices and the audio backend are given by the caller: {@link NeonRally} uses the desktop ones, the tests
 * the headless ones, with the same game code.
 * </p>
 *
 * <p>
 * Use: {@link #create(Platform, RenderBackend, Clock, Log, long)}, attach the input devices to {@link #getInput()}
 * and the audio backend with {@link #attach(AudioBackend)}, then {@link #run()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class Game
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 640;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 360;

    /** Initial capacity of the render commands, above the busiest frame (the menu). */
    private static final int COMMANDS = 512;

    /**
     * Creates the game on a platform, with its menu active once the loop starts.
     *
     * @param platform The platform, with the render backend attached, not started.
     * @param renderer The render backend.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @param seed The seed of the computer opponent.
     * @return The game.
     */
    public static Game create(Platform platform, RenderBackend renderer, Clock clock, Log log, long seed)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, COMMANDS);
        final SceneManager scenes = new SceneManager();
        final Context context = new Context(platform, renderer.getTextureStore(), commands, scenes);
        final Controls controls = context.getControls();
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step ->
        {
            controls.advance();
            context.getCourt().update(step);
            scenes.update(step);
        }, (alpha, delta) ->
        {
            commands.clear();
            scenes.render(alpha, delta);
            renderer.present(commands);
        });
        final MenuScene menu = new MenuScene(context);
        final MatchScene match = new MatchScene(context, seed);
        context.attach(loop, menu, match);
        scenes.switchTo(menu);
        return new Game(platform, loop, scenes, context);
    }

    /** The platform. */
    private final Platform platform;
    /** The loop. */
    private final GameLoop loop;
    /** The scenes. */
    private final SceneManager scenes;
    /** What the scenes share. */
    private final Context context;

    /**
     * Creates the game.
     *
     * @param platform The platform.
     * @param loop The loop.
     * @param scenes The scenes.
     * @param context What the scenes share.
     */
    private Game(Platform platform, GameLoop loop, SceneManager scenes, Context context)
    {
        this.platform = platform;
        this.loop = loop;
        this.scenes = scenes;
        this.context = context;
    }

    /**
     * Returns the action state the input devices are attached to.
     *
     * @return The input state of the keyboard and the mouse.
     */
    public InputState getInput()
    {
        return context.getControls().getState();
    }

    /**
     * Returns the inbox of the loop, given to the input devices and the audio backend.
     *
     * @return The inbox.
     */
    public Inbox getInbox()
    {
        return loop.getInbox();
    }

    /**
     * Attaches the audio backend and loads the sounds, before the start.
     *
     * @param backend The audio backend, {@code null} to play silently.
     */
    public void attach(AudioBackend backend)
    {
        context.attach(backend);
    }

    /**
     * Starts the platform with the loop. On the desktop the call returns when the window is closed or the player quits;
     * on the headless platform it returns at once, and the test runs the frames.
     */
    public void start()
    {
        platform.start(loop, loop.getInbox());
    }

    /**
     * Exits the active scene and releases the images and sounds; called once, after the loop has ended.
     */
    public void close()
    {
        scenes.clear();
        context.release();
    }

    /**
     * Runs the game until the window is closed or the player quits, then releases it.
     */
    public void run()
    {
        try
        {
            start();
        }
        finally
        {
            close();
        }
    }

    /**
     * Returns what the scenes share, for the tests.
     *
     * @return The context.
     */
    Context getContext()
    {
        return context;
    }

    /**
     * Returns the scenes, for the tests.
     *
     * @return The scenes.
     */
    SceneManager getScenes()
    {
        return scenes;
    }
}
