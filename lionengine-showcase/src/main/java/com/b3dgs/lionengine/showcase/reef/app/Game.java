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
package com.b3dgs.lionengine.showcase.reef.app;

import java.util.List;

import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.ShowcaseGame;

/**
 * Pearl Puff on any platform, and what its scenes share: the settings, the input, the images, the sounds and the
 * animated background, over the frame of a {@link ShowcaseGame} (REQ-DOC-001, ADR-0112).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input, then updates the active scene (the menu or a game). The images
 * and sounds are loaded once, here, on the thread that creates the game, and released when the game ends; nothing the
 * image cache confines to that thread is done while the loop runs. The platform, the render backend, the input devices
 * and the audio backend are given by the caller: {@link PearlPuff} uses the desktop ones, the tests the headless ones,
 * with the same game code.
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
    private static final String NAME = "reef";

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
     * @param context What the launcher gives the game, its wiring not started.
     * @param seed The seed of the first game; each next game takes the next one.
     * @return The game.
     */
    public static Game create(GameContext context, long seed)
    {
        return create(context, Assets.createResources(), seed);
    }

    /**
     * Creates the game on a platform with its files read from given resources, with its menu active once the loop
     * starts: on Android, the assets of the application (ADR-0145).
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources serving the game files under their keys, such as {@code fonts/proportional.fnt}.
     * @param seed The seed of the first game; each next game takes the next one.
     * @return The game.
     */
    public static Game create(GameContext context, Resources resources, long seed)
    {
        final Game game = new Game(context, resources);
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
    /** Animated background. */
    private final Backdrop backdrop;

    /**
     * Creates the game and loads the images.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources of the files.
     */
    private Game(GameContext context, Resources resources)
    {
        super(context, resources);
        assets = new Assets(resources, getTextures());
        sounds = Sounds.create(resources);
        setFont(assets.getFont(), Layers.TEXT);
        backdrop = new Backdrop(assets, getCommands());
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
        attachAudio(sounds.getAudio());
        applyVolumes();
    }

    @Override
    public void enableTouch()
    {
        controls.enableTouch();
    }

    @Override
    protected void release()
    {
        sounds.release();
        assets.release();
    }

    /**
     * Applies the volumes of the settings.
     */
    void applyVolumes()
    {
        sounds.setVolumes(settings.getMusic(), settings.getEffects(), Settings.MAX_VOLUME);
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
     * Returns the animated background.
     *
     * @return The backdrop.
     */
    Backdrop getBackdrop()
    {
        return backdrop;
    }
}
