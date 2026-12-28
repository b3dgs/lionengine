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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Draws debug shapes over a scene: the collision box of each object as a rectangle outline, the range of one of them
 * as a translucent disc with its edge, and its velocity as a line (REQ-DOC-001, REQ-SPRITE-015, ADR-0197).
 *
 * <p>
 * The shapes are entries of the {@link CommandBuffer}, written by a {@link Shapes} that owns the white pixel they draw.
 * Its style (color, line width, layer, blend mode) applies to the shapes drawn after it is set, so the overlay sets its
 * layer once, above the scene, and changes the color between the shapes. A rectangle with whole coordinates covers
 * exactly its width by its height in pixels, and its outline lies inside it, so a box drawn at the bounds of an object
 * traces the pixels of its edge; every backend covers the same pixels. Close the shapes to release their texture.
 * </p>
 *
 * @since 11.0.0
 */
public final class DebugShapesExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 120;
    /** Side of an object in pixels. */
    public static final int SIDE = 16;
    /** Color of the background: dark blue. */
    public static final int BACKGROUND = 0xFF203040;
    /** Color of the objects: sand. */
    public static final int OBJECT = 0xFFC0A060;
    /** Color of the collision boxes: opaque green. */
    public static final int BOX = 0xFF00FF00;
    /** Color of the range disc: translucent red. */
    public static final int RANGE = 0x40FF0000;
    /** Color of the edge of the range and of the velocity: opaque yellow. */
    public static final int EDGE = 0xFFFFFF00;
    /** Radius of the range in pixels. */
    public static final float RANGE_RADIUS = 30.0F;
    /** Layer of the overlay, above the scene. */
    public static final int OVERLAY_LAYER = 10;
    /** Horizontal positions of the objects, their left edges. */
    private static final float[] OBJECTS_X =
    {
        24.0F, 96.0F
    };
    /** Vertical positions of the objects, their top edges. */
    private static final float[] OBJECTS_Y =
    {
        40.0F, 64.0F
    };
    /** Line width of the velocity, in pixels. */
    private static final float VELOCITY_WIDTH = 2.0F;
    /** Length of the velocity line per pixel per second: a tenth of a second of motion. */
    private static final double VELOCITY_SCALE = 0.1;
    /** Center of an object from its left or top edge, in pixels. */
    private static final double HALF_SIDE = SIDE / 2.0;
    /** Height of a gauge, in pixels. */
    private static final float GAUGE_HEIGHT = 4.0F;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 64;

    /**
     * Private constructor.
     */
    private DebugShapesExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the number of objects of the scene.
     *
     * @return The number of objects.
     */
    public static int getObjects()
    {
        return OBJECTS_X.length;
    }

    /**
     * Draws a gauge that fades: a filled rectangle of the box color whose opacity is set apart, on the commands that
     * {@link Shapes#fillRectangle(CommandBuffer, float, float, float, float)} returns. An empty gauge draws nothing.
     *
     * @param commands The render commands of the frame.
     * @param shapes The shapes to draw with.
     * @param length The length of the gauge, in whole pixels.
     * @param opacity The opacity, in {@code [0, 1]}.
     */
    public static void gauge(CommandBuffer commands, Shapes shapes, int length, float opacity)
    {
        if (length > 0)
        {
            shapes.color(BOX).fillRectangle(commands, 0.0F, 0.0F, (float) length, GAUGE_HEIGHT).alpha(opacity);
        }
    }

    /**
     * Draws what a guard sees as a polygon: a translucent field with its opaque border, inside it. The points may
     * follow the walls that hide the rest, so the polygon is concave as often as not. The array is read during the
     * call: a game writes its points in the same one at each frame.
     *
     * @param commands The render commands of the frame.
     * @param shapes The shapes to draw with.
     * @param points The points of the field, {@code x} then {@code y} each, in pixels.
     */
    public static void sight(CommandBuffer commands, Shapes shapes, float[] points)
    {
        shapes.color(RANGE).fillPolygon(commands, points);
        shapes.color(EDGE).width(1.0F).polygon(commands, points);
    }

    /**
     * Draws one frame: the background and the objects, then the overlay: a box around each object, the range of the
     * first one, filled then outlined, and its velocity from its center; then releases the textures.
     *
     * @param backend The render backend that presents the frame.
     * @param velocityX The horizontal velocity of the first object, in pixels per second, drawn as the motion of a
     *            tenth of a second.
     * @param velocityY The vertical velocity of the first object, in pixels per second.
     */
    public static void run(RenderBackend backend, float velocityX, float velocityY)
    {
        final TextureStore textures = backend.getTextureStore();
        final int background = textures.create(1, 1, new int[]
        {
            BACKGROUND
        });
        final int object = textures.create(1, 1, new int[]
        {
            OBJECT
        });
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        commands.add(background, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        for (int i = 0; i < OBJECTS_X.length; i++)
        {
            commands.add(object, 0, 0, 1, 1)
                    .position(OBJECTS_X[i], OBJECTS_Y[i])
                    .scale(SIDE, SIDE)
                    .layer(1);
        }

        try (Shapes shapes = new Shapes(textures))
        {
            shapes.layer(OVERLAY_LAYER).color(BOX).width(1.0F);
            for (int i = 0; i < OBJECTS_X.length; i++)
            {
                shapes.rectangle(commands, OBJECTS_X[i], OBJECTS_Y[i], SIDE, SIDE);
            }
            final float centerX = (float) (OBJECTS_X[0] + HALF_SIDE);
            final float centerY = (float) (OBJECTS_Y[0] + HALF_SIDE);
            shapes.color(RANGE).fillCircle(commands, centerX, centerY, RANGE_RADIUS);
            shapes.color(EDGE).circle(commands, centerX, centerY, RANGE_RADIUS);
            final float endX = (float) (centerX + velocityX * VELOCITY_SCALE);
            final float endY = (float) (centerY + velocityY * VELOCITY_SCALE);
            shapes.width(VELOCITY_WIDTH).line(commands, centerX, centerY, endX, endY);
            backend.present(commands);
        }

        textures.release(background);
        textures.release(object);
    }
}
