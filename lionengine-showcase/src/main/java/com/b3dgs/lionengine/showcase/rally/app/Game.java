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
package com.b3dgs.lionengine.showcase.rally.app;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.rally.Match;
import com.b3dgs.lionengine.showcase.rally.Settings;

/**
 * Neon Rally on any platform, and what its scenes share: the settings, the input, the images, the sounds and the
 * court, over the frame of a {@link ShowcaseGame} (REQ-DOC-001).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input, then updates the active scene (the menu or a match). The images
 * and sounds are loaded once and released when the game ends, so going from the menu to a match and back loads
 * nothing. The platform, the render backend, the input devices and the audio backend are given by the caller:
 * {@link NeonRally} uses the desktop ones, the tests the headless ones, with the same game code.
 * </p>
 *
 * @since 11.0.0
 */
public final class Game extends ShowcaseGame
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 640;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 360;

    /** Name of the game: its package, the folder of its settings file. */
    private static final String NAME = "rally";
    /** Volume of the music, in percent, below the other sounds. */
    private static final int MUSIC_VOLUME = 45;
    /** Largest volume, in percent, the one of the other sounds. */
    private static final int MAX_VOLUME = 100;
    /** Events of a match with a sound, the most important first. */
    private static final int[] EVENTS =
    {
        Match.EVENT_GOAL, Match.EVENT_HIT, Match.EVENT_WALL
    };
    /** Sounds of the events, in the same order. */
    private static final ResourceKey[] EFFECTS =
    {
        Assets.GOAL, Assets.HIT, Assets.WALL
    };
    /** Initial capacity of the render commands, above the busiest frame (the menu). */
    private static final int COMMANDS = 512;

    /**
     * Returns the actions the game declares, those of its default bindings: the editor launcher of the game gives them
     * to the editor, which checks a bindings file of the game against them (ADR-0342).
     *
     * @return The actions.
     * @since 11.0.0
     */
    public static List<Action> getActions()
    {
        return Controls.bindings(new Settings()).getActions();
    }

    /**
     * Creates the game on a platform, with its menu active once the loop starts.
     *
     * @param platform The platform, not started; the game attaches the render backend to it.
     * @param renderer The render backend.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @param seed The seed of the computer opponent.
     * @return The game.
     */
    public static Game create(Platform platform, RenderBackend renderer, Clock clock, Log log, long seed)
    {
        return create(platform, renderer, Assets.createResources(), clock, log, seed);
    }

    /**
     * Creates the game on a platform with its files read from given resources, with its menu active once the loop
     * starts: on Android, the assets of the application (ADR-0145).
     *
     * @param platform The platform, not started; the game attaches the render backend to it.
     * @param renderer The render backend.
     * @param resources The resources serving the game files under their keys, such as {@code fonts/proportional.fnt}.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @param seed The seed of the computer opponent.
     * @return The game.
     */
    public static Game create(Platform platform,
                              RenderBackend renderer,
                              Resources resources,
                              Clock clock,
                              Log log,
                              long seed)
    {
        final Game game = new Game(platform, renderer, resources, clock, log);
        final Runnable input = game.controls::advance;
        game.open(input, new MenuScene(game), new MatchScene(game, seed));
        return game;
    }

    /** Game options. */
    private final Settings settings = new Settings();
    /** Input. */
    private final Controls controls = new Controls(settings);
    /** Images. */
    private final Assets assets;
    /** Sounds. */
    private final GameSounds sounds;
    /** View of the court. */
    private final Court court;
    /** Sparks of the contacts of the ball. */
    private final Sparks sparks;

    /**
     * Creates the game and loads the images.
     *
     * @param platform The platform.
     * @param renderer The render backend of the platform.
     * @param resources The resources of the files.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     */
    private Game(Platform platform, RenderBackend renderer, Resources resources, Clock clock, Log log)
    {
        super(platform, renderer, resources, COMMANDS, clock, log);
        assets = new Assets(resources, renderer.getTextureStore());
        sounds = new GameSounds(resources, Assets.MUSIC, Assets.MENU, EVENTS, EFFECTS);
        setFont(assets.getFont(), Assets.TEXT_LAYER);
        court = new Court(getCommands(), assets, settings);
        sparks = Sparks.create(resources, renderer.getTextureStore());
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, settings);
        controls.apply(settings);
    }

    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        controls.getSeats().attach(slots);
    }

    @Override
    public void attach(AudioBackend backend)
    {
        sounds.attach(backend);
        sounds.setVolumes(MUSIC_VOLUME, MAX_VOLUME, MAX_VOLUME);
        attachAudio(sounds.getAudio());
    }

    @Override
    protected void release()
    {
        sparks.release();
        sounds.release();
        assets.release();
    }

    /**
     * Switches between the horizontal and the vertical view: the keys of the paddles follow it.
     */
    void rotateView()
    {
        settings.rotate();
        controls.apply(settings);
    }

    /**
     * Returns the game options.
     *
     * @return The settings.
     */
    Settings getSettings()
    {
        return settings;
    }

    /**
     * Returns the input.
     *
     * @return The controls.
     */
    Controls getControls()
    {
        return controls;
    }

    /**
     * Returns the images.
     *
     * @return The assets.
     */
    Assets getAssets()
    {
        return assets;
    }

    /**
     * Returns the sounds.
     *
     * @return The sounds.
     */
    GameSounds getSounds()
    {
        return sounds;
    }

    /**
     * Returns the arena: the court in its view, the background, the animations and the effects.
     *
     * @return The court.
     */
    Court getCourt()
    {
        return court;
    }

    /**
     * Returns the sparks of the contacts of the ball.
     *
     * @return The sparks.
     */
    Sparks getSparks()
    {
        return sparks;
    }
}
