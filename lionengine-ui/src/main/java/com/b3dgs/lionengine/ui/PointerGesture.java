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
 * The pointer of a screen: the hover, the press that captures a widget, its drag and its release, the wheel, and the
 * tooltip it shows (REQ-UI-005, REQ-UI-007, ADR-0198, ADR-0203, ADR-0207, ADR-0276, ADR-0467), as the class
 * documentation of {@link UiScreen} describes. Allocates nothing. Runtime thread only.
 */
final class PointerGesture
{
    /**
     * Tells whether a widget can be captured, or stay so.
     *
     * @param screen The screen.
     * @param widget The widget.
     * @return {@code true} if the screen is open and the widget is focusable and on the top page.
     */
    private static boolean isCapturable(UiScreen screen, Widget widget)
    {
        final Page page = screen.getPage();
        return !screen.isClosed() && page != null && widget.isFocusable() && widget.getPage() == page;
    }

    /**
     * Tells whether the pointer is over the frame of the top page.
     *
     * @param page The top page, {@code null} for none.
     * @param input The input of the step.
     * @return {@code true} if it is, inside the frame of the game.
     */
    private static boolean isOverFrame(Page page, UiInput input)
    {
        final boolean inside = page != null && input.isPointerInside();
        return inside && page.isInFrame(page.getScreen().getMirror().point(input.getPointerX()), input.getPointerY());
    }

    /**
     * Shows the focus and gives it to the focusable widget a hovering pointer entered, telling the listener when it
     * changes.
     *
     * @param screen The screen.
     * @param entered The widget entered.
     */
    private static void enter(UiScreen screen, Widget entered)
    {
        screen.setFocusShown(true);
        final Page page = entered.getPage();
        if (page.getFocus() != entered)
        {
            page.setFocus(entered);
            screen.focused(entered);
        }
    }

    /**
     * Tells whether the pointer of a step drags the captured widget: the primary button pressed or held with the
     * pointer inside the frame, or released, a finger lifted being outside the frame.
     *
     * @param input The input of the step.
     * @return {@code true} if the captured widget follows the pointer in this step.
     */
    private static boolean isDragging(UiInput input)
    {
        final boolean down = input.isPrimaryPressed() || input.isPrimaryHeld();
        return input.isPrimaryReleased() || down && input.isPointerInside();
    }

    /** The repeat of a held press, with the times of the screen. */
    private final DirectionRepeat repeat;
    /** The tooltip. */
    private final TooltipTracker tooltips = new TooltipTracker();
    /** The widget captured by a press, {@code null} for none. */
    private Widget captured;
    /** {@code true} while the pointer is over the captured widget: it is drawn pressed. */
    private boolean capturedOver;
    /** {@code true} while the gesture of a capture ended before its release goes on, until the release. */
    private boolean holding;
    /** The widget a hovering pointer was over at the previous update, {@code null} for none. */
    private Widget hovered;

    /**
     * Creates the pointer of a screen, over no widget.
     *
     * @param delay The delay before the first repeat of a held direction or press, in seconds.
     * @param interval The interval between two repeats, in seconds.
     */
    PointerGesture(double delay, double interval)
    {
        repeat = new DirectionRepeat(delay, interval);
    }

    /**
     * Returns the repeat of the held directions and presses, with the times of the screen.
     *
     * @return The repeat.
     */
    DirectionRepeat getRepeat()
    {
        return repeat;
    }

    /**
     * Returns the tooltip the pointer shows.
     *
     * @return The tooltip.
     */
    TooltipTracker getTooltips()
    {
        return tooltips;
    }

    /**
     * Returns the widget captured by a press.
     *
     * @return The widget, {@code null} for none.
     */
    Widget getCaptured()
    {
        return captured;
    }

    /**
     * Tells whether a widget is drawn pressed.
     *
     * @param widget The widget.
     * @return {@code true} for the captured widget while the pointer is over it.
     */
    boolean isPressed(Widget widget)
    {
        return capturedOver && widget == captured;
    }

    /**
     * Ends the capture and hides the tooltip, at the close of the screen.
     */
    void close()
    {
        tooltips.hide();
        captured = null;
        capturedOver = false;
    }

    /**
     * Handles the pointer of a step: the hover, the press, the tooltip, the release, then the end of the gesture.
     *
     * @param screen The screen.
     * @param input The input of the step.
     * @param seconds The duration of the step.
     * @return {@code true} if the pointer was over a visible widget of the top page or its frame at the start of the
     *         step, or a gesture was in progress at its start.
     */
    boolean update(UiScreen screen, UiInput input, double seconds)
    {
        final Page page = screen.getPage();
        final Widget over = findWidget(page, input);
        final boolean taken = over != null || isActive() || isOverFrame(page, input);
        final boolean hover = input.isPointerHover();
        hover(screen, over, hover);
        scroll(screen, over, input);
        if (!screen.isClosed() && input.isPrimaryPressed())
        {
            press(screen, over, hover, input);
        }
        drag(screen, input, seconds);
        followTooltip(screen, over, input, seconds);
        if (!screen.isClosed() && input.isPrimaryReleased())
        {
            release(screen, over, input);
        }
        if (!input.isPrimaryHeld())
        {
            captured = null;
            holding = false;
        }
        capturedOver = captured != null && captured == over;
        return taken;
    }

    /**
     * Ends the capture of a widget that is no longer focusable or no longer on the top page, without activation; its
     * gesture goes on until the release.
     *
     * @param screen The screen.
     */
    void validate(UiScreen screen)
    {
        if (captured != null && !isCapturable(screen, captured))
        {
            captured = null;
            capturedOver = false;
            holding = true;
        }
    }

    /**
     * Checks whether a gesture is in progress: a widget captured, or a capture ended before its release.
     *
     * @return {@code true} while the primary button of a press the screen took is held.
     */
    boolean isActive()
    {
        return captured != null || holding;
    }

    /**
     * Returns the widget under the pointer of a step.
     *
     * @param page The top page, {@code null} for none.
     * @param input The input of the step.
     * @return The visible widget of the page under it, {@code null} for none or a position not read.
     */
    private Widget findWidget(Page page, UiInput input)
    {
        Widget over = null;
        if (page != null && isPointerRead(input))
        {
            over = page.getWidgetAt(page.getScreen().getMirror().point(input.getPointerX()), input.getPointerY());
        }
        return over;
    }

    /**
     * Scrolls the widget under the pointer by the wheel, unless a widget is pressed.
     *
     * @param screen The screen.
     * @param over The widget under the pointer, {@code null} for none.
     * @param input The input of the step.
     */
    private void scroll(UiScreen screen, Widget over, UiInput input)
    {
        final int rows = input.getScroll();
        if (rows != 0 && over != null && captured == null && isCapturable(screen, over))
        {
            over.scroll(rows);
        }
    }

    /**
     * Tells whether the position of the pointer is read in a step: while it is inside the frame, and at the release of
     * a press, the one the screen holds or the one of the same step, since a finger lifted is outside the frame from
     * then, its position being the last one it touched. A mouse released off the frame is over no widget by its
     * position.
     *
     * @param input The input of the step.
     * @return {@code true} if a widget may be under the pointer.
     */
    private boolean isPointerRead(UiInput input)
    {
        final boolean lifted = input.isPrimaryReleased() && (captured != null || input.isPrimaryPressed());
        return lifted || input.isPointerInside();
    }

    /**
     * Follows the pointer for the tooltip, and ends the capture of a press whose long press shows its tooltip: its
     * release activates nothing, its gesture staying the screen's until then.
     *
     * @param screen The screen.
     * @param over The widget under the pointer at the start of the step, {@code null} for none.
     * @param input The input of the step.
     * @param seconds The duration of the step.
     */
    private void followTooltip(UiScreen screen, Widget over, UiInput input, double seconds)
    {
        if (!screen.isClosed() && tooltips.update(over, input, seconds) && captured != null)
        {
            captured = null;
            holding = true;
        }
    }

    /**
     * Gives the focus to the focusable widget a hovering pointer enters, unless a widget is captured or a field edited,
     * and tells the listener when the focus changes.
     *
     * @param screen The screen.
     * @param over The widget under the pointer, {@code null} for none.
     * @param hover {@code true} if the pointer hovers.
     */
    private void hover(UiScreen screen, Widget over, boolean hover)
    {
        Widget entered = null;
        if (hover)
        {
            entered = over;
        }
        if (entered != hovered)
        {
            hovered = entered;
            final boolean free = captured == null && screen.getEditedField() == null;
            if (free && entered != null && entered.isFocusable())
            {
                enter(screen, entered);
            }
        }
    }

    /**
     * Handles a press: hides the focus without hover, ends the editing of another widget, then captures a focusable
     * widget of the top page under the pointer and gives it the focus.
     *
     * @param screen The screen.
     * @param over The widget under the pointer at the start of the step, {@code null} for none.
     * @param hover {@code true} if the pointer hovers.
     * @param input The input of the step.
     */
    private void press(UiScreen screen, Widget over, boolean hover, UiInput input)
    {
        captured = null;
        holding = false;
        if (!hover)
        {
            screen.setFocusShown(false);
        }
        screen.leave(over);
        if (over != null && isCapturable(screen, over))
        {
            captured = over;
            over.getPage().setFocus(over);
            over.pressAt(screen.getMirror().point(input.getPointerX()), input.getPointerY());
        }
    }

    /**
     * Sets the value of the captured widget at the pointer while the primary button is pressed, held or released in
     * this step and the pointer read, makes the moves of its held press, and tells the listener of each
     * change.
     *
     * @param screen The screen.
     * @param input The input of the step.
     * @param seconds The duration of the step.
     */
    private void drag(UiScreen screen, UiInput input, double seconds)
    {
        final Widget target = captured;
        if (!screen.isClosed() && target != null && isDragging(input))
        {
            final double px = screen.getMirror().point(input.getPointerX());
            final double py = input.getPointerY();
            if (target.drag(px, py, screen.getTheme()))
            {
                screen.changed(target);
            }
            final int moves = countHold(input, seconds);
            for (int i = 0; i < moves && !screen.isClosed() && target.hold(px, py); i++)
            {
                screen.changed(target);
            }
        }
    }

    /**
     * Counts the moves of the held press of the captured widget in a step: one at the press, then one at the repeat
     * delay and at each repeat interval after it, none in the step of the release.
     *
     * @param input The input of the step.
     * @param seconds The duration of the step.
     * @return The number of moves.
     */
    private int countHold(UiInput input, double seconds)
    {
        final int moves;
        if (input.isPrimaryPressed())
        {
            repeat.startPress();
            moves = 1;
        }
        else if (input.isPrimaryReleased())
        {
            moves = 0;
        }
        else
        {
            moves = repeat.updatePress(seconds);
        }
        return moves;
    }

    /**
     * Handles a release: ends the gesture and releases the captured widget when the pointer is over it, which
     * activates it.
     *
     * @param screen The screen.
     * @param over The widget under the pointer at the start of the step, {@code null} for none.
     * @param input The input of the step.
     */
    private void release(UiScreen screen, Widget over, UiInput input)
    {
        final Widget target = captured;
        captured = null;
        holding = false;
        if (target != null && target == over)
        {
            target.releaseAt(screen, screen.getMirror().point(input.getPointerX()), input.getPointerY());
        }
    }
}
