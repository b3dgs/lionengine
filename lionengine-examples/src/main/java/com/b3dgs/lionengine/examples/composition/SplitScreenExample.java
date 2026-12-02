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
package com.b3dgs.lionengine.examples.composition;

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.composition.SplitLayout;
import com.b3dgs.lionengine.composition.ViewFrame;
import com.b3dgs.lionengine.composition.Views;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Split screen: two local players, each followed by the camera of its own view, side by side over the same world
 * (REQ-MP-001, REQ-CAM-004, REQ-CAM-009, ADR-0031 section 3, ADR-0099, ADR-0146 decision 5, ADR-0149).
 *
 * <p>
 * Setup: the logical frame is {@value #FRAME_WIDTH} by {@value #FRAME_HEIGHT} pixels, cut by
 * {@link SplitLayout#SIDE_BY_SIDE} into two views of 160 by 180 pixels ({@link Views#split}); each camera shows
 * {@value #VIEW_WIDTH} m across its view, {@value #PIXELS_PER_METER} pixels per meter, and follows the walker of its
 * player by its key ({@code 1} or {@code 2}) through a small follow lookup over the walkers. Player 1 walks with the
 * left half of the keyboard ({@code A}, {@code D}), player 2 with the right half (the arrows), each through a device
 * of its own.
 * </p>
 *
 * <p>
 * Each step delivers the inbox, captures the cameras, moves the walkers, then updates the cameras, which follow at
 * once. Each frame renders both views with {@link Views#render}: the renderer draws both walkers in each view from
 * the {@link ViewTransform} of the frame, so each player sees itself in the middle of its view and the other one
 * where the world puts it, and the backend clips each view to its half. Headless: {@link #run(Log, RenderBackend)}
 * plays a script of key events, posted from the calling thread, and presents one frame per step to the given backend.
 * </p>
 *
 * @since 11.0.0
 */
public final class SplitScreenExample
{
    /** Width of the logical frame, in pixels. */
    public static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int FRAME_HEIGHT = 180;
    /** Pixels per meter of each view. */
    public static final int PIXELS_PER_METER = 16;
    /** Width of each view, in meters: its 160 pixels at {@value #PIXELS_PER_METER} pixels per meter. */
    public static final double VIEW_WIDTH = 10.0;
    /** Presentation factor of the frames: half-way to the next step. */
    public static final double ALPHA = 0.5;
    /** Steps of the script, one frame each. */
    public static final int STEPS = 60;
    /** Size of a walker sprite, in pixels. */
    public static final int SPRITE = 16;
    /** Start of player 1, in meters. */
    public static final double FIRST_START = 0.0;
    /** Start of player 2, in meters. */
    public static final double SECOND_START = 3.0;
    /** Height of the walkers' centers, in meters. */
    public static final double GROUND = 0.5;

    /** Step of the script, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Step at which player 1 starts walking right. */
    private static final int FIRST_WALK = 5;
    /** Step at which player 2 starts walking left. */
    private static final int SECOND_WALK = 10;
    /** Step at which both players stop. */
    private static final int STOP = 40;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 8;
    /** Pivot of the walker sprite, its center, in pixels. */
    private static final float PIVOT = 8.0F;
    /** Centimeters per meter, for the log. */
    private static final double CENTIMETERS_PER_METER = 100.0;
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;

    /**
     * Private constructor.
     */
    private SplitScreenExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the script: player 1 walks right, player 2 walks left past it, both stop; one frame per step.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the walkers.
     * @param backend The render backend receiving the frames.
     * @return The positions of the walkers and of the cameras at the end.
     */
    public static Result run(Log log, RenderBackend backend)
    {
        final Inbox inbox = new GameLoop(LoopConfig.DEFAULT, log, step ->
        {
            // The example runs the steps itself.
        }, (alpha, delta) ->
        {
            // The example renders the frames itself.
        }).getInbox();
        final Walker[] walkers = {new Walker(inbox, Walker.LEFT_HALF, FIRST_START, GROUND),
                                  new Walker(inbox, Walker.RIGHT_HALF, SECOND_START, GROUND)};
        final Views views = Views.split(SplitLayout.SIDE_BY_SIDE,
                                        FRAME_WIDTH,
                                        FRAME_HEIGHT,
                                        List.of(follower(walkers, 1), follower(walkers, 2)));
        final TextureStore textures = backend.getTextureStore();
        final int texture = textures.create(SPRITE, SPRITE, sprite());
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
        for (int step = 0; step < STEPS; step++)
        {
            post(walkers, step);
            // Update step: the inbox first, as the loop does, then the cameras capture, the world moves, they follow.
            inbox.deliverAll();
            for (int i = 0; i < walkers.length; i++)
            {
                views.get(i).getCamera().capture();
                walkers[i].update(STEP);
            }
            for (int i = 0; i < walkers.length; i++)
            {
                views.get(i).getCamera().update(STEP);
            }
            // Frame: both views, the same world in each.
            commands.clear();
            views.render(commands, ALPHA, (buffer, frame) -> draw(buffer, frame, walkers, texture));
            backend.present(commands);
        }
        textures.release(texture);
        final Result result = new Result(walkers[0].getX(),
                                         walkers[1].getX(),
                                         views.get(0).getCamera().getX(),
                                         views.get(1).getCamera().getX());
        log.log(LogLevel.INFO,
                "Walkers at x in centimeters:",
                Math.round(result.firstX() * CENTIMETERS_PER_METER),
                Math.round(result.secondX() * CENTIMETERS_PER_METER));
        return result;
    }

    /**
     * Creates the camera of a player: {@value #VIEW_WIDTH} m across, following the walker of the player.
     *
     * @param walkers The walkers.
     * @param key The key of the walker to follow, its rank from {@code 1}.
     * @return The camera, centered on the walker.
     */
    private static Camera follower(Walker[] walkers, long key)
    {
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
        camera.getFollow().setLookup((target, position) ->
        {
            final Walker walker = walkers[(int) target - 1];
            position[0] = walker.getX();
            position[1] = walker.getY();
            return true;
        });
        camera.getFollow().start(key);
        camera.snap();
        return camera;
    }

    /**
     * Posts the key events of a step, as the keyboard adapter does from its platform thread.
     *
     * @param walkers The walkers.
     * @param step The step.
     */
    private static void post(Walker[] walkers, int step)
    {
        switch (step)
        {
            case FIRST_WALK -> walkers[0].getKeys().press(Key.D);
            case SECOND_WALK -> walkers[1].getKeys().press(Key.LEFT);
            case STOP ->
            {
                walkers[0].getKeys().release(Key.D);
                walkers[1].getKeys().release(Key.LEFT);
            }
            default ->
            {
                // No key event at this step.
            }
        }
    }

    /**
     * Draws both walkers in a view, centered on their interpolated positions; the second one above the first.
     *
     * @param commands The commands, the viewport set to the view's.
     * @param frame The values of the view.
     * @param walkers The walkers.
     * @param texture The texture of the walkers.
     */
    private static void draw(CommandBuffer commands, ViewFrame frame, Walker[] walkers, int texture)
    {
        final ViewTransform transform = frame.getTransform();
        for (int i = 0; i < walkers.length; i++)
        {
            final Walker walker = walkers[i];
            commands.add(texture, 0, 0, SPRITE, SPRITE)
                    .position((float) transform.toScreenX(walker.getX(frame.getAlpha())),
                              (float) transform.toScreenY(walker.getY()))
                    .pivot(PIVOT, PIVOT)
                    .layer(i);
        }
    }

    /**
     * Creates the pixels of the walker sprite: a white square.
     *
     * @return The pixels.
     */
    private static int[] sprite()
    {
        final int[] pixels = new int[SPRITE * SPRITE];
        Arrays.fill(pixels, WHITE);
        return pixels;
    }

    /**
     * Outcome of {@link SplitScreenExample#run(Log, RenderBackend)}.
     *
     * @param firstX The position of player 1, in meters.
     * @param secondX The position of player 2, in meters.
     * @param firstCameraX The center of the camera of view 1, in meters.
     * @param secondCameraX The center of the camera of view 2, in meters.
     * @since 11.0.0
     */
    public record Result(double firstX, double secondX, double firstCameraX, double secondCameraX)
    {
        // Values only.
    }
}
