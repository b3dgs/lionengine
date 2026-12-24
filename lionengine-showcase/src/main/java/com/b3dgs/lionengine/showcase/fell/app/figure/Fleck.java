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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A small picture that flies or plays over a fight: a drop of blood, a splinter, a puff of dust, a flash. Its places
 * are in meters, Y up, its angles in degrees.
 */
final class Fleck
{
    /** Speed from which a drop is drawn as a streak, in meters per second. */
    private static final double FAST = 2.4;
    /** Cells between a drop and the streak of the same size. */
    private static final int STREAK = 3;
    /** Share of the life after which a fleck fades. */
    private static final double FADE = 0.75;
    /** Degrees in a radian. */
    private static final double DEGREES = 180.0 / Math.PI;

    /** What it is. */
    private FleckKind kind = FleckKind.DROP;
    /** Sheet. */
    private SpriteSheet sheet;
    /** Image. */
    private Image image;
    /** Cell. */
    private int frame;
    /** Place along the ground. */
    private double x;
    /** Height. */
    private double y;
    /** Place before the last step. */
    private double previousX;
    /** Height before the last step. */
    private double previousY;
    /** Speed along the ground, in meters per second. */
    private double speedX;
    /** Speed up. */
    private double speedY;
    /** Angle. */
    private double angle;
    /** Turn, in degrees per second. */
    private double turn;
    /** Scale. */
    private double size = 1.0;
    /** Height of the ground it falls on, nearer or farther than the soldiers. */
    private double ground;
    /** Age, in seconds. */
    private double age;
    /** Life, in seconds. */
    private double life;

    /**
     * Creates a fleck that is over.
     */
    Fleck()
    {
        super();
    }

    /**
     * Starts another fleck.
     *
     * @param newKind What it is.
     * @param newSheet Its sheet.
     * @param newImage Its image.
     * @param newFrame Its cell, the first one of a fleck that plays.
     */
    void start(FleckKind newKind, SpriteSheet newSheet, Image newImage, int newFrame)
    {
        kind = newKind;
        sheet = newSheet;
        image = newImage;
        frame = newFrame;
        speedX = 0.0;
        speedY = 0.0;
        angle = 0.0;
        turn = 0.0;
        size = 1.0;
        ground = 0.0;
        age = 0.0;
        life = newKind.getLife();
    }

    /**
     * Puts the fleck at a place.
     *
     * @param newX The place along the ground.
     * @param newY The height.
     * @param newGround The height of the ground it falls on.
     */
    void place(double newX, double newY, double newGround)
    {
        x = newX;
        y = newY;
        previousX = newX;
        previousY = newY;
        ground = newGround;
    }

    /**
     * Throws the fleck.
     *
     * @param newSpeedX The speed along the ground, in meters per second.
     * @param newSpeedY The speed up.
     */
    void launch(double newSpeedX, double newSpeedY)
    {
        speedX = newSpeedX;
        speedY = newSpeedY;
    }

    /**
     * Turns the fleck.
     *
     * @param newAngle The angle.
     * @param newTurn The turn, in degrees per second.
     */
    void turn(double newAngle, double newTurn)
    {
        angle = newAngle;
        turn = newTurn;
    }

    /**
     * Sizes the fleck.
     *
     * @param newSize The scale.
     */
    void setSize(double newSize)
    {
        size = newSize;
    }

    /**
     * Advances the fleck.
     *
     * @param step The step, in seconds.
     * @return {@code true} if it reached the ground in this step and ends there.
     */
    boolean update(double step)
    {
        age += step;
        previousX = x;
        previousY = y;
        speedY -= kind.getGravity() * step;
        x += speedX * step;
        y += speedY * step;
        angle += turn * step;
        boolean landed = false;
        if (kind.getGravity() > 0.0 && y <= ground && speedY < 0.0)
        {
            y = ground;
            speedY *= -kind.getBounce();
            speedX *= kind.getBounce();
            turn *= kind.getBounce();
            if (kind.getBounce() <= 0.0)
            {
                landed = true;
                age = life;
            }
        }
        return landed;
    }

    /**
     * Tells whether the fleck is over.
     *
     * @return {@code true} at the end of its life.
     */
    boolean isOver()
    {
        return age >= life;
    }

    /**
     * Returns what the fleck is.
     *
     * @return The kind.
     */
    FleckKind getKind()
    {
        return kind;
    }

    /**
     * Returns the place along the ground.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the height of the ground the fleck falls on.
     *
     * @return The height, in meters.
     */
    double getGround()
    {
        return ground;
    }

    /**
     * Returns the cell shown.
     *
     * @return The cell.
     */
    int getFrame()
    {
        final int shown;
        if (kind.getFrames() > 1)
        {
            shown = frame + Math.min(kind.getFrames() - 1, (int) (age / life * kind.getFrames()));
        }
        else if (kind == FleckKind.DROP && isFast())
        {
            shown = frame + STREAK;
        }
        else
        {
            shown = frame;
        }
        return shown;
    }

    /**
     * Tells whether the fleck flies fast enough to leave a streak.
     *
     * @return {@code true} for a streak.
     */
    private boolean isFast()
    {
        return speedX * speedX + speedY * speedY > FAST * FAST;
    }

    /**
     * Draws the fleck.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        final double shownX = Posture.mix(previousX, x, alpha);
        final double shownY = Posture.mix(previousY, y, alpha);
        final double along = kind == FleckKind.DROP ? Math.atan2(speedY, speedX) * DEGREES : angle;
        final double fading = kind.isFading() ? Math.min(1.0, (1.0 - age / life) / (1.0 - FADE)) : 1.0;
        final float scale = (float) (view.getFactor() * size);
        view.stamp(commands, sheet, getFrame(), image, shownX, shownY)
            .scale(scale, scale)
            .rotation((float) along)
            .alpha((float) Math.max(0.0, fading))
            .layer(layer);
        if (kind.isLight())
        {
            commands.tint(CommandBuffer.NO_TINT);
        }
    }
}
