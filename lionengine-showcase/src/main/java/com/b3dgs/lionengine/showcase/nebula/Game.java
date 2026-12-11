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
package com.b3dgs.lionengine.showcase.nebula;

import java.util.List;
import java.util.function.Supplier;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.Rumbles;
import com.b3dgs.lionengine.showcase.ShowcaseGame;

/**
 * Star Moth on any platform, and what its scenes share: the settings, the input, the images, the sounds and the
 * background, over the frame of a {@link ShowcaseGame} (REQ-DOC-001, ADR-0148).
 *
 * <p>
 * The game runs at a logical frame of {@value #WIDTH} by {@value #HEIGHT} pixels, scaled to the window by whole
 * factors. Each update step first advances the input, then updates the active scene (the menu or a flight). The images
 * and the sounds are loaded once, here, on the thread that creates the game, and released when the game ends; nothing
 * the image cache confines to that thread is done while the loop runs. The platform, the render backend, the input
 * devices and the audio backend are given by the caller: {@link StarMoth} uses the desktop ones, the tests the headless
 * ones, with the same game code.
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
    private static final String NAME = "nebula";
    /** Initial capacity of the render commands, above the busiest frame. */
    private static final int COMMANDS = 1024;
    /** Events with a sound, by priority. */
    private static final int[] EVENTS =
    {
        Stage.EVENT_LOST,
        Stage.EVENT_CROSSED,
        Stage.EVENT_HURT,
        Stage.EVENT_START,
        Stage.EVENT_SPARK,
        Stage.EVENT_PICKUP,
        Stage.EVENT_BURST,
        Stage.EVENT_HIT,
        Stage.EVENT_SHOT
    };
    /** Sounds of the events, in the same order. */
    private static final ResourceKey[] EFFECTS =
    {
        Assets.LOST,
        Assets.CROSSED,
        Assets.HURT,
        Assets.START,
        Assets.SPARK,
        Assets.SPARK,
        Assets.BURST,
        Assets.HIT,
        Assets.SHOT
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
     * Creates the game on a platform, with its menu active once the loop starts and its waves drawn from the time.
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
     * starts and its waves drawn from the time: on Android, the assets of the application (ADR-0145).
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
        return create(platform, renderer, resources, clock, log, clock.nanoTime());
    }

    /**
     * Creates the game on a platform with its files read from given resources and the seed of its waves, with its menu
     * active once the loop starts: the same seed gives the same flights.
     *
     * @param platform The platform, not started; the game attaches the render backend to it.
     * @param renderer The render backend.
     * @param resources The resources serving the game files under their keys, such as {@code fonts/proportional.fnt}.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @param seed The seed of the waves.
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
        final Runnable input = game::advanceInput;
        game.open(input, new MenuScene(game), new PlayScene(game, seed));
        return game;
    }

    /** Game options. */
    private final Settings settings = new Settings();
    /** Input. */
    private final Controls controls = new Controls();
    /** Images. */
    private final Assets assets;
    /** Particles of the flight. */
    private final Particles particles;
    /** Sounds. */
    private final GameSounds sounds;
    /** Background. */
    private final Backdrop backdrop;
    /** The system cursor, {@code null} where the platform has none. */
    private final SystemCursor cursor;
    /** The capture of the mouse, {@code null} where the platform has none. */
    private final PointerCapture capture;
    /** The presented frame of the platform. */
    private final Supplier<PresentationGeometry> geometry;
    /** Best score of the session. */
    private int best;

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
        particles = Particles.create(resources, renderer.getTextureStore());
        sounds = new GameSounds(resources, Assets.MUSIC, Assets.MENU, EVENTS, EFFECTS);
        setFont(assets.getFont());
        backdrop = new Backdrop(assets, getCommands());
        cursor = platform.getCapability(SystemCursor.class);
        capture = platform.getCapability(PointerCapture.class);
        geometry = platform::getPresentationGeometry;
    }

    /**
     * Advances the input, once per update step, with the motion of the mouse while it is captured.
     */
    private void advanceInput()
    {
        controls.advance(capture, geometry.get());
    }

    /**
     * Captures or releases the mouse, where the platform captures it (ADR-0306): captured during a flight, which it
     * steers without the window edges stopping it, released on the pause, in the menu and at the end, so that
     * {@code ESCAPE} always gives the pointer back. A platform without the capture (a touch screen) changes nothing.
     *
     * @param captured {@code true} to capture the mouse.
     */
    void setPointerCaptured(boolean captured)
    {
        if (capture != null)
        {
            capture.setCaptured(captured);
        }
    }

    /**
     * Shows or hides the system cursor over the window, where the platform has one: hidden during a flight, which the
     * pointer steers, shown in the menu. A platform without a system cursor (a touch screen) changes nothing.
     *
     * @param visible {@code true} to show the cursor.
     */
    void setCursorVisible(boolean visible)
    {
        if (cursor != null)
        {
            cursor.setVisible(visible);
        }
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
     * Attaches the first gamepad slot to the player: its left stick or its pad moves the moth, its button {@code A}
     * fires, and it drives the menu; a gamepad plugged in later simply starts to play (ADR-0138). The slot also
     * rumbles.
     *
     * @param slots The gamepad slots, in order; the first one plays, the others are left unattached.
     */
    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        if (!slots.isEmpty())
        {
            slots.get(0).attach(getInput());
            controls.getRumbles().add(slots.get(0));
        }
    }

    @Override
    protected void release()
    {
        setPointerCaptured(false);
        sounds.release();
        particles.release();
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
     * Keeps the best score of the session.
     *
     * @param score The score of a flight ended.
     */
    void keepBest(int score)
    {
        best = Math.max(best, score);
    }

    /**
     * Returns the best score of the session.
     *
     * @return The best score of the flights ended, {@code 0} before the first one.
     */
    int getBest()
    {
        return best;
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
     * Returns the particles of the flight.
     *
     * @return The particles.
     */
    Particles getParticles()
    {
        return particles;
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
     * Returns the background.
     *
     * @return The backdrop.
     */
    Backdrop getBackdrop()
    {
        return backdrop;
    }
}
