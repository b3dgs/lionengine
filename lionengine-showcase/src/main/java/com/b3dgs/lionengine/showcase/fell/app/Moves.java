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
package com.b3dgs.lionengine.showcase.fell.app;

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.fell.Combo;

/**
 * What teaches the special attacks and the counterattack, in the language of the player: the zones of each combination,
 * for the page of the menu, and a line for each, for the pause of a match (ADR-0516).
 *
 * <p>
 * The texts are written when they are first read and after a change of language: reading them allocates nothing.
 * </p>
 */
final class Moves
{
    /** The combinations. */
    private static final Combo[] COMBOS = Combo.values();

    /** The texts of the game. */
    private final GameStrings strings;
    /** The zones of each combination. */
    private final String[] sequences = new String[COMBOS.length];
    /** The line of each combination, then that of the counterattack. */
    private final String[] lines = new String[COMBOS.length + 1];
    /** Revision of the texts written. */
    private int revision = -1;

    /**
     * Creates the texts.
     *
     * @param strings The texts of the game.
     */
    Moves(GameStrings strings)
    {
        super();

        this.strings = strings;
    }

    /**
     * Writes the texts, if the language changed.
     */
    private void refresh()
    {
        if (revision != strings.getRevision())
        {
            revision = strings.getRevision();
            for (final Combo combo : COMBOS)
            {
                final CharSequence[] zones = new CharSequence[Combo.LENGTH];
                for (int i = 0; i < zones.length; i++)
                {
                    zones[i] = strings.getChoice(combo.getZone(i));
                }
                final String sequence = strings.append(new StringBuilder(), "move.sequence", zones).toString();
                sequences[combo.ordinal()] = sequence;
                lines[combo.ordinal()] = createLine(strings.getChoice(combo), sequence);
            }
            lines[COMBOS.length] = createLine(strings.get("option.counter"), strings.get("move.after"));
        }
    }

    /**
     * Creates a line.
     *
     * @param name The name of the move.
     * @param how How it is done.
     * @return The line.
     */
    private String createLine(String name, String how)
    {
        return strings.append(new StringBuilder(), "move.line", name, how).toString();
    }

    /**
     * Returns the zones of a combination, in their order.
     *
     * @param combo The combination.
     * @return The zones, such as {@code HIGH - FRONT - LOW}.
     */
    String getSequence(Combo combo)
    {
        refresh();
        return sequences[combo.ordinal()];
    }

    /**
     * Returns the number of lines.
     *
     * @return One for each combination, and one for the counterattack.
     */
    int getLineCount()
    {
        return lines.length;
    }

    /**
     * Returns a line.
     *
     * @param index The rank of the line.
     * @return The name of the move and how it is done.
     */
    String getLine(int index)
    {
        refresh();
        return lines[index];
    }
}
