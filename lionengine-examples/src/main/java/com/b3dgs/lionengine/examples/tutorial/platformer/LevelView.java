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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.composition.ViewFrame;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws the objects of the level over the background and the tile map: the den, the coins, the hedgehogs, the fox,
 * then the counter of the coins and, at the end, the message of the level cleared.
 *
 * <p>
 * The view reads the level but never changes it. The scene calls {@link #render(CommandBuffer, ViewFrame)} once per
 * displayed frame, after it has drawn the background and the tile map. The world is in meters, Y up, and the frame in
 * pixels, Y down: the transform of the view converts ({@code toScreenX}, {@code toScreenY}). The fox and the hedgehogs
 * are drawn between their positions of the last two steps ({@link ViewFrame#getAlpha()}), so they move smoothly at any
 * frame rate. Each sprite has its pivot at the feet of what it shows, so it is drawn at the bottom of the object, and a
 * negative horizontal scale mirrors it: the fox and the hedgehog face their walk.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelView
{
    /** Cells per row of the fox, the coin and the hedgehog animations. */
    public static final int FRAMES = 4;
    /** Row of the fox running. */
    public static final int RUN_ROW = 1;
    /** Cell of the fox rising. */
    public static final int JUMP_CELL = 8;
    /** Cell of the fox falling. */
    public static final int FALL_CELL = 9;
    /** Cell of the den with the fox inside. */
    public static final int DEN_CLEARED = 1;
    /** Text of the level cleared. */
    public static final String CLEARED = "LEVEL CLEAR!";

    /** Speed under which the fox stands still, in meters per second. */
    private static final double STILL = 0.5;
    /** Cells of the run per meter run. */
    private static final double STRIDE = 2.0;
    /** Cells per second of the fox standing still. */
    private static final double IDLE_RATE = 2.0;
    /** Cells per second of a coin spinning. */
    private static final double SPIN_RATE = 8.0;
    /** Cells per second of a hedgehog walking. */
    private static final double WALK_RATE = 6.0;
    /** Center of the coin of the counter, in pixels from the top-left corner of the frame. */
    private static final int COUNTER_COIN = 24;
    /** Left edge of the counter text, in pixels. */
    private static final int COUNTER_X = 44;
    /** Top edge of the counter text, in pixels. */
    private static final int COUNTER_Y = 14;
    /** Scale of the counter text. */
    private static final int COUNTER_SCALE = 2;
    /** Top edge of the message, in pixels. */
    private static final int MESSAGE_Y = 120;
    /** Scale of the message. */
    private static final int MESSAGE_SCALE = 4;
    /** Gold, packed {@code 0xAARRGGBB}: the message. */
    private static final int GOLD = 0xFFFFC107;
    /** Separator of the counter. */
    private static final String OF = " / ";
    /** Longest counter, in characters. */
    private static final int COUNTER_LENGTH = 16;

    // #region view-fox-frame
    /**
     * Returns the cell of the fox for its state: rising or falling in the air, running, or still.
     *
     * @param grounded {@code true} if the fox stands on a floor.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second, Y up.
     * @param x The horizontal position, in meters: the run animates with the distance, so the feet follow the ground.
     * @param time The time since the start, in seconds: the fox standing still breathes.
     * @return The cell of the fox sheet.
     */
    public static int getFoxFrame(boolean grounded, double velocityX, double velocityY, double x, double time)
    {
        final int cell;
        if (!grounded)
        {
            cell = velocityY > 0.0 ? JUMP_CELL : FALL_CELL;
        }
        else if (Math.abs(velocityX) > STILL)
        {
            cell = RUN_ROW * FRAMES + Math.floorMod((int) Math.floor(x * STRIDE), FRAMES);
        }
        else
        {
            cell = (int) (time * IDLE_RATE) % FRAMES;
        }
        return cell;
    }
    // #endregion view-fox-frame

    /**
     * Interpolates between the positions of the last two steps.
     *
     * @param previous The value at the step before.
     * @param current The value at the last step.
     * @param alpha The part of the step elapsed, from {@code 0} to {@code 1}.
     * @return The value drawn.
     */
    private static double interpolate(double previous, double current, double alpha)
    {
        return previous + (current - previous) * alpha;
    }

    /** The level. */
    private final Level level;
    /** The fox. */
    private final Sprite fox;
    /** The coin, also drawn in the counter. */
    private final Sprite coin;
    /** The hedgehog. */
    private final Sprite hedgehog;
    /** The den. */
    private final Sprite den;
    /** The font. */
    private final BitmapFont font;
    /** The style of the counter. */
    private final TextStyle counterStyle = new TextStyle().scale(COUNTER_SCALE);
    /** The style of the message. */
    private final TextStyle messageStyle = new TextStyle().align(TextAlign.CENTER).scale(MESSAGE_SCALE).tint(GOLD);
    /** The counter, written again at each frame without allocating. */
    private final StringBuilder counter = new StringBuilder(COUNTER_LENGTH);

    /**
     * Creates the view.
     *
     * @param assets The sheets and the font.
     * @param level The level to draw.
     */
    public LevelView(PlatformerAssets assets, Level level)
    {
        super();

        this.level = level;
        fox = new Sprite(assets.getFox());
        coin = new Sprite(assets.getItems());
        hedgehog = new Sprite(assets.getMonsters());
        den = new Sprite(assets.getDen());
        font = assets.getFont();
    }

    // #region view-render
    /**
     * Draws the objects of the level in a view, in drawing order: each command covers the ones before.
     *
     * @param commands The render commands of the frame.
     * @param frame The frame of the view: its transform and the interpolation factor.
     */
    public void render(CommandBuffer commands, ViewFrame frame)
    {
        final ViewTransform transform = frame.getTransform();
        final double alpha = frame.getAlpha();
        renderGoal(commands, transform);
        renderCoins(commands, transform);
        renderHedgehogs(commands, transform, alpha);
        if (!level.isCleared())
        {
            renderFox(commands, transform, alpha);
        }
        renderCounter(commands, frame);
    }
    // #endregion view-render

    // #region view-goal
    /**
     * Draws the den, the fox inside once the level is cleared.
     *
     * @param commands The render commands of the frame.
     * @param transform The transform of the view.
     */
    private void renderGoal(CommandBuffer commands, ViewTransform transform)
    {
        final Area goal = level.getGoal();
        den.setFrame(level.isCleared() ? DEN_CLEARED : 0);
        den.render(commands,
                   transform.toScreenX(goal.left() + goal.width() / 2.0),
                   transform.toScreenY(goal.bottom()));
    }
    // #endregion view-goal

    // #region view-coins
    /**
     * Draws the coins not taken, spinning.
     *
     * @param commands The render commands of the frame.
     * @param transform The transform of the view.
     */
    private void renderCoins(CommandBuffer commands, ViewTransform transform)
    {
        final Coins coins = level.getCoins();
        coin.setFrame((int) (level.getTime() * SPIN_RATE) % FRAMES);
        for (int i = 0; i < coins.size(); i++)
        {
            if (!coins.isTaken(i))
            {
                final Area area = coins.get(i);
                coin.render(commands,
                            transform.toScreenX(area.left() + area.width() / 2.0),
                            transform.toScreenY(area.bottom() + area.height() / 2.0));
            }
        }
    }
    // #endregion view-coins

    // #region view-hedgehogs
    /**
     * Draws the hedgehogs walking, facing their walk: the image faces left, so walking right mirrors it.
     *
     * @param commands The render commands of the frame.
     * @param transform The transform of the view.
     * @param alpha The part of the step elapsed.
     */
    private void renderHedgehogs(CommandBuffer commands, ViewTransform transform, double alpha)
    {
        final Hedgehogs hedgehogs = level.getHedgehogs();
        hedgehog.setFrame((int) (level.getTime() * WALK_RATE) % FRAMES);
        for (int i = 0; i < hedgehogs.size(); i++)
        {
            final Transformable position = hedgehogs.getTransformable(i);
            final double x = interpolate(position.getPreviousX(), position.getX(), alpha);
            final double y = interpolate(position.getPreviousY(), position.getY(), alpha);
            hedgehog.setScale(-hedgehogs.getFacing(i), 1.0);
            hedgehog.render(commands,
                            transform.toScreenX(x),
                            transform.toScreenY(y - Hedgehogs.HEIGHT / 2.0));
        }
    }
    // #endregion view-hedgehogs

    // #region view-fox
    /**
     * Draws the fox, facing its run.
     *
     * @param commands The render commands of the frame.
     * @param transform The transform of the view.
     * @param alpha The part of the step elapsed.
     */
    private void renderFox(CommandBuffer commands, ViewTransform transform, double alpha)
    {
        final Fox hero = level.getFox();
        final Transformable position = hero.getTransformable();
        final Movable velocity = hero.getMovable();
        final double x = interpolate(position.getPreviousX(), position.getX(), alpha);
        final double y = interpolate(position.getPreviousY(), position.getY(), alpha);
        fox.setFrame(getFoxFrame(hero.isGrounded(),
                                 velocity.getVelocityX(),
                                 velocity.getVelocityY(),
                                 position.getX(),
                                 level.getTime()));
        fox.setScale(hero.getFacing(), 1.0);
        fox.render(commands, transform.toScreenX(x), transform.toScreenY(y - Fox.HEIGHT / 2.0));
    }
    // #endregion view-fox

    // #region view-counter
    /**
     * Draws the counter of the coins in the top-left corner and, once the level is cleared, its message.
     *
     * @param commands The render commands of the frame.
     * @param frame The frame of the view.
     */
    private void renderCounter(CommandBuffer commands, ViewFrame frame)
    {
        final Coins coins = level.getCoins();
        coin.setFrame(0);
        coin.render(commands, COUNTER_COIN, COUNTER_COIN);
        counter.setLength(0);
        counter.append(coins.getCount()).append(OF).append(coins.size());
        font.draw(commands, counter, COUNTER_X, COUNTER_Y, counterStyle);
        if (level.isCleared())
        {
            font.draw(commands, CLEARED, frame.getWidth() / 2.0, MESSAGE_Y, messageStyle);
        }
    }
    // #endregion view-counter
}
