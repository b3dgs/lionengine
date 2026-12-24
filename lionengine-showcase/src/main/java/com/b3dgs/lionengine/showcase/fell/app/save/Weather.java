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
package com.b3dgs.lionengine.showcase.fell.app.save;

/**
 * The weather a match is fought in, which changes no rule.
 *
 * @since 11.0.0
 */
public enum Weather
{
    /** Drawn for each match, and changing while it is played. */
    RANDOM,
    /** A clear sky, for the whole match. */
    CLEAR,
    /** Rain, for the whole match. */
    RAIN,
    /** A storm, for the whole match. */
    STORM,
    /** Snow that falls, for the whole match. */
    SNOW,
    /** Fog, for the whole match. */
    FOG,
    /** A dry gale full of dust, for the whole match. */
    DUST
}
