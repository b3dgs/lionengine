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
 * A value widget holding a number changed by steps, with a {@code -} part and a {@code +} part at the ends of its
 * control, clamped to the bounds it has (REQ-UI-005, REQ-EDIT-004, ADR-0198 decisions 5, 6 and 7, ADR-0207,
 * ADR-0347).
 *
 * <p>
 * Value: a real number, {@code 0} clamped to the bounds at creation. The bounds are optional: {@link #NO_MIN} and
 * {@link #NO_MAX} (infinities) mean none, so that a stepper of a number with one bound or none (a slider needs both)
 * is clamped to the bound it has and goes on without limit the other way. {@link Direction#LEFT} and
 * {@link Direction#RIGHT} across the axis of its page change it by one step, down and up, clamped (no wrap); a held
 * direction repeats and stops at a bound, as for a {@link Slider}. By the pointer, a press on the {@code -} part
 * steps down and a press on the {@code +} part steps up at once, a press and its release in one step (a tap) being one
 * step; while the primary button stays held with the pointer over the part pressed, the part steps again at the repeat
 * delay and at each repeat interval after it, those of the screen ({@link UiScreen#setRepeat(double, double)}), as a
 * held direction does, and nothing steps while the pointer is off the part pressed, the repeat going on when it comes
 * back. A press elsewhere on the stepper (its label, its value text) only focuses it. {@code confirm} and the release
 * of the pointer do nothing to a stepper. Each change tells the listener once ({@link UiListener#onChanged(Widget)}):
 * a step that keeps the value, at a bound, tells nothing. The game sets the value with {@link #setValue(double)},
 * clamped, which tells no listener.
 * </p>
 *
 * <p>
 * The sum of a value and a step is a {@code double} sum, not rounded: a step of {@code 0.1} gives
 * {@code 0.30000000000000004} after three steps from {@code 0}. The game rounds the value for its own use and for its
 * value text.
 * </p>
 *
 * <p>
 * Value text: given by the game with {@link Widget#setValueText(CharSequence)} (empty by default), centered between the
 * parts, read at each frame and never replaced by the stepper: the game writes it again in its listener at each
 * change. Layout: the control takes the right half of the rectangle, from {@code controlX = x + floorDiv(width, 2)}
 * to the right edge; the {@code -} part is at its left end and the {@code +} part at its right end, each
 * {@code min(height, floorDiv(controlWidth - 1, 2))} pixels wide and as high as the widget (a square on a row at
 * least as wide as it is high, so that a row of 32 pixels gives parts of 32 by 32 for a finger), the value text
 * between them. A stepper whose control would be narrower than {@value #MIN_CONTROL} pixels (one pixel for each part
 * and one for the value) is refused when it is placed ({@link #setBounds(int, int, int, int)},
 * {@link Page#column(int, int, int, int, int)}, {@link Page#row(int, int, int, int, int)}, or {@link Page#add(Widget)}
 * for a stepper placed before). Each part is drawn as a filled rectangle in the track color of the {@link UiTheme} with
 * its sign, a bar of {@code scale} pixels thick (two crossed bars for the {@code +}), in the knob color, or in the
 * disabled text color of a disabled stepper, so that no glyph of the font is needed; the part pressed is drawn inverted
 * (knob color, sign in the track color) while the stepper is drawn pressed. The value markers of the theme are not
 * drawn.
 * </p>
 *
 * @since 11.0.0
 */
public final class Stepper extends Widget
{
    /** The bound of a stepper without lowest value. */
    public static final double NO_MIN = Double.NEGATIVE_INFINITY;
    /** The bound of a stepper without highest value. */
    public static final double NO_MAX = Double.POSITIVE_INFINITY;
    /** The part of a press that is not on a part. */
    static final int NO_PART = 0;
    /** The {@code -} part: its sign is the direction of its step. */
    static final int MINUS = -1;
    /** The {@code +} part: its sign is the direction of its step. */
    static final int PLUS = 1;
    /** The narrowest control, in pixels: one for each part and one for the value text. */
    static final int MIN_CONTROL = 3;

    /** The lowest value, {@link #NO_MIN} for none. */
    private final double min;
    /** The highest value, {@link #NO_MAX} for none. */
    private final double max;
    /** The change of one step. */
    private final double step;
    /** The value. */
    private double value;
    /** The part under the pointer at its press, {@link #NO_PART} for none. */
    private int pressedPart;

    /**
     * Creates an enabled, visible stepper without bounds, on {@code 0}, at {@code (0, 0)} of size {@code 1} by
     * {@code 1}, to place before it is drawn.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param step The change of one step (finite, above {@code 0}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, the label {@code null}, or the step not
     *             finite or not above {@code 0}.
     */
    public Stepper(String id, CharSequence label, double step)
    {
        this(id, label, NO_MIN, NO_MAX, step);
    }

    /**
     * Creates an enabled, visible stepper on {@code 0} clamped to its bounds, at {@code (0, 0)} of size {@code 1} by
     * {@code 1}, to place before it is drawn.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param min The lowest value, {@link #NO_MIN} for none.
     * @param max The highest value (above {@code min}), {@link #NO_MAX} for none.
     * @param step The change of one step (finite, above {@code 0}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, the label {@code null}, a bound not a
     *             number, {@code min >= max}, or the step not finite or not above {@code 0}.
     */
    public Stepper(String id, CharSequence label, double min, double max, double step)
    {
        super(id, label);

        if (Double.isNaN(min) || Double.isNaN(max) || min >= max)
        {
            throw new IllegalArgumentException("Bounds not valid: " + min + " / " + max);
        }
        if (!Double.isFinite(step) || step <= 0.0)
        {
            throw new IllegalArgumentException("Step not finite or not above 0: " + step);
        }
        this.min = min;
        this.max = max;
        this.step = step;
        value = Math.clamp(0.0, min, max);
    }

    /**
     * Returns the lowest value.
     *
     * @return The lowest value, {@link #NO_MIN} for none.
     */
    public double getMin()
    {
        return min;
    }

    /**
     * Returns the highest value.
     *
     * @return The highest value, {@link #NO_MAX} for none.
     */
    public double getMax()
    {
        return max;
    }

    /**
     * Returns the step.
     *
     * @return The change of one step, above {@code 0}.
     */
    public double getStep()
    {
        return step;
    }

    /**
     * Returns the value.
     *
     * @return The value, in {@code [min, max]}.
     */
    public double getValue()
    {
        return value;
    }

    /**
     * Sets the value, clamped to the bounds; the listener is not told and the value text is not changed. Allocates
     * nothing.
     *
     * @param value The value; below {@code min} gives {@code min}, above {@code max} gives {@code max}.
     * @throws IllegalArgumentException If the value is not a number; nothing changes then.
     */
    public void setValue(double value)
    {
        if (Double.isNaN(value))
        {
            throw new IllegalArgumentException("Value not a number");
        }
        this.value = Math.clamp(value, min, max);
    }

    /**
     * Returns the left edge of the control.
     *
     * @return The middle of the widget, {@code x + floorDiv(width, 2)}, in pixels of the logical frame.
     */
    int getControlX()
    {
        return getX() + Math.floorDiv(getWidth(), 2);
    }

    /**
     * Returns the width of a part.
     *
     * @return {@code min(height, floorDiv(controlWidth - 1, 2))} pixels, at least {@code 1} for a stepper placed.
     */
    int getPartWidth()
    {
        final int controlWidth = getX() + getWidth() - getControlX();
        return Math.min(getHeight(), Math.floorDiv(controlWidth - 1, 2));
    }

    /**
     * Returns the part at a position.
     *
     * @param px The horizontal position, in pixels of the logical frame.
     * @param py The vertical position, in pixels of the logical frame, Y down.
     * @return {@link #MINUS} or {@link #PLUS} over a part, {@link #NO_PART} elsewhere, off the rectangle included.
     */
    int getPartAt(double px, double py)
    {
        int part = NO_PART;
        if (contains(px, py))
        {
            final int partWidth = getPartWidth();
            if (px < getControlX() + partWidth && px >= getControlX())
            {
                part = MINUS;
            }
            else if (px >= getX() + getWidth() - partWidth)
            {
                part = PLUS;
            }
        }
        return part;
    }

    /**
     * Returns the part pressed by the pointer.
     *
     * @return The part under the pointer at its last press, {@link #NO_PART} for none.
     */
    int getPressedPart()
    {
        return pressedPart;
    }

    @Override
    boolean canFocus()
    {
        return true;
    }

    @Override
    void activate(UiScreen screen)
    {
        // A stepper has no activation
    }

    @Override
    boolean shift(Direction direction, boolean pressed)
    {
        boolean changed = false;
        if (direction == Direction.RIGHT)
        {
            changed = change(PLUS);
        }
        else if (direction == Direction.LEFT)
        {
            changed = change(MINUS);
        }
        return changed;
    }

    @Override
    void pressAt(double px, double py)
    {
        pressedPart = getPartAt(px, py);
    }

    @Override
    boolean hold(double px, double py)
    {
        return pressedPart != NO_PART && getPartAt(px, py) == pressedPart && change(pressedPart);
    }

    @Override
    void checkWidth(Page target, int newWidth)
    {
        if (newWidth - Math.floorDiv(newWidth, 2) < MIN_CONTROL)
        {
            throw new IllegalArgumentException("Stepper control narrower than " + MIN_CONTROL + ": " + getId() + ", "
                                               + newWidth);
        }
    }

    @Override
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int partWidth = getPartWidth();
        final int minusX = getControlX();
        final int plusX = getX() + getWidth() - partWidth;
        int pressed = NO_PART;
        if (state == WidgetState.PRESSED)
        {
            pressed = pressedPart;
        }
        drawPart(canvas, minusX, MINUS, pressed, state);
        drawPart(canvas, plusX, PLUS, pressed, state);
        final int top = canvas.getTextTop(getY(), getHeight());
        final int center = Math.floorDiv(minusX + partWidth + plusX, 2);
        final int color = theme.getTextColor(state);
        canvas.drawText(getLabel(), getX() + theme.getPadding(), top, TextAlign.LEFT, color);
        canvas.drawText(getValueText(), center, top, TextAlign.CENTER, color);
    }

    /**
     * Draws a part: its filled rectangle, then its sign, a bar of {@code scale} pixels thick, crossed by a vertical bar
     * for the {@code +}.
     *
     * @param canvas The canvas.
     * @param left The left edge of the part.
     * @param part {@link #MINUS} or {@link #PLUS}.
     * @param pressed The part drawn pressed, {@link #NO_PART} for none.
     * @param state The state of the stepper.
     */
    private void drawPart(WidgetCanvas canvas, int left, int part, int pressed, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        int fill = theme.getTrackColor();
        int sign = theme.getKnobColor();
        if (part == pressed)
        {
            fill = theme.getKnobColor();
            sign = theme.getTrackColor();
        }
        else if (state == WidgetState.DISABLED)
        {
            sign = theme.getTextColor(state);
        }
        final int width = getPartWidth();
        final int height = getHeight();
        canvas.fill(left, getY(), width, height, fill);
        final int side = Math.min(width, height);
        final int thickness = Math.min(theme.getScale(), side);
        final int length = Math.clamp(side / 2, thickness, side);
        canvas.fill(left + Math.floorDiv(width - length, 2),
                    getY() + Math.floorDiv(height - thickness, 2),
                    length,
                    thickness,
                    sign);
        if (part == PLUS)
        {
            canvas.fill(left + Math.floorDiv(width - thickness, 2),
                        getY() + Math.floorDiv(height - length, 2),
                        thickness,
                        length,
                        sign);
        }
    }

    /**
     * Steps the value up or down, clamped, when it changes.
     *
     * @param sign {@link #MINUS} to step down, {@link #PLUS} to step up.
     * @return {@code true} if the value changed: {@code false} at a bound, or when the sum leaves the finite numbers.
     */
    private boolean change(int sign)
    {
        final double next = Math.clamp(value + sign * step, min, max);
        final boolean changed = Double.isFinite(next) && Double.compare(next, value) != 0;
        if (changed)
        {
            value = next;
        }
        return changed;
    }
}
