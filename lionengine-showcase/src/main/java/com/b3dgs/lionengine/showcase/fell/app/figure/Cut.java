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

import java.util.List;

import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * What the last blow of a round cuts, by its zone: the slots that leave the body as one piece, the bone they leave at,
 * the wound of each side, and the animation of the fall.
 */
enum Cut
{
    /** The top attack: the head. */
    HEAD(Bones.HEAD, Bones.NECK, "wound-neck", "neck-body", 1, "fall-head", List.of(Bones.HEAD)),
    /** The front attack: the weapon arm at the elbow, with the weapon. */
    ARM(Bones.FOREARM, Bones.ELBOW, "wound-elbow", "elbow-body", 3, "fall-arm",
        List.of(Dress.WEAPON, Bones.FOREARM, "fist-near")),
    /** The down attack: the front leg at the knee. */
    LEG(Bones.SHIN, Bones.KNEE, "wound-knee", "knee-body", 5, "fall-leg", List.of(Bones.FOOT, Bones.SHIN));

    /** Bone of the joint that is cut. */
    private final String joint;
    /** Bone of the wound, on the body. */
    private final String stump;
    /** Slot of the wound of the body. */
    private final String wound;
    /** What it shows. */
    private final String flesh;
    /** Cell of the wound of the piece in the sheet of the wounds. */
    private final int cap;
    /** Animation of the fall. */
    private final String fall;
    /** Slots that leave. */
    private final List<String> slots;

    /**
     * Creates a cut.
     *
     * @param joint The bone of the joint that is cut.
     * @param stump The bone of the wound, on the body.
     * @param wound The slot of the wound of the body.
     * @param flesh What it shows.
     * @param cap The cell of the wound of the piece in the sheet of the wounds.
     * @param fall The animation of the fall.
     * @param slots The slots that leave.
     */
    Cut(String joint, String stump, String wound, String flesh, int cap, String fall, List<String> slots)
    {
        this.joint = joint;
        this.stump = stump;
        this.wound = wound;
        this.flesh = flesh;
        this.cap = cap;
        this.fall = fall;
        this.slots = slots;
    }

    /**
     * Returns what a blow cuts.
     *
     * @param zone The zone of the blow.
     * @return The cut.
     */
    static Cut of(Zone zone)
    {
        return switch (zone)
        {
            case HIGH -> HEAD;
            case LOW -> LEG;
            default -> ARM;
        };
    }

    /**
     * Opens the wound of a body and hides what leaves it.
     *
     * @param skeleton The body.
     */
    void open(Skeleton skeleton)
    {
        skeleton.setAttachment(wound, flesh);
        for (int i = 0; i < slots.size(); i++)
        {
            skeleton.setSlotVisible(slots.get(i), false);
        }
    }

    /**
     * Closes the wound of a body and shows again what left it.
     *
     * @param skeleton The body.
     */
    void heal(Skeleton skeleton)
    {
        skeleton.setAttachment(wound, null);
        for (int i = 0; i < slots.size(); i++)
        {
            skeleton.setSlotVisible(slots.get(i), true);
        }
    }

    /**
     * Returns the bone of the joint that is cut.
     *
     * @return The name of the bone.
     */
    String getJoint()
    {
        return joint;
    }

    /**
     * Returns the bone the blood comes from, on the body.
     *
     * @return The name of the bone.
     */
    String getStump()
    {
        return stump;
    }

    /**
     * Returns the wound of the piece.
     *
     * @return The cell in the sheet of the wounds.
     */
    int getCap()
    {
        return cap;
    }

    /**
     * Returns the animation of the fall.
     *
     * @return The name of the animation.
     */
    String getFall()
    {
        return fall;
    }

    /**
     * Returns the slots that leave.
     *
     * @return The names, from the back to the front.
     */
    List<String> getSlots()
    {
        return slots;
    }
}
