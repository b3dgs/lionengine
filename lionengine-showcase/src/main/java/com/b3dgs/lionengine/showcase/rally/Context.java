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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.LoopControl;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * What the scenes of the game share: the settings, the input, the display options, the images, the sounds, the text
 * and the court, the render commands of the frame, and the way to another scene.
 *
 * <p>
 * Created once by {@link Game}; the images and sounds are loaded once and released when the game ends, so going from
 * the menu to a match and back loads nothing. Runtime thread only.
 * </p>
 */
final class Context
{
    /** Game options. */
    private final Settings settings = new Settings();
    /** Input. */
    private final Controls controls = new Controls(settings);
    /** Display options. */
    private final Display display;
    /** Images. */
    private final Assets assets;
    /** Sounds. */
    private final Sounds sounds;
    /** Text drawer. */
    private final Text text;
    /** View of the court. */
    private final Court court;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Scenes of the game. */
    private final SceneManager scenes;
    /** The loop, to quit. */
    private LoopControl loop;
    /** The menu. */
    private Scene menu;
    /** The match. */
    private Scene match;

    /**
     * Creates the context and loads the images.
     *
     * @param platform The platform.
     * @param textures The textures of the render backend.
     * @param commands The render commands of the frame.
     * @param scenes The scenes of the game.
     */
    Context(Platform platform, TextureStore textures, CommandBuffer commands, SceneManager scenes)
    {
        this.commands = commands;
        this.scenes = scenes;
        final Resources resources = Assets.createResources();
        display = new Display(platform);
        assets = new Assets(resources, textures);
        sounds = new Sounds(resources);
        text = new Text(assets.getFont(), commands);
        court = new Court(commands);
    }

    /**
     * Gives the loop and the scenes, once created.
     *
     * @param loop The loop, to quit.
     * @param menu The menu.
     * @param match The match.
     */
    void attach(LoopControl loop, Scene menu, Scene match)
    {
        this.loop = loop;
        this.menu = menu;
        this.match = match;
    }

    /**
     * Attaches the audio backend.
     *
     * @param backend The backend, {@code null} to play silently.
     */
    void attach(AudioBackend backend)
    {
        sounds.attach(backend);
    }

    /**
     * Goes to the menu, at the end of the current step.
     */
    void showMenu()
    {
        scenes.switchTo(menu);
    }

    /**
     * Starts a match, at the end of the current step.
     */
    void showMatch()
    {
        scenes.switchTo(match);
    }

    /**
     * Quits the game: the loop stops after the current iteration.
     */
    void quit()
    {
        loop.stop();
    }

    /**
     * Releases the images and sounds; called once, when the game ends.
     */
    void release()
    {
        sounds.release();
        assets.release();
    }

    /**
     * Draws the background of every scene.
     */
    void drawBackground()
    {
        final int width = assets.getBackground().getWidth();
        final int height = assets.getBackground().getHeight();
        commands.add(assets.getBackground().getTexture(), 0, 0, width, height);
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
     * Returns the display options.
     *
     * @return The display.
     */
    Display getDisplay()
    {
        return display;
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
    Sounds getSounds()
    {
        return sounds;
    }

    /**
     * Returns the text drawer.
     *
     * @return The text.
     */
    Text getText()
    {
        return text;
    }

    /**
     * Returns the view of the court.
     *
     * @return The court.
     */
    Court getCourt()
    {
        return court;
    }
}
