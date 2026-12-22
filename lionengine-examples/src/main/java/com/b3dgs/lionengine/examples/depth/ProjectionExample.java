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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.camera.Projection;

/**
 * The projection of a world with depth, alone: the place and the scale of the pillars of a row, the size of a pillar
 * on screen, a tap converted back to the world, and a pillar that disappears when the camera walks past it
 * (REQ-DEPTH-001, ADR-0250, ADR-0251).
 *
 * <p>
 * The logical frame is 320 by 180 pixels and the view {@link #VIEW_WIDTH} meters wide: 16 pixels per meter at the
 * reference depth, which is the view width by default, 20 m. The world is in meters, X to the right, Y up, Z away from
 * the viewer. {@link #PILLARS} pillars, {@link #PILLAR_HEIGHT} m tall, stand on the floor ({@code y = 0}) in a row
 * 3 m left of the camera, the first at {@code z = 14} and one every {@link #SPACING} m behind it. The camera looks
 * along Z from {@link #CAMERA_Y} m above the floor.
 * </p>
 *
 * <p>
 * First frame, the camera at {@code z = 4}. The first pillar is 10 m away, half the reference depth: its scale is
 * {@code 2} and its foot is drawn at {@code (64, 138)}; the last one, 40 m away, has a scale of {@code 0.5} and its
 * foot at {@code (136, 102)}. Both feet, and those between, lie on one screen line through the vanishing point, the
 * center of the frame: the edge of the floor converges there, with nothing computed per pillar. A pillar is drawn
 * {@code height * pixelsPerUnit * scale} pixels tall, 96 for the first; a game gives the scale to its sprite and never
 * computes that size. A tap on the top of the first pillar converts back, at the depth of the pillar, to its world
 * point.
 * </p>
 *
 * <p>
 * Second frame, the camera at {@code z = 13}, one meter before the first pillar: closer than the near limit (a
 * sixteenth of the view width, 1.25 m), that pillar is not visible, its scale is {@code 0} and the three others are
 * drawn larger. A game does not write this by hand for sprites: the depth layer of the engine places, scales, orders
 * and hides them with this projection.
 * </p>
 *
 * <p>
 * Third frame, the logical frame became {@link #WIDE_FRAME_WIDTH} pixels wide, as for a wide screen or half of a split
 * one: {@link Projection#setFrame(int, int, double)} is given the view width of as many pixels per meter, so the
 * pillars keep their sizes and the vanishing point moves to the middle of the new frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class ProjectionExample
{
    /** Width of the logical frame, in pixels. */
    public static final int FRAME_WIDTH = 320;
    /** Width of the logical frame at the third frame, in pixels. */
    public static final int WIDE_FRAME_WIDTH = 400;
    /** Height of the logical frame, in pixels. */
    public static final int FRAME_HEIGHT = 180;
    /** Width of the view at the reference depth, in meters: 16 pixels per meter. */
    public static final double VIEW_WIDTH = 20.0;
    /** Height of the camera above the floor, in meters. */
    public static final double CAMERA_Y = 1.5;
    /** Depth of the camera at the first frame, in meters. */
    public static final double CAMERA_Z = 4.0;
    /** Depth of the camera at the second frame, in meters: one meter before the first pillar. */
    public static final double CAMERA_Z_CLOSE = 13.0;
    /** Horizontal position of the row of pillars, in meters: 3 m left of the camera. */
    public static final double PILLAR_X = -3.0;
    /** Height of a pillar, in meters. */
    public static final double PILLAR_HEIGHT = 3.0;
    /** Depth of the first pillar, in meters. */
    public static final double FIRST_Z = 14.0;
    /** Distance between two pillars, in meters. */
    public static final double SPACING = 10.0;
    /** Number of pillars. */
    public static final int PILLARS = 4;

    /**
     * Private constructor.
     */
    private ProjectionExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Projects the row of pillars at the two frames.
     *
     * @return The values of the frames.
     */
    public static Result run()
    {
        final Projection projection = new Projection(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
        final double lastZ = FIRST_Z + (PILLARS - 1) * SPACING;

        // First frame: the camera of the projection is set before drawing, here at eye height.
        projection.setCamera(0.0, CAMERA_Y, CAMERA_Z);
        final Foot first = foot(projection, FIRST_Z);
        final Foot last = foot(projection, lastZ);

        // The size on screen of something measured in meters; a sprite takes the scale alone.
        final double height = PILLAR_HEIGHT * projection.getPixelsPerUnit() * first.scale();

        // Picking: a tap on the top of the first pillar, converted back at the depth of the pillar.
        final double topY = projection.toScreenY(PILLAR_HEIGHT, FIRST_Z);
        final double pickedX = projection.toWorldX(first.x(), FIRST_Z);
        final double pickedY = projection.toWorldY(topY, FIRST_Z);

        // Second frame: the camera walked forward, the first pillar is closer than the near limit.
        projection.setCamera(0.0, CAMERA_Y, CAMERA_Z_CLOSE);
        int visible = 0;
        for (int i = 0; i < PILLARS; i++)
        {
            if (projection.isVisible(FIRST_Z + i * SPACING))
            {
                visible++;
            }
        }
        final Foot hidden = foot(projection, FIRST_Z);

        // Third frame: a wider frame, the camera back at the place of the first one.
        projection.setFrame(WIDE_FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH * WIDE_FRAME_WIDTH / FRAME_WIDTH);
        projection.setCamera(0.0, CAMERA_Y, CAMERA_Z);
        return new Result(first, last, height, new Pick(pickedX, pickedY), visible, hidden, foot(projection, FIRST_Z));
    }

    /**
     * Projects the foot of the pillar at a depth.
     *
     * @param projection The projection, its camera set.
     * @param z The depth of the pillar, in meters.
     * @return The place of its foot on screen and its scale.
     */
    private static Foot foot(Projection projection, double z)
    {
        return new Foot(projection.toScreenX(PILLAR_X, z), projection.toScreenY(0.0, z), projection.getScale(z));
    }

    /**
     * Foot of a pillar on screen.
     *
     * @param x The horizontal position, in pixels of the logical frame.
     * @param y The vertical position, in pixels from the top.
     * @param scale The scale of a sprite drawn there: {@code 1} at the reference depth, {@code 0} when not visible.
     * @since 11.0.0
     */
    public record Foot(double x, double y, double scale)
    {
        // Value type of the example.
    }

    /**
     * World point of a tap on the screen.
     *
     * @param x The horizontal world position, in meters.
     * @param y The vertical world position, in meters.
     * @since 11.0.0
     */
    public record Pick(double x, double y)
    {
        // Value type of the example.
    }

    /**
     * Result of the example.
     *
     * @param first The foot of the first pillar at the first frame.
     * @param last The foot of the last pillar at the first frame.
     * @param height The height of the first pillar on screen at the first frame, in pixels.
     * @param picked The world point of a tap on the top of the first pillar.
     * @param visible The number of visible pillars at the second frame.
     * @param hidden The foot of the first pillar at the second frame: on the vanishing point, with a scale of
     *            {@code 0}.
     * @param wide The foot of the first pillar in the wide frame.
     * @since 11.0.0
     */
    public record Result(Foot first,
                         Foot last,
                         double height,
                         Pick picked,
                         int visible,
                         Foot hidden,
                         Foot wide)
    {
        // Value type of the example.
    }
}
