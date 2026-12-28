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
package com.b3dgs.lionengine.examples.ios;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.examples.audio.SoundCheck;
import com.b3dgs.lionengine.examples.graphics.DesertRun;
import com.b3dgs.lionengine.examples.input.TouchTargets;
import com.b3dgs.lionengine.examples.render.MovingRectangle;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ios.CoreGraphicsDecoder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.launcher.ios.GameApplication;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.ios.IosLogSink;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Runs the scenes of the desktop examples, unchanged, on an iPhone, an iPad or the iOS simulator: {@link TouchTargets},
 * or the one the first argument names, {@code desert} for {@link DesertRun}, {@code rectangle} for
 * {@link MovingRectangle}, {@code sound} for {@link SoundCheck} (REQ-DOC-001, REQ-PLATFORM-008, ADR-0543).
 *
 * <p>
 * Only the wiring is of iOS: {@link GameApplication} opens the window, the touches, the gamepads and the sound, the
 * files come with the classes of the application, and the JPEG is decoded by {@link CoreGraphicsDecoder}.
 * </p>
 *
 * @since 11.0.0
 */
public final class IosExamples extends GameApplication
{
    /** Folder of the examples in the class path. */
    private static final String ROOT = "com/b3dgs/lionengine/examples/";
    /** Largest pixel count of an image decoded by the system: 1024 by 1024. */
    private static final int MAX_PIXELS = 1024 * 1024;
    /** Size of the moving rectangle frame. */
    private static final int RECTANGLE_WIDTH = 320;
    /** Height of the moving rectangle frame. */
    private static final int RECTANGLE_HEIGHT = 240;

    /** Name of the example to run, set before the system creates the application. */
    private static String example = "";

    /**
     * Starts the application.
     *
     * @param arguments The name of the example, none for the first one.
     */
    public static void main(String[] arguments)
    {
        if (arguments.length > 0)
        {
            example = arguments[0];
        }
        launch(arguments, IosExamples.class);
    }

    /**
     * Returns the files of an example, packaged with its classes.
     *
     * @param folder The folder.
     * @return The resources.
     */
    private static Resources open(String folder)
    {
        return new Resources(new ClassPathProvider(IosExamples.class.getClassLoader(), ROOT + folder));
    }

    /**
     * Creates the application, by the system.
     */
    public IosExamples()
    {
        super();
    }

    @Override
    protected LaunchOptions createOptions()
    {
        final LaunchOptions options = switch (example)
        {
            case "desert" -> LaunchOptions.of("LionEngine - desert", DesertRun.WIDTH, DesertRun.HEIGHT);
            case "rectangle" -> LaunchOptions.of("LionEngine - rectangle", RECTANGLE_WIDTH, RECTANGLE_HEIGHT);
            case "sound" -> LaunchOptions.of("LionEngine - sound check", SoundCheck.WIDTH, SoundCheck.HEIGHT);
            default -> LaunchOptions.of("LionEngine - touch targets", TouchTargets.WIDTH, TouchTargets.HEIGHT);
        };
        return options.withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW)).withLog(new Log(new IosLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        return switch (example)
        {
            case "desert" -> createDesert(context);
            case "rectangle" -> new MovingRectangle(context.getRenderer().getTextureStore(),
                                                    context.getWiring().getCommands(),
                                                    RECTANGLE_WIDTH,
                                                    RECTANGLE_HEIGHT);
            case "sound" -> new SoundCheck(context.getAudio(),
                                           open("audio/sounds"),
                                           context.getRenderer().getTextureStore(),
                                           context.getWiring().getCommands());
            default -> createTargets(context);
        };
    }

    /**
     * Creates the desert, whose backdrop is a JPEG.
     *
     * @param context The game.
     * @return The scene.
     */
    private static Scene createDesert(GameContext context)
    {
        final ImageCache cache = new ImageCache(open("graphics/desert"), context.getRenderer().getTextureStore());
        cache.setDecoder("jpg", new CoreGraphicsDecoder(MAX_PIXELS));
        return new DesertRun(cache, context.getWiring().getCommands());
    }

    /**
     * Creates the targets, hit by touch, with a keyboard or with a gamepad.
     *
     * @param context The game.
     * @return The scene.
     */
    private static Scene createTargets(GameContext context)
    {
        final InputState input = new InputState(TouchTargets.bindings());
        // The scene advances its input state itself, so the wiring does not get it (GameContext.addInput would).
        context.getDevice().attach(input);
        context.getGamepads().getGamepad(0).attach(input);
        return new TouchTargets(input, context.getRenderer().getTextureStore(), context.getWiring().getCommands());
    }
}
