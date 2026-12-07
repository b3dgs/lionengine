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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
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

/**
 * Grim Hollow: a small hack and slash of the showcase, a soldier against the skeletons and the goblins of a ruined
 * hollow (ADR-0183).
 *
 * <p>
 * Seen from above on a map of tiles (grass, trees, rocks, cliffs, the ruins of a farm and of a chapel), the soldier
 * walks with the keyboard, runs with shift and swings its weapon toward the pointer with the mouse. Running and
 * swinging spend its endurance: out of breath, it can neither run nor swing until it rested. The monsters wander, give
 * chase when they see the soldier, and leave gold, flasks, weapons and armor when slain. The soldier picks them up by
 * walking on them; its backpack, the things it wears and its belt of flasks are an inventory screen of the engine,
 * where the mouse moves, wears, drinks and throws things back on the ground. The hunt is won once the monsters asked
 * for are slain. Played with the keyboard and the mouse, or by touch on Android (ADR-0184): a pad of virtual buttons
 * walks and runs, a finger on the world swings toward it, and the inventory screen takes taps, long presses and
 * carries. The first gamepad plays the menu only: its D-pad chooses, its button {@code A} activates and its button
 * {@code B} goes back; the hunt itself is not played with a gamepad.
 * </p>
 *
 * <p>
 * The game owns its images, its level, its sounds and its two scenes, a menu and the hunt. The game logic allocates
 * nothing at each step but the items the monsters leave and the short notices of the display.
 * </p>
 *
 * @since 11.0.0
 */
public final class Game extends ShowcaseGame
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 640;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 360;

    /** Name of the game: its package, the folder of its settings file. */
    private static final String NAME = "hollow";
    /** Capacity of the command buffer: three tile layers, the monsters, the loot, the panels and the texts. */
    private static final int COMMANDS = 4096;
    /** The events with a sound, by decreasing priority. */
    private static final int[] EVENTS =
    {
        Events.DEFEAT,
        Events.VICTORY,
        Events.HURT,
        Events.BURN,
        Events.START,
        Events.SLAIN,
        Events.BREAK,
        Events.TIRED,
        Events.DRINK,
        Events.EQUIP,
        Events.GOLD,
        Events.PICKUP,
        Events.REFUSE,
        Events.OPEN,
        Events.CLOSE,
        Events.DROP,
        Events.HIT,
        Events.GROWL,
        Events.SHOOT,
        Events.SWING,
        Events.THUNDER,
        Events.FIRE,
        Events.RAIN,
        Events.WIND
    };
    /** The sound of each event of {@link #EVENTS}. */
    private static final ResourceKey[] EFFECTS =
    {
        Assets.DEFEAT,
        Assets.VICTORY,
        Assets.HURT,
        Assets.BURN,
        Assets.START,
        Assets.SLAIN,
        Assets.BREAK,
        Assets.TIRED,
        Assets.DRINK,
        Assets.EQUIP,
        Assets.GOLD,
        Assets.PICKUP,
        Assets.REFUSE,
        Assets.OPEN,
        Assets.CLOSE,
        Assets.DROP,
        Assets.HIT,
        Assets.GROWL,
        Assets.SHOOT,
        Assets.SWING,
        Assets.THUNDER,
        Assets.FIRE,
        Assets.RAIN,
        Assets.WIND
    };

    /**
     * Creates the game with its packaged resources.
     *
     * @param platform The platform.
     * @param renderer The renderer.
     * @param clock The clock, which also seeds the hunts.
     * @param log The log.
     * @return The game.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public static Game create(Platform platform, RenderBackend renderer, Clock clock, Log log)
    {
        return create(platform, renderer, Assets.createResources(), clock, log);
    }

    /**
     * Creates the game.
     *
     * @param platform The platform.
     * @param renderer The renderer.
     * @param resources The resources.
     * @param clock The clock, which also seeds the hunts.
     * @param log The log.
     * @return The game.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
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
     * Creates the game with a seed, so that a test plays the same hunt each time.
     *
     * @param platform The platform.
     * @param renderer The renderer.
     * @param resources The resources.
     * @param clock The clock.
     * @param log The log.
     * @param seed The seed of the first hunt.
     * @return The game.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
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
        game.open(input, new MenuScene(game), new PlayScene(game, seed));
        return game;
    }

    /** The settings. */
    private final Settings settings = new Settings();
    /** The controls. */
    private final Controls controls = new Controls(settings);
    /** The images, the level and the panels. */
    private final Assets assets;
    /** The blood, the bone shards and the splinters. */
    private final Gore gore;
    /** The smoke and the embers of the fires. */
    private final Fumes fumes;
    /** The splashes of the rain. */
    private final Drizzle drizzle;
    /** The sounds. */
    private final GameSounds sounds;
    /** The names and descriptions of the items, in the language of the player. */
    private final ItemTexts items;

    /**
     * Creates the game.
     *
     * @param platform The platform.
     * @param renderer The renderer.
     * @param resources The resources.
     * @param clock The clock.
     * @param log The log.
     */
    private Game(Platform platform, RenderBackend renderer, Resources resources, Clock clock, Log log)
    {
        super(platform, renderer, resources, COMMANDS, clock, log);
        assets = new Assets(resources, renderer.getTextureStore());
        gore = Gore.create(resources, renderer.getTextureStore());
        fumes = Fumes.create(resources, renderer.getTextureStore());
        drizzle = Drizzle.create(resources, renderer.getTextureStore());
        sounds = new GameSounds(resources, Assets.MUSIC, Assets.MENU, EVENTS, EFFECTS);
        items = new ItemTexts(assets.getWares().getCatalog(), getStrings());
        setFont(assets.getFont());
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    @Override
    public void enableTouch()
    {
        controls.enableTouch();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, settings);
        controls.apply(settings);
    }

    /**
     * Attaches the first gamepad slot to the menu: its D-pad chooses, its button {@code A} activates and its button
     * {@code B} goes back (in the menu, and from the hunt to the menu); a gamepad plugged in later simply plays the
     * menu. The hunt takes no gamepad.
     *
     * @param slots The gamepad slots, in order; the first one plays the menu, the others are left unattached.
     */
    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        if (!slots.isEmpty())
        {
            slots.get(0).attach(getInput());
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
    protected void release()
    {
        sounds.release();
        gore.release();
        fumes.release();
        drizzle.release();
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
     * Returns the settings.
     *
     * @return The settings.
     */
    Settings getSettings()
    {
        return settings;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    Controls getControls()
    {
        return controls;
    }

    /**
     * Returns the splashes of the rain.
     *
     * @return The drizzle.
     */
    Drizzle getDrizzle()
    {
        return drizzle;
    }

    /**
     * Returns the smoke and the embers of the fires.
     *
     * @return The fumes.
     */
    Fumes getFumes()
    {
        return fumes;
    }

    /**
     * Returns the blood, the bone shards and the splinters.
     *
     * @return The gore.
     */
    Gore getGore()
    {
        return gore;
    }

    /**
     * Returns the images, the level and the panels.
     *
     * @return The assets.
     */
    Assets getAssets()
    {
        return assets;
    }

    /**
     * Returns the names and descriptions of the items, in the language of the player.
     *
     * @return The texts of the items.
     */
    ItemTexts getItems()
    {
        return items;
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
}
