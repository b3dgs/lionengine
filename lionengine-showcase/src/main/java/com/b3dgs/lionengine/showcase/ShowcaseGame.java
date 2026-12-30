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
package com.b3dgs.lionengine.showcase;

import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.composition.SavedDocument;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * The frame of a game of the showcase on any platform: its render commands, its display options, its scenes (a menu
 * and a game), its shaders ({@link GameShader}) and its loop, wired by the {@link GameWiring} of {@code composition}
 * (ADR-0104, ADR-0112, ADR-0153).
 *
 * <p>
 * Each update step first measures the frame and runs the input of the game (it advances its input state), through the
 * {@link LoopHook} of the wiring, then updates the active scene; each frame clears the render commands, lets the scene
 * add its own, and presents them, the hook measuring it. A game extends this class with what it shares between its
 * scenes (settings, input, images, sounds), creates its scenes, then {@link #open(Runnable, Scene, Scene)} with them;
 * the menu is active once the loop starts. The audio system of the game, attached with {@link #attachAudio(Audio)},
 * pauses while the application is in the background (ADR-0147). Runtime thread only, but for the creation and
 * {@link #close()}, on the thread that runs the platform.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ShowcaseGame implements Showcase
{
    /** The loop wiring. */
    private final GameWiring wiring;
    /** The platform. */
    private final Platform platform;
    /** The log of the game. */
    private final Log log;
    /** Display options. */
    private final DisplayOptions display;
    /** The texts of the game, in the language of the player. */
    private final GameStrings strings;
    /** The render backend. */
    private final RenderBackend renderer;
    /** The time of the last frames. */
    private final FrameTimes frames;
    /** Text drawer, once the font is set. */
    private GameText text;
    /** The settings file, once the game keeps its settings. */
    private SavedDocument<SettingsContent> settings;
    /** The menu, once open. */
    private Scene menu;
    /** The game scene, once open. */
    private Scene match;

    /**
     * Creates the frame of a game over the loop wiring of its launcher, and reads the texts of the game in the
     * languages of every game.
     *
     * @param context What the launcher gives the game, its wiring not started, the logical frame of its platform the
     *            frame of the game.
     * @param resources The resources of the game, serving its strings files then the common ones ({@link GameStrings}).
     * @throws ResourceException If a strings file is missing or cannot be read.
     * @throws DefinitionException If a strings file is invalid.
     */
    protected ShowcaseGame(GameContext context, Resources resources)
    {
        this(context, resources, Language.EVERY_GAME);
    }

    /**
     * Creates the frame of a game over the loop wiring of its launcher, and reads the texts of the game in the
     * languages it offers.
     *
     * @param context What the launcher gives the game, its wiring not started, the logical frame of its platform the
     *            frame of the game.
     * @param resources The resources of the game, serving its strings files then the common ones ({@link GameStrings}).
     * @param languages The languages the game offers.
     * @throws ResourceException If a strings file is missing or cannot be read.
     * @throws DefinitionException If a strings file is invalid.
     */
    protected ShowcaseGame(GameContext context, Resources resources, List<Language> languages)
    {
        wiring = context.getWiring();
        platform = context.getPlatform();
        log = context.getOptions().log();
        display = new DisplayOptions(platform, platform.getLogicalWidth(), platform.getLogicalHeight());
        strings = new GameStrings(resources, languages);
        renderer = context.getRenderer();
        GameShader.register(renderer);
        frames = new FrameTimes(context.getClock(), FrameTimes.DEFAULT_CAPACITY);
    }

    /**
     * Sets the input and the scenes of the game, the menu active once the loop starts.
     *
     * @param input The input of the game, run first at each update step.
     * @param menu The menu.
     * @param match The game scene.
     */
    protected final void open(Runnable input, Scene menu, Scene match)
    {
        wiring.setLoopHook(new FrameHook(frames, input));
        this.menu = menu;
        this.match = match;
    }

    /**
     * Sets the font of the text of the game, once its images are loaded.
     *
     * @param font The font.
     * @param layer The layer of the text.
     */
    protected final void setFont(BitmapFont font, int layer)
    {
        setFont(font, layer, null);
    }

    /**
     * Sets the fonts of the text of a game whose languages have letters outside its bitmap font.
     *
     * @param font The bitmap font.
     * @param layer The layer of the text.
     * @param scripts The fonts of the texts the bitmap font cannot write, {@code null} for none.
     */
    protected final void setFont(BitmapFont font, int layer, ScriptFonts scripts)
    {
        text = new GameText(font, layer, wiring.getCommands(), scripts);
    }

    /**
     * Attaches the audio system of the game, paused while the application is in the background (ADR-0147); called once,
     * from {@link #attach(com.b3dgs.lionengine.audio.AudioBackend)}.
     *
     * @param audio The audio system, on a silent backend without sound device.
     */
    protected final void attachAudio(Audio audio)
    {
        wiring.attachAudio(audio);
    }

    /**
     * Keeps the settings of the game in a store: reads its settings file now, and saves it at the checkpoints of the
     * menu ({@link #saveSettings()}) and when the application goes to the background (REQ-SAVE-006, ADR-0193). A game
     * overrides {@link #keepSettings(SaveStore)} with a call to it, then applies what it read.
     *
     * @param store The store of the saves.
     * @param name The name of the game, its package: the file is {@code <name>/settings.json}.
     * @param content The options of the game, which its settings file holds with the display options.
     */
    protected final void keep(SaveStore store, String name, SettingsContent content)
    {
        settings = SettingsFile.keep(platform, store, name, content, strings, display, log);
    }

    /**
     * Releases the images and sounds of the game; called once by {@link #close()}.
     */
    protected abstract void release();

    /**
     * Saves the settings file if an option changed since it was read or saved; nothing if the game keeps no settings.
     * A menu calls it when the player leaves one of its pages and when the menu ends; a game never calls it during
     * play.
     */
    public final void saveSettings()
    {
        if (settings != null)
        {
            settings.save();
        }
    }

    /**
     * Shows or hides the system cursor over the window, where the platform has one (REQ-PLATFORM-004): a game hides it
     * while it plays and shows it again in its menu, where the mouse chooses the options. A platform without a system
     * cursor (a touch screen) changes nothing.
     *
     * @param visible {@code true} to show the cursor.
     */
    public final void setCursorVisible(boolean visible)
    {
        final SystemCursor cursor = platform.getCapability(SystemCursor.class);
        if (cursor != null)
        {
            cursor.setVisible(visible);
        }
    }

    /**
     * Goes to the menu, at the end of the current step.
     */
    public final void showMenu()
    {
        wiring.getScenes().switchTo(menu);
    }

    /**
     * Goes to the game scene, at the end of the current step.
     */
    public final void showMatch()
    {
        wiring.getScenes().switchTo(match);
    }

    /**
     * Quits the game: the loop stops after the current iteration.
     */
    public final void quit()
    {
        wiring.stop();
    }

    /**
     * Slows down or speeds up the update steps of the game, for a slow motion: the loop runs fewer or more steps for
     * the same real time, each with the same constant step, and the frames keep their rate.
     *
     * @param scale The time scale, {@code 1} for the normal speed, within the range of the loop
     *            ({@link GameLoop#setTimeScale(double)}).
     * @throws IllegalArgumentException If the scale is outside the range of the loop.
     */
    public final void setTimeScale(double scale)
    {
        wiring.getLoop().setTimeScale(scale);
    }

    /**
     * Returns the render commands of the frame.
     *
     * @return The commands.
     */
    public final CommandBuffer getCommands()
    {
        return wiring.getCommands();
    }

    /**
     * Returns the texture store of the render backend, for the fills of the menus ({@code ui} screens).
     *
     * @return The store.
     */
    public final TextureStore getTextures()
    {
        return renderer.getTextureStore();
    }

    /**
     * Returns the renderer, for a game that draws into a texture.
     *
     * @return The renderer.
     */
    public final RenderBackend getRenderer()
    {
        return renderer;
    }

    /**
     * Returns the text drawer.
     *
     * @return The text, once the font is set.
     */
    public final GameText getText()
    {
        return text;
    }

    /**
     * Returns the texts of the game, in the language of the player.
     *
     * @return The texts.
     */
    public final GameStrings getStrings()
    {
        return strings;
    }

    /**
     * Returns the display options.
     *
     * @return The display options.
     */
    public final DisplayOptions getDisplay()
    {
        return display;
    }

    /**
     * Returns the scenes.
     *
     * @return The scenes.
     */
    public final SceneManager getScenes()
    {
        return wiring.getScenes();
    }

    @Override
    public final Inbox getInbox()
    {
        return wiring.getInbox();
    }

    @Override
    public final FrameTimes getFrameTimes()
    {
        return frames;
    }

    @Override
    public final void enableCrt()
    {
        display.enableCrt(renderer);
    }

    @Override
    public final Scene getFirstScene()
    {
        return menu;
    }

    @Override
    public final void start()
    {
        wiring.start(menu);
    }

    @Override
    public final void close()
    {
        wiring.close();
        if (settings != null)
        {
            settings.detach();
        }
        release();
    }

    /**
     * The loop hook of a game: measures each frame from its first step, or its render without a step, to the end of its
     * present, and runs the input of the game before the input states of the wiring advance.
     */
    private static final class FrameHook implements LoopHook
    {
        /** The frame times. */
        private final FrameTimes times;
        /** The input of the game. */
        private final Runnable input;

        /**
         * Creates the hook.
         *
         * @param times The frame times.
         * @param input The input of the game, run at each step.
         */
        FrameHook(FrameTimes times, Runnable input)
        {
            this.times = times;
            this.input = input;
        }

        @Override
        public void beforeStep()
        {
            times.begin();
            input.run();
        }

        @Override
        public void beforeRender()
        {
            times.begin();
        }

        @Override
        public void afterRender()
        {
            times.end();
        }
    }
}
