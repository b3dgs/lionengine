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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.FlashCurve;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The arena on screen: the animated background, the court in the horizontal or the vertical view, the neon sprites,
 * and the effects of a point (a camera shake and a flash).
 *
 * <p>
 * The court is centered in the logical frame. In the horizontal view the court {@code x} goes right and {@code y} goes
 * down: player 1 is on the left. In the vertical view the court is turned a quarter turn counter-clockwise: {@code x}
 * goes up and {@code y} goes right, player 1 is at the bottom. In both views a paddle moves along the screen axis its
 * keys and the mouse follow: {@link #toCourtY(double, double)} reads the pointer on that axis. Images are drawn as they
 * are in the horizontal view and turned with the render command rotation in the vertical one.
 * </p>
 *
 * <p>
 * The grid below the horizon scrolls and the paddles and the ball breathe, through {@link Animator}s of sheet frames
 * advanced by the update step. A shake comes from a {@link Camera} of one pixel per meter used only for its shake: the
 * court, the paddles and the ball move by its whole-pixel offset, the background and the text do not.
 * </p>
 */
final class Court
{
    /** Rotation of the images in the vertical view, in degrees counter-clockwise. */
    private static final float QUARTER_TURN = 90.0F;
    /** Center of the logical frame. */
    private static final int CENTER_X = Game.WIDTH / 2;
    /** Center of the logical frame. */
    private static final int CENTER_Y = Game.HEIGHT / 2;
    /** Half of the court length. */
    private static final double HALF_LENGTH = Tuning.LENGTH / 2.0;
    /** Half of the court width. */
    private static final double HALF_WIDTH = Tuning.WIDTH / 2.0;
    /** Top of the grid, the horizon line of the background. */
    private static final int HORIZON = 210;
    /** Frames of the grid scrolling. */
    private static final int GRID_FRAMES = 8;
    /** Duration of a grid frame, in seconds. */
    private static final double GRID_FRAME = 0.07;
    /** Frames of the breathing glow. */
    private static final int GLOW_FRAMES = 6;
    /** Duration of a glow frame, in seconds. */
    private static final double GLOW_FRAME = 0.11;
    /** Opacity of a flash at its start. */
    private static final double FLASH_ALPHA = 0.55;
    /** No tint. */
    private static final int NO_TINT = 0xFFFFFFFF;
    /** Color bits of a tint. */
    private static final int RGB = 0xFFFFFF;
    /** Layer of the background. */
    private static final int BACKGROUND_LAYER = -2;
    /** Layer of the flash, below the text. */
    private static final int FLASH_LAYER = Assets.TEXT_LAYER - 1;

    /**
     * Returns the frames {@code 0} to {@code count - 1}.
     *
     * @param count The number of frames.
     * @return The frames, in order.
     */
    private static int[] frames(int count)
    {
        final int[] frames = new int[count];
        for (int i = 0; i < count; i++)
        {
            frames[i] = i;
        }
        return frames;
    }

    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Images of the game. */
    private final Assets assets;
    /** Camera used for its shake only, one pixel per meter, centered on the frame. */
    private final Camera camera = new Camera(Game.WIDTH, Game.HEIGHT, Game.WIDTH);
    /** Scrolling of the grid. */
    private final Animator grid = new Animator();
    /** Breathing of the glow. */
    private final Animator glow = new Animator();
    /** Current view. */
    private Settings.View view = Settings.View.HORIZONTAL;
    /** Horizontal offset of the shake of this frame, in pixels. */
    private int shakeX;
    /** Vertical offset of the shake of this frame, in pixels. */
    private int shakeY;

    /**
     * Creates the arena in the horizontal view, its animations playing.
     *
     * @param commands The render commands of the frame.
     * @param assets The images of the game.
     */
    Court(CommandBuffer commands, Assets assets)
    {
        this.commands = commands;
        this.assets = assets;
        grid.play(new Animation(frames(GRID_FRAMES), GRID_FRAME, AnimationLoop.LOOP));
        glow.play(new Animation(frames(GLOW_FRAMES), GLOW_FRAME, AnimationLoop.PING_PONG));
    }

    /**
     * Sets the view.
     *
     * @param view The view.
     */
    void setView(Settings.View view)
    {
        this.view = view;
    }

    /**
     * Returns the view.
     *
     * @return The view.
     */
    Settings.View getView()
    {
        return view;
    }

    /**
     * Advances the animations and the shake by one update step; each scene that draws the court calls it at each of its
     * steps.
     *
     * @param seconds The step duration, in seconds.
     */
    void update(double seconds)
    {
        camera.capture();
        camera.update(seconds);
        grid.update(seconds);
        glow.update(seconds);
    }

    /**
     * Shakes the court and flashes the screen.
     *
     * @param amplitude The shake amplitude, in pixels.
     * @param duration The duration of the shake and the flash, in seconds.
     * @param color The color of the flash, packed {@code 0xAARRGGBB}; its alpha byte is ignored, the opacity of the
     *            flash starts at 0.55.
     */
    void impact(double amplitude, double duration, int color)
    {
        camera.shake(amplitude, Tuning.SHAKE_FREQUENCY, duration);
        assets.getFlash().start(color & RGB, duration, FLASH_ALPHA, 0.0, FlashCurve.LINEAR);
    }

    /**
     * Returns the frame of the grid scrolling.
     *
     * @return The frame, from {@code 0} to {@code 7}.
     */
    int getGridFrame()
    {
        return grid.getFrame();
    }

    /**
     * Converts a court position to a horizontal frame position, the shake included.
     *
     * @param x The position along the court.
     * @param y The position across the court.
     * @return The horizontal position in logical-frame pixels.
     */
    double toFrameX(double x, double y)
    {
        final double offset = view == Settings.View.HORIZONTAL ? x - HALF_LENGTH : y - HALF_WIDTH;
        return CENTER_X + shakeX + offset;
    }

    /**
     * Converts a court position to a vertical frame position, the shake included.
     *
     * @param x The position along the court.
     * @param y The position across the court.
     * @return The vertical position in logical-frame pixels.
     */
    double toFrameY(double x, double y)
    {
        final double offset = view == Settings.View.HORIZONTAL ? y - HALF_WIDTH : HALF_LENGTH - x;
        return CENTER_Y + shakeY + offset;
    }

    /**
     * Converts a frame position, such as the mouse pointer, to a position across the court, without the shake.
     *
     * @param frameX The horizontal position in logical-frame pixels.
     * @param frameY The vertical position in logical-frame pixels.
     * @return The position across the court, on the axis the paddles move along.
     */
    double toCourtY(double frameX, double frameY)
    {
        final double frame = view == Settings.View.HORIZONTAL ? frameY - CENTER_Y : frameX - CENTER_X;
        return frame + HALF_WIDTH;
    }

    /**
     * Draws the background: the sky and the scrolling grid; begins a frame by reading the shake offset.
     *
     * @param alpha The interpolation factor of the frame.
     */
    void drawBackground(double alpha)
    {
        shakeX = -(camera.getPixelX(alpha) + CENTER_X);
        shakeY = camera.getPixelY(alpha) + CENTER_Y;
        final Image sky = assets.getBackground();
        commands.add(sky.getTexture(), 0, 0, sky.getWidth(), sky.getHeight()).layer(BACKGROUND_LAYER);
        final SpriteSheet sheet = assets.getGrid();
        final int frame = grid.getFrame();
        commands.add(sheet.getImage().getTexture(),
                     sheet.getCellX(frame),
                     sheet.getCellY(frame),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position(0.0F, HORIZON)
                .layer(BACKGROUND_LAYER);
    }

    /**
     * Draws the court.
     *
     * @param layer The layer.
     */
    void drawCourt(int layer)
    {
        final Image image = assets.getCourt();
        commands.add(image.getTexture(), 0, 0, image.getWidth(), image.getHeight());
        place(image.getWidth(), image.getHeight(), HALF_LENGTH, HALF_WIDTH).layer(layer);
    }

    /**
     * Draws the breathing frame of a neon sheet of the horizontal view, centered on a court position.
     *
     * @param sheet The sheet of glow frames.
     * @param x The position along the court.
     * @param y The position across the court.
     * @param stretch The scale across the court, {@code 1} for none.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     * @param layer The layer.
     */
    void drawNeon(SpriteSheet sheet, double x, double y, double stretch, int color, int layer)
    {
        drawNeon(sheet, x, y, stretch, color, 1.0, layer);
    }

    /**
     * Draws the breathing frame of a neon sheet as a faint copy, as the trail of the ball.
     *
     * @param sheet The sheet of glow frames.
     * @param x The position along the court.
     * @param y The position across the court.
     * @param opacity The opacity, from {@code 0} to {@code 1}.
     * @param layer The layer.
     */
    void drawGhost(SpriteSheet sheet, double x, double y, double opacity, int layer)
    {
        drawNeon(sheet, x, y, 1.0, NO_TINT, opacity, layer);
    }

    /**
     * Draws the breathing frame of a neon sheet of the horizontal view, centered on a court position.
     *
     * @param sheet The sheet of glow frames.
     * @param x The position along the court.
     * @param y The position across the court.
     * @param stretch The scale across the court, {@code 1} for none.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     * @param opacity The opacity, from {@code 0} to {@code 1}.
     * @param layer The layer.
     */
    private void drawNeon(SpriteSheet sheet,
                          double x,
                          double y,
                          double stretch,
                          int color,
                          double opacity,
                          int layer)
    {
        final int frame = glow.getFrame();
        final int width = sheet.getCellWidth();
        final int height = sheet.getCellHeight();
        commands.add(sheet.getImage().getTexture(), sheet.getCellX(frame), sheet.getCellY(frame), width, height);
        place(width, height, x, y).scale(1.0F, (float) stretch).tint(color).alpha((float) opacity).layer(layer);
    }

    /**
     * Advances the flash by the frame time and draws it, fading out, over the whole frame. The unscaled time keeps it
     * fading during a pause.
     *
     * @param unscaledSeconds The unscaled frame time, in seconds.
     */
    void drawFlash(double unscaledSeconds)
    {
        assets.getFlash().update(unscaledSeconds);
        assets.getFlash().render(commands, Game.WIDTH, Game.HEIGHT, FLASH_LAYER);
    }

    /**
     * Places the last render command, a source rectangle of the horizontal view, centered on a court position and
     * turned for the view.
     *
     * @param width The width of the source rectangle.
     * @param height The height of the source rectangle.
     * @param x The position along the court.
     * @param y The position across the court.
     * @return The render commands, to complete the entry.
     */
    private CommandBuffer place(int width, int height, double x, double y)
    {
        return commands.pivot((float) (width / 2.0), (float) (height / 2.0))
                       .position((float) toFrameX(x, y), (float) toFrameY(x, y))
                       .rotation(view == Settings.View.HORIZONTAL ? 0.0F : QUARTER_TURN);
    }
}
