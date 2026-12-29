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
package com.b3dgs.lionengine.showcase;

import java.util.List;

import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Finds what a frame recorded by a test draws with a shader of the showcase.
 */
public final class DrawnShaders
{
    /**
     * Returns the commands drawn with a shader.
     *
     * @param frame The commands of the frame.
     * @param shader The shader.
     * @return The commands, in the order of the frame.
     */
    public static List<RecordedCommand> of(List<RecordedCommand> frame, GameShader shader)
    {
        return frame.stream()
                    .filter(command -> command.getMaterial() != null && command.getMaterial().shader() == shader)
                    .toList();
    }

    /**
     * Returns how much of its effect a command drawn with a shader of the showcase shows.
     *
     * @param command The command.
     * @return The amount, from {@code 0} to {@code 1}.
     */
    public static float amount(RecordedCommand command)
    {
        return command.getMaterial().values().getLast();
    }

    /**
     * Private constructor.
     */
    private DrawnShaders()
    {
        throw new UnsupportedOperationException();
    }
}
