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
package com.b3dgs.lionengine.showcase.demos;

import java.util.List;
import java.util.function.Function;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * One demo played step by step without its application: no loop, no menu, no window.
 */
public final class DemoFixture implements AutoCloseable
{
    /** The length of a step, in seconds. */
    public static final double STEP = 1.0 / 60.0;
    /** The sounds played at once. */
    private static final int VOICES = 16;

    /** What the game logs. */
    private final SettingsFixture saves = new SettingsFixture();
    /** What the demos draw. */
    private final RecordingBackend renderer = new RecordingBackend();
    /** The audio of the demo. */
    private final Audio audio = new Audio(new SilentAudioBackend(), VOICES, VoicePolicy.STEAL);
    /** The controls of the demo. */
    private final DemoControls controls = new DemoControls();
    /** The game the demo is given. */
    private final BareGame game;
    /** What the demo is given. */
    private final DemoKit kit;
    /** The demo. */
    private Demo demo;

    /**
     * Creates the fixture, without a demo.
     */
    public DemoFixture()
    {
        super();
        final HeadlessPlatform platform = new HeadlessPlatform(DemoKit.WIDTH,
                                                               DemoKit.HEIGHT,
                                                               DisplayOptions.initialRequest(DemoKit.WIDTH,
                                                                                             DemoKit.HEIGHT),
                                                               saves.getLog().getSink());
        final Resources resources = PackagedResources.create(DemoFixture.class);
        renderer.keepLastFrames(1);
        game = new BareGame(GameContexts.create(platform, renderer, () -> 0L, saves.getLog()), resources);
        controls.setPlatform(platform, null);
        kit = new DemoKit(game, resources, audio, controls);
    }

    /**
     * Opens the demo.
     *
     * @param <T> The type of the demo.
     * @param factory The constructor of the demo.
     * @return The demo.
     */
    public <T extends Demo> T open(Function<DemoKit, T> factory)
    {
        final T opened = factory.apply(kit);
        demo = opened;
        return opened;
    }

    /**
     * Plays one step and draws it.
     */
    public void step()
    {
        controls.getInput().advance();
        demo.update(STEP);
        controls.endStep();
        game.getCommands().clear();
        demo.render(game.getCommands(), 1.0);
        renderer.present(game.getCommands());
    }

    /**
     * Plays steps, each drawn.
     *
     * @param seconds The time to play, in seconds.
     */
    public void play(double seconds)
    {
        for (int i = 0; i < Math.round(seconds / STEP); i++)
        {
            step();
        }
    }

    /**
     * Plays one step with an action pressed.
     *
     * @param action The action.
     */
    public void tap(Action action)
    {
        controls.take(action);
        step();
    }

    /**
     * Holds a key or a button, until {@link #release(int)}.
     *
     * @param code The code.
     */
    public void press(int code)
    {
        controls.getInput().getState().press(code);
    }

    /**
     * Releases a key or a button.
     *
     * @param code The code.
     */
    public void release(int code)
    {
        controls.getInput().getState().release(code);
    }

    /**
     * Moves the pointer.
     *
     * @param x The place, in pixels of the frame.
     * @param y The place, in pixels of the frame, down.
     */
    public void point(double x, double y)
    {
        controls.getInput().getState().setPointer(0, x, y, true);
    }

    /**
     * Returns what the demo is given.
     *
     * @return The kit.
     */
    public DemoKit getKit()
    {
        return kit;
    }

    /**
     * Returns the renderer.
     *
     * @return The renderer, which keeps what was drawn.
     */
    public RecordingBackend getRenderer()
    {
        return renderer;
    }

    /**
     * Counts what the last frame draws with a texture.
     *
     * @param texture The texture.
     * @return The number of commands.
     */
    public int count(int texture)
    {
        return (int) getFrame().stream().filter(command -> command.getTexture() == texture).count();
    }

    /**
     * Returns the last frame.
     *
     * @return What the last step drew.
     */
    public List<RecordedCommand> getFrame()
    {
        return renderer.getLastFrame();
    }

    /**
     * Returns a line of the values shown.
     *
     * @param row The line.
     * @return The text, in English unless the language was changed.
     */
    public String getLine(int row)
    {
        return kit.getReport().get(row).toString();
    }

    @Override
    public void close()
    {
        kit.close();
        game.release();
    }

    /**
     * A game without a scene.
     */
    private static final class BareGame extends ShowcaseGame
    {
        /** The image of the font. */
        private final SheetGroup sheets;

        /**
         * Creates the game.
         *
         * @param context The platform and the renderer.
         * @param resources The files.
         */
        BareGame(GameContext context, Resources resources)
        {
            super(context, resources);
            sheets = new SheetGroup(new ImageCache(resources, getTextures()));
            final ResourceKey key = new ResourceKey("fonts/proportional.fnt");
            setFont(new FontLoader(resources).load(sheets, key), DemoKit.LAYER_PANEL);
        }

        @Override
        public InputState getInput()
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public void attach(AudioBackend backend)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        protected void release()
        {
            sheets.release();
        }
    }
}
