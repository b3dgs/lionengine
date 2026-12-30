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
package com.b3dgs.lionengine.showcase.ridge.app;

import java.util.List;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.app.audio.Sounds;
import com.b3dgs.lionengine.showcase.ridge.app.hud.Hud;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.showcase.ridge.app.replay.Shelf;
import com.b3dgs.lionengine.showcase.ridge.app.save.Settings;
import com.b3dgs.lionengine.showcase.ridge.app.stage.Stage;

/**
 * Windfall Ridge on any platform, and what its scenes share: the settings, the input, the data of the rules, the
 * stage, the display and the sounds, over the frame of a {@link ShowcaseGame} (REQ-DOC-001).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input, then updates the active scene (the menu or a match). The maps,
 * the catalog and the images are loaded once, here, on the thread that creates the game, and released when the game
 * ends; nothing the image cache confines to that thread is done while the loop runs. The platform, the render backend,
 * the input devices and the audio backend are given by the caller: {@link WindfallRidge} uses the desktop ones, the
 * tests the headless ones, with the same game code.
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
    private static final String NAME = "ridge";

    /**
     * Returns the actions the game declares, those of its default bindings: the editor launcher of the game gives them
     * to the editor, which checks a bindings file of the game against them (ADR-0342).
     *
     * @return The actions.
     * @since 11.0.0
     */
    public static List<Action> getActions()
    {
        return Controls.getActions();
    }

    /**
     * Creates the game on a platform, with its menu active once the loop starts.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @return The game.
     */
    public static Game create(GameContext context)
    {
        return create(context, Assets.createResources());
    }

    /**
     * Creates the game on a platform with its files read from given resources, with its menu active once the loop
     * starts: on Android, the assets of the application (ADR-0145).
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources serving the game files under their keys, such as {@code fonts/proportional.fnt}.
     * @return The game.
     */
    public static Game create(GameContext context, Resources resources)
    {
        final Game game = new Game(context, resources);
        game.attract = new Attract(game);
        game.duels = new Duels(game);
        game.replay = new ReplayScene(game);
        game.open(game.controls::advance, MenuScene.create(game), new PlayScene(game));
        return game;
    }

    /** Game options. */
    private final Settings settings = new Settings();
    /** Input. */
    private final Controls controls = new Controls();
    /** The source of the seeds of the matches. */
    private final RandomSource random;
    /** The parts that hold files. */
    private final Parts parts;
    /** The time, for the network. */
    private final Clock time;
    /** The platform, for the network. */
    private final Platform platform;
    /** Where to tell what goes wrong. */
    private final Log log;
    /** Where the last match is watched, created with the scenes. */
    private ReplayScene replay;
    /** The matches over the network, created with the scenes. */
    private Duels duels;
    /** Match behind the menu, created with the scenes, once the game is built. */
    private Attract attract;

    /**
     * Creates the game and loads its files.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources of the files.
     */
    private Game(GameContext context, Resources resources)
    {
        super(context, resources);

        time = context.getClock();
        platform = context.getPlatform();
        log = context.getOptions().log();
        random = new RandomSource(time.nanoTime());
        parts = Parts.create(resources, getTextures());
        setFont(parts.assets().getFont(), Layers.TEXT);
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    /**
     * Plays the sounds and the music through the output of the platform.
     *
     * @param backend The audio output of the platform.
     */
    @Override
    public void attach(AudioBackend backend)
    {
        parts.sounds().attach(backend);
        attachAudio(parts.sounds().getAudio());
        applyVolumes();
    }

    /**
     * Assigns the built-in device to the players: on Android, the vibrator of the phone.
     *
     * @param device The built-in device.
     */
    @Override
    public void attachBuiltIn(InputDevice device)
    {
        controls.attachBuiltIn(device);
    }

    /**
     * Gives every gamepad to the crew whose turn it is and to the menu.
     *
     * @param slots The gamepad slots.
     */
    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        controls.attachGamepads(slots);
    }

    @Override
    protected void release()
    {
        duels.close();
        parts.release();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, settings);
        replay.getShelf().open(store);
        applyVolumes();
        applyRumble();
    }

    /**
     * Plays the game by touch (ADR-0145): a finger pulls the shot and taps the crops, two show the whole map, and
     * buttons drive and pause. Called once, before the start.
     */
    @Override
    public void enableTouch()
    {
        controls.enableTouch();
        parts.hud().setRaised(true);
    }

    /**
     * Offers the matches over the local network, encrypted, where the platform opens a socket: not in a web page.
     * Called once, before the start.
     */
    public void enableNetwork()
    {
        duels.enable();
    }

    /**
     * Applies the volumes of the settings.
     */
    void applyVolumes()
    {
        parts.sounds().setVolumes(settings.getMusic(), settings.getEffects(), Settings.MAX_VOLUME);
    }

    /**
     * Applies the rumble option of the settings.
     */
    void applyRumble()
    {
        controls.setRumble(settings.isRumble());
    }

    /**
     * Shows the last match again.
     */
    void showReplay()
    {
        getScenes().switchTo(replay);
    }

    /**
     * Returns the last match.
     *
     * @return The shelf that keeps it.
     */
    Shelf getShelf()
    {
        return replay.getShelf();
    }

    /**
     * Returns the matches over the network.
     *
     * @return The duels.
     */
    Duels getDuels()
    {
        return duels;
    }

    /**
     * Returns the time.
     *
     * @return The clock of the loop.
     */
    Clock getTime()
    {
        return time;
    }

    /**
     * Returns the platform.
     *
     * @return The platform.
     */
    Platform getPlatform()
    {
        return platform;
    }

    /**
     * Returns where to tell what goes wrong.
     *
     * @return The log.
     */
    Log getLog()
    {
        return log;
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
     * Returns the source of the seeds of the matches.
     *
     * @return The random source.
     */
    RandomSource getRandom()
    {
        return random;
    }

    /**
     * Returns the font and the fills.
     *
     * @return The assets.
     */
    Assets getAssets()
    {
        return parts.assets();
    }

    /**
     * Returns the maps and the catalog the matches are played over.
     *
     * @return The data.
     */
    RidgeData getData()
    {
        return parts.data();
    }

    /**
     * Returns the stage.
     *
     * @return The stage.
     */
    Stage getStage()
    {
        return parts.stage();
    }

    /**
     * Returns the display.
     *
     * @return The display.
     */
    Hud getHud()
    {
        return parts.hud();
    }

    /**
     * Returns the sounds.
     *
     * @return The sounds.
     */
    Sounds getSounds()
    {
        return parts.sounds();
    }

    /**
     * Returns the match behind the menu.
     *
     * @return The attract mode.
     */
    Attract getAttract()
    {
        return attract;
    }
}
