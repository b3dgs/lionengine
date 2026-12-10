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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

/**
 * What a cell of the {@link Board} holds: nothing yet, or the mark of one of the two players.
 *
 * <p>
 * {@link #NONE} also stands for "nobody", the winner of a round that is not won, so that no method of the board ever
 * returns {@code null}.
 * </p>
 *
 * @since 11.0.0
 */
public enum Mark
{
    // #region mark
    /** No mark: a free cell, or no winner. */
    NONE,
    /** The mark of the first player, who opens each round. */
    X,
    /** The mark of the second player. */
    O;

    /**
     * Returns the mark of the other player, to pass the turn.
     *
     * @return {@link #O} for {@link #X}, {@link #X} for {@link #O}, {@link #NONE} for {@link #NONE}.
     */
    public Mark other()
    {
        return switch (this)
        {
            case X -> O;
            case O -> X;
            default -> NONE;
        };
    }
    // #endregion mark
}
