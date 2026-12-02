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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * The frame of a game of the showcase on any platform: its render commands, its display options, its scenes (a menu
 * and a game) and its loop (ADR-0104, ADR-0112).
 *
 * <p>
 * Each update step first runs the input of the game (it advances its input state), then updates the active scene;
 * each frame clears the render commands, lets the scene add its own, and presents them. A game extends this class with
 * what it shares between its scenes (settings, input, images, sounds), creates its scenes, then
 * {@link #open(RenderBackend, Clock, Log, Runnable, Scene, Scene)} the loop with the menu active. Runtime thread only,
 * but for the creation and {@link #close()}, on the thread that runs the platform.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ShowcaseGame implements Showcase
{
    /** The platform. */
    private final Platform platform;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Display options. */
    private final DisplayOptions display;
    /** The render backend, once open. */
    private RenderBackend renderer;
    /** Scenes of the game. */
    private final SceneManager scenes = new SceneManager();
    /** Text drawer, once the font is set. */
    private GameText text;
    /** The loop, once open. */
    private GameLoop loop;
    /** The menu, once open. */
    private Scene menu;
    /** The game scene, once open. */
    private Scene match;
    /** The time of the last frames, once open. */
    private FrameTimes frames;

    /**
     * Creates the frame of a game.
     *
     * @param platform The platform, with the render backend attached, not started.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @param capacity The initial capacity of the render commands, above the busiest frame.
     */
    protected ShowcaseGame(Platform platform, int width, int height, int capacity)
    {
        this.platform = platform;
        commands = new CommandBuffer(width, height, capacity);
        display = new DisplayOptions(platform, width, height);
    }

    /**
     * Creates the loop, the menu active once it starts.
     *
     * @param renderer The render backend.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @param input The input of the game, run first at each update step.
     * @param menu The menu.
     * @param match The game scene.
     */
    protected final void open(RenderBackend renderer, Clock clock, Log log, Runnable input, Scene menu, Scene match)
    {
        this.renderer = renderer;
        final FrameTimes times = new FrameTimes(clock, FrameTimes.DEFAULT_CAPACITY);
        frames = times;
        loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step ->
        {
            times.begin();
            input.run();
            scenes.update(step);
        }, (alpha, delta) ->
        {
            times.begin();
            commands.clear();
            scenes.render(alpha, delta);
            renderer.present(commands);
            times.end();
        });
        this.menu = menu;
        this.match = match;
        scenes.switchTo(menu);
    }

    /**
     * Sets the font of the text of the game, once its images are loaded.
     *
     * @param font The font, with the layer of the text.
     */
    protected final void setFont(BitmapFont font)
    {
        text = new GameText(font, commands);
    }

    /**
     * Releases the images and sounds of the game; called once by {@link #close()}.
     */
    protected abstract void release();

    /**
     * Goes to the menu, at the end of the current step.
     */
    public final void showMenu()
    {
        scenes.switchTo(menu);
    }

    /**
     * Goes to the game scene, at the end of the current step.
     */
    public final void showMatch()
    {
        scenes.switchTo(match);
    }

    /**
     * Quits the game: the loop stops after the current iteration.
     */
    public final void quit()
    {
        loop.stop();
    }

    /**
     * Slows down or speeds up the update steps of the game, for a slow motion: the loop runs fewer or more steps for
     * the same real time, each with the same constant step, and the frames keep their rate.
     *
     * @param scale The time scale, {@code 1} for the normal speed, within the range of the loop
     *            ({@link GameLoop#setTimeScale(double)}).
     * @throws IllegalArgumentException If the scale is outside the range of the loop.
     */
    public final void setTimeScale(double scale)
    {
        loop.setTimeScale(scale);
    }

    /**
     * Returns the render commands of the frame.
     *
     * @return The commands.
     */
    public final CommandBuffer getCommands()
    {
        return commands;
    }

    /**
     * Returns the text drawer.
     *
     * @return The text, once the font is set.
     */
    public final GameText getText()
    {
        return text;
    }

    /**
     * Returns the display options.
     *
     * @return The display options.
     */
    public final DisplayOptions getDisplay()
    {
        return display;
    }

    /**
     * Returns the scenes.
     *
     * @return The scenes.
     */
    public final SceneManager getScenes()
    {
        return scenes;
    }

    @Override
    public final Inbox getInbox()
    {
        return loop.getInbox();
    }

    @Override
    public final FrameTimes getFrameTimes()
    {
        return frames;
    }

    @Override
    public final void enableCrt()
    {
        display.enableCrt(renderer);
    }

    @Override
    public final void start()
    {
        platform.start(loop, loop.getInbox());
    }

    @Override
    public final void close()
    {
        scenes.clear();
        release();
    }
}
