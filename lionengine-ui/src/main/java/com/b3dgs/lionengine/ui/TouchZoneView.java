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
package com.b3dgs.lionengine.ui;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.SwipeDirection;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.input.TouchSlide;
import com.b3dgs.lionengine.input.TouchStick;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Drawing of the sticks and of the slides of a touch screen, without a font: what a game with its own look of buttons
 * takes from {@link TouchControls} (REQ-IN-022, REQ-UI-005, ADR-0640).
 *
 * <p>
 * A stick is a disc of its radius and a knob. A floating one is drawn under the finger, and, where it is not held, only
 * at the place at rest the game chose ({@link com.b3dgs.lionengine.input.TouchZone#setRest(double, double)}). A slide
 * is a disc, brighter while its press is held, with an arrow in each direction that has an action, brighter while the
 * finger slid there. Only those that are on are drawn.
 * </p>
 *
 * <p>
 * Allocates nothing once created. Runtime thread only. The view owns a texture, released by {@link #close()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchZoneView implements AutoCloseable
{
    /** Radius of a knob over the one of its stick. */
    private static final double KNOB = 0.4;
    /** Tip of an arrow from the center, over the radius. */
    private static final double TIP = 0.85;
    /** Base of an arrow from the center, over the radius. */
    private static final double BASE = 0.6;
    /** Half width of the base of an arrow, over the radius. */
    private static final double SPREAD = 0.25;
    /** Values of the points of an arrow. */
    private static final int ARROW_VALUES = 6;
    /** Directions of the arrows. */
    private static final SwipeDirection[] WAYS =
    {
        SwipeDirection.LEFT, SwipeDirection.RIGHT, SwipeDirection.UP, SwipeDirection.DOWN
    };

    /** The shapes. */
    private final Shapes shapes;
    /** The points of an arrow, written again for each. */
    private final float[] arrow = new float[ARROW_VALUES];
    /** The color of a control not held. */
    private int color = TouchControls.DEFAULT_COLOR;
    /** The color of a control held, of the knobs and of the arrows. */
    private int heldColor = TouchControls.DEFAULT_HELD_COLOR;

    /**
     * Creates the view.
     *
     * @param textures The texture store of the render backend (never {@code null}).
     * @throws IllegalArgumentException If the store is {@code null}.
     */
    public TouchZoneView(TextureStore textures)
    {
        super();
        shapes = new Shapes(textures);
    }

    /**
     * Sets the colors of the controls.
     *
     * @param normal The color of a control not held, packed {@code 0xAARRGGBB}, its alpha being the opacity.
     * @param held The color of a control held, of the knobs and of the arrows, packed {@code 0xAARRGGBB}.
     */
    public void setColors(int normal, int held)
    {
        color = normal;
        heldColor = held;
    }

    /**
     * Draws the sticks and the slides that are on.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param areas The areas that hold them (never {@code null}).
     * @param layer The layer of the shapes.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void render(CommandBuffer commands, TouchAreas areas, int layer)
    {
        Checks.notNull(areas, "Areas");
        if (areas.isEnabled())
        {
            shapes.layer(layer);
            for (int index = 0; index < areas.getStickCount(); index++)
            {
                final TouchStick stick = areas.getStick(index);
                if (stick.isEnabled() && isShown(stick))
                {
                    drawStick(commands, stick);
                }
            }
            for (int index = 0; index < areas.getSlideCount(); index++)
            {
                final TouchSlide slide = areas.getSlide(index);
                if (slide.isEnabled())
                {
                    drawSlide(commands, slide);
                }
            }
        }
    }

    /**
     * Tells whether a stick has a place to be drawn at.
     *
     * @param stick The stick.
     * @return {@code true} unless it waits for a finger to have one.
     */
    private static boolean isShown(TouchStick stick)
    {
        return stick.isHeld() || stick.isPlaced() || !stick.isFloating();
    }

    /**
     * Draws a stick: the disc of its radius, then its knob.
     *
     * @param commands The command buffer.
     * @param stick The stick.
     */
    private void drawStick(CommandBuffer commands, TouchStick stick)
    {
        final double radius = stick.getRadius();
        disc(commands, color, stick.getCenterX(), stick.getCenterY(), radius);
        disc(commands, heldColor, stick.getKnobX(), stick.getKnobY(), radius * KNOB);
    }

    /**
     * Draws a slide: its disc, then an arrow for each direction that acts.
     *
     * @param commands The command buffer.
     * @param slide The slide.
     */
    private void drawSlide(CommandBuffer commands, TouchSlide slide)
    {
        final double radius = slide.getRadius();
        final double x = slide.getCenterX();
        final double y = slide.getCenterY();
        disc(commands, slide.isHeld(SwipeDirection.NONE) ? heldColor : color, x, y, radius);
        for (final SwipeDirection way : WAYS)
        {
            if (slide.getAction(way) != null)
            {
                drawArrow(commands, way, x, y, radius);
                if (slide.isHeld(way))
                {
                    drawArrow(commands, way, x, y, radius);
                }
            }
        }
    }

    /**
     * Draws a disc.
     *
     * @param commands The command buffer.
     * @param argb The color.
     * @param x The horizontal center.
     * @param y The vertical center.
     * @param radius The radius.
     */
    private void disc(CommandBuffer commands, int argb, double x, double y, double radius)
    {
        shapes.color(argb).fillCircle(commands, (float) x, (float) y, (float) radius);
    }

    /**
     * Draws the arrow of a direction, near the edge of the disc; twice, it is brighter.
     *
     * @param commands The command buffer.
     * @param way The direction.
     * @param x The horizontal center of the disc.
     * @param y The vertical center of the disc.
     * @param radius The radius of the disc.
     */
    private void drawArrow(CommandBuffer commands, SwipeDirection way, double x, double y, double radius)
    {
        final double wayX = switch (way)
        {
            case LEFT -> -radius;
            case RIGHT -> radius;
            default -> 0.0;
        };
        final double wayY = switch (way)
        {
            case UP -> -radius;
            case DOWN -> radius;
            default -> 0.0;
        };
        setCorner(0, x + wayX * TIP, y + wayY * TIP);
        setCorner(1, x + wayX * BASE - wayY * SPREAD, y + wayY * BASE + wayX * SPREAD);
        setCorner(2, x + wayX * BASE + wayY * SPREAD, y + wayY * BASE - wayX * SPREAD);
        shapes.color(heldColor).fillPolygon(commands, arrow);
    }

    /**
     * Sets a corner of the arrow.
     *
     * @param corner The corner, from {@code 0}.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void setCorner(int corner, double x, double y)
    {
        arrow[2 * corner] = (float) x;
        arrow[2 * corner + 1] = (float) y;
    }

    /**
     * Releases the texture of the shapes. Idempotent; the view cannot draw afterwards.
     */
    @Override
    public void close()
    {
        shapes.close();
    }
}
