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
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Weapon;

/**
 * Dresses a soldier: the piece of each slot of its skeleton, from its loadout.
 */
final class Dress
{
    /** Slot of the head, with its helmet. */
    static final String HEAD = Bones.HEAD;
    /** Start of the names of the slots of the shield: {@link #BEHIND} the chest or {@link #BEFORE} it. */
    static final String SHIELD = "shield";
    /** Start of the names of the slots of the upper arm of the far side. */
    static final String FAR_ARM = "upper-arm-far";
    /** Start of the names of the slots of the forearm of the far side. */
    static final String FAR_FOREARM = "forearm-far";
    /** End of the names of the slots behind the chest. */
    static final String BEHIND = "-behind";
    /** End of the names of the slots before the chest. */
    static final String BEFORE = "-before";
    /** Slot of the weapon. */
    static final String WEAPON = "weapon";
    /** Slot of the fist of the shield arm, hidden behind a shield. */
    static final String FIST = "fist-far";
    /** What the slot of the shield shows until it is worn. */
    static final String WHOLE = "held";
    /** What it shows then. */
    static final String BATTERED = "held-battered";

    /** What the slots of the armor show, by grade. */
    private static final String[] GRADES =
    {
        "none", "leather", "plate"
    };
    /** What the slot of the weapon shows, by weapon. */
    private static final String[] WEAPONS =
    {
        "sword", "axe", "greatsword", "greataxe"
    };
    /** Slots of the cuirass. */
    private static final String[] CUIRASS =
    {
        "torso-open", "torso-side", "torso-closed", Bones.HIPS, "panel-front", "panel-back", "upper-arm-near",
        FAR_ARM + BEHIND, FAR_ARM + BEFORE
    };
    /** Slots of the greaves. */
    private static final String[] GREAVES =
    {
        "thigh-near", "shin-near", "foot-near", "thigh-far", Bones.SHIN, Bones.FOOT
    };
    /** Slots of the gauntlets. */
    private static final String[] GAUNTLETS =
    {
        Bones.FOREARM, "fist-near", FAR_FOREARM + BEHIND, FAR_FOREARM + BEFORE, FIST
    };

    /**
     * Returns the name of a grade.
     *
     * @param grade The grade.
     * @return What a slot shows for it.
     */
    private static String getName(ArmorGrade grade)
    {
        return GRADES[grade.ordinal()];
    }

    /**
     * Returns the name of a weapon.
     *
     * @param weapon The weapon.
     * @return What the slot of the weapon shows for it.
     */
    static String getName(Weapon weapon)
    {
        return WEAPONS[weapon.ordinal()];
    }

    /**
     * Dresses a whole soldier: nothing is cut, its shield is new.
     *
     * @param skeleton The soldier.
     * @param loadout What it carries.
     */
    static void dress(Skeleton skeleton, Loadout loadout)
    {
        for (final Cut cut : Cut.values())
        {
            cut.heal(skeleton);
        }
        skeleton.setAttachment(HEAD, getName(loadout.helmet()));
        skeleton.setAttachment(WEAPON, getName(loadout.weapon()));
        put(skeleton, CUIRASS, loadout.cuirass());
        put(skeleton, GREAVES, loadout.greaves());
        put(skeleton, GAUNTLETS, loadout.gauntlets());
        hold(skeleton, loadout.shield() ? WHOLE : null);
        Turn.SIDE.show(skeleton);
    }

    /**
     * Puts a piece of armor on.
     *
     * @param skeleton The soldier.
     * @param slots The slots it covers.
     * @param grade Its grade.
     */
    private static void put(Skeleton skeleton, String[] slots, ArmorGrade grade)
    {
        for (final String slot : slots)
        {
            skeleton.setAttachment(slot, getName(grade));
        }
    }

    /**
     * Puts a shield on the arm, or shows the fist without one.
     *
     * @param skeleton The soldier.
     * @param shield What the slot of the shield shows, {@code null} without a shield.
     */
    static void hold(Skeleton skeleton, String shield)
    {
        skeleton.setAttachment(SHIELD + BEHIND, shield);
        skeleton.setAttachment(SHIELD + BEFORE, shield);
        skeleton.setSlotVisible(FIST, shield == null);
    }

    /**
     * Returns what a soldier holds on its far arm.
     *
     * @param skeleton The soldier.
     * @return {@link #WHOLE}, {@link #BATTERED}, or {@code null} without a shield.
     */
    static String getShield(Skeleton skeleton)
    {
        return skeleton.getAttachment(SHIELD + BEFORE);
    }

    /**
     * Private constructor.
     */
    private Dress()
    {
        super();
    }
}
