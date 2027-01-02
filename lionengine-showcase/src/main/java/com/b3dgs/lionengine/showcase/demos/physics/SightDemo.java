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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What an eye sees in a room, found with rays.
 *
 * @since 11.0.0
 */
public final class SightDemo implements Demo
{
    /** Pixels of a meter. */
    private static final double SCALE = 20.0;
    /** Color of what is hidden. */
    private static final int DARK = 0xFF181E30;
    /** Color of what is seen. */
    private static final int LIT = 0xFF586898;
    /** Color of the boxes and pillars. */
    private static final int STONE = 0xFFA89070;
    /** Color of a person seen. */
    private static final int SEEN = 0xFFF05040;
    /** Color of a person hidden. */
    private static final int HIDDEN = 0xFF5A6478;
    /** Color of the eye. */
    private static final int EYE = 0xFFFFE87A;
    /** Color of the rays. */
    private static final int RAY = 0x90FFE87A;
    /** Rays between two rays shown. */
    private static final int SKIPPED = 4;
    /** Layer of the rays. */
    private static final int LAYER_RAYS = 2;
    /** Layer of the people. */
    private static final int LAYER_PEOPLE = 3;
    /** Speed of the eye alone, in radians per second. */
    private static final double TURN = 0.25;
    /** Turns up of the eye alone. */
    private static final double UP = 2.3;
    /** Part of the view the eye alone crosses. */
    private static final double REACH = 0.42;
    /** Part of the turn of the lamp done in a step. */
    private static final double SMOOTH = 0.1;
    /** Number of values of a triangle. */
    private static final int TRIANGLE_VALUES = 6;
    /** Place of the last corner of a triangle. */
    private static final int LAST = 4;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The room. */
    private final Gallery gallery = new Gallery();
    /** The place asked for the eye. */
    private final Hand hand = new Hand(DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
    /** The corners of a triangle, in pixels. */
    private final float[] triangle = new float[TRIANGLE_VALUES];
    /** Place of the eye, in meters. */
    private double x = Gallery.WIDTH / 2.0 - 2.0 - 1.0;
    /** Place of the eye, in meters, up. */
    private double y = Gallery.HEIGHT / 2.0;
    /** Direction of the lamp: its part to the right. */
    private double lookX = 1.0;
    /** Direction of the lamp: its part up. */
    private double lookY;
    /** Whether the eye has a lamp. */
    private boolean lamp;
    /** Whether the rays are shown. */
    private boolean shown;
    /** Time of the eye alone, in seconds. */
    private double alone;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public SightDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
    }

    /**
     * Returns the room.
     *
     * @return The room.
     */
    Gallery getGallery()
    {
        return gallery;
    }

    /**
     * Moves the eye to the place asked, if it is free.
     */
    private void move()
    {
        final double goalX = Math.clamp(hand.getX() / SCALE, Gallery.RADIUS, Gallery.WIDTH - Gallery.RADIUS);
        final double goalY =
            Math.clamp((DemoKit.BOTTOM - hand.getY()) / SCALE, Gallery.RADIUS, Gallery.HEIGHT - Gallery.RADIUS);
        final double distance = Math.hypot(goalX - x, goalY - y);
        if (distance > SMOOTH)
        {
            lookX += ((goalX - x) / distance - lookX) * SMOOTH;
            lookY += ((goalY - y) / distance - lookY) * SMOOTH;
        }
        if (Gallery.isFree(goalX, goalY))
        {
            x += (goalX - x) * SMOOTH;
            y += (goalY - y) * SMOOTH;
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            lamp = !lamp;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            shown = !shown;
        }
        hand.update(controls, seconds);
        if (hand.isIdle())
        {
            alone += seconds;
            hand.place(DemoKit.WIDTH * (1.0 / 2.0 + REACH * Turn.sin(TURN * alone)),
                       DemoKit.HEIGHT / 2.0 * (1.0 + REACH * Turn.sin(UP * TURN * alone)));
        }
        move();
        gallery.update(seconds, x, y, Math.toDegrees(Math.atan2(lookY, lookX)), lamp);
        final Report report = kit.getReport();
        report.set(0, "rays", gallery.getRays());
        report.set(1, "seen", gallery.getSeen());
    }

    /**
     * Converts a place to the frame.
     *
     * @param meters The place, in meters.
     * @return The place, in pixels.
     */
    private static float toX(double meters)
    {
        return (float) (meters * SCALE);
    }

    /**
     * Converts a place to the frame.
     *
     * @param meters The place, in meters, up.
     * @return The place, in pixels, down.
     */
    private static float toY(double meters)
    {
        return (float) (DemoKit.BOTTOM - meters * SCALE);
    }

    /**
     * Draws what the eye sees, and its rays.
     *
     * @param commands The commands of the frame.
     */
    private void renderSight(CommandBuffer commands)
    {
        final Shapes pen = kit.getShapes();
        pen.layer(0).color(LIT);
        triangle[0] = toX(gallery.getEyeX());
        triangle[1] = toY(gallery.getEyeY());
        for (int i = 1; i < gallery.getRays(); i++)
        {
            triangle[2] = toX(gallery.getEndX(i - 1));
            triangle[2 + 1] = toY(gallery.getEndY(i - 1));
            triangle[LAST] = toX(gallery.getEndX(i));
            triangle[LAST + 1] = toY(gallery.getEndY(i));
            pen.fillPolygon(commands, triangle);
        }
        if (shown)
        {
            pen.layer(LAYER_RAYS).color(RAY);
            for (int i = 0; i < gallery.getRays(); i += SKIPPED)
            {
                pen.line(commands, triangle[0], triangle[1], toX(gallery.getEndX(i)), toY(gallery.getEndY(i)));
            }
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, DARK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        renderSight(commands);
        final Shapes pen = kit.getShapes();
        pen.layer(1).color(STONE);
        for (final double[] box : Gallery.BOXES)
        {
            pen.fillRectangle(commands,
                              toX(box[0] - box[2] / 2.0),
                              toY(box[1] + box[2 + 1] / 2.0),
                              toX(box[2]),
                              toX(box[2 + 1]));
        }
        for (final double[] pillar : Gallery.PILLARS)
        {
            pen.fillCircle(commands, toX(pillar[0]), toY(pillar[1]), toX(pillar[2]));
        }
        pen.layer(LAYER_PEOPLE);
        for (int i = 0; i < Gallery.PEOPLE_COUNT; i++)
        {
            final Transformable place = gallery.getPerson(i);
            pen.color(gallery.isSeen(i) ? SEEN : HIDDEN);
            pen.fillCircle(commands, toX(place.getX(alpha)), toY(place.getY(alpha)), toX(Gallery.RADIUS));
        }
        pen.color(EYE).fillCircle(commands, triangle[0], triangle[1], toX(Gallery.RADIUS));
    }
}
