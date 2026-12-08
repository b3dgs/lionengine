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

/**
 * Kind of a stage of a {@link CommandBuffer}, read through {@link RenderStage#getKind()} (ADR-0209).
 *
 * @since 11.0.0
 */
public enum StageKind
{
    /**
     * An effect, added by {@link CommandBuffer#effect(int, OutputFilter)}: a custom post filter run on the logical
     * frame drawn so far, its output replacing the frame inside the viewport of the stage (REQ-FILTER-009).
     */
    EFFECT,
    /**
     * A lighting, added by {@link CommandBuffer#lighting(int, int)} with its lights: the frame inside the viewport of
     * the stage multiplied by a light map of an ambient color and point lights (REQ-SPRITE-016).
     */
    LIGHTING,
    /**
     * A line scroll, added by {@link CommandBuffer#lineScroll(int, LineTable)}: each line of the frame inside the
     * viewport of the stage replaced by a line of the frame drawn so far, walked by its row of a line table
     * (ADR-0256, REQ-RASTER-002).
     */
    LINE_SCROLL
}
