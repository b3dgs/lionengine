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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.input.TouchStick;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Drawing of the controls a game puts on a touch screen: the areas and the sticks of the {@link TouchAreas} of its
 * input state (REQ-IN-020, REQ-UI-005, ADR-0551).
 *
 * <p>
 * The areas and the sticks play, whatever draws them; this only shows those that are on. An area is a translucent
 * rectangle, brighter while held, with its label, in the font, the scale and the normal text color of the theme, or its
 * image, at its center. A stick is a disc of its radius and a knob, a floating one being shown while it is held only.
 * The game lays the areas out, inside the safe area of the screen, and turns them on while it is played by touch.
 * </p>
 *
 * <p>
 * {@link #render(CommandBuffer, int)} draws the shapes on a layer, the labels and the images on the one above, and
 * allocates nothing. Runtime thread only. The controls own a texture, released by {@link #close()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchControls implements AutoCloseable
{
    /** Color of a control not held: white, translucent. */
    public static final int DEFAULT_COLOR = 0x33FFFFFF;
    /** Color of a control held, and of the knobs. */
    public static final int DEFAULT_HELD_COLOR = 0x73FFFFFF;

    /** Radius of a knob over the one of its stick. */
    private static final double KNOB = 0.4;

    /** The areas and the sticks. */
    private final TouchAreas areas;
    /** The theme of the labels. */
    private final UiTheme theme;
    /** The shapes. */
    private final Shapes shapes;
    /** The style of the labels. */
    private final TextStyle style = new TextStyle();
    /** The label of each area, {@code null} for none. */
    private String[] labels = new String[0];
    /** The image of each area, {@code null} for none. */
    private Image[] images = new Image[0];
    /** The color of a control not held. */
    private int color = DEFAULT_COLOR;
    /** The color of a control held. */
    private int heldColor = DEFAULT_HELD_COLOR;

    /**
     * Creates the drawing of the controls of a state, without labels.
     *
     * @param state The input state, whose areas and sticks are drawn, those added later too (never {@code null}).
     * @param theme The theme of the labels (never {@code null}).
     * @param textures The texture store of the render backend (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public TouchControls(InputState state, UiTheme theme, TextureStore textures)
    {
        super();
        areas = Checks.notNull(state, "State").getTouchAreas();
        this.theme = Checks.notNull(theme, "Theme");
        shapes = new Shapes(textures);
        style.align(TextAlign.CENTER).scale(theme.getScale()).tint(theme.getTextColor(WidgetState.NORMAL));
    }

    /**
     * Sets the label of an area, drawn at its center.
     *
     * @param area The index of the area.
     * @param label The label, {@code null} for none.
     * @throws IllegalArgumentException If there is no such area.
     */
    public void setLabel(int area, String label)
    {
        grow(area);
        labels[area] = label;
    }

    /**
     * Sets the image of an area, drawn at its center at the scale of the theme, in place of its label.
     *
     * @param area The index of the area.
     * @param image The image, which the game releases, {@code null} for none.
     * @throws IllegalArgumentException If there is no such area.
     */
    public void setImage(int area, Image image)
    {
        grow(area);
        images[area] = image;
    }

    /**
     * Sets the colors of the controls.
     *
     * @param normal The color of a control not held, packed {@code 0xAARRGGBB}, its alpha being the opacity.
     * @param held The color of a control held and of the knobs, packed {@code 0xAARRGGBB}.
     */
    public void setColors(int normal, int held)
    {
        color = normal;
        heldColor = held;
    }

    /**
     * Draws the controls that are on.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param layer The layer of the shapes; the labels and the images go to the one above.
     */
    public void render(CommandBuffer commands, int layer)
    {
        shapes.layer(layer);
        style.layer(layer + 1);
        for (int area = 0; area < areas.getCount(); area++)
        {
            if (areas.isEnabled(area))
            {
                drawArea(commands, area);
            }
        }
        for (int index = 0; index < areas.getStickCount(); index++)
        {
            final TouchStick stick = areas.getStick(index);
            if (areas.isEnabled() && stick.isEnabled() && (stick.isHeld() || !stick.isFloating()))
            {
                drawStick(commands, stick);
            }
        }
    }

    /**
     * Draws an area, and its label or its image.
     *
     * @param commands The command buffer.
     * @param area The index of the area.
     */
    private void drawArea(CommandBuffer commands, int area)
    {
        final double x = areas.getX(area);
        final double y = areas.getY(area);
        final double width = areas.getWidth(area);
        final double height = areas.getHeight(area);
        shapes.color(areas.isHeld(area) ? heldColor : color)
              .fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
        final double centerX = x + width / 2.0;
        final double centerY = y + height / 2.0;
        final int scale = theme.getScale();
        if (area < labels.length && images[area] != null)
        {
            final Image image = images[area];
            image.draw(commands)
                 .position((float) Math.floor(centerX - image.getWidth() * scale / 2.0),
                           (float) Math.floor(centerY - image.getHeight() * scale / 2.0))
                 .scale((float) scale, (float) scale)
                 .layer(style.getLayer());
        }
        else if (area < labels.length && labels[area] != null)
        {
            final int top = (int) Math.floor(centerY - theme.getFont().getLineHeight() * scale / 2.0);
            theme.getFont().draw(commands, labels[area], (int) Math.floor(centerX), top, style);
        }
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
        shapes.color(color).fillCircle(commands, (float) stick.getCenterX(), (float) stick.getCenterY(),
                                       (float) radius);
        shapes.color(heldColor)
              .fillCircle(commands, (float) stick.getKnobX(), (float) stick.getKnobY(), (float) (radius * KNOB));
    }

    /**
     * Makes room for the label and the image of an area.
     *
     * @param area The index of the area.
     * @throws IllegalArgumentException If there is no such area.
     */
    private void grow(int area)
    {
        if (area < 0 || area >= areas.getCount())
        {
            throw new IllegalArgumentException("No touch area: " + area);
        }
        if (area >= labels.length)
        {
            labels = Arrays.copyOf(labels, areas.getCount());
            images = Arrays.copyOf(images, areas.getCount());
        }
    }

    /**
     * Releases the texture of the shapes. Idempotent; the controls cannot draw afterwards.
     */
    @Override
    public void close()
    {
        shapes.close();
    }
}
