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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonPicture;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * The trail of a weapon that swings: the shape its blade swept, several places for each step so that a fast blow leaves
 * an arc, which fades at once (ADR-0599). It is one {@link Mesh}, a pair of vertices for each place: the foot of the
 * edge, faint, and the point, bright.
 */
final class Trail
{
    /** Places left by a step. */
    private static final int BETWEEN = 4;
    /** Places kept. */
    private static final int CAPACITY = 32;
    /** Time a place takes to fade, in seconds. */
    private static final double LIFE = 0.085;
    /** Opacity of a new place at the point of the blade. */
    private static final double OPACITY = 0.6;
    /** The same for a special blow. */
    private static final double BRIGHT = 0.9;
    /** Part of the opacity at the foot of the edge. */
    private static final double INNER = 0.25;
    /** Color of the trail of a plain blow. */
    private static final int WHITE = 0xFFFFFF;
    /** Most of the opacity of a color. */
    private static final double ALPHA_MOST = 255.0;
    /** Place of the opacity in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Distance from the hand to the point of each weapon of the sheet, in pixels of the sheet. */
    private static final double[] POINTS =
    {
        56.0, 46.0, 84.0, 74.0
    };
    /** Distance from the hand to the foot of the edge of each weapon. */
    private static final double[] FEET =
    {
        12.0, 22.0, 12.0, 42.0
    };
    /** Distance from the grip to the edge of each weapon. */
    private static final double[] EDGES =
    {
        0.0, 12.0, 0.0, 16.0
    };
    /** Half a turn, in degrees. */
    private static final double HALF_TURN = 180.0;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;
    /** Bone of the hand on the weapon. */
    private static final String HAND = Bones.WEAPON_HAND;

    /** Files. */
    private final Art art;
    /** Places of the hand along the ground, in meters. */
    private final double[] x = new double[CAPACITY];
    /** Its heights. */
    private final double[] height = new double[CAPACITY];
    /** The angles of the weapon, in degrees. */
    private final double[] angle = new double[CAPACITY];
    /** Their ages, in seconds. */
    private final double[] age = new double[CAPACITY];
    /** {@code true} for a place that follows the previous one in the same swing. */
    private final boolean[] joined = new boolean[CAPACITY];
    /** The shape of the frame drawn. */
    private final Mesh sweep = new Mesh(2 * CAPACITY, 2 * CAPACITY);
    /** Next place to write. */
    private int next;
    /** Weapon. */
    private SkeletonPicture weapon;
    /** {@code true} during a special blow. */
    private boolean lit;
    /** Color of the light of a special blow. */
    private int light;
    /** {@code true} for a soldier that faces left. */
    private boolean mirrored;
    /** {@code true} once the swing left a place, which the next one follows. */
    private boolean continued;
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
     * Forgets every place.
     */
    void clear()
    {
        Arrays.fill(age, LIFE);
        swinging = false;
    }

    /**
     * Sets the light of the weapon.
     *
     * @param special {@code true} during a special blow, {@code false} for a plain one.
     * @param newLight The color of the light of a special blow, packed {@code 0xRRGGBB}.
     */
    void setLight(boolean special, int newLight)
    {
        lit = special;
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
        continued = continued && swings;
        lastX = newX;
        lastHeight = newHeight;
        lastAngle = newAngle;
    }

    /**
     * Leaves a place.
     *
     * @param newX The hand along the ground, in meters.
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
        joined[next] = continued;
        continued = true;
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
        if (getCount() > 1)
        {
            final Image fill = art.getFill();
            sweep.clear();
            boolean before = false;
            // From the oldest place to the freshest
            for (int i = 0; i < CAPACITY; i++)
            {
                final int place = (next + i) % CAPACITY;
                final boolean alive = age[place] < LIFE;
                if (alive)
                {
                    cut(fill, view, place, before && joined[place]);
                }
                before = alive;
            }
            fill.draw(commands).mesh(sweep, WrapMode.CLAMP).tint(view.getTint()).layer(layer);
        }
    }

    /**
     * Adds the blade at a place to the shape, from the foot of its edge to its point.
     *
     * @param fill The white image the shape is filled with.
     * @param view The view.
     * @param place The rank of the place.
     * @param join {@code true} to fill the shape from the previous place.
     */
    private void cut(Image fill, View view, int place, boolean join)
    {
        final double factor = view.getFactor();
        final double cos = Angles.cos(angle[place]) * factor;
        final double sin = Angles.sin(angle[place]) * factor;
        final double column = view.getColumn(x[place]);
        final double line = view.getLine(height[place]);
        final double edge = mirrored ? -EDGES[weapon.frame()] : EDGES[weapon.frame()];
        final double foot = FEET[weapon.frame()];
        final double point = POINTS[weapon.frame()];
        final double middleX = fill.getWidth() / 2.0;
        final double middleY = fill.getHeight() / 2.0;
        final int low = sweep.addVertex(column + edge * cos - foot * sin,
                                        line - edge * sin - foot * cos,
                                        middleX,
                                        middleY);
        final int high = sweep.addVertex(column + edge * cos - point * sin,
                                         line - edge * sin - point * cos,
                                         middleX,
                                         middleY);
        final double shown = (lit ? BRIGHT : OPACITY) * (1.0 - age[place] / LIFE);
        final int color = lit ? light : WHITE;
        sweep.setColor(low, fade(color, shown * INNER));
        sweep.setColor(high, fade(color, shown));
        if (join)
        {
            sweep.addTriangle(low - 2, high - 2, high);
            sweep.addTriangle(low - 2, high, low);
        }
    }

    /**
     * Gives an opacity to a color.
     *
     * @param color The color, packed {@code 0xRRGGBB}.
     * @param opacity The opacity, from 0 to 1.
     * @return The color, packed {@code 0xAARRGGBB}.
     */
    private static int fade(int color, double opacity)
    {
        return (int) (opacity * ALPHA_MOST) << ALPHA_SHIFT | color;
    }

    /**
     * Returns the number of places drawn.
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
