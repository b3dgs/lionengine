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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.graphics.skeleton.Skeleton;

/**
 * The side of its chest a soldier shows, and what follows from it: the picture of the chest, and the place of the arm
 * of the far side with its shield, behind the chest or before it.
 *
 * <p>
 * The shoulders turn about the spine: when the weapon is drawn back, the weapon shoulder goes behind and the chest
 * opens to the viewer, so that the far arm passes before it; seen from the side or closed, the chest hides the far arm.
 * The animations move the joints of the shoulders and say the turn by the bone {@link Bones#TURN}; the drawing
 * order of a skeleton does not change with an animation, so the slots of the far arm are there twice, and the torso
 * once for each side: this class shows the ones of the turn.
 * </p>
 */
enum Turn
{
    /** The chest open to the viewer, the weapon shoulder behind. */
    OPEN("torso-open", true),
    /** The body from its side. */
    SIDE("torso-side", false),
    /** The back to the viewer, the weapon shoulder before. */
    CLOSED("torso-closed", false);

    /** Place of the bone of the turn for a turn of 1, in pixels. */
    static final double SCALE = 10.0;

    /** Turns, once: a step allocates nothing. */
    private static final Turn[] TURNS = values();
    /** Turn under which the chest is open. */
    private static final double OPENED = -0.6;
    /** Turn over which it is closed. */
    private static final double SHUT = 0.3;
    /** Slots of the far arm, from the shoulder to what it holds. */
    private static final String[] BEHIND =
    {
        Dress.FAR_ARM + Dress.BEHIND, Dress.FAR_FOREARM + Dress.BEHIND, Dress.SHIELD + Dress.BEHIND
    };
    /** The same slots before the chest. */
    private static final String[] BEFORE =
    {
        Dress.FAR_ARM + Dress.BEFORE, Dress.FAR_FOREARM + Dress.BEFORE, Dress.SHIELD + Dress.BEFORE
    };

    /**
     * Returns the side that a soldier shows.
     *
     * @param skeleton The soldier, posed; its place and its scale are those of the art.
     * @return The side.
     */
    static Turn of(Skeleton skeleton)
    {
        final double place = skeleton.getBoneX(Bones.TURN);
        final double turn = (skeleton.isMirrored() ? -place : place) / SCALE;
        final Turn side;
        if (turn < OPENED)
        {
            side = OPEN;
        }
        else
        {
            side = turn > SHUT ? CLOSED : SIDE;
        }
        return side;
    }

    /** Slot of the torso. */
    private final String torso;
    /** {@code true} for the far arm before the chest. */
    private final boolean before;

    /**
     * Creates a side.
     *
     * @param torso The slot of the torso.
     * @param before {@code true} for the far arm before the chest.
     */
    Turn(String torso, boolean before)
    {
        this.torso = torso;
        this.before = before;
    }

    /**
     * Shows this side of a soldier.
     *
     * @param skeleton The soldier.
     */
    void show(Skeleton skeleton)
    {
        for (final Turn turn : TURNS)
        {
            skeleton.setSlotVisible(turn.torso, turn == this);
        }
        for (int i = 0; i < BEHIND.length; i++)
        {
            skeleton.setSlotVisible(BEHIND[i], !before);
            skeleton.setSlotVisible(BEFORE[i], before);
        }
    }

    /**
     * Returns the slot of the torso.
     *
     * @return The name of the slot.
     */
    String getTorso()
    {
        return torso;
    }

    /**
     * Tells whether the far arm is before the chest.
     *
     * @return {@code false} if the chest hides it.
     */
    boolean isBefore()
    {
        return before;
    }
}
