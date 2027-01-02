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
package com.b3dgs.lionengine.showcase.demos.app;

import java.util.List;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The technical demos of the showcase (ADR-0642): a menu that lists the capabilities of the engine, and a scene that
 * shows one of them alone.
 *
 * @since 11.0.0
 */
public final class Game extends ShowcaseGame
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = DemoKit.WIDTH;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = DemoKit.HEIGHT;

    /** Name of the program: its package, the folder of its settings file. */
    private static final String NAME = "demos";
    /** Number of voices. */
    private static final int VOICES = 16;

    /**
     * Creates the program over the files packaged with its classes.
     *
     * @param context What the launcher gives the program, its wiring not started.
     * @return The program.
     */
    public static Game create(GameContext context)
    {
        return create(context, PackagedResources.create(Game.class));
    }

    /**
     * Creates the program.
     *
     * @param context What the launcher gives the program, its wiring not started.
     * @param resources The files of the program, then the common ones.
     * @return The program.
     */
    public static Game create(GameContext context, Resources resources)
    {
        final Game game = new Game(context, resources);
        game.open(game.controls.getInput()::advance, new MenuScene(game), new StageScene(game));
        return game;
    }

    /** The files. */
    private final Resources resources;
    /** The choice of the menu. */
    private final Choice choice = new Choice();
    /** The input. */
    private final DemoControls controls = new DemoControls();
    /** The images. */
    private final Assets assets;
    /** The sound. */
    private Audio audio = new Audio(new SilentAudioBackend(), VOICES, VoicePolicy.STEAL);
    /** {@code true} on a touch screen. */
    private boolean touch;

    /**
     * Creates the program.
     *
     * @param context What the launcher gives the program.
     * @param resources The files of the program.
     */
    private Game(GameContext context, Resources resources)
    {
        super(context, resources);
        this.resources = resources;
        controls.setPlatform(context.getPlatform(), context.getDevice());
        assets = new Assets(resources, getTextures());
        setFont(assets.getFont(), DemoKit.LAYER_PANEL + 2);
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, choice);
    }

    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        for (final InputDevice slot : slots)
        {
            slot.attach(getInput());
        }
        controls.setGamepads(slots);
    }

    @Override
    public void attach(AudioBackend backend)
    {
        audio = new Audio(backend, VOICES, VoicePolicy.STEAL);
        attachAudio(audio);
    }

    @Override
    public void enableTouch()
    {
        touch = true;
    }

    @Override
    protected void release()
    {
        assets.release();
    }

    /**
     * Returns the resources of the demos.
     *
     * @return The resources.
     */
    Resources getResources()
    {
        return resources;
    }

    /**
     * Shows the demo chosen.
     */
    void openDemo()
    {
        saveSettings();
        showMatch();
    }

    /**
     * Ends the program, its settings saved.
     */
    void leave()
    {
        saveSettings();
        quit();
    }

    /**
     * Checks if the player has a touch screen: the texts name no key then.
     *
     * @return {@code true} if they have.
     */
    boolean isTouch()
    {
        return touch;
    }

    /**
     * Returns the sound.
     *
     * @return The sound.
     */
    Audio getAudio()
    {
        return audio;
    }

    /**
     * Returns the choice of the menu.
     *
     * @return The choice.
     */
    Choice getChoice()
    {
        return choice;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    DemoControls getControls()
    {
        return controls;
    }

    /**
     * Returns the images of the menu and of the panel.
     *
     * @return The images.
     */
    Assets getAssets()
    {
        return assets;
    }
}
