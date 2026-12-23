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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Match;

/**
 * What the pointer is over and what the selection may do there, as the constants the {@link Pointer} chooses its shape
 * from (real-time-strategy.md, "Display").
 */
final class Hover
{
    /**
     * Returns what is under the pointer.
     *
     * @param match The match.
     * @param selection The selection of the player, which knows the object under the pointer.
     * @param lens The world as the frame shows it.
     * @param x The horizontal position of the pointer, in pixels of the frame.
     * @param y The vertical position of the pointer, in pixels of the frame, Y down.
     * @return One of the hover constants of {@link Pointer}.
     */
    static int getTarget(Match match, Selection selection, Lens lens, double x, double y)
    {
        final long id = selection.getHovered();
        final Board board = match.getBoard();
        final int target;
        if (id == Board.NONE)
        {
            final boolean tree = match.getRealm()
                                      .getWoods()
                                      .isTree((int) Math.floor(lens.toWorldX(x)), (int) Math.floor(lens.toWorldY(y)));
            target = tree ? Pointer.HOVER_TREE : Pointer.HOVER_NONE;
        }
        else if (Commands.isOwnSite(match, id))
        {
            target = Pointer.HOVER_SITE;
        }
        else if (board.isUnit(id) || board.isBuilding(id))
        {
            target = board.getSideOf(id) == match.getPlayer() ? Pointer.HOVER_OWN : Pointer.HOVER_OTHER;
        }
        else
        {
            target = Pointer.HOVER_MINE;
        }
        return target;
    }

    /**
     * Returns what the selection commands.
     *
     * @param board The objects.
     * @param selection The selection of the player.
     * @return {@link Pointer#IDLE}, {@link Pointer#COMMANDING} or {@link Pointer#WORKING}.
     */
    static int getCommand(Board board, Selection selection)
    {
        final int command;
        if (selection.hasWorker(board))
        {
            command = Pointer.WORKING;
        }
        else
        {
            command = selection.isCommanding() ? Pointer.COMMANDING : Pointer.IDLE;
        }
        return command;
    }

    /**
     * Private constructor.
     */
    private Hover()
    {
        throw new UnsupportedOperationException();
    }
}
