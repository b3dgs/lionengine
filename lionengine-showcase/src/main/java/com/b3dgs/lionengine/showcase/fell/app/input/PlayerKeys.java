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
package com.b3dgs.lionengine.showcase.fell.app.input;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The keys of the two players on one keyboard: {@value #COUNT} key slots each, the crimson player first, in one
 * {@link KeySlots} so that two players never share a key (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * By default the crimson player walks and aims with {@code A}, {@code D}, {@code W} and {@code S}, and attacks, blocks
 * and hops with {@code F}, {@code G} and {@code H}; the azure player has the arrows, and {@code J}, {@code K} and
 * {@code L}. The hands of two people fit side by side, and none of these keys is a modifier, which the desktop would
 * take for itself.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerKeys
{
    /** Key that walks to the left. */
    public static final int WALK_LEFT = 0;
    /** Key that walks to the right. */
    public static final int WALK_RIGHT = WALK_LEFT + 1;
    /** Key held to aim high. */
    public static final int AIM_HIGH = WALK_RIGHT + 1;
    /** Key held to aim low. */
    public static final int AIM_LOW = AIM_HIGH + 1;
    /** Key that attacks. */
    public static final int ATTACK = AIM_LOW + 1;
    /** Key held to block. */
    public static final int BLOCK = ATTACK + 1;
    /** Key that hops. */
    public static final int JUMP = BLOCK + 1;
    /** Number of keys of a player. */
    public static final int COUNT = JUMP + 1;

    /**
     * Creates the keys of the two players, with their defaults.
     *
     * @return The keys, {@code 2 *} {@value #COUNT} slots.
     */
    public static KeySlots create()
    {
        return new KeySlots(Key.A,
                            Key.D,
                            Key.W,
                            Key.S,
                            Key.F,
                            Key.G,
                            Key.H,
                            Key.LEFT,
                            Key.RIGHT,
                            Key.UP,
                            Key.DOWN,
                            Key.J,
                            Key.K,
                            Key.L);
    }

    /**
     * Returns the slot of a key of a player.
     *
     * @param side The side of the player.
     * @param key The key, such as {@link #ATTACK}.
     * @return The slot in the keys of the two players.
     */
    public static int getSlot(Side side, int key)
    {
        return side.ordinal() * COUNT + key;
    }

    /**
     * Private constructor.
     */
    private PlayerKeys()
    {
        throw new UnsupportedOperationException();
    }
}
