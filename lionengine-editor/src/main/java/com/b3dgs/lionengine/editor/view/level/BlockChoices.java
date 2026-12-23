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
package com.b3dgs.lionengine.editor.view.level;

import java.util.List;

import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The blocks a front end offers to the block tool ({@link BlockTools}): its palette, with the button that cuts a block
 * and the refusal of the last cut (ADR-0480). Thread: the one of the view.
 *
 * @since 11.0.0
 */
public interface BlockChoices
{
    /**
     * Shows the blocks of a tileset, the selected one kept if it is still there.
     *
     * @param keys The key of the blocks file of each block (never {@code null}).
     * @param blocks The blocks, one per key (never {@code null}).
     * @param tileset The tileset that draws them, {@code null} if no tile layer is shown.
     */
    void show(List<String> keys, List<TileBlock> blocks, Tileset tileset);

    /**
     * Returns the selected block.
     *
     * @return The block, {@code null} if none.
     */
    TileBlock getSelected();

    /**
     * Allows or forbids the cut of a block ({@link BlockTools#cut()}).
     *
     * @param enabled {@code true} while a rectangle of cells is selected.
     */
    void setCutEnabled(boolean enabled);

    /**
     * Shows why the last cut was refused.
     *
     * @param text The refusal, empty for none (never {@code null}).
     */
    void setRefusal(String text);
}
