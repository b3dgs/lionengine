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
package com.b3dgs.lionengine.showcase.meadow;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.LevelObjectKind;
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

/**
 * Fox Hop on any platform, and what its scenes share: the settings, the input, the images, the sounds and the
 * background, over the frame of a {@link ShowcaseGame} (REQ-DOC-001, ADR-0133).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input, then updates the active scene (the menu or a game). The level,
 * the images and the sounds are loaded once, here, on the thread that creates the game, and released when the game
 * ends; nothing the image cache confines to that thread is done while the loop runs. The platform, the render backend,
 * the input devices and the audio backend are given by the caller: {@link FoxHop} uses the desktop ones, the tests the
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
    /** Registry id of a monster placed in the level, an object kind of {@link #getLevelObjects()}. */
    public static final String MONSTER = LevelKinds.MONSTER;

    /** Name of the game: its package, the folder of its settings file. */
    private static final String NAME = "meadow";
    /** Initial capacity of the render commands, above the busiest frame. */
    private static final int COMMANDS = 1024;
    /** Events with a sound, by priority. */
    private static final int[] EVENTS =
    {
        Stage.EVENT_OVER,
        Stage.EVENT_DIE,
        Stage.EVENT_CLEAR,
        Stage.EVENT_LIFE,
        Stage.EVENT_HURT,
        Stage.EVENT_HEART,
        Stage.EVENT_STOMP,
        Stage.EVENT_COIN,
        Stage.EVENT_BUMP,
        Stage.EVENT_JUMP,
        Stage.EVENT_SPLASH
    };
    /** Sounds of the events, in the same order. */
    private static final ResourceKey[] EFFECTS =
    {
        Assets.OVER,
        Assets.DIE,
        Assets.CLEAR,
        Assets.LIFE,
        Assets.HURT,
        Assets.HEART,
        Assets.STOMP,
        Assets.COIN,
        Assets.BUMP,
        Assets.JUMP,
        Assets.SPLASH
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
        return Controls.bindings(new Settings()).getActions();
    }

    /**
     * Returns the object kinds the level places by registry id, with the schemas of their values: the editor launcher
     * of the game gives them to the editor, which checks and imports the objects of the level with them
     * (level-format.md decision 27, ADR-0390). The game creates its monsters through kinds of the same ids and schemas.
     *
     * @return The object kinds, {@link #MONSTER} with its value {@code kind}; their factories read the values, and the
     *         kinds they return refuse to create an object.
     * @since 11.0.0
     */
    public static Registry<LevelObjectKind> getLevelObjects()
    {
        return LevelKinds.create(LevelKinds.NOT_BUILT);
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
        final Runnable input = game::advance;
        game.open(input, new MenuScene(game), new PlayScene(game));
        return game;
    }

    /** Game options. */
    private final Settings settings = new Settings();
    /** Input. */
    private final Controls controls = new Controls(settings);
    /** Debug tools of a development build, {@code null} otherwise. */
    private Probe probe;
    /** In-game editor of a development build, {@code null} otherwise. */
    private Editing editing;
    /** The resources of the files of the game. */
    private final Resources resources;
    /** The store of the saves, {@code null} until the game keeps its settings. */
    private SaveStore store;
    /** Level and images. */
    private final Assets assets;
    /** Sounds. */
    private final GameSounds sounds;
    /** Background. */
    private final Backdrop backdrop;
    /** Colors of the tiles line by line, and the water. */
    private final Raster raster;
    /** Dust of the fox and sparkles of the coins. */
    private final Particles particles;

    /**
     * Creates the game and loads the level and the images.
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
        this.resources = resources;
        assets = new Assets(resources, renderer.getTextureStore());
        sounds = new GameSounds(resources, Assets.MUSIC, Assets.MENU, EVENTS, EFFECTS);
        setFont(assets.getFont());
        backdrop = new Backdrop(assets, getCommands());
        raster = Raster.create(resources, assets, renderer.getTextureStore());
        particles = Particles.create(resources, assets, renderer.getTextureStore());
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        this.store = store;
        keep(store, NAME, settings);
        controls.apply(settings);
        applyRumble();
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
     * Attaches the first gamepad slot to the player: its left stick or its D-pad runs, its button {@code A} jumps, and
     * it drives the menu; a gamepad plugged in later simply starts to play, and hides the virtual buttons
     * while connected. The slot also rumbles (ADR-0202).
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
        if (editing != null)
        {
            editing.exit();
        }
        if (probe != null)
        {
            probe.close();
        }
        sounds.release();
        particles.release();
        raster.close();
        backdrop.close();
        assets.release();
    }

    /**
     * Advances the input and, in a development build, counts the step and toggles the debug tools on their key. Called
     * by the loop before each step.
     */
    private void advance()
    {
        controls.advance();
        if (probe != null)
        {
            probe.step();
            if (controls.wasDebug())
            {
                probe.toggle();
            }
        }
    }

    /**
     * Gives the game its debug tools: a development build, enabled by the launch argument (ADR-0215). The game closes
     * them with itself.
     *
     * @param tools The tools, {@code null} for none.
     */
    void setProbe(Probe tools)
    {
        probe = tools;
    }

    /**
     * Returns the debug tools.
     *
     * @return The tools, {@code null} when the game is not a development build.
     */
    Probe getProbe()
    {
        return probe;
    }

    /**
     * Gives the game its in-game editor: a development build, decided by the launcher (in-game-editor.md). The editor
     * is created with the play scene and closed with it.
     *
     * @param editor The editor, {@code null} for none.
     */
    void setEditing(Editing editor)
    {
        editing = editor;
    }

    /**
     * Returns the in-game editor.
     *
     * @return The editor, {@code null} when the game is not a development build with the editor.
     */
    Editing getEditing()
    {
        return editing;
    }

    /**
     * Returns the resources of the files of the game.
     *
     * @return The resources.
     */
    Resources getResources()
    {
        return resources;
    }

    /**
     * Returns the store of the saves the game keeps its settings in, the writable storage of the game.
     *
     * @return The store, {@code null} until {@link #keepSettings(SaveStore)} gave one.
     */
    SaveStore getStore()
    {
        return store;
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
     * Returns the level and the images.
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
     * Returns the background.
     *
     * @return The backdrop.
     */
    Backdrop getBackdrop()
    {
        return backdrop;
    }

    /**
     * Returns the raster effects.
     *
     * @return The colors of the tiles line by line, and the water.
     */
    Raster getRaster()
    {
        return raster;
    }

    /**
     * Returns the particles.
     *
     * @return The dust of the fox and the sparkles of the coins.
     */
    Particles getParticles()
    {
        return particles;
    }
}
