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
package com.b3dgs.lionengine.render;

import com.b3dgs.lionengine.Checks;

/**
 * Check, shared by the backends, of the commands drawn into a texture (ADR-0583, REQ-SPRITE-022):
 * {@link RenderBackend#draw(int, CommandBuffer)} and {@link RenderBackend#drawOver(int, CommandBuffer)} draw entries,
 * and refuse what belongs to a frame that is presented.
 *
 * @since 11.0.0
 */
public final class TargetCommands
{
    /** Refusal of a store or a backend that draws into no texture. */
    static final String ERROR_UNSUPPORTED = "No texture to draw into: ";

    /** Holder of the reads. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates the check.
     */
    public TargetCommands()
    {
        super();
    }

    /**
     * Checks the commands drawn into a texture. Allocates nothing.
     *
     * @param commands The commands.
     * @param width The width of the texture in pixels.
     * @param height The height of the texture in pixels.
     * @throws IllegalArgumentException If {@code commands} is {@code null}, its logical size is not the one of the
     *             texture, or it holds a stage, a guard band, a raster or a line table.
     */
    public void check(CommandBuffer commands, int width, int height)
    {
        Checks.notNull(commands, "Commands");
        if (commands.getLogicalWidth() != width || commands.getLogicalHeight() != height)
        {
            throw new IllegalArgumentException("Commands of a frame of " + commands.getLogicalWidth()
                                               + 'x'
                                               + commands.getLogicalHeight()
                                               + " for a texture of "
                                               + width
                                               + 'x'
                                               + height);
        }
        if (commands.getStageCount() > 0 || commands.getGuard() > 0)
        {
            throw new IllegalArgumentException("A texture is drawn without stage nor guard band");
        }
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, command);
            if (command.getLineTable() != null || command.raster != CommandBuffer.NO_RASTER)
            {
                throw new IllegalArgumentException("A texture is drawn without raster nor line table: entry " + entry);
            }
        }
    }
}
