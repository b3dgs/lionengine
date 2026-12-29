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
package com.b3dgs.lionengine.examples.web;

import java.io.IOException;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.examples.audio.SoundCheck;
import com.b3dgs.lionengine.examples.graphics.DesertRun;
import com.b3dgs.lionengine.examples.input.TouchTargets;
import com.b3dgs.lionengine.examples.render.MovingRectangle;
import com.b3dgs.lionengine.examples.ui.TextFieldExample;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.web.BrowserImageDecoder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.launcher.web.WebLauncher;
import com.b3dgs.lionengine.platform.web.WebLogSink;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.web.WebFiles;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Runs the scenes of the desktop examples, unchanged, in a web page: {@link TouchTargets}, or the one the address
 * names, {@code ?arg=desert} for {@link DesertRun}, {@code ?arg=rectangle} for {@link MovingRectangle},
 * {@code ?arg=sound} for {@link SoundCheck}, {@code ?arg=text} for {@link TextFieldExample} (REQ-DOC-001, REQ-PLATFORM-009, ADR-0545).
 *
 * <p>
 * Only the wiring is of the web: {@link WebLauncher} opens the canvas, the devices and the sound, the files are beside
 * the page, and the JPEG is decoded by {@link BrowserImageDecoder}.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebExamples
{
    /** Largest pixel count of an image decoded by the browser: 1024 by 1024. */
    private static final int MAX_PIXELS = 1024 * 1024;
    /** Size of the moving rectangle frame. */
    private static final int RECTANGLE_WIDTH = 320;
    /** Height of the moving rectangle frame. */
    private static final int RECTANGLE_HEIGHT = 240;

    /**
     * Starts the page.
     *
     * @param arguments The name of the example, none for the first one.
     */
    public static void main(String[] arguments)
    {
        final String example = arguments.length > 0 ? arguments[0] : "";
        final LaunchOptions options = switch (example)
        {
            case "desert" -> LaunchOptions.of("LionEngine - desert", DesertRun.WIDTH, DesertRun.HEIGHT);
            case "rectangle" -> LaunchOptions.of("LionEngine - rectangle", RECTANGLE_WIDTH, RECTANGLE_HEIGHT);
            case "sound" -> LaunchOptions.of("LionEngine - sound check", SoundCheck.WIDTH, SoundCheck.HEIGHT);
            case "text" -> LaunchOptions.of("LionEngine - text", TextFieldExample.WIDTH, TextFieldExample.HEIGHT);
            default -> LaunchOptions.of("LionEngine - touch targets", TouchTargets.WIDTH, TouchTargets.HEIGHT);
        };
        WebLauncher.launch(options.withLog(new Log(new WebLogSink())), context -> create(example, context));
    }

    /**
     * Returns the files of an example, all in memory.
     *
     * @param folder The folder.
     * @return The resources.
     */
    private static Resources open(String folder)
    {
        try
        {
            final WebFiles files = WebFiles.open("assets/" + folder);
            files.preload(WebLauncher::showProgress);
            return new Resources(files);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Creates the scene of an example.
     *
     * @param example The name of the example.
     * @param context The game.
     * @return The scene.
     */
    private static Scene create(String example, GameContext context)
    {
        return switch (example)
        {
            case "desert" -> createDesert(context);
            case "rectangle" -> new MovingRectangle(context.getRenderer().getTextureStore(),
                                                    context.getWiring().getCommands(),
                                                    RECTANGLE_WIDTH,
                                                    RECTANGLE_HEIGHT);
            case "sound" -> new SoundCheck(context.getAudio(),
                                           open("sounds"),
                                           context.getRenderer().getTextureStore(),
                                           context.getWiring().getCommands());
            case "text" -> createText(context);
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
        final ImageCache cache = new ImageCache(open("desert"), context.getRenderer().getTextureStore());
        cache.setDecoder("jpg", new BrowserImageDecoder(MAX_PIXELS));
        return new DesertRun(cache, context.getWiring().getCommands());
    }

    /**
     * Creates the text fields, typed with a keyboard, an input method or an on-screen keyboard.
     *
     * @param context The game.
     * @return The scene.
     */
    private static Scene createText(GameContext context)
    {
        final InputState input = new InputState(TextFieldExample.bindings());
        // The scene advances its input state itself, as the targets.
        context.getDevice().attach(input);
        context.getGamepads().getGamepad(0).attach(input);
        final Resources resources = open("text");
        return new TextFieldExample(context.getPlatform(),
                                    input,
                                    resources,
                                    new ImageCache(resources, context.getRenderer().getTextureStore()),
                                    context.getWiring().getCommands(),
                                    context.getRenderer().getTextureStore());
    }

    /**
     * Creates the targets, hit with the mouse, by touch, with a keyboard or with a gamepad.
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

    /**
     * Private constructor.
     */
    private WebExamples()
    {
        throw new UnsupportedOperationException();
    }
}
