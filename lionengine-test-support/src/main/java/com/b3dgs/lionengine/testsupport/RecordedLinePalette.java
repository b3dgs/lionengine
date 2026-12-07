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
package com.b3dgs.lionengine.testsupport;

/**
 * Description of a line palette created in the {@link RecordingBackend} (ADR-0245, REQ-RASTER-001); its colors are
 * read with {@link RecordingBackend#getLineColors(int)}.
 *
 * <p>
 * Immutable: a copy of the state when it was asked.
 * </p>
 *
 * @param colors The number of colors per line.
 * @param lines The number of lines.
 * @param updates The number of {@link com.b3dgs.lionengine.render.TextureStore#update(int)} calls since its creation.
 * @since 11.0.0
 */
public record RecordedLinePalette(int colors, int lines, int updates)
{
    // Value type of the recording backend.
}
