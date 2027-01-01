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
package com.b3dgs.lionengine.showcase.fell.app;

import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.app.audio.Sounds;
import com.b3dgs.lionengine.showcase.fell.app.figure.Figures;
import com.b3dgs.lionengine.showcase.fell.app.hud.Hud;
import com.b3dgs.lionengine.showcase.fell.app.input.Controls;
import com.b3dgs.lionengine.showcase.fell.app.input.PadButtons;
import com.b3dgs.lionengine.showcase.fell.app.input.PlayerKeys;
import com.b3dgs.lionengine.showcase.fell.app.save.Gore;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * Crimson Fell on any platform, and what its scenes share: the settings, the input, the stage, the soldiers, the
 * display and the sounds, over the frame of a {@link ShowcaseGame} (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input, then updates the active scene (the menu or a match). The images
 * and the sounds are loaded once, here, on the thread that creates the game, and released when the game ends; nothing
 * the image cache confines to that thread is done while the loop runs. The platform, the render backend, the input
 * devices and the audio backend are given by the caller: {@link CrimsonFell} uses the desktop ones, the tests the
 * headless ones, with the same game code.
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
    private static final String NAME = "fell";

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
        game.open(game.controls::advance, MenuScene.create(game), new PlayScene(game));
        return game;
    }

    /** Game options. */
    private final Settings settings = new Settings(PlayerKeys.create(), PadButtons.create(), PadButtons.create());
    /** Input. */
    private final Controls controls = new Controls(settings.getKeys(),
                                                   settings.getButtons(Side.LEFT),
                                                   settings.getButtons(Side.RIGHT));
    /** The source of the seeds of the matches and of the loadouts drawn. */
    private final RandomSource random;
    /** The parts that hold files: the font and the fills, the stage, the soldiers, the display and the sounds. */
    private final Parts parts;
    /** The weather of the stage, given to the sounds. */
    private final WeatherVoice voice;
    /** The battle far behind the duel. */
    private final FarBattle battle;
    /** The slow motion of a cut and of the last blow of a match. */
    private final SlowMotion slowMotion;
    /** What teaches the special attacks. */
    private final Moves moves;
    /** Duel behind the menu, created with the scenes, once the game is built. */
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

        random = new RandomSource(context.getClock().nanoTime());
        parts = Parts.create(resources, getTextures());
        moves = new Moves(getStrings());
        slowMotion = new SlowMotion(this::setTimeScale);
        voice = WeatherVoice.create(parts.stage(), parts.sounds());
        battle = FarBattle.create(parts.stage(), parts.sounds());
        setFont(parts.assets().getFont(), Layers.TEXT);
        applyGore();
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    /**
     * Plays through an output, and starts the music, which goes on from the menu to a match and back: the streams of
     * the sounds belong to the thread that creates the game, so no scene starts them.
     *
     * @param backend The audio output of the platform.
     */
    @Override
    public void attach(AudioBackend backend)
    {
        parts.sounds().attach(backend);
        attachAudio(parts.sounds().getAudio());
        applyVolumes();
        parts.sounds().startMusic();
    }

    /**
     * Assigns the built-in device to the crimson player, whom it rumbles: on Android, the vibrator of the phone.
     *
     * @param device The built-in device.
     */
    @Override
    public void attachBuiltIn(InputDevice device)
    {
        controls.attachBuiltIn(device);
    }

    /**
     * Gives the gamepad slots to the players, as their settings say (ADR-0521); each one also plays the menu.
     *
     * @param slots The gamepad slots, in order; those after the second one are left unattached.
     */
    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        controls.attachGamepads(slots);
    }

    /**
     * Plays the game by touch (ADR-0145, ADR-0640): a player against the computer walks and aims with the left thumb,
     * attacks, blocks and hops with the right one, and has a pause button.
     */
    @Override
    public void enableTouch()
    {
        controls.enableTouch();
    }

    @Override
    protected void release()
    {
        parts.release();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, settings);
        controls.apply();
        applyDevices();
        applyRumble();
        applyGore();
        applyVolumes();
    }

    /**
     * Applies the volumes of the settings.
     */
    void applyVolumes()
    {
        parts.sounds().setVolumes(settings.getMusic(), settings.getEffects(), Settings.MAX_VOLUME);
    }

    /**
     * Gives each player what the settings say it plays with.
     */
    void applyDevices()
    {
        for (final Side side : Side.values())
        {
            switch (settings.getDevice(side))
            {
                case KEYBOARD -> controls.setKeyboard(side);
                case PAD_1 -> controls.setGamepad(side, 0);
                case PAD_2 -> controls.setGamepad(side, 1);
                default -> controls.setAuto(side);
            }
        }
    }

    /**
     * Applies the rumble option of the settings.
     */
    void applyRumble()
    {
        controls.setRumble(settings.isRumble());
    }

    /**
     * Starts the stage of a match, or of the duel behind the menu, in the weather of the settings.
     *
     * @param seed The seed of the match.
     */
    void startStage(long seed)
    {
        applyWeather();
        getStage().start(seed);
    }

    /**
     * Gives the stage the weather of the settings: a stage that runs comes to it by a fade, its hour going on.
     */
    void applyWeather()
    {
        final int kind = switch (settings.getWeather())
        {
            case CLEAR -> Stage.WEATHER_CLEAR;
            case RAIN -> Stage.WEATHER_RAIN;
            case STORM -> Stage.WEATHER_STORM;
            case SNOW -> Stage.WEATHER_SNOW;
            case FOG -> Stage.WEATHER_FOG;
            case DUST -> Stage.WEATHER_DUST;
            default -> Stage.WEATHER_RANDOM;
        };
        getStage().setWeather(kind);
    }

    /**
     * Applies the gore option of the settings.
     */
    void applyGore()
    {
        final Gore gore = settings.getGore();
        parts.figures().setGore(gore.isBlood(), gore.isCuts());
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
     * Returns the source of the seeds of the matches and of the loadouts drawn.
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
     * Returns the stage.
     *
     * @return The stage.
     */
    Stage getStage()
    {
        return parts.stage();
    }

    /**
     * Returns the soldiers.
     *
     * @return The figures.
     */
    Figures getFigures()
    {
        return parts.figures();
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
     * Returns what gives the weather of the stage to the sounds.
     *
     * @return The voice of the weather.
     */
    WeatherVoice getVoice()
    {
        return voice;
    }

    /**
     * Returns what links the battle far behind the duel to the duel and to the sounds.
     *
     * @return The battle.
     */
    FarBattle getBattle()
    {
        return battle;
    }

    /**
     * Returns the slow motion, which drives the time of the loop.
     *
     * @return The slow motion.
     */
    SlowMotion getSlowMotion()
    {
        return slowMotion;
    }

    /**
     * Returns what teaches the special attacks and the counterattack.
     *
     * @return The moves.
     */
    Moves getMoves()
    {
        return moves;
    }

    /**
     * Returns the duel behind the menu.
     *
     * @return The attract mode.
     */
    Attract getAttract()
    {
        return attract;
    }
}
