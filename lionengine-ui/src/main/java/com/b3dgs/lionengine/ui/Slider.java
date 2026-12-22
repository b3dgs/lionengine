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

/**
 * A value widget holding a whole number in {@code [min, max]}, changed by steps and clamped, with a track and a knob
 * (REQ-UI-005, ADR-0198 decisions 6, 7 and 12, ADR-0207).
 *
 * <p>
 * Value: {@code min} at creation. {@link Direction#LEFT} and {@link Direction#RIGHT} across the axis of its page change
 * it by one step, clamped to {@code [min, max]} (no wrap); a held direction repeats and stops at an end. By the
 * pointer, a press on the track, or right of it, sets the value at the pointer at once, and the value follows the
 * pointer while the primary button stays held and the pointer inside the frame, even off the slider; a press left of
 * the track, on the label, by more than half a knob, only gives the slider the focus until its release (ADR-0467). The
 * value at the pointer is {@code min + round((px - trackX) / trackWidth * (max - min) / step) * step}, rounded half up,
 * then clamped to {@code [min, max]}, {@code px} being the horizontal position of the pointer. {@code confirm} and the
 * release of the pointer do nothing to a slider. Each change tells the listener once ({@link
 * UiListener#onChanged(Widget)}): a move of the pointer that keeps the value tells nothing. The game sets the value
 * with {@link #setValue(int)}, clamped, which tells no listener.
 * </p>
 *
 * <p>
 * Track: from the middle of the widget, {@code trackX = x + floorDiv(width, 2)}, to the left of the value column, whose
 * width is the width of the value text of {@code max} at the scale of the theme plus the padding:
 * {@code trackWidth = x + width - (textWidth(max) + padding) - trackX}. A slider whose track would be narrower than
 * {@code 1} pixel is refused when it is placed in a page ({@link #setBounds(int, int, int, int)},
 * {@link Page#column(int, int, int, int, int)}, {@link Page#row(int, int, int, int, int)}, or {@link Page#add(Widget)}
 * for a slider placed before). The track is drawn as a line of {@code scale} pixels thick, centered vertically in the
 * rectangle, in the track color of the theme; the knob is {@code knobWidth * scale} pixels wide and as tall as the line
 * of the font times the scale, at the top of the texts, centered on {@code trackX + floor((value - min) * trackWidth /
 * (max - min))}, in the knob color ({@link UiTheme}).
 * </p>
 *
 * <p>
 * Value text: the number, written by the slider into a text it owns at each change, without allocation. A text set with
 * {@link #setValueText(CharSequence)} is replaced at the next change of the value. The value markers of the theme are
 * drawn around it while the slider is focused.
 * </p>
 *
 * @since 11.0.0
 */
public final class Slider extends Widget
{
    /** Characters of the longest number, {@code -2147483648}. */
    private static final int NUMBER_CAPACITY = 11;

    /** The lowest value. */
    private final int min;
    /** The highest value. */
    private final int max;
    /** The step of a direction and of the pointer. */
    private final int step;
    /** The value text of {@code max}, which sets the width of the value column. */
    private final String maxText;
    /** The value text, the number of the value. */
    private final StringBuilder number = new StringBuilder(NUMBER_CAPACITY);
    /** The value. */
    private int value;
    /** {@code true} if the last press of the pointer was on the track: the value then follows the pointer. */
    private boolean grabbed;

    /**
     * Creates an enabled, visible slider of step {@code 1} on {@code min}, at {@code (0, 0)} of size {@code 1} by
     * {@code 1}, to place before it is drawn.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param min The lowest value.
     * @param max The highest value (above {@code min}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, the label {@code null}, or {@code min} not
     *             below {@code max}.
     */
    public Slider(String id, CharSequence label, int min, int max)
    {
        this(id, label, min, max, 1);
    }

    /**
     * Creates an enabled, visible slider on {@code min}, at {@code (0, 0)} of size {@code 1} by {@code 1}, to place
     * before it is drawn.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param min The lowest value.
     * @param max The highest value (above {@code min}).
     * @param step The change of one direction, and the grid of the values set by the pointer from {@code min} (at least
     *            {@code 1}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, the label {@code null}, {@code min >= max}
     *             or the step below {@code 1}.
     */
    public Slider(String id, CharSequence label, int min, int max, int step)
    {
        super(id, label);

        if (min >= max)
        {
            throw new IllegalArgumentException("Minimum not below maximum: " + min + " >= " + max);
        }
        if (step < 1)
        {
            throw new IllegalArgumentException("Step below 1: " + step);
        }
        this.min = min;
        this.max = max;
        this.step = step;
        maxText = Integer.toString(max);
        value = min;
        number.append(min);
        setValueText(number);
    }

    /**
     * Returns the lowest value.
     *
     * @return The lowest value.
     */
    public int getMin()
    {
        return min;
    }

    /**
     * Returns the highest value.
     *
     * @return The highest value, above {@link #getMin()}.
     */
    public int getMax()
    {
        return max;
    }

    /**
     * Returns the step.
     *
     * @return The change of one direction, at least {@code 1}.
     */
    public int getStep()
    {
        return step;
    }

    /**
     * Returns the value.
     *
     * @return The value, in {@code [min, max]}.
     */
    public int getValue()
    {
        return value;
    }

    /**
     * Sets the value, clamped to {@code [min, max]}, and writes its value text; the listener is not told. Allocates
     * nothing.
     *
     * @param value The value; below {@code min} gives {@code min}, above {@code max} gives {@code max}.
     */
    public void setValue(int value)
    {
        this.value = Math.clamp(value, min, max);
        number.setLength(0);
        number.append(this.value);
        setValueText(number);
    }

    /**
     * Returns the left edge of the track.
     *
     * @return The middle of the widget, {@code x + floorDiv(width, 2)}, in pixels of the logical frame.
     */
    int getTrackX()
    {
        return getX() + Math.floorDiv(getWidth(), 2);
    }

    /**
     * Returns the width of the track with a theme.
     *
     * @param theme The theme of the screen.
     * @return The width, in pixels, at least {@code 1} once the slider is placed in a page.
     */
    int getTrackWidth(UiTheme theme)
    {
        return getTrackWidth(theme, getWidth());
    }

    /**
     * Returns the position of the knob on the track.
     *
     * @param trackWidth The width of the track.
     * @return The distance from the left edge of the track to the center of the knob, {@code floor((value - min) *
     *         trackWidth / (max - min))}, in pixels.
     */
    int getKnobOffset(int trackWidth)
    {
        return (int) (((long) value - min) * trackWidth / ((long) max - min));
    }

    /**
     * Returns the value at a horizontal position of the pointer.
     *
     * @param px The horizontal position, in pixels of the logical frame.
     * @param theme The theme of the screen.
     * @return The value of the formula of the class documentation, clamped.
     */
    int getValueAt(double px, UiTheme theme)
    {
        final double range = (double) max - min;
        final double steps = Math.floor((px - getTrackX()) / getTrackWidth(theme) * range / step + 0.5);
        final double at = min + steps * step;
        return (int) Math.clamp(at, min, max);
    }

    @Override
    boolean canFocus()
    {
        return true;
    }

    @Override
    void activate(UiScreen screen)
    {
        // A slider has no activation
    }

    @Override
    boolean shift(Direction direction, boolean pressed)
    {
        long next = value;
        if (direction == Direction.RIGHT)
        {
            next += step;
        }
        else if (direction == Direction.LEFT)
        {
            next -= step;
        }
        return change(Math.clamp(next, min, max));
    }

    @Override
    void pressAt(double px, double py)
    {
        final UiTheme theme = getPage().getScreen().getTheme();
        final double half = theme.getKnobWidth() * theme.getScale() / 2.0;
        grabbed = px >= getTrackX() - half;
    }

    @Override
    boolean drag(double px, double py, UiTheme theme)
    {
        return grabbed && change(getValueAt(px, theme));
    }

    @Override
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int scale = theme.getScale();
        final int trackX = getTrackX();
        final int trackWidth = getTrackWidth(theme);
        final int trackY = getY() + Math.floorDiv(getHeight() - scale, 2);
        canvas.fill(trackX, trackY, trackWidth, scale, theme.getTrackColor());
        final int knobWidth = theme.getKnobWidth() * scale;
        final int knobX = trackX + getKnobOffset(trackWidth) - Math.floorDiv(knobWidth, 2);
        final int knobY = canvas.getTextTop(getY(), getHeight());
        canvas.fill(knobX, knobY, knobWidth, canvas.getTextHeight(), theme.getKnobColor());
        super.draw(canvas, state);
    }

    @Override
    boolean hasValueMarkers()
    {
        return true;
    }

    @Override
    void checkWidth(Page target, int newWidth)
    {
        if (target != null && getTrackWidth(target.getScreen().getTheme(), newWidth) < 1)
        {
            throw new IllegalArgumentException("Slider track narrower than 1 pixel: " + getId() + " " + newWidth);
        }
    }

    /**
     * Returns the width of the track at a width of the slider.
     *
     * @param theme The theme of the screen.
     * @param width The width of the slider.
     * @return The width of the track, in pixels, below {@code 1} when the slider is too narrow.
     */
    private int getTrackWidth(UiTheme theme, int width)
    {
        final int column = theme.getFont().getWidth(maxText, theme.getScale()) + theme.getPadding();
        return width - Math.floorDiv(width, 2) - column;
    }

    /**
     * Sets a value already clamped when it differs.
     *
     * @param next The value.
     * @return {@code true} if the value changed.
     */
    private boolean change(int next)
    {
        final boolean changed = next != value;
        if (changed)
        {
            setValue(next);
        }
        return changed;
    }
}
