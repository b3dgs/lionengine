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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Scene drawing a runner, animated from a PNG sprite sheet, across a desert backdrop decoded from a JPEG image
 * (REQ-SPRITE-009, REQ-RES-002, REQ-DOC-001, ADR-0116).
 *
 * <p>
 * The same scene runs on the desktop ({@code DesertRunDesktop}) and on Android ({@code DesertRunAndroid}): it only
 * reads its two images by key through the {@link ImageCache} it is given. The wiring of each platform decides where the
 * files are and how a JPEG is decoded: on the desktop, the files packaged with the classes and the ImageIO decoder; on
 * Android, the assets of the application and the {@code BitmapFactory} decoder, both registered for the extension
 * {@code jpg}. The PNG sheet is decoded by the built-in decoder everywhere. The runner loops its four poses while it
 * crosses the frame, and comes back on the left once it has left it on the right.
 * </p>
 *
 * <p>
 * The images are acquired when the scene is created, while the game is wired, and released when it is disposed, once
 * the loop has stopped ({@code SceneManager.clear()}): both happen on the thread that wires the game, which owns the
 * image cache (ADR-0055); the runtime thread only animates and draws them. A scene that acquired them in
 * {@link #enter()}, on the runtime thread, could not release them after the loop stopped, on the desktop and on
 * Android alike ({@code OQ-187}).
 * </p>
 *
 * @since 11.0.0
 */
public final class DesertRun implements Scene
{
    /** Logical frame width in pixels, the width of the backdrop. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels, the height of the backdrop. */
    public static final int HEIGHT = 240;
    /** Folder of the images: the package folder next to this class on the desktop, the asset folder on Android. */
    public static final String FOLDER = "desert";
    /** Key of the backdrop, a JPEG image of {@link #WIDTH} by {@link #HEIGHT} pixels. */
    public static final ResourceKey BACKDROP = new ResourceKey("desert.jpg");
    /** Key of the runner image, a PNG sheet of four poses in one row. */
    public static final ResourceKey RUNNER_IMAGE = new ResourceKey("runner.png");
    /** Id of the runner sheet. */
    public static final ResourceKey RUNNER_SHEET = new ResourceKey("sheets/runner");
    /** Width of a runner pose in pixels. */
    public static final int CELL_WIDTH = 24;
    /** Height of a runner pose in pixels. */
    public static final int CELL_HEIGHT = 32;
    /** Running animation: the four poses, 0.1 s each, looped. */
    public static final Animation RUN = new Animation(new int[]
    {
        0, 1, 2, 3
    }, 0.1, AnimationLoop.LOOP);
    /** Speed of the runner in logical-frame pixels per second. */
    public static final double SPEED = 48.0;
    /** Vertical position of the center of the runner, in logical-frame pixels. */
    public static final double GROUND = 196.0;
    /** Horizontal position of the center of the runner when the scene enters: just outside the frame on the left. */
    public static final double START = -CELL_WIDTH / 2.0;

    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Backdrop image, acquired until the scene is disposed. */
    private final Image backdropImage;
    /** Sheets of the scene, acquired until the scene is disposed. */
    private final SheetGroup sheets;
    /** Backdrop sprite. */
    private final Sprite backdropSprite;
    /** Runner sprite and its animation. */
    private final AnimatedSprite runner;
    /** Horizontal position of the runner at the last step, in pixels. */
    private double x;
    /** Horizontal position of the runner at the step before, in pixels. */
    private double previousX;

    /**
     * Creates the scene and acquires its images, on the thread that wires the game.
     *
     * @param cache The image cache of the game, reading {@link #BACKDROP} and {@link #RUNNER_IMAGE}, with a decoder
     *            registered for {@code jpg}.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an image is missing or unreadable.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image is invalid.
     */
    public DesertRun(ImageCache cache, CommandBuffer commands)
    {
        super();

        this.commands = commands;
        backdropImage = cache.load(BACKDROP);
        backdropSprite = new Sprite(backdropImage);
        backdropSprite.setPivot(0.0, 0.0);
        sheets = new SheetGroup(cache);
        runner = new AnimatedSprite(new Sprite(sheets.add(RUNNER_SHEET,
                                                          RUNNER_IMAGE,
                                                          new SheetGrid(CELL_WIDTH, CELL_HEIGHT))));
        runner.getSprite().setLayer(1);
    }

    /**
     * Returns the horizontal position of the runner at the last step.
     *
     * @return The position of its center in logical-frame pixels.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the pose of the runner shown at the last step.
     *
     * @return The cell index of the pose in the sheet.
     */
    public int getPose()
    {
        return runner.getSprite().getFrame();
    }

    /**
     * Starts the run from the left of the frame.
     */
    @Override
    public void enter()
    {
        x = START;
        previousX = START;
        runner.play(RUN);
    }

    @Override
    public void update(double stepSeconds)
    {
        previousX = x;
        x += SPEED * stepSeconds;
        if (x >= WIDTH + CELL_WIDTH / 2.0)
        {
            x -= WIDTH + CELL_WIDTH;
            previousX -= WIDTH + CELL_WIDTH;
        }
        runner.update(stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        backdropSprite.render(commands);
        runner.render(commands, previousX + (x - previousX) * alpha, GROUND);
    }

    /**
     * Stops the animation; the images stay acquired until the scene is disposed.
     */
    @Override
    public void exit()
    {
        runner.stop();
    }

    /**
     * Releases the images, on the thread that created the scene, once the loop has stopped.
     */
    @Override
    public void dispose()
    {
        sheets.release();
        backdropImage.release();
    }
}
