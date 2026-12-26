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
package com.b3dgs.lionengine.examples.launcher;

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.awt.AwtLauncher;
import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneFlow;
import com.b3dgs.lionengine.runtime.SceneFlowBuilder;

/**
 * A game written once for every launcher: its options, and a factory that takes its input, its sounds, its saves and
 * its release from the {@link GameContext}, with a scene flow that gives the first scene (REQ-DOC-001, ADR-0487).
 *
 * <p>
 * Two scenes, a title and a level, each a color. {@code ENTER}, or the button {@code A} of any gamepad, goes to the
 * other scene; {@code ESCAPE} ends the game. The number of launches is kept in the saves of the game: in the folder of
 * the user on the desktop, in the files folder of the application on Android, in memory in a test. The same
 * {@link #create(GameContext)} runs in {@code LwjglLauncher}, in {@code AwtLauncher} where OpenGL is not available
 * (ADR-0523) or with the argument {@value #AWT}, and headless in {@code LaunchExampleTest}, through
 * the {@code GameLaunch} the launchers share.
 * </p>
 *
 * @since 11.0.0
 */
public final class LaunchExample
{
    /** Launch argument of the AWT window. */
    public static final String AWT = "--awt";
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 90;
    /** Id of the title scene. */
    public static final String TITLE = "game:title";
    /** Id of the level scene. */
    public static final String LEVEL = "game:level";
    /** Color of the title scene. */
    public static final int TITLE_COLOR = 0xFF204060;
    /** Color of the level scene. */
    public static final int LEVEL_COLOR = 0xFF206040;
    /** Save of the number of launches. */
    public static final ResourceKey LAUNCHES = new ResourceKey("launches.txt");

    /** Name of the saves of the game. */
    private static final String STORAGE = "lionengine-launch-example";
    /** Volume of the game, from 0 to 1. */
    private static final double VOLUME = 0.8;

    // #region launch-options
    /**
     * Creates the options of the game, the same on every front-end.
     *
     * @return The options.
     */
    public static LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine - launch", WIDTH, HEIGHT).withStorage(STORAGE);
    }
    // #endregion launch-options

    // #region launch-create
    /**
     * Creates the game: attaches every device to its input state, sets the volume, counts the launch in the saves,
     * asks for the release of its shapes and starts its scene flow.
     *
     * @param context What the launcher gives the game.
     * @return {@code null}: the flow gives the first scene.
     */
    public static Scene create(GameContext context)
    {
        final ColorScene.Controls controls = new ColorScene.Controls();
        context.addInput(controls.getInput());
        context.getAudio().setMasterGain(VOLUME);
        countLaunch(context.getSaves());

        final Shapes shapes = createShapes(context);
        final SceneFlow<GameContext> flow = new SceneFlowBuilder<GameContext>()
            .scene(TITLE, game -> new ColorScene(shapes, TITLE_COLOR, game.getWiring().getCommands(), controls))
            .scene(LEVEL, game -> new ColorScene(shapes, LEVEL_COLOR, game.getWiring().getCommands(), controls))
            .start(TITLE)
            .switchTo(TITLE, ColorScene.NEXT, LEVEL)
            .switchTo(LEVEL, ColorScene.NEXT, TITLE)
            .exit(SceneFlowBuilder.ANY_SCENE, ColorScene.QUIT)
            .build();
        controls.setFlow(flow);
        flow.start(context, context.getWiring().getScenes(), context.getWiring().getLoop());
        return null;
    }

    /**
     * Creates the shapes the scenes share, released with the game.
     *
     * @param context What the launcher gives the game.
     * @return The shapes, closed at the end of the game.
     */
    private static Shapes createShapes(GameContext context)
    {
        final Shapes shapes = new Shapes(context.getRenderer().getTextureStore());
        context.onClose(shapes::close);
        return shapes;
    }
    // #endregion launch-create

    /**
     * Counts one more launch in the saves.
     *
     * @param saves The saves of the game.
     */
    private static void countLaunch(SaveStore saves)
    {
        final int launches = readLaunches(saves) + 1;
        saves.write(LAUNCHES, Integer.toString(launches).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads the number of launches.
     *
     * @param saves The saves of the game.
     * @return The number of launches, {@code 0} before the first one.
     * @throws ResourceException If the save exists and cannot be read.
     */
    public static int readLaunches(SaveStore saves)
    {
        try
        {
            return saves.read(LAUNCHES, (key, data) -> Integer.parseInt(new String(data, StandardCharsets.UTF_8)));
        }
        catch (final ResourceException exception)
        {
            if (exception.getReason() != ResourceException.Reason.MISSING)
            {
                throw exception;
            }
            return 0;
        }
    }

    // #region launch-main
    /**
     * Opens the window and runs the game until it ends: the OpenGL window, or the AWT one where OpenGL is
     * not available.
     *
     * @param args The launch arguments: {@value #AWT} for the AWT window, none for the default.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final LaunchOptions options = createOptions();
        final boolean awt = args.length > 0 && AWT.equals(args[0]);
        if (!awt && LwjglPlatform.isAvailable(options.log().getSink()))
        {
            LwjglLauncher.launch(options, LaunchExample::create);
        }
        else
        {
            AwtLauncher.launch(options, LaunchExample::create);
        }
    }
    // #endregion launch-main

    /**
     * Private constructor.
     */
    private LaunchExample()
    {
        throw new UnsupportedOperationException();
    }
}
