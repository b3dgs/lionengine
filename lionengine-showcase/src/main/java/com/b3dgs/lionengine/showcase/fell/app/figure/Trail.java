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

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonPicture;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The trail of a weapon that swings: pale images of it at the places it was, several for each step so that a fast blow
 * leaves an arc, which fade at once.
 */
final class Trail
{
    /** Images left by a step. */
    private static final int BETWEEN = 4;
    /** Images kept. */
    private static final int CAPACITY = 32;
    /** Time an image takes to fade, in seconds. */
    private static final double LIFE = 0.085;
    /** Opacity of a new image. */
    private static final double OPACITY = 0.26;
    /** Opacity of the freshest copy of a special blow. */
    private static final double BRIGHT = 0.5;
    /** Half a turn, in degrees. */
    private static final double HALF_TURN = 180.0;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;
    /** Bone of the hand on the weapon. */
    private static final String HAND = Bones.WEAPON_HAND;

    /** Files. */
    private final Art art;
    /** Places of the images along the ground, in meters. */
    private final double[] x = new double[CAPACITY];
    /** Their heights. */
    private final double[] height = new double[CAPACITY];
    /** Their angles, in degrees. */
    private final double[] angle = new double[CAPACITY];
    /** Their ages, in seconds. */
    private final double[] age = new double[CAPACITY];
    /** Next image to write. */
    private int next;
    /** Weapon. */
    private SkeletonPicture weapon;
    /** Weapons in the light of a special blow, {@code null} for a plain one. */
    private Image light;
    /** {@code true} for a soldier that faces left. */
    private boolean mirrored;
    /** {@code true} if the weapon was already swinging at the last step. */
    private boolean swinging;
    /** Last place of the hand along the ground. */
    private double lastX;
    /** Last height of the hand. */
    private double lastHeight;
    /** Last angle of the weapon. */
    private double lastAngle;

    /**
     * Creates a trail.
     *
     * @param art The files.
     */
    Trail(Art art)
    {
        this.art = art;
        clear();
    }

    /**
     * Forgets every image.
     */
    void clear()
    {
        Arrays.fill(age, LIFE);
        swinging = false;
    }

    /**
     * Sets the light of the weapon.
     *
     * @param newLight The weapons in the light of a special blow, {@code null} for a plain one.
     */
    void setLight(Image newLight)
    {
        light = newLight;
    }

    /**
     * Advances the trail.
     *
     * @param figure The body, posed.
     * @param swings {@code true} while its weapon swings.
     * @param step The step, in seconds.
     */
    void update(Figure figure, boolean swings, double step)
    {
        for (int i = 0; i < CAPACITY; i++)
        {
            age[i] += step;
        }
        final Skeleton skeleton = figure.getSkeleton();
        final double newX = figure.getBoneX(HAND);
        final double newHeight = figure.getBoneHeight(HAND);
        final double newAngle = skeleton.getBoneRotation(HAND);
        if (swings && swinging)
        {
            weapon = art.getPicture(Dress.WEAPON, skeleton.getAttachment(Dress.WEAPON));
            mirrored = skeleton.isMirrored();
            final double turn = newAngle - lastAngle;
            final double way = turn - TURN * Math.floor((turn + HALF_TURN) / TURN);
            for (int i = 0; i < BETWEEN; i++)
            {
                final double weight = (double) i / BETWEEN;
                add(Posture.mix(lastX, newX, weight),
                    Posture.mix(lastHeight, newHeight, weight),
                    lastAngle + way * weight,
                    step * (1.0 - weight));
            }
        }
        swinging = swings;
        lastX = newX;
        lastHeight = newHeight;
        lastAngle = newAngle;
    }

    /**
     * Leaves an image.
     *
     * @param newX Its place along the ground, in meters.
     * @param newHeight Its height, in meters.
     * @param newAngle Its angle, in degrees.
     * @param newAge Its age, in seconds.
     */
    private void add(double newX, double newHeight, double newAngle, double newAge)
    {
        x[next] = newX;
        height[next] = newHeight;
        angle[next] = newAngle;
        age[next] = newAge;
        next = (next + 1) % CAPACITY;
    }

    /**
     * Draws the trail.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, int layer)
    {
        for (int i = 0; i < CAPACITY; i++)
        {
            if (age[i] < LIFE)
            {
                final SpriteSheet sheet = art.getSheet(weapon.sheet());
                final Image image = light == null ? art.getWhite(weapon.sheet()) : light;
                view.stamp(commands, sheet, weapon.frame(), image, x[i], height[i])
                    .scale((float) (mirrored ? -view.getFactor() : view.getFactor()), (float) view.getFactor())
                    .rotation((float) angle[i])
                    .alpha((float) ((light == null ? OPACITY : BRIGHT) * (1.0 - age[i] / LIFE)))
                    .layer(layer);
            }
        }
    }

    /**
     * Returns the number of images drawn.
     *
     * @return The number.
     */
    int getCount()
    {
        int count = 0;
        for (final double seconds : age)
        {
            count += seconds < LIFE ? 1 : 0;
        }
        return count;
    }
}
