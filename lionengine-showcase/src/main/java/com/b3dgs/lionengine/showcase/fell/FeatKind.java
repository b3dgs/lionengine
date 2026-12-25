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
package com.b3dgs.lionengine.showcase.fell;

/**
 * What a soldier did beyond a plain attack or a plain guard, for the slow motion, the flash and the sounds that belong
 * to it. The blow itself is told by the {@link DuelEvent}s of the same step, as any other.
 *
 * @since 11.0.0
 */
public enum FeatKind
{
    /** Two blows of a {@link Combo} landed: its third zone, struck in time, is a special attack. */
    COMBO_READY,
    /** The windup of a special attack starts. */
    SPECIAL_START,
    /** A special attack meets the opponent or its guard; it is not told when it is parried, clashes or misses. */
    SPECIAL_LANDED,
    /**
     * A special attack is over, its weapon brought back, or the attack stopped by a hit, a parry or a clash: the
     * strength is {@code 1} if it had landed, {@code 0} otherwise. Each {@link #SPECIAL_START} has one, told in the
     * step after the one that stopped the attack.
     */
    SPECIAL_END,
    /** The windup of a counterattack starts. */
    COUNTER_START,
    /** A counterattack meets the opponent or its guard, and gives its endurance back. */
    COUNTER_LANDED
}
