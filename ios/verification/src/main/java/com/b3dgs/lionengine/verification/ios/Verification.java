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
package com.b3dgs.lionengine.verification.ios;

import java.util.Arrays;

import org.robovm.apple.foundation.NSRange;
import org.robovm.apple.foundation.NSThread;
import org.robovm.apple.uikit.UITextField;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.ios.IosAudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.examples.material.DissolveShader;
import com.b3dgs.lionengine.examples.material.MaterialPanel;
import com.b3dgs.lionengine.examples.render.SmoothPanel;
import com.b3dgs.lionengine.examples.shadow.ShadowPanel;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.launcher.ios.GameApplication;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.SafeArea;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.ios.IosLogSink;
import com.b3dgs.lionengine.platform.ios.IosPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Application that checks the iOS front-end and ends with a status: it draws a known frame and reads it back, uses the
 * saves, the resources, an image, a socket and the text entry, waits for the sound to advance, then stops its loop to
 * see the game start again, where it ends (REQ-PLATFORM-008, ADR-0543).
 */
public final class Verification extends GameApplication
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
    /** Frames drawn before the capture. */
    private static final int CAPTURE_FRAME = 30;
    /** Frames drawn before the end of a run. */
    private static final int LAST_FRAME = 180;
    /** Frames drawn before the exit, the time for the verdict to leave the application. */
    private static final int EXIT_FRAME = 300;
    /** Frame where the text entry starts, and types. */
    private static final int TEXT_FRAME = 20;
    /** Frame where the text must have arrived, and a second one be composed. */
    private static final int TEXT_CHECK_FRAME = 30;
    /** Text typed. */
    private static final String TYPED = "h\u00e9";
    /** Text composed. */
    private static final String COMPOSED = "ka";
    /** Runs of the game: the first one, then its starts after an end. */
    private static final int RUNS = 4;

    /**
     * Starts the application.
     *
     * @param arguments The arguments, unused.
     */
    public static void main(String[] arguments)
    {
        launch(arguments, Verification.class);
    }

    /** Results. */
    private final Checklist list = new Checklist();
    /** Launches of the game. */
    private int launches;
    /** Exit status, known at the end of the last run. */
    private int status;

    /**
     * Creates the application, by the system.
     */
    public Verification()
    {
        super();
    }

    @Override
    protected LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine - verification", WIDTH, HEIGHT)
                            .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                            .withStorage("verification")
                            .withShaders(DissolveShader.createResources())
                            .withLog(new Log(new IosLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        launches++;
        list.check("game created", true, launches);
        final Watch watch = new Watch(context);
        context.getWiring().setLoopHook(watch);
        return new Square(context, watch);
    }

    /**
     * Checks the frame read back.
     *
     * @param context The game.
     */
    private void checkFrame(GameContext context)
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

        final Platform platform = context.getPlatform();
        final int width = platform.getSurfaceWidth();
        final int height = platform.getSurfaceHeight();
        final int[] surface = new int[width * height];
        context.getRenderer().capture(FrameSource.SURFACE, surface);
        final int left = platform.getPresentationGeometry().x() + 1;
        final int top = platform.getPresentationGeometry().y() + 1;
        final int shown = surface[top * width + left];
        list.check("square presented on " + width + " x " + height, shown == COLOR, Integer.toHexString(shown));
        final SafeArea area = platform.getCapability(SafeArea.class);
        list.check("safe area",
                   Math.min(Math.min(area.getLeft(), area.getRight()), Math.min(area.getTop(), area.getBottom())) >= 0,
                   area.getLeft() + ", " + area.getTop() + ", " + area.getRight() + ", " + area.getBottom());
    }

    /**
     * Ends a run: the loop stops and the application starts the game again, until the last run gives the verdict.
     *
     * @param context The game.
     */
    private void endRun(GameContext context)
    {
        if (launches == 1)
        {
            final long played = context.getAudioBackend() instanceof final IosAudioBackend sound
                ? sound.getPlayedFrames()
                : -1L;
            list.check("sound frames played", played > 0L, played);
        }
        if (launches < RUNS)
        {
            context.getWiring().stop();
        }
        else
        {
            list.check("started again after each end", launches == RUNS, launches);
            status = list.end();
        }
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
        }

        @Override
        public void exit()
        {
            panel.close();
            shadows.close();
            smooth.close();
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
        /** Texts of the player. */
        private final InputState input = new InputState(new BindingsBuilder().build());
        /** Text typed. */
        private final StringBuilder typed = new StringBuilder();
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

        /**
         * Returns the field the player types in.
         *
         * @return The field of the platform.
         */
        private UITextField getField()
        {
            final IosPlatform platform = (IosPlatform) context.getPlatform();
            return (UITextField) platform.getController().getView().getSubviews().get(0);
        }

        /**
         * Checks the text typed and composed, as the on-screen keyboard gives them.
         */
        private void checkText()
        {
            final TextEntry entry = context.getPlatform().getCapability(TextEntry.class);
            if (frames == TEXT_FRAME)
            {
                entry.start();
                final UITextField field = getField();
                list.check("text field focused", field.isFirstResponder(), field.isFirstResponder());
                field.insertText(TYPED + "x");
                field.deleteBackward();
                field.setMarkedText(COMPOSED, new NSRange(COMPOSED.length(), 0));
            }
            else if (frames == TEXT_CHECK_FRAME)
            {
                list.check("text typed", TYPED.contentEquals(typed), typed);
                final String composed = input.getComposition().getText();
                list.check("text composed", COMPOSED.equals(composed), composed);
            }
            else if (frames == LAST_FRAME)
            {
                final int covered = entry.getCoveredHeight();
                list.check("keyboard height", covered < context.getPlatform().getSurfaceHeight(), covered);
                entry.stop();
            }
        }

        @Override
        public void afterRender()
        {
            frames++;
            if (launches == 1)
            {
                checkText();
            }
            if (frames == CAPTURE_FRAME && launches == 1)
            {
                list.check("loop on the main thread", NSThread.isCurrentThreadMainThread(), Thread.currentThread());
                list.run("frame read back", () ->
                {
                    checkFrame(context);
                    return frames;
                });
                SystemChecks.run(list, context.getSaves());
            }
            else if (frames == LAST_FRAME)
            {
                endRun(context);
            }
            else if (frames == EXIT_FRAME)
            {
                System.exit(status);
            }
        }
    }
}
