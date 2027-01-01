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
package com.b3dgs.lionengine.input.touch;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.input.TouchSlide;
import com.b3dgs.lionengine.input.TouchStick;
import com.b3dgs.lionengine.input.TouchZone;

/**
 * The controls of a game held with two thumbs: one moves with a stick that appears under it and follows it, the other
 * acts with a button that also slides, each anywhere on its half of the screen (REQ-IN-022, ADR-0640).
 *
 * <p>
 * The zones of the thumbs go past the edges of the presented frame, over the borders a wide screen leaves beside it,
 * which count from the creation ({@link TouchAreas#setBorders(boolean)}): the thumbs rest there and hide nothing. The
 * controls are drawn at rest in the bottom corners, where the thumbs are, as a hint of what they do. The areas added to
 * the same state, such as a pause, are held before the zones under them.
 * </p>
 *
 * <p>
 * Created with the controls, off until the areas are enabled. Runtime thread; the controls allocate nothing once
 * added.
 * </p>
 *
 * @since 11.0.0
 */
public final class Thumbs
{
    /** Center at rest, from the edges of the frame, in radii. */
    private static final double REST = 1.25;

    /** The areas of the touch screen. */
    private final TouchAreas areas;
    /** Width of the frame. */
    private double width;
    /** Height of the frame. */
    private double height;
    /** Top of the zones. */
    private double top;
    /** Whether the left thumb acts. */
    private boolean leftHanded;
    /** The stick, {@code null} if none. */
    private TouchStick stick;
    /** The slide, {@code null} if none. */
    private TouchSlide slide;

    /**
     * Creates the thumbs of a state, without a control, and counts the fingers beside the frame.
     *
     * @param state The input state whose actions are held (never {@code null}).
     * @param width The width of the logical frame, in pixels, finite and positive.
     * @param height The height of the logical frame, in pixels, finite and positive.
     * @throws IllegalArgumentException If the state is {@code null} or a size not finite or not positive.
     */
    public Thumbs(InputState state, double width, double height)
    {
        super();
        areas = Checks.notNull(state, "State").getTouchAreas();
        resize(width, height);
        areas.setBorders(true);
    }

    /**
     * Adds the stick of the thumb that moves, floating and following.
     *
     * @param horizontal The analog action of the horizontal axis, {@code null} if none.
     * @param vertical The analog action of the vertical axis, {@code null} if none.
     * @param radius The way of the thumb that gives the value {@code 1}, in logical-frame pixels, finite and positive.
     * @return The stick, for its other settings.
     * @throws IllegalArgumentException If both actions are {@code null}, or one is not analog or not declared by the
     *             bindings of the state, or the radius not finite or not positive.
     * @throws IllegalStateException If the stick is already added.
     */
    public TouchStick addStick(Action horizontal, Action vertical, double radius)
    {
        checkFree(stick);
        stick = areas.addStick(horizontal, vertical, 0.0, 0.0, width, height);
        stick.setRadius(radius);
        stick.setFloating(true);
        stick.setFollowing(true);
        place();
        return stick;
    }

    /**
     * Adds the slide of the thumb that acts.
     *
     * @param press The action of the press, {@code null} if none.
     * @param radius The radius it is drawn at, in logical-frame pixels, finite and positive.
     * @return The slide, for the actions of its directions.
     * @throws IllegalArgumentException If the action is not declared by the bindings of the state, or the radius not
     *             finite or not positive.
     * @throws IllegalStateException If the slide is already added.
     */
    public TouchSlide addSlide(Action press, double radius)
    {
        checkFree(slide);
        slide = areas.addSlide(press, 0.0, 0.0, width, height);
        slide.setRadius(radius);
        place();
        return slide;
    }

    /**
     * Keeps a band at the top of the frame out of the zones, such as that of a display whose parts are tapped.
     *
     * @param pixels The height of the band, in logical-frame pixels, in {@code [0, height)}.
     * @throws IllegalArgumentException If out of range.
     */
    public void setTop(double pixels)
    {
        if (!(pixels >= 0.0 && pixels < height))
        {
            throw new IllegalArgumentException("Top band out of [0, " + height + "): " + pixels);
        }
        top = pixels;
        place();
    }

    /**
     * Swaps the thumbs, for a player who acts with the left one.
     *
     * @param swapped {@code true} for the stick on the right.
     */
    public void setLeftHanded(boolean swapped)
    {
        leftHanded = swapped;
        place();
    }

    /**
     * Follows the size of the frame, when the game changes it. The band kept at the top is removed.
     *
     * @param frameWidth The width of the logical frame, in pixels, finite and positive.
     * @param frameHeight The height of the logical frame, in pixels, finite and positive.
     * @throws IllegalArgumentException If a size is not finite or not positive.
     */
    public void resize(double frameWidth, double frameHeight)
    {
        width = Checks.positive(frameWidth, "Frame width");
        height = Checks.positive(frameHeight, "Frame height");
        top = 0.0;
        place();
    }

    /**
     * Places the controls: each zone is half of the frame and, as wide as the frame again, the border beside it.
     */
    private void place()
    {
        place(stick, leftHanded);
        place(slide, !leftHanded);
    }

    /**
     * Places a control.
     *
     * @param zone The control, {@code null} if none.
     * @param right {@code true} for the right half.
     */
    private void place(TouchZone zone, boolean right)
    {
        if (zone != null)
        {
            final double middle = width / 2.0;
            zone.setBounds(right ? middle : -width, top, width + middle, height * 2.0 - top);
            final double rest = zone.getRadius() * REST;
            zone.setRest(right ? width - rest : rest, height - rest);
        }
    }

    /**
     * Checks that a control is not added yet.
     *
     * @param zone The control, {@code null} if none.
     * @throws IllegalStateException If it is.
     */
    private static void checkFree(TouchZone zone)
    {
        if (zone != null)
        {
            throw new IllegalStateException("Control of the thumb already added");
        }
    }
}
