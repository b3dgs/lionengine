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
package com.b3dgs.lionengine.verification.web;

import java.io.IOException;
import java.util.Arrays;

import org.teavm.jso.JSBody;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.web.WebAudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.launcher.web.WebLauncher;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.web.WebLogSink;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.web.WebFiles;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Page that checks the web front-end and sends the result to its server: it draws a known frame and reads it back,
 * reads files, images and saves, talks to its server, takes a key and a press given by the page itself, waits for the sound to advance, then
 * stops its loop and runs the game a second time on the same canvas (REQ-PLATFORM-009, ADR-0545).
 */
public final class Verification
{
    /** Logical width. */
    static final int WIDTH = 320;
    /** Logical height. */
    static final int HEIGHT = 180;
    /** Side of the square. */
    static final int SIDE = 20;
    /** Color of the square, whose components differ, so that a swap shows. */
    static final int COLOR = 0xFF3080F0;
    /** Black, opaque. */
    static final int BLACK = 0xFF000000;
    /** Frame of the capture. */
    private static final int CAPTURE_FRAME = 10;
    /** Frame of the key and of the press. */
    private static final int INPUT_FRAME = 20;
    /** Frame where they must have arrived. */
    private static final int INPUT_CHECK_FRAME = 25;
    /** Frame from which the sound is checked. */
    private static final int SOUND_FRAME = 60;
    /** Last frame of a run whose sound does not play: a browser may start its output a few seconds late. */
    private static final int LAST_FRAME = 600;
    /** Action of the key. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Action of the press. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);

    /**
     * Presses a key, and touches the center of the canvas.
     *
     * @param id The identifier of the canvas.
     */
    @JSBody(params = "id", script = """
        var canvas = document.getElementById(id), box = canvas.getBoundingClientRect();
        canvas.dispatchEvent(new KeyboardEvent('keydown', {code: 'Space', key: ' ', cancelable: true}));
        canvas.dispatchEvent(new PointerEvent('pointerdown', {pointerType: 'touch', pointerId: 5, buttons: 1,
            clientX: box.left + box.width / 2, clientY: box.top + box.height / 2, cancelable: true}));
        """)
    private static native void press(String id);

    /**
     * Starts the page.
     *
     * @param arguments None.
     * @throws IOException If the server does not give the files.
     */
    public static void main(String[] arguments) throws IOException
    {
        final Checklist list = new Checklist();
        final WebFiles files = WebFiles.open("assets");
        final int[] last = new int[2];
        files.preload((loaded, count) ->
        {
            WebLauncher.showProgress(loaded, count);
            last[0] = loaded;
            last[1] = count;
        });
        list.check("files loaded", last[0] == last[1] && last[0] > 0, last[0] + " of " + last[1]);
        BrowserChecks.run(list, files);
        NetworkChecks.run(list);
        final Verification verification = new Verification(list);
        for (int run = 1; run <= 2; run++)
        {
            final int expected = run;
            list.run("game ended", () -> verification.launch(expected));
        }
        list.end();
    }

    /** Results. */
    private final Checklist list;
    /** Launches of the game. */
    private int launches;

    /**
     * Creates the checks of the game.
     *
     * @param list The results.
     */
    private Verification(Checklist list)
    {
        super();
        this.list = list;
    }

    /**
     * Runs the game until its end.
     *
     * @param expected The launches expected at the end.
     * @return The launches.
     */
    private Object launch(int expected)
    {
        WebLauncher.launch(LaunchOptions.of("LionEngine - verification", WIDTH, HEIGHT)
                                        .withStorage(BrowserChecks.GAME)
                                        .withLog(new Log(new WebLogSink())),
                           context ->
                           {
                               launches++;
                               context.getWiring().setLoopHook(new Watch(context));
                               return new Square(context);
                           });
        if (launches != expected)
        {
            throw new IllegalStateException("launches: " + launches);
        }
        return launches;
    }

    /**
     * Checks the frame read back.
     *
     * @param context The game.
     * @return The size of the surface.
     */
    private Object checkFrame(GameContext context)
    {
        final int[] logical = new int[WIDTH * HEIGHT];
        context.getRenderer().capture(FrameSource.LOGICAL, logical);
        list.check("square drawn, top left pixel", logical[0] == COLOR, Integer.toHexString(logical[0]));
        final int below = logical[SIDE * WIDTH];
        list.check("black below the square", below == BLACK, Integer.toHexString(below));

        final Platform platform = context.getPlatform();
        final int width = platform.getSurfaceWidth();
        final int height = platform.getSurfaceHeight();
        final int[] surface = new int[width * height];
        context.getRenderer().capture(FrameSource.SURFACE, surface);
        final int left = platform.getPresentationGeometry().x() + 1;
        final int top = platform.getPresentationGeometry().y() + 1;
        final int shown = surface[top * width + left];
        list.check("square presented", shown == COLOR, Integer.toHexString(shown));
        return width + " x " + height;
    }

    /**
     * Gives what the sound played.
     *
     * @param context The game.
     * @return The number of frames played, negative if the game has no sound.
     */
    private static long getPlayed(GameContext context)
    {
        return context.getAudioBackend() instanceof final WebAudioBackend sound ? sound.getPlayedFrames() : -1L;
    }

    /**
     * Scene of the frame: a square at the top left corner.
     */
    private static final class Square implements Scene
    {
        /** Game. */
        private final GameContext context;
        /** Texture. */
        private int texture;

        /**
         * Creates the scene.
         *
         * @param context The game.
         */
        Square(GameContext context)
        {
            super();
            this.context = context;
        }

        @Override
        public void enter()
        {
            final int[] pixels = new int[SIDE * SIDE];
            Arrays.fill(pixels, COLOR);
            final TextureStore textures = context.getRenderer().getTextureStore();
            texture = textures.create(SIDE, SIDE, pixels);
        }

        @Override
        public void update(double stepSeconds)
        {
            // The frame is still.
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            context.getWiring().getCommands().add(texture, 0, 0, SIDE, SIDE).position(0.0f, 0.0f);
        }

        @Override
        public void exit()
        {
            context.getRenderer().getTextureStore().release(texture);
        }
    }

    /**
     * Counts the frames and checks at the chosen ones.
     */
    private final class Watch implements LoopHook
    {
        /** Game. */
        private final GameContext context;
        /** State of the keys and of the pointer. */
        private final InputState input = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                             .bind(FIRE, PointerButton.LEFT)
                                                                             .build());
        /** Frames presented. */
        private int frames;

        /**
         * Creates the watch.
         *
         * @param context The game.
         */
        Watch(GameContext context)
        {
            super();
            this.context = context;
            context.addInput(input);
        }

        @Override
        public void afterRender()
        {
            frames++;
            if (frames == CAPTURE_FRAME)
            {
                list.run("frame read back", () -> checkFrame(context));
            }
            else if (frames == INPUT_FRAME)
            {
                press(WebLauncher.CANVAS);
            }
            else if (frames == INPUT_CHECK_FRAME)
            {
                list.check("key held", input.isDown(JUMP), input.isDown(JUMP));
                list.check("touch held", input.isDown(FIRE), input.isDown(FIRE));
                list.check("touch at the center",
                           Math.abs(input.getPointerX(0) - WIDTH / 2) < 1.0
                                                  && Math.abs(input.getPointerY(0) - HEIGHT / 2) < 1.0,
                           input.getPointerX(0) + ", " + input.getPointerY(0));
            }
            else if (frames >= SOUND_FRAME)
            {
                final long played = getPlayed(context);
                if (played > 0L || frames == LAST_FRAME)
                {
                    list.check("sound frames played", played > 0L, played);
                    context.getWiring().stop();
                }
            }
        }
    }
}
