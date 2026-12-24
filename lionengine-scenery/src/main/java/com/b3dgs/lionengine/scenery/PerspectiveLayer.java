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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * A plane drawn in perspective from an image, each row at its own horizontal scale and speed: a floor that goes away
 * to the horizon, or a ceiling of clouds (ADR-0256, REQ-FLOOR-001).
 *
 * <p>
 * The image is drawn in perspective by its artist: the row {@code i} of the plane, {@code 0} at its far edge, shows
 * the row {@code i} of the image, {@code W} texels wide and {@code H} rows high. The layer only gives each row its
 * horizontal scale, in frame pixels per texel, linear from the far edge to the near edge:
 * {@code scale_i = scaleTop + (scaleBottom - scaleTop) * (i + 0.5) / H}. The ratio {@code scaleBottom / scaleTop} is
 * the depth of the view: {@code 1} is flat, larger is deeper.
 * </p>
 *
 * <p>
 * Every row is read from one phase, {@code frac((scrollX * nearFactor + drift) / (W * scaleBottom)) * W} texels,
 * computed from the absolute scroll at each render and never accumulated, so that changing the near scale or the near
 * factor at a scroll other than {@code 0} moves the whole plane at once. A scene that changes them while it has
 * scrolled, a depth tuned by keys or a speed eased over time, gives its scroll with the change
 * ({@link #setScale(double, double, double)}, {@link #setFactor(double, double, double)}): the plane then keeps its
 * place at that scroll (ADR-0297). The drift term of the phase holds what such a change added: from then on the
 * plane is placed from that change, not from the scroll alone, and the methods without scroll continue from there.
 * At the pixel {@code x} of a row, counted
 * from the left edge of the plane, the position in the image is {@code ((x + 0.5 - cx) / scale_i + phase) mod W},
 * {@code cx} the vanishing point. The row {@code i} thus moves on screen at {@code nearFactor * scale_i / scaleBottom}
 * times the scroll, the near edge at {@code nearFactor} times the scroll, and every row comes back to its start
 * together after the scroll travels {@code W * scaleBottom / nearFactor} pixels: there is no reset, no copy to place
 * and no seam, at any scroll, negative or huge.
 * </p>
 *
 * <p>
 * The walk along a row is done in whole numbers, the same in every renderer (ADR-0256, decision 10): a render
 * computes, for each row, a start {@code floor(u * LineTable.ONE)}, {@code u} the position at the first pixel wrapped
 * into {@code [0, W)}, and a step {@code round(LineTable.ONE / scale_i)}, written in a {@link LineTable} the entry of
 * the layer is drawn through ({@link CommandBuffer#lines(LineTable, int, WrapMode)}). The step being rounded, the
 * position at the far end of a row is off by at most its width over {@code 2 * LineTable.ONE} of a texel.
 * </p>
 *
 * <p>
 * Conventions, those of {@link ParallaxLayer}: the scroll is the position of the view, X to the right and Y up; the
 * top row of the plane is drawn at {@code floor(offsetY + scrollY * factorY)}, Y down on screen, and its left edge at
 * {@code floor(offsetX)}; a positive drift moves the plane to the right. The layer refers to its image and does not
 * own it: the caller keeps it loaded and releases it. It is rendered once per frame
 * ({@link #render(CommandBuffer, double, double, int, int)}). Nothing is allocated after the creation. Not
 * thread-safe: owned by the code that renders it, on the runtime thread. A floor under the sprites of a
 * {@link DepthLayer}, whose camera moves in depth too, is a {@link DepthFloor}.
 * </p>
 *
 * @since 11.0.0
 */
public final class PerspectiveLayer
{
    /**
     * Side of the view a plane is on.
     *
     * @since 11.0.0
     */
    public enum Orientation
    {
        /** A floor: the far edge at the top, the wide rows at the bottom. */
        FLOOR,
        /** A ceiling: the same plane upside down, the wide rows at the top and the far edge at the bottom. */
        CEILING
    }

    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";
    /** Name of a scroll, for the messages. */
    private static final String SCROLL = "Scroll";
    /** Half a pixel, the center of a pixel and of a row. */
    private static final double HALF = 0.5;

    /**
     * Wraps a value into a period.
     *
     * @param value The value.
     * @param period The period, positive.
     * @return The value in {@code [0, period)}; {@code 0} when it cannot be computed, a value or a period beyond the
     *         range of a {@code double}.
     */
    static double wrap(double value, double period)
    {
        final double wrapped = value - period * Math.floor(value / period);
        return wrapped >= 0.0 && wrapped < period ? wrapped : 0.0;
    }

    /** Image, kept loaded by the caller. */
    private final Image image;
    /** Line table of the rows, written at each render. */
    private final LineTable table;
    /** Scale of each row of the plane at the last render, the far edge first. */
    private final double[] scales;
    /** Scale of the far edge, in frame pixels per texel. */
    private double scaleTop = 1.0;
    /** Scale of the near edge, in frame pixels per texel. */
    private double scaleBottom = 1.0;
    /** Speed of the near edge relative to the horizontal scroll. */
    private double nearFactor = 1.0;
    /** Part of the vertical scroll the plane follows. */
    private double factorY = 1.0;
    /** Horizontal position of the left edge, in pixels. */
    private double offsetX;
    /** Vertical position of the top row at a scroll of {@code 0}, in pixels. */
    private double offsetY;
    /** Speed of the drift, in pixels per second at the near edge. */
    private double drift;
    /**
     * Distance drifted, and what the changes made at a scroll added to keep the plane in place, as the scroll they are
     * worth in pixels at the near edge, wrapped into the width of the image there.
     */
    private double moved;
    /** Vanishing point, in pixels from the left edge of the plane; used unless {@link #centered}. */
    private double vanishingX;
    /** Whether the vanishing point is the center of the width of the plane. */
    private boolean centered = true;
    /** Orientation. */
    private Orientation orientation = Orientation.FLOOR;
    /** Orientation of the last render, which the table holds. */
    private Orientation rendered = Orientation.FLOOR;
    /** Width of the plane in pixels, {@code 0} for the width of the frame. */
    private int width;
    /** Layer of the entry. */
    private int layer;
    /** Tint of the entry, {@code 0xAARRGGBB}. */
    private int tint = CommandBuffer.NO_TINT;
    /** Opacity of the entry, in {@code [0, 1]}. */
    private float alpha = 1.0F;

    /**
     * Creates a layer over an image: a floor as wide as the frame, flat (both scales {@code 1}), following the scroll
     * (both factors {@code 1}), without drift, its vanishing point at the center of its width.
     *
     * @param image The image, drawn in perspective and kept loaded by the caller.
     * @throws IllegalArgumentException If the image is {@code null}.
     */
    public PerspectiveLayer(Image image)
    {
        Checks.notNull(image, "Image");
        this.image = image;
        table = new LineTable(image.getHeight());
        scales = new double[image.getHeight()];
        Arrays.fill(scales, 1.0);
    }

    /**
     * Sets the depth of the view: the horizontal scale of the far edge and of the near edge.
     *
     * @param top The scale of the far edge, in frame pixels per texel, finite and positive.
     * @param bottom The scale of the near edge, in frame pixels per texel, finite and positive. The same value as
     *            {@code top} is a plane repeated at one scale.
     * @throws IllegalArgumentException If a scale is not finite and positive; nothing is changed.
     */
    public void setScale(double top, double bottom)
    {
        if (!(Double.isFinite(top) && Double.isFinite(bottom) && top > 0.0 && bottom > 0.0))
        {
            throw new IllegalArgumentException("Scales not finite and positive: " + top + SEPARATOR + bottom);
        }
        scaleTop = top;
        scaleBottom = bottom;
    }

    /**
     * Sets the depth of the view as {@link #setScale(double, double)}, keeping the plane where it is at a scroll: the
     * position of the image under the vanishing point is the same before and after on every row at that scroll, and
     * the rows spread from it by their new scales. A depth changed while the view has scrolled so does not move the
     * whole plane at once (ADR-0297). The layer keeps the difference beside its drift, and the renders that follow
     * continue from there at any scroll. The scale of the far edge does not enter the phase: changing it alone keeps
     * the plane in place with either method.
     *
     * <p>
     * The place is kept exactly with numbers a {@code double} holds, and otherwise within the rounding of the scroll
     * times the near factor: one position of the line table at most ten million pixels away, with scales from
     * {@code 0.1} to {@code 10}. A scroll times a factor beyond the range of a number is accepted, and the plane then
     * restarts from the scroll alone, its drift lost.
     * </p>
     *
     * @param top The scale of the far edge, in frame pixels per texel, finite and positive.
     * @param bottom The scale of the near edge, in frame pixels per texel, finite and positive.
     * @param scrollX The horizontal scroll at which the plane keeps its place, finite: the one the last frame
     *            showed. A scene that draws between two steps gives the scroll at the start of the step that changes
     *            the values, where the frames before and after the change meet.
     * @throws IllegalArgumentException If a scale is not finite and positive or the scroll is not finite; nothing is
     *             changed.
     */
    public void setScale(double top, double bottom, double scrollX)
    {
        Checks.finite(scrollX, SCROLL);
        final double before = scaleBottom;
        setScale(top, bottom);
        keep(scrollX, nearFactor, before);
    }

    /**
     * Returns the horizontal scale of the far edge.
     *
     * @return The scale, in frame pixels per texel, {@code 1} by default.
     */
    public double getScaleTop()
    {
        return scaleTop;
    }

    /**
     * Returns the horizontal scale of the near edge.
     *
     * @return The scale, in frame pixels per texel, {@code 1} by default.
     */
    public double getScaleBottom()
    {
        return scaleBottom;
    }

    /**
     * Sets the parts of the scroll the plane follows.
     *
     * @param near The speed of the near edge relative to the horizontal scroll, finite: {@code 0} still, {@code 1}
     *            with the world; every other row follows from its scale.
     * @param y The part of the vertical scroll, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setFactor(double near, double y)
    {
        Checks.finite(near, y, "Factors");
        nearFactor = near;
        factorY = y;
    }

    /**
     * Sets the parts of the scroll the plane follows as {@link #setFactor(double, double)}, keeping the plane where
     * it is at a horizontal scroll: every row shows at that scroll what it showed before the change, and moves at its
     * new speed from there (ADR-0297). The layer keeps the difference beside its drift. The vertical part is set as
     * by {@link #setFactor(double, double)}: changing it at a vertical scroll other than {@code 0} moves the plane up
     * or down. The precision and the products beyond the range of a number are those of
     * {@link #setScale(double, double, double)}.
     *
     * @param near The speed of the near edge relative to the horizontal scroll, finite.
     * @param y The part of the vertical scroll, finite.
     * @param scrollX The horizontal scroll at which the plane keeps its place, finite: the one the last frame
     *            showed. A scene that draws between two steps gives the scroll at the start of the step that changes
     *            the values, where the frames before and after the change meet.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setFactor(double near, double y, double scrollX)
    {
        Checks.finite(scrollX, SCROLL);
        final double before = nearFactor;
        setFactor(near, y);
        keep(scrollX, before, scaleBottom);
    }

    /**
     * Returns the speed of the near edge relative to the horizontal scroll.
     *
     * @return The factor, {@code 1} by default.
     */
    public double getNearFactor()
    {
        return nearFactor;
    }

    /**
     * Returns the part of the vertical scroll the plane follows.
     *
     * @return The part, {@code 1} by default.
     */
    public double getFactorY()
    {
        return factorY;
    }

    /**
     * Sets the position of the plane on screen at a scroll of {@code 0}.
     *
     * @param x The horizontal position of its left edge, in pixels, finite.
     * @param y The vertical position of its top row, in pixels, Y down, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setOffset(double x, double y)
    {
        Checks.finite(x, y, "Offsets");
        offsetX = x;
        offsetY = y;
    }

    /**
     * Returns the horizontal position of the left edge of the plane.
     *
     * @return The position, in pixels, {@code 0} by default.
     */
    public double getOffsetX()
    {
        return offsetX;
    }

    /**
     * Returns the vertical position of the top row of the plane at a scroll of {@code 0}.
     *
     * @return The position, in pixels, Y down, {@code 0} by default.
     */
    public double getOffsetY()
    {
        return offsetY;
    }

    /**
     * Sets the speed at which the plane moves by itself, as clouds do.
     *
     * @param pixelsPerSecond The speed of the near edge, in pixels per second, finite; positive moves the plane to
     *            the right, as the drift of a {@link ParallaxLayer}.
     * @throws IllegalArgumentException If the speed is not finite; nothing is changed.
     */
    public void setDrift(double pixelsPerSecond)
    {
        Checks.finite(pixelsPerSecond, "Drift");
        drift = pixelsPerSecond;
    }

    /**
     * Returns the speed at which the plane moves by itself, not the distance it moved.
     *
     * @return The speed of the near edge, in pixels per second, positive to the right, {@code 0} by default.
     */
    public double getDrift()
    {
        return drift;
    }

    /**
     * Advances the drift.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the time is negative or not finite.
     */
    public void update(double seconds)
    {
        Checks.notNegative(seconds, "Elapsed time");
        moved = wrap(moved - drift * seconds, image.getWidth() * scaleBottom);
    }

    /**
     * Sets the vanishing point, the column every row is scaled around.
     *
     * @param x The vanishing point, in pixels from the left edge of the plane, finite. The default is the center of
     *            the width of the plane, whatever that width becomes.
     * @throws IllegalArgumentException If the value is not finite; nothing is changed.
     */
    public void setVanishingX(double x)
    {
        Checks.finite(x, "Vanishing point");
        vanishingX = x;
        centered = false;
    }

    /**
     * Tells whether the vanishing point is the center of the width of the plane, whatever that width is.
     *
     * @return {@code true} until {@link #setVanishingX(double)} is called.
     */
    public boolean isCentered()
    {
        return centered;
    }

    /**
     * Returns the vanishing point set by {@link #setVanishingX(double)}.
     *
     * @return The vanishing point, in pixels from the left edge of the plane; {@code 0} and not used while the plane is
     *         {@linkplain #isCentered() centered}.
     */
    public double getVanishingX()
    {
        return vanishingX;
    }

    /**
     * Sets the side of the view the plane is on.
     *
     * @param orientation The orientation (never {@code null}).
     * @throws IllegalArgumentException If the orientation is {@code null}.
     */
    public void setOrientation(Orientation orientation)
    {
        Checks.notNull(orientation, "Orientation");
        this.orientation = orientation;
    }

    /**
     * Returns the side of the view the plane is on.
     *
     * @return The orientation, {@link Orientation#FLOOR} by default.
     */
    public Orientation getOrientation()
    {
        return orientation;
    }

    /**
     * Sets the width of the plane.
     *
     * @param pixels The width in pixels, positive. The default is the width of the frame given to each render.
     * @throws IllegalArgumentException If the width is not positive.
     */
    public void setWidth(int pixels)
    {
        Checks.positive(pixels, "Width");
        width = pixels;
    }

    /**
     * Returns the width of the plane.
     *
     * @return The width, in pixels; {@code 0} until it is set, for the width of the frame of each render.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Sets the layer of the entry of the plane.
     *
     * @param layer The layer, {@code 0} by default.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Returns the layer of the entry of the plane.
     *
     * @return The layer, {@code 0} by default.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Draws the plane: computes the start and the step of each of its rows for a scroll, and adds one entry drawn
     * through their table.
     *
     * <p>
     * The layer has one table, which the commands refer to without copying it: render a layer once per frame. Two
     * views of one frame, a split screen, take one layer each over the same image; rendered twice in a frame, a layer
     * shows the plane of its last render in both.
     * </p>
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The horizontal position of the view, in pixels, X to the right, finite.
     * @param scrollY The vertical position of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive; not used by the plane, whose height is the one of
     *            its image, and kept for the signature of {@link ParallaxLayer}.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size is not
     *             positive; nothing is added.
     */
    public void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        Checks.notNull(commands, "Commands");
        Checks.finite(scrollX, scrollY, SCROLL);
        Checks.positive(width, height, "Frame size");
        final int planeWidth = this.width > 0 ? this.width : width;
        final int texels = image.getWidth();
        final int rows = image.getHeight();
        final double center = centered ? planeWidth * HALF : vanishingX;
        final double phase = wrap(scrollX * nearFactor + moved, texels * scaleBottom) / scaleBottom;
        rendered = orientation;
        for (int row = 0; row < rows; row++)
        {
            final double scale = scaleTop + (scaleBottom - scaleTop) * (row + HALF) / rows;
            final double first = wrap((HALF - center) / scale + phase, texels);
            final long step = Math.round(LineTable.ONE / scale);
            scales[row] = scale;
            table.set(line(row),
                      row,
                      (int) Math.floor(first * LineTable.ONE),
                      (int) Math.min(step, Integer.MAX_VALUE));
        }
        image.draw(commands)
             .position((float) Math.floor(offsetX), (float) Math.floor(offsetY + scrollY * factorY))
             .layer(layer)
             .tint(tint)
             .alpha(alpha)
             .lines(table, planeWidth, WrapMode.REPEAT);
    }

    /**
     * Sets the tint of the entry of the plane, multiplied with the colors and the opacity of the image: the color of
     * the hour for a layer of a background ({@link ThemeView#getTintColor(String)}), its opacity by the alpha of the
     * tint. A new definition of the background keeps it.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     */
    public void setTint(int argb)
    {
        tint = argb;
    }

    /**
     * Returns the tint of the entry of the plane.
     *
     * @return The tint, {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} by default.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Sets the opacity of the entry of the plane, for the fade of a theme.
     *
     * @param value The opacity, in {@code [0, 1]}.
     */
    void setAlpha(float value)
    {
        alpha = value;
    }

    /**
     * Returns the horizontal scale of a row of the plane at the last render.
     *
     * @param row The row of the plane, {@code 0} at its far edge, in {@code [0, H)}.
     * @return The scale, in frame pixels per texel; {@code 1} before the first render.
     * @throws IndexOutOfBoundsException If {@code row} is outside the plane.
     */
    public double getRowScale(int row)
    {
        return scales[row];
    }

    /**
     * Returns the position in the image of the first pixel of a row of the plane at the last render.
     *
     * @param row The row of the plane, {@code 0} at its far edge, in {@code [0, H)}.
     * @return The start, in {@code 1 / LineTable.ONE} of a texel, in {@code [0, W * LineTable.ONE)}.
     * @throws IndexOutOfBoundsException If {@code row} is outside the plane.
     */
    public int getRowStart(int row)
    {
        return table.getStart(line(row));
    }

    /**
     * Returns the step of a row of the plane from a pixel to the next at the last render.
     *
     * @param row The row of the plane, {@code 0} at its far edge, in {@code [0, H)}.
     * @return The step, in {@code 1 / LineTable.ONE} of a texel: {@code 0} for a scale beyond
     *         {@code 2 * LineTable.ONE} pixels per texel, and at most the largest {@code int}.
     * @throws IndexOutOfBoundsException If {@code row} is outside the plane.
     */
    public int getRowStep(int row)
    {
        return table.getStep(line(row));
    }

    /**
     * Keeps the phase of the plane at a scroll after its near factor or its near scale changed: the drift takes the
     * difference, so that the position under the vanishing point is what it was. Nothing is computed when neither
     * changed.
     *
     * @param scrollX The scroll.
     * @param near The near factor before the change.
     * @param bottom The scale of the near edge before the change.
     */
    private void keep(double scrollX, double near, double bottom)
    {
        if (Double.compare(near, nearFactor) != 0 || Double.compare(bottom, scaleBottom) != 0)
        {
            final double texels = image.getWidth();
            final double position = wrap(scrollX * near + moved, texels * bottom) * scaleBottom / bottom;
            moved = wrap(position - scrollX * nearFactor, texels * scaleBottom);
        }
    }

    /**
     * Returns the line of the entry that shows a row of the plane.
     *
     * @param row The row of the plane, {@code 0} at its far edge.
     * @return The line from the top of the entry: the row itself for a floor, the rows upside down for a ceiling.
     */
    private int line(int row)
    {
        return rendered == Orientation.CEILING ? scales.length - 1 - row : row;
    }
}
