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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * The tooltip of a screen: which widget it is shown for, when it is shown and hidden, and the drawing of its box
 * (REQ-UI-007, ADR-0272 decision 10, ADR-0276).
 *
 * <p>
 * A hovering mouse: the widget under the pointer, a visible widget of the top page, enabled or disabled, is tracked
 * from the step the pointer enters it; the seconds of the next steps are summed while the pointer stays over it, and
 * its tooltip is shown once they reach the delay (with an epsilon of {@code 1e-9} s), until the pointer leaves it. A
 * step with the primary button pressed or held hides it, and it stays hidden until the pointer leaves the widget.
 * </p>
 *
 * <p>
 * A finger (no hover): the widget a press touches is tracked; the seconds of the next steps are summed while the press
 * is held, and its tooltip is shown once they reach the delay, until the release; a move of more than
 * {@value ListBox#DRAG_DISTANCE} pixels from the press on either axis hides it for the rest of the press. The step that
 * shows it tells the screen, which ends the capture of the press: the release then activates nothing.
 * </p>
 *
 * <p>
 * A widget no longer visible or no longer on the top page hides its tooltip ({@link #validate(Page)}). The box holds
 * the lines of the text, split at {@code '\n'}, in the font of the theme at its scale, the padding of the theme around
 * them; it is placed above the widget, its left edge at the widget's, moved left to stay inside the bounds, and below
 * the widget when there is no room above; then kept inside the bounds, at their top and left edges first. Box on
 * {@code layer + 2}, text on {@code layer + 3}.
 * </p>
 */
final class TooltipTracker
{
    /** Margin of the sum of the seconds against rounding, in seconds. */
    private static final double EPSILON = 1e-9;
    /** Character that breaks a line. */
    private static final char LINE_BREAK = '\n';
    /** Offset of the layer of the box from the layer of the fills. */
    private static final int BOX_LAYER = 2;
    /** Offset of the layer of the text from the layer of the fills. */
    private static final int TEXT_LAYER = 3;

    /** The view of one line of the text. */
    private final TextLine line = new TextLine();
    /** The delay before the tooltip is shown, in seconds. */
    private double delay = UiScreen.DEFAULT_TOOLTIP_DELAY;
    /** The left edge of the bounds. */
    private int boundsX;
    /** The top edge of the bounds. */
    private int boundsY;
    /** The width of the bounds. */
    private int boundsWidth = Integer.MAX_VALUE;
    /** The height of the bounds. */
    private int boundsHeight = Integer.MAX_VALUE;
    /** The widget tracked, {@code null} for none. */
    private Widget target;
    /** The seconds summed since the widget was tracked. */
    private double elapsed;
    /** {@code true} if the widget is tracked by a finger press. */
    private boolean touch;
    /** {@code true} while the tooltip may not be shown for the widget tracked. */
    private boolean blocked;
    /** {@code true} while the tooltip is shown. */
    private boolean shown;
    /** The horizontal position of the press of a finger. */
    private double pressX;
    /** The vertical position of the press of a finger. */
    private double pressY;
    /** The width of the widest line measured. */
    private int textWidth;
    /** The number of lines measured. */
    private int lines;

    /**
     * Creates a tracker with the default delay and open bounds.
     */
    TooltipTracker()
    {
        super();
    }

    /**
     * Returns the delay before the tooltip is shown.
     *
     * @return The delay, in seconds.
     */
    double getDelay()
    {
        return delay;
    }

    /**
     * Sets the delay before the tooltip is shown.
     *
     * @param seconds The delay, in seconds (finite, positive, checked by the caller).
     */
    void setDelay(double seconds)
    {
        delay = seconds;
    }

    /**
     * Sets the bounds of the box.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width (at least {@code 1}, checked by the caller).
     * @param height The height (at least {@code 1}, checked by the caller).
     */
    void setBounds(int x, int y, int width, int height)
    {
        boundsX = x;
        boundsY = y;
        boundsWidth = width;
        boundsHeight = height;
    }

    /**
     * Returns the widget whose tooltip is shown.
     *
     * @return The widget, {@code null} while no tooltip is shown.
     */
    Widget getShown()
    {
        Widget widget = null;
        if (shown)
        {
            widget = target;
        }
        return widget;
    }

    /**
     * Follows the pointer of a step.
     *
     * @param over The visible widget of the top page under the pointer at the start of the step, {@code null} for
     *            none.
     * @param input The input of the step.
     * @param seconds The duration of the step, in seconds.
     * @return {@code true} if the long press of a finger shows its tooltip in this step: its capture ends.
     */
    boolean update(Widget over, UiInput input, double seconds)
    {
        boolean revealed = false;
        if (input.isPointerHover())
        {
            updateMouse(over, input, seconds);
        }
        else
        {
            revealed = updateFinger(over, input, seconds);
        }
        return revealed;
    }

    /**
     * Hides the tooltip of a widget no longer visible or no longer on the top page.
     *
     * @param page The top page, {@code null} for none.
     */
    void validate(Page page)
    {
        if (target != null && (!target.isVisible() || target.getPage() != page))
        {
            hide();
        }
    }

    /**
     * Hides the tooltip and tracks no widget.
     */
    void hide()
    {
        target = null;
        elapsed = 0.0;
        touch = false;
        blocked = false;
        shown = false;
    }

    /**
     * Draws the box and the lines of the tooltip shown, if its widget is visible on the page drawn and its text not
     * empty.
     *
     * @param commands The command buffer.
     * @param theme The theme.
     * @param shapes The shapes of the fills.
     * @param images The images of the theme.
     * @param page The page drawn.
     * @param layer The layer of the fills of the widgets.
     */
    void render(CommandBuffer commands, UiTheme theme, Shapes shapes, ThemeImages images, Page page, int layer)
    {
        final Widget widget = getShown();
        if (widget != null && widget.isVisible() && widget.getPage() == page && !Widget.isEmpty(widget.getTooltip()))
        {
            final CharSequence text = widget.getTooltip();
            final BitmapFont font = theme.getFont();
            final int scale = theme.getScale();
            final int padding = theme.getPadding();
            measure(font, text, scale);
            final int lineHeight = font.getLineHeight() * scale;
            final int boxWidth = textWidth + 2 * padding;
            final int boxHeight = lines * lineHeight + 2 * padding;
            final int left = placeLeft(widget, boxWidth);
            final int top = placeTop(widget, boxHeight);
            if (images.hasTooltip())
            {
                images.drawTooltip(commands, left, top, boxWidth, boxHeight, layer + BOX_LAYER);
            }
            else if (theme.getTooltipColor() != UiTheme.NO_FILL)
            {
                shapes.layer(layer + BOX_LAYER)
                      .color(theme.getTooltipColor())
                      .fillRectangle(commands, (float) left, (float) top, (float) boxWidth, (float) boxHeight);
            }
            font.setLayer(layer + TEXT_LAYER);
            drawLines(commands, theme, text, left + padding, top + padding);
        }
    }

    /**
     * Follows a hovering mouse.
     *
     * @param over The widget under the pointer, {@code null} for none.
     * @param input The input of the step.
     * @param seconds The duration of the step.
     */
    private void updateMouse(Widget over, UiInput input, double seconds)
    {
        if (touch || over != target)
        {
            track(over, false, input);
        }
        else if (target != null)
        {
            elapsed += seconds;
        }
        if (input.isPrimaryPressed() || input.isPrimaryHeld())
        {
            blocked = true;
        }
        reveal();
    }

    /**
     * Follows a finger.
     *
     * @param over The widget under the pointer, {@code null} for none.
     * @param input The input of the step.
     * @param seconds The duration of the step.
     * @return {@code true} if the tooltip is shown from this step.
     */
    private boolean updateFinger(Widget over, UiInput input, double seconds)
    {
        boolean revealed = false;
        if (input.isPrimaryPressed())
        {
            track(over, true, input);
        }
        else if (touch && target != null && input.isPrimaryHeld())
        {
            if (hasMoved(input))
            {
                blocked = true;
            }
            else
            {
                elapsed += seconds;
            }
            revealed = reveal();
        }
        else
        {
            hide();
        }
        return revealed;
    }

    /**
     * Tracks a widget from this step.
     *
     * @param widget The widget, {@code null} for none.
     * @param finger {@code true} for the press of a finger.
     * @param input The input of the step.
     */
    private void track(Widget widget, boolean finger, UiInput input)
    {
        target = widget;
        touch = finger && widget != null;
        elapsed = 0.0;
        blocked = false;
        shown = false;
        pressX = input.getPointerX();
        pressY = input.getPointerY();
    }

    /**
     * Tells whether a finger moved too far from its press.
     *
     * @param input The input of the step.
     * @return {@code true} if it moved more than the drag distance on an axis.
     */
    private boolean hasMoved(UiInput input)
    {
        final double dx = Math.abs(input.getPointerX() - pressX);
        final double dy = Math.abs(input.getPointerY() - pressY);
        return dx > ListBox.DRAG_DISTANCE || dy > ListBox.DRAG_DISTANCE;
    }

    /**
     * Shows the tooltip once the delay is reached, unless blocked or without text.
     *
     * @return {@code true} if it is shown from this step.
     */
    private boolean reveal()
    {
        final boolean before = shown;
        final boolean due = elapsed >= delay - EPSILON;
        shown = !blocked && target != null && !Widget.isEmpty(target.getTooltip()) && due;
        return shown && !before;
    }

    /**
     * Measures the lines of a text: their number and the width of the widest.
     *
     * @param font The font.
     * @param text The text.
     * @param scale The scale.
     */
    private void measure(BitmapFont font, CharSequence text, int scale)
    {
        textWidth = 0;
        lines = 0;
        final int length = text.length();
        int start = 0;
        for (int i = 0; i <= length; i++)
        {
            if (i == length || text.charAt(i) == LINE_BREAK)
            {
                line.set(text, start, i);
                textWidth = Math.max(textWidth, font.getWidth(line, scale));
                lines++;
                start = i + 1;
            }
        }
    }

    /**
     * Draws the lines of a text from the top-left corner of the first.
     *
     * @param commands The command buffer.
     * @param theme The theme.
     * @param text The text.
     * @param left The left edge of the lines.
     * @param top The top edge of the first line.
     */
    private void drawLines(CommandBuffer commands, UiTheme theme, CharSequence text, int left, int top)
    {
        final BitmapFont font = theme.getFont();
        final int scale = theme.getScale();
        final int lineHeight = font.getLineHeight() * scale;
        final int color = theme.getTextColor(WidgetState.NORMAL);
        final int length = text.length();
        int start = 0;
        int lineTop = top;
        for (int i = 0; i <= length; i++)
        {
            if (i == length || text.charAt(i) == LINE_BREAK)
            {
                line.set(text, start, i);
                font.draw(commands, line, left, lineTop, TextAlign.LEFT, scale, color);
                lineTop += lineHeight;
                start = i + 1;
            }
        }
    }

    /**
     * Returns the left edge of the box: the left edge of the widget, moved left to end inside the bounds, then kept
     * inside their left edge.
     *
     * @param widget The widget.
     * @param boxWidth The width of the box.
     * @return The left edge.
     */
    private int placeLeft(Widget widget, int boxWidth)
    {
        final long right = (long) boundsX + boundsWidth;
        final long width = boxWidth;
        long left = widget.getX();
        if (left + width > right)
        {
            left = right - width;
        }
        return (int) Math.max(left, boundsX);
    }

    /**
     * Returns the top edge of the box: above the widget, below it when there is no room above, then kept inside the
     * bounds, at their top edge first.
     *
     * @param widget The widget.
     * @param boxHeight The height of the box.
     * @return The top edge.
     */
    private int placeTop(Widget widget, int boxHeight)
    {
        final long bottom = (long) boundsY + boundsHeight;
        final long height = boxHeight;
        long top = widget.getY() - height;
        if (top < boundsY)
        {
            top = (long) widget.getY() + widget.getHeight();
        }
        if (top + height > bottom)
        {
            top = bottom - height;
        }
        return (int) Math.max(top, boundsY);
    }
}
