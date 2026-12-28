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
 * Rules of the {@code HQ2X} and {@code HQ3X} scalers, given to a render backend by
 * {@link RenderBackend#registerHqx(HqxRules)} (ADR-0567, REQ-FILTER-001, REQ-FILTER-004).
 *
 * <p>
 * The engine holds the algorithm ({@link Hqx} and its shader) but not the rules: they are ported from hqx, under its
 * own license, and come with the optional module {@code render-hqx}. The same arguments always give the same rule. Any
 * thread.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface HqxRules
{
    /**
     * Returns a rule.
     *
     * @param scale The scale, {@value Hqx#MIN_SCALE} or {@value Hqx#MAX_SCALE}.
     * @param pattern The pattern, from {@code 0} to {@value Hqx#PATTERNS} excluded.
     * @param edges The edge state, from {@code 0} to {@value Hqx#EDGE_STATES} excluded.
     * @param pixel The target pixel of the block, {@code row * scale + column}, from the top-left.
     * @return The rule, three slots packed as {@link Hqx} states.
     * @throws IllegalArgumentException If an argument is out of its range.
     */
    int getRule(int scale, int pattern, int edges, int pixel);
}
