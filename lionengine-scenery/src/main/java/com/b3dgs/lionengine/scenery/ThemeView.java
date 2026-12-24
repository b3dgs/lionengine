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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * What a level draws and tints itself with: a {@link Theme}, the {@link ThemeFade} from one to another while it
 * changes, or the {@link ThemeCycle} of the themes that follow each other (REQ-RASTER-006, REQ-RASTER-009, ADR-0439,
 * ADR-0461, ADR-0503, ADR-0511).
 *
 * <p>
 * A game keeps one field of this type: the fade during the change, the second theme alone after it. Each frame it
 * updates the view, draws it, writes its colors into the line program of the tiles and reads its tints, whichever it
 * is. Closing the view releases what it owns only: a fade and a cycle leave their themes open, for the code that built
 * them.
 * </p>
 *
 * <p>
 * A light ({@link #setLight(int)}), such as the grey of a cloudy sky or a lightning, multiplies the colors the view
 * gives, whichever it is. It is a value of the view: a fade and a cycle neither read nor change the light of their
 * themes, and the game gives its light to the new view when the view changes.
 * </p>
 *
 * <p>
 * The background is not here: a theme gives its own ({@link Theme#getBackground()}), while a fade may draw two, one
 * over the other. The line palette is not the same object in a theme and in a fade: the owner of a tile map gives it
 * the one of the new view when the view changes; the one of a cycle stays the same. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface ThemeView extends AutoCloseable
{
    /**
     * Advances the drift of the background, the time of the water ({@link #getTime()}) and a fade by time.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the time is negative or not finite.
     * @throws IllegalStateException If the view is closed.
     */
    void update(double seconds);

    /**
     * Draws the sky, then the background.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not positive.
     * @throws IllegalStateException If the view is closed.
     */
    void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height);

    /**
     * Writes the bands of the gradation into the line program of the tiles, anchored to the world from the camera
     * line, for the line palette of the view ({@link #getLinePalette()}). Nothing is written without gradation.
     *
     * @param program The line program of the tiles, of the lines of the theme (never {@code null}).
     * @param cameraY The level line shown by the line {@code 0} of the frame, Y down.
     * @throws IllegalArgumentException If the program is {@code null}.
     * @throws IllegalStateException If the view is closed.
     */
    void apply(LineProgram program, int cameraY);

    /**
     * Returns the tint of a group of drawn objects, a mask to bake into a variant of an image. Allocates nothing.
     *
     * @param group The group, as the theme file names it.
     * @return The color transform of the group, {@link ColorTransform#NONE} for a group that is not listed.
     * @throws IllegalStateException If the view is closed.
     */
    ColorTransform getTint(String group);

    /**
     * Returns the tint of a group as a color to multiply the pixels with, for what is tinted again at each frame:
     * {@code Sprite.setTint}, {@link ParallaxLayer#setTint(int)}, {@link PerspectiveLayer#setTint(int)} or
     * {@link CommandBuffer#tint(int)}. It is white moved toward the color of the group by its amount, each component
     * {@code 255 + (component - 255) * amount} rounded to the nearest, whatever the color depth: a white pixel gets
     * the same color as by the mask of {@link #getTint(String)}, a darker one keeps its shade in place of moving
     * toward the color. It is then multiplied by the light ({@link #getLight()}), also for a group that is not listed.
     * Allocates nothing.
     *
     * @param group The group, as the theme file names it.
     * @return The tint, {@code 0xFFRRGGBB}; the light, {@link CommandBuffer#NO_TINT} without one, for a group that is
     *         not listed.
     * @throws IllegalStateException If the view is closed.
     */
    default int getTintColor(String group)
    {
        final ColorTransform tint = getTint(group);
        final int argb = ThemeColors.toTint(tint.getMaskColor(), tint.getMaskAmount());
        return ThemeColors.light(argb, getLight(), ThemeColors.DEPTH_FULL);
    }

    /**
     * Sets the light: a color that multiplies, component by component, the colors the view gives, those of the sky, of
     * every line of its line palette and of {@link #getTintColor(String)}. Any time, a lightning of a few frames as
     * well as a weather of a minute: the tints follow at once, the sky and the line palette at the next
     * {@link #render(CommandBuffer, double, double, int, int)}, the line palette also at the next
     * {@link #apply(LineProgram, int)}. Their colors are computed again when the light changes only. Allocates nothing.
     *
     * <p>
     * The colors of a theme in 4 bits are rounded again to 4 bits under a light. What does not come from the view keeps
     * its colors: the mask of {@link #getTint(String)}, the water, and a layer of the background with neither the line
     * palette of the view nor a tint.
     * </p>
     *
     * @param argb The light, {@code 0xRRGGBB}: white, {@link CommandBuffer#NO_TINT}, for none, the default. Its alpha
     *            is ignored.
     * @throws IllegalStateException If the view is closed.
     */
    void setLight(int argb);

    /**
     * Returns the light.
     *
     * @return The light, {@code 0xFFRRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     */
    int getLight();

    /**
     * Returns the line palette of the gradation, for the opt-in of a tile map (ADR-0249): resolved by its owner with
     * the line program {@link #apply(LineProgram, int)} wrote. {@link LinePalette#getColor(int, int)} gives the colors
     * drawn, under the light; the rows of its raster palette hold no light.
     *
     * @return The line palette, owned by the view; {@code null} without gradation.
     * @throws IllegalStateException If the view is closed.
     */
    LinePalette getLinePalette();

    /**
     * Returns the water, resolved by the game with {@link #getTime()}.
     *
     * @return The water, owned by its theme; {@code null} without water.
     * @throws IllegalStateException If the view is closed.
     */
    Water getWater();

    /**
     * Returns the time to resolve the water with.
     *
     * @return The sum of the times given to {@link #update(double)}, in seconds.
     */
    double getTime();

    /**
     * Tells whether the view is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    boolean isClosed();

    /**
     * Releases what the view owns. Idempotent.
     */
    @Override
    void close();
}
