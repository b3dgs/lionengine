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
package com.b3dgs.lionengine.showcase.colonnade;

import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.FrameTimes;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.Showcase;

/**
 * Moonlit Colonnade on any platform: a visual demo of depth for 2D sprites, one scene over the loop wiring of
 * {@code composition} (REQ-DEPTH-002, REQ-DEPTH-003, REQ-DEPTH-004, REQ-DOC-001, ADR-0304).
 *
 * <p>
 * Not a game of the showcase but a picture to look at: it has no menu, no settings, no text and no sound, so it is a
 * {@link Showcase} of its own instead of a {@code ShowcaseGame}, which holds what the games share. The frame is
 * {@value #WIDTH} by {@value #HEIGHT} pixels. Each update step advances the input, then the scene; the images are
 * loaded at the creation and released by {@link #close()}. The platform and the render backend are given by the
 * caller: {@link MoonlitColonnade} uses the desktop ones, the Android activity and the web page their own, the tests
 * the headless ones.
 * </p>
 *
 * @since 11.0.0
 */
public final class Game implements Showcase
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 640;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 360;

    /**
     * Creates the demo on a platform, with its files read from the class path.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @return The demo.
     */
    public static Game create(GameContext context)
    {
        return create(context, PackagedResources.create(Game.class));
    }

    /**
     * Creates the demo on a platform, with its files given by the caller: the assets of an application or of a page.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources serving the files of the demo under their keys.
     * @return The demo.
     */
    public static Game create(GameContext context, Resources resources)
    {
        return new Game(context, resources);
    }

    /** The loop wiring. */
    private final GameWiring wiring;
    /** The input. */
    private final InputState input = new InputState(Keys.createBindings());
    /** The time of the last frames. */
    private final FrameTimes frames;
    /** The images. */
    private final Art art;
    /** The scene. */
    private final WalkScene scene;

    /**
     * Creates the demo and loads its images.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources serving the files of the demo under their keys.
     */
    private Game(GameContext context, Resources resources)
    {
        super();

        wiring = context.getWiring();
        wiring.addInput(input);
        frames = new FrameTimes(context.getClock(), FrameTimes.DEFAULT_CAPACITY);
        wiring.setLoopHook(frames);
        art = new Art(new ImageCache(resources, context.getRenderer().getTextureStore()));
        scene = new WalkScene(art, context.getRenderer(), input, wiring.getCommands(), this::quit);
    }

    /**
     * Ends the demo: the loop stops after the current iteration.
     */
    void quit()
    {
        wiring.stop();
    }

    /**
     * Returns the scene.
     *
     * @return The scene.
     */
    WalkScene getScene()
    {
        return scene;
    }

    @Override
    public InputState getInput()
    {
        return input;
    }

    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        if (!slots.isEmpty())
        {
            slots.get(0).attach(input);
        }
    }

    @Override
    public Inbox getInbox()
    {
        return wiring.getInbox();
    }

    @Override
    public void attach(AudioBackend backend)
    {
        // The demo has no sound.
    }

    @Override
    public FrameTimes getFrameTimes()
    {
        return frames;
    }

    @Override
    public Scene getFirstScene()
    {
        return scene;
    }

    @Override
    public void start()
    {
        wiring.start(scene);
    }

    @Override
    public void close()
    {
        wiring.close();
        scene.release();
        art.release();
    }
}
