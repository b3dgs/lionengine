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

import java.util.Locale;

import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * The names of the animations of a grip, one hand or two hands on the haft. They are made once: a step allocates
 * nothing.
 */
enum Stance
{
    /** One hand on the weapon, the other one free or with a shield. */
    ONE("one"),
    /** Both hands on the haft. */
    TWO("two");

    /** Start of the names of the guards. */
    private static final String GUARD = "guard";
    /** Guards behind a shield, by zone. */
    private static final String[] SHIELD = byZone(Stance.GUARD, "shield");

    /**
     * Returns the names of an animation that has one for each zone.
     *
     * @param move The move.
     * @param end The end of the names.
     * @return The names, by zone.
     */
    private static String[] byZone(String move, String end)
    {
        return new String[]
        {
            move + "-high-" + end, move + "-mid-" + end, move + "-low-" + end
        };
    }

    /**
     * Returns the grip of a soldier.
     *
     * @param loadout What it carries.
     * @return The grip.
     */
    static Stance of(Loadout loadout)
    {
        return loadout.weapon().isTwoHanded() ? TWO : ONE;
    }

    /** Stands. */
    private final String stand;
    /** Walks forward. */
    private final String forward;
    /** Walks backward. */
    private final String backward;
    /** Hops. */
    private final String hop;
    /** Strikes the head. */
    private final String chop;
    /** Strikes the chest with the point. */
    private final String thrust;
    /** Strikes the chest with the edge. */
    private final String swing;
    /** Strikes the legs. */
    private final String sweep;
    /** The third blows, by combination. */
    private final String[] specials;
    /** Guards with the weapon, by zone. */
    private final String[] guards;
    /** Is hit, by zone. */
    private final String[] staggers;
    /** Is thrown off balance. */
    private final String parried;
    /** Is out of breath. */
    private final String exhausted;
    /** Raises its weapon. */
    private final String victory;

    /**
     * Creates a grip.
     *
     * @param end The end of the names of its animations.
     */
    Stance(String end)
    {
        stand = "stand-" + end;
        forward = "walk-forward-" + end;
        backward = "walk-back-" + end;
        hop = "hop-" + end;
        chop = "attack-high-" + end;
        thrust = "attack-thrust-" + end;
        swing = "attack-swing-" + end;
        sweep = "attack-low-" + end;
        specials = new String[Combo.values().length];
        for (final Combo combo : Combo.values())
        {
            specials[combo.ordinal()] = "special-" + combo.name().toLowerCase(Locale.ROOT) + "-" + end;
        }
        guards = byZone(GUARD, end);
        staggers = byZone("stagger", end);
        parried = "parried-" + end;
        exhausted = "exhausted-" + end;
        victory = "victory-" + end;
    }

    /**
     * Returns the animation of a soldier standing.
     *
     * @return The name.
     */
    String getStand()
    {
        return stand;
    }

    /**
     * Returns the animation of a walk.
     *
     * @param back {@code true} for a walk backward.
     * @return The name.
     */
    String getWalk(boolean back)
    {
        return back ? backward : forward;
    }

    /**
     * Returns the animation of a hop.
     *
     * @return The name.
     */
    String getHop()
    {
        return hop;
    }

    /**
     * Returns the animation of an attack.
     *
     * @param zone The zone attacked.
     * @param axe {@code true} for an axe, which has no point.
     * @return The name.
     */
    String getAttack(Zone zone, boolean axe)
    {
        return switch (zone)
        {
            case HIGH -> chop;
            case LOW -> sweep;
            default -> axe ? swing : thrust;
        };
    }

    /**
     * Returns the animation of the third blow of a combination, at the times of an attack.
     *
     * @param combo The combination.
     * @return The name.
     */
    String getSpecial(Combo combo)
    {
        return specials[combo.ordinal()];
    }

    /**
     * Returns the animation of a guard.
     *
     * @param zone The zone guarded.
     * @param shield {@code true} behind a shield.
     * @return The name.
     */
    String getGuard(Zone zone, boolean shield)
    {
        return (shield ? SHIELD : guards)[zone.ordinal()];
    }

    /**
     * Returns the animation of a soldier hit.
     *
     * @param zone The zone hit.
     * @return The name.
     */
    String getStagger(Zone zone)
    {
        return staggers[zone.ordinal()];
    }

    /**
     * Returns the animation of a soldier thrown off balance.
     *
     * @return The name.
     */
    String getParried()
    {
        return parried;
    }

    /**
     * Returns the animation of a soldier out of breath.
     *
     * @return The name.
     */
    String getExhausted()
    {
        return exhausted;
    }

    /**
     * Returns the animation of a winner.
     *
     * @return The name.
     */
    String getVictory()
    {
        return victory;
    }
}
