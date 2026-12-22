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
package com.b3dgs.lionengine.showcase.coast.app;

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
import com.b3dgs.lionengine.showcase.Rumbles;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.coast.Race;

/**
 * Copper Coast on any platform, and what its scenes share: the settings, the input, the images, the sounds and the
 * road behind the menu, over the frame of a {@link ShowcaseGame} (REQ-DOC-001, ADR-0455).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input, then updates the active scene (the menu or a run). The images
 * and the sounds are loaded once, here, on the thread that creates the game, and released when the game ends; nothing
 * the image cache confines to that thread is done while the loop runs. The platform, the render backend, the input
 * devices and the audio backend are given by the caller: {@link CopperCoast} uses the desktop ones, the tests the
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
    private static final String NAME = "coast";
    /** Initial capacity of the render commands, above the busiest frame. */
    private static final int COMMANDS = 2048;
    /** Events with a sound, by priority. */
    private static final int[] EVENTS =
    {
        Race.EVENT_GOAL,
        Race.EVENT_OVER,
        Race.EVENT_TIME_UP,
        Race.EVENT_CRASH,
        Race.EVENT_CHECKPOINT,
        Race.EVENT_GO,
        Race.EVENT_COUNT,
        Race.EVENT_TURBO,
        Race.EVENT_BUMP,
        Race.EVENT_CLOSE,
        Race.EVENT_WARN
    };
    /** Sounds of the events, in the same order. */
    private static final ResourceKey[] EFFECTS =
    {
        Assets.GOAL,
        Assets.OVER,
        Assets.TIME_UP,
        Assets.CRASH,
        Assets.CHECKPOINT,
        Assets.GO,
        Assets.BEEP,
        Assets.TURBO,
        Assets.BUMP,
        Assets.PASS,
        Assets.WARN
    };

    /**
     * Returns the actions the game declares, those of its default bindings: the editor launcher of the game gives them
     * to the editor, which checks a bindings file of the game against them (ADR-0342).
     *
     * @return The actions.
     * @since 11.0.0
     */
    public static List<Action> getActions()
    {
        return Controls.bindings().getActions();
    }

    /**
     * Creates the game on a platform, with its menu active once the loop starts.
     *
     * @param platform The platform, not started; the game attaches the render backend to it.
     * @param renderer The render backend.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @return The game.
     */
    public static Game create(Platform platform, RenderBackend renderer, Clock clock, Log log)
    {
        return create(platform, renderer, Assets.createResources(), clock, log);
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
     * @return The game.
     */
    public static Game create(Platform platform,
                              RenderBackend renderer,
                              Resources resources,
                              Clock clock,
                              Log log)
    {
        final Game game = new Game(platform, renderer, resources, clock, log);
        game.attract = new Attract(game);
        game.open(game.controls::advance, MenuScene.create(game), new PlayScene(game));
        return game;
    }

    /** Game options. */
    private final Settings settings = new Settings();
    /** Input. */
    private final Controls controls = new Controls();
    /** Images. */
    private final Assets assets;
    /** Sounds. */
    private final GameSounds sounds;
    /** Loops of the engine and of the tyres. */
    private final Motor motor;
    /** Road rolling behind the menu, created with the scenes, once the game is built. */
    private Attract attract;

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
        motor = new Motor(resources);
        setFont(assets.getFont(), Assets.TEXT_LAYER);
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    @Override
    public void attach(AudioBackend backend)
    {
        sounds.attach(backend);
        attachAudio(sounds.getAudio());
        motor.attach(sounds.getAudio());
        applyVolumes();
    }

    /**
     * Adds the built-in device to the rumble: on Android, the vibrator of the phone.
     *
     * @param device The built-in device.
     */
    @Override
    public void attachBuiltIn(InputDevice device)
    {
        controls.getRumbles().add(device);
    }

    /**
     * Attaches the first gamepad slot to the player: its left stick or its pad steers, its triggers or its buttons
     * accelerate and brake, and it moves in the menu; a gamepad plugged in later simply starts to play (ADR-0138) and
     * hides the touch buttons. The slot also rumbles.
     *
     * @param slots The gamepad slots, in order; the first one plays, the others are left unattached.
     */
    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        if (!slots.isEmpty())
        {
            slots.get(0).attach(getInput());
            controls.setGamepad(slots.get(0));
            controls.getRumbles().add(slots.get(0));
        }
    }

    /**
     * Plays the game by touch (ADR-0145): five buttons on the frame steer, brake, fire the turbo and pause, and the
     * throttle opens by itself.
     */
    @Override
    public void enableTouch()
    {
        controls.enableTouch();
    }

    @Override
    protected void release()
    {
        motor.release();
        sounds.release();
        assets.release();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, settings);
        applyRumble();
    }

    /**
     * Applies the volumes of the settings.
     */
    void applyVolumes()
    {
        sounds.setVolumes(settings.getMusic(), settings.getEffects(), Settings.MAX_VOLUME);
    }

    /**
     * Applies the rumble option of the settings.
     */
    void applyRumble()
    {
        controls.getRumbles().setEnabled(settings.isRumble());
    }

    /**
     * Returns the rumble.
     *
     * @return The rumble.
     */
    Rumbles getRumbles()
    {
        return controls.getRumbles();
    }

    /**
     * Keeps the best score in the settings, never lowered.
     *
     * @param score The score of a run ended.
     */
    void keepBest(int score)
    {
        settings.setBest(Math.max(settings.getBest(), score));
    }

    /**
     * Returns the best score, kept in the settings file.
     *
     * @return The best score of the runs ended, {@code 0} before the first one.
     */
    int getBest()
    {
        return settings.getBest();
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
     * Returns the loops of the engine and of the tyres.
     *
     * @return The motor.
     */
    Motor getMotor()
    {
        return motor;
    }

    /**
     * Returns the road rolling behind the menu.
     *
     * @return The attract mode.
     */
    Attract getAttract()
    {
        return attract;
    }
}
