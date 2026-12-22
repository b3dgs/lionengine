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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * The definition of a water read from its file by {@link WaterLoader}: a rest line, the height of a band, a tide, a
 * ripple, a tint and a surface line (REQ-EDIT-002, REQ-DEF-002, ADR-0357).
 *
 * <p>
 * Every value holds the range of its parameter in the file. A {@link Water} is built from it, and takes a new
 * definition while it runs ({@link Water#setDefinition(WaterDefinition)}). The values are read by the water; the rest
 * line is public, for a game that derives from it what its rules or its drawings need, such as the height of a splash.
 * </p>
 *
 * <p>
 * Immutable: any thread may read it, and one definition may build several waters.
 * </p>
 *
 * @since 11.0.0
 */
public final class WaterDefinition
{
    /** Rest line of the surface, in level lines from the top of the level. */
    final int line;
    /** Lines of each band of the water. */
    final int band;
    /** Largest move of the surface by the tide, in lines. */
    final int tideLines;
    /** Seconds of one tide. */
    final double tideSeconds;
    /** Largest shift of a line, in pixels. */
    final double amplitude;
    /** Lines of one wave of the ripple. */
    final double length;
    /** Lines per second the wave travels. */
    final double speed;
    /** Lines that share a shift. */
    final int strip;
    /** Color of the tint, {@code 0xFFRRGGBB}. */
    final int tintColor;
    /** Opacity of the tint, in {@code [0, 1]}. */
    final float tintOpacity;
    /** Color of the surface line, {@code 0xFFRRGGBB}. */
    final int surfaceColor;
    /** Opacity of the surface line, in {@code [0, 1]}. */
    final float surfaceOpacity;
    /** Render layer of the tint, of the surface line and of the line scroll. */
    final int layer;

    /**
     * Reads a definition through the parameters of {@link WaterSchema}, each member absent taking its default. The
     * caller checks then that every member was read ({@link Configuration#checkAllRead()}).
     *
     * @param file The configuration of the root object of the document (never {@code null}).
     * @throws DefinitionException If the format or the version is not the expected one, or a member is of the wrong
     *             kind or refused by its parameter.
     */
    WaterDefinition(Configuration file)
    {
        WaterSchema.KIND.read(file);
        WaterSchema.FILE_VERSION.readInt(file);
        line = WaterSchema.LINE.readInt(file);
        band = WaterSchema.BAND.readInt(file);
        final Configuration tide = WaterSchema.TIDE.read(file);
        tideLines = DefinitionValues.readInt(tide, WaterSchema.TIDE_LINES);
        tideSeconds = DefinitionValues.readDouble(tide, WaterSchema.TIDE_SECONDS);
        final Configuration ripple = WaterSchema.RIPPLE.read(file);
        amplitude = DefinitionValues.readDouble(ripple, WaterSchema.AMPLITUDE);
        length = DefinitionValues.readDouble(ripple, WaterSchema.LENGTH);
        speed = DefinitionValues.readDouble(ripple, WaterSchema.SPEED);
        strip = DefinitionValues.readInt(ripple, WaterSchema.STRIP);
        final Configuration tint = WaterSchema.TINT.read(file);
        tintColor = DefinitionValues.readInt(tint, WaterSchema.TINT_COLOR);
        tintOpacity = (float) DefinitionValues.readDouble(tint, WaterSchema.TINT_OPACITY);
        final Configuration surface = WaterSchema.SURFACE.read(file);
        surfaceColor = DefinitionValues.readInt(surface, WaterSchema.SURFACE_COLOR);
        surfaceOpacity = (float) DefinitionValues.readDouble(surface, WaterSchema.SURFACE_OPACITY);
        layer = WaterSchema.LAYER.readInt(file);
    }

    /**
     * Returns the rest line: the level line of the surface when the tide is at rest.
     *
     * @return The line, in level lines (pixels) from the top of the level, Y down, at least {@code 0}.
     */
    public int getLine()
    {
        return line;
    }
}
