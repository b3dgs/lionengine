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
import com.b3dgs.lionengine.examples.material.MaterialPanel;
import com.b3dgs.lionengine.examples.render.SmoothPanel;
import com.b3dgs.lionengine.examples.shadow.ShadowPanel;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.launcher.web.WebLauncher;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.web.WebLogSink;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.web.WebFiles;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Page that checks the web front-end and sends the result to its server: it draws a known frame and reads it back,
 * reads files, images and saves, talks to its server, takes a key, a press and a text given by the page itself, waits
 * for the sound to advance, then stops its loop and runs the game a second time on the same canvas (REQ-PLATFORM-009,
 * ADR-0545).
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
    /** Left side of the panel of the shaders and the meshes. */
    private static final int PANEL_X = 40;
    /** Top side of this panel. */
    private static final int PANEL_Y = 40;
    /** Top side of the panel of the shadows, under this one. */
    private static final int SHADOWS_Y = 100;
    /** Top side of the panel of the smooth textures, under this one. */
    private static final int SMOOTH_Y = 145;
    /** Top side of the rows of the large texture, at the left. */
    private static final int LARGE_Y = 60;
    /** Frame of the capture. */
    private static final int CAPTURE_FRAME = 10;
    /** Frame of the key and of the press. */
    private static final int INPUT_FRAME = 20;
    /** Frame where they must have arrived. */
    private static final int INPUT_CHECK_FRAME = 25;
    /** Frame where the page types. */
    private static final int TEXT_FRAME = 35;
    /** Frame where the text must have arrived. */
    private static final int TEXT_CHECK_FRAME = 40;
    /** Text typed by the page. */
    private static final String TYPED = "h\u00e9";
    /** Text composed by the page. */
    private static final String COMPOSED = "ka";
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
     * Types in the text field that follows the canvas, erases a character, then composes.
     *
     * @param id The identifier of the canvas.
     * @param typed The text typed, followed by a character that is erased.
     * @param composed The text composed.
     */
    @JSBody(params = {"id", "typed", "composed"}, script = """
        var field = document.getElementById(id).nextElementSibling;
        field.value += typed + 'x';
        field.dispatchEvent(new InputEvent('input'));
        field.value = field.value.slice(0, -1);
        field.dispatchEvent(new InputEvent('input'));
        field.dispatchEvent(new CompositionEvent('compositionupdate', {data: composed}));
        """)
    private static native void type(String id, String typed, String composed);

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
        final Verification verification = new Verification(list, files);
        for (int run = 1; run <= 2; run++)
        {
            final int expected = run;
            list.run("game ended", () -> verification.launch(expected));
        }
        list.end();
    }

    /** Results. */
    private final Checklist list;
    /** Files of the page. */
    private final WebFiles files;
    /** Launches of the game. */
    private int launches;

    /**
     * Creates the checks of the game.
     *
     * @param list The results.
     * @param files The files of the page.
     */
    private Verification(Checklist list, WebFiles files)
    {
        super();
        this.files = files;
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
                                        .withShaders(new Resources(files))
                                        .withLog(new Log(new WebLogSink())),
                           context ->
                           {
                               launches++;
                               final Watch watch = new Watch(context);
                               context.getWiring().setLoopHook(watch);
                               return new Square(context, watch);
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
     * @param large The texture uploaded by bands.
     * @return The size of the surface.
     */
    private Object checkFrame(GameContext context, LargeTexture large)
    {
        final int[] logical = new int[WIDTH * HEIGHT];
        context.getRenderer().capture(FrameSource.LOGICAL, logical);
        list.check("square drawn, top left pixel", logical[0] == COLOR, Integer.toHexString(logical[0]));
        final int below = logical[SIDE * WIDTH];
        list.check("black below the square", below == BLACK, Integer.toHexString(below));
        final String errors = MaterialPanel.check(logical, WIDTH, PANEL_X, PANEL_Y);
        list.check("shader, mesh and texture drawn into", errors.isEmpty(), errors);
        final String wrong = ShadowPanel.check(logical, WIDTH, PANEL_X, SHADOWS_Y);
        list.check("cast shadows", wrong.isEmpty(), wrong);
        final String sharp = SmoothPanel.check(logical, WIDTH, PANEL_X, SMOOTH_Y);
        list.check("smooth textures", sharp.isEmpty(), sharp);
        final String rows = large.check(logical, WIDTH, 0, LARGE_Y);
        list.check("large texture by bands, its pixels dropped", rows.isEmpty(), rows);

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
        /** Told each step. */
        private final Watch watch;
        /** Texture. */
        private int texture;
        /** Shaders, meshes and texture drawn into. */
        private MaterialPanel panel;
        /** Cast shadows. */
        private ShadowPanel shadows;
        /** Smooth textures. */
        private SmoothPanel smooth;

        /**
         * Creates the scene.
         *
         * @param context The game.
         * @param watch Told each step.
         */
        Square(GameContext context, Watch watch)
        {
            super();
            this.context = context;
            this.watch = watch;
        }

        @Override
        public void enter()
        {
            final int[] pixels = new int[SIDE * SIDE];
            Arrays.fill(pixels, COLOR);
            final TextureStore textures = context.getRenderer().getTextureStore();
            texture = textures.create(SIDE, SIDE, pixels);
            panel = new MaterialPanel(context.getRenderer());
            shadows = new ShadowPanel(context.getRenderer());
            smooth = new SmoothPanel(context.getRenderer());
            watch.large = new LargeTexture(textures);
        }

        @Override
        public void update(double stepSeconds)
        {
            watch.step();
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            final CommandBuffer commands = context.getWiring().getCommands();
            commands.add(texture, 0, 0, SIDE, SIDE).position(0.0f, 0.0f);
            panel.render(commands, PANEL_X, PANEL_Y);
            shadows.render(commands, PANEL_X, SHADOWS_Y);
            smooth.render(commands, PANEL_X, SMOOTH_Y);
            watch.large.render(commands, 0, LARGE_Y);
        }

        @Override
        public void exit()
        {
            panel.close();
            shadows.close();
            smooth.close();
            watch.large.close();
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
        /** Text typed. */
        private final StringBuilder typed = new StringBuilder();
        /** Texture uploaded by bands, made by the scene. */
        private LargeTexture large;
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

        /**
         * Reads the text of the step.
         */
        void step()
        {
            input.getTypedText().applyTo(typed);
        }

        @Override
        public void afterRender()
        {
            frames++;
            if (frames == CAPTURE_FRAME)
            {
                list.run("frame read back", () -> checkFrame(context, large));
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
                context.getPlatform().getCapability(TextEntry.class).start();
            }
            else if (frames == TEXT_FRAME)
            {
                typed.setLength(0);
                type(WebLauncher.CANVAS, TYPED, COMPOSED);
            }
            else if (frames == TEXT_CHECK_FRAME)
            {
                list.check("text typed", TYPED.contentEquals(typed), typed);
                final String composed = input.getComposition().getText();
                list.check("text composed", COMPOSED.equals(composed), composed);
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
