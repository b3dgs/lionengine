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
 * The effect of a direction on the top page of a screen: the focus moves, or the value or the selection of the focused
 * widget changes (REQ-UI-002).
 */
final class DirectionMoves
{
    /**
     * Private constructor.
     */
    private DirectionMoves()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Moves the focus of the top page in a direction, or changes the value of its focused widget across the axis, as
     * many times as the repeat says, telling the listener of each move or change; stops at the first that changes
     * nothing.
     *
     * @param screen The screen.
     * @param direction The active direction.
     * @param moves The number of moves.
     * @param pressed {@code true} if the direction was pressed in this step: its first move is the move of the press.
     */
    static void apply(UiScreen screen, Direction direction, int moves, boolean pressed)
    {
        boolean moving = true;
        for (int i = 0; i < moves && moving && !screen.isClosed(); i++)
        {
            final Page page = screen.getPage();
            moving = page != null && move(screen, page, direction, pressed && i == 0);
        }
    }

    /**
     * Moves the focus of a page in a direction, or changes the value of its focused widget when the direction is across
     * the axis and the widget has no link for it, and tells the listener.
     *
     * @param screen The screen.
     * @param page The top page.
     * @param direction The direction.
     * @param pressed {@code true} for the move of the press of the direction.
     * @return {@code true} if the focus or the value changed.
     */
    private static boolean move(UiScreen screen, Page page, Direction direction, boolean pressed)
    {
        final Widget focus = page.getFocus();
        final boolean changed;
        if (focus != null && focus.selects(direction))
        {
            changed = select(screen, page, focus, direction, pressed);
        }
        else if (focus != null && focus.getLink(direction) == null && page.isAcross(direction))
        {
            changed = shift(screen, focus, direction, pressed);
        }
        else
        {
            changed = moveFocus(screen, page, direction);
        }
        return changed;
    }

    /**
     * Moves the selection of a list by a direction, and leaves the list by the rule of the page on the press of the
     * direction at an end.
     *
     * @param screen The screen.
     * @param page The top page.
     * @param focus The focused list.
     * @param direction The direction.
     * @param pressed {@code true} for the move of the press of the direction.
     * @return {@code true} if the selection or the focus changed.
     */
    private static boolean select(UiScreen screen, Page page, Widget focus, Direction direction, boolean pressed)
    {
        boolean changed = shift(screen, focus, direction, pressed);
        if (!changed && pressed)
        {
            changed = moveFocus(screen, page, direction);
        }
        return changed;
    }

    /**
     * Changes the value of the focused widget by a direction, and tells the listener of a change.
     *
     * @param screen The screen.
     * @param focus The focused widget.
     * @param direction The direction.
     * @param pressed {@code true} for the move of the press of the direction.
     * @return {@code true} if the value changed.
     */
    private static boolean shift(UiScreen screen, Widget focus, Direction direction, boolean pressed)
    {
        final boolean changed = focus.shift(direction, pressed);
        if (changed)
        {
            screen.changed(focus);
        }
        return changed;
    }

    /**
     * Moves the focus of a page by a direction, and tells the listener of a move.
     *
     * @param screen The screen.
     * @param page The top page.
     * @param direction The direction.
     * @return {@code true} if the focus moved.
     */
    private static boolean moveFocus(UiScreen screen, Page page, Direction direction)
    {
        final boolean moved = page.move(direction);
        if (moved)
        {
            screen.focused(page.getFocus());
        }
        return moved;
    }
}
