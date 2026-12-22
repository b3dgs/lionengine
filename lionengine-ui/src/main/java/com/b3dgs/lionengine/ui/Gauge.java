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

import com.b3dgs.lionengine.graphics.TextAlign;

/**
 * A widget showing a fraction as a bar: the health of a unit, the progress of a building (REQ-UI-008, ADR-0272
 * decision 10, ADR-0281).
 *
 * <p>
 * The fraction is set by the game, clamped to {@code [0, 1]}, {@code 0} at creation. It is drawn inside the rectangle
 * of the widget less the padding of the theme: the gauge back color of the theme over the whole bar, then the fill
 * color of the gauge (its own color, or the gauge color of the theme while it has none) over
 * {@code round(fraction * barWidth)} pixels from the left edge of the bar, then the label centered over the bar in the
 * text color of its state ({@link UiTheme#withGaugeColors(int, int)}). Its value text is not drawn. As a
 * {@link Label}, a gauge never takes the focus and is never pressed; it may have a tooltip
 * ({@link Widget#setTooltip(CharSequence)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Gauge extends Widget
{
    /** The color of a gauge drawn in the gauge color of its theme: the default. */
    public static final int THEME_COLOR = 0;

    /** The fraction, in {@code [0, 1]}. */
    private double fraction;
    /** The own fill color, {@link #THEME_COLOR} for the color of the theme. */
    private int color = THEME_COLOR;

    /**
     * Creates an enabled, visible gauge at {@code (0, 0)} of size {@code 1} by {@code 1}, empty, in the gauge color of
     * the theme.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The text drawn centered over the bar, read at each frame (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the text is {@code null}.
     */
    public Gauge(String id, CharSequence label)
    {
        super(id, label);
    }

    /**
     * Returns the fraction shown.
     *
     * @return The fraction, in {@code [0, 1]}, {@code 0} at creation.
     */
    public double getFraction()
    {
        return fraction;
    }

    /**
     * Sets the fraction shown, clamped to {@code [0, 1]}. No listener is told.
     *
     * @param fraction The fraction (finite; below {@code 0} shown as {@code 0}, above {@code 1} as {@code 1}).
     * @throws IllegalArgumentException If the fraction is not finite; nothing changes then.
     */
    public void setFraction(double fraction)
    {
        if (!Double.isFinite(fraction))
        {
            throw new IllegalArgumentException("Fraction not finite: " + fraction);
        }
        this.fraction = Math.clamp(fraction, 0.0, 1.0);
    }

    /**
     * Returns the own fill color of the gauge.
     *
     * @return The color as ARGB, {@link #THEME_COLOR} (the default) for the gauge color of the theme.
     */
    public int getColor()
    {
        return color;
    }

    /**
     * Sets the own fill color of the gauge, drawn in place of the gauge color of the theme.
     *
     * @param argb The color as ARGB, {@link #THEME_COLOR} for the gauge color of the theme.
     */
    public void setColor(int argb)
    {
        color = argb;
    }

    /**
     * Returns the width of the filled part of a bar.
     *
     * @param barWidth The width of the bar, in pixels.
     * @return {@code round(fraction * barWidth)}, in pixels.
     */
    int getFillWidth(int barWidth)
    {
        return (int) Math.round(fraction * barWidth);
    }

    @Override
    boolean canFocus()
    {
        return false;
    }

    @Override
    void activate(UiScreen screen)
    {
        // Nothing to activate: a gauge never takes the focus, and its shortcut code does nothing
    }

    @Override
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int padding = theme.getPadding();
        final int barX = getX() + padding;
        final int barY = getY() + padding;
        final int barWidth = getWidth() - 2 * padding;
        final int barHeight = getHeight() - 2 * padding;
        canvas.fill(barX, barY, barWidth, barHeight, theme.getGaugeBackColor());
        int fill = color;
        if (fill == THEME_COLOR)
        {
            fill = theme.getGaugeColor();
        }
        canvas.fill(barX, barY, getFillWidth(barWidth), barHeight, fill);
        final int center = getX() + Math.floorDiv(getWidth(), 2);
        final int top = canvas.getTextTop(getY(), getHeight());
        canvas.drawText(getLabel(), center, top, TextAlign.CENTER, theme.getTextColor(state));
    }
}
