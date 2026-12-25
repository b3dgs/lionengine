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

/**
 * The names of the bones of the skeleton that the view reads; a slot of the armor has the name of its bone.
 */
final class Bones
{
    /** Hips, the root of the body. */
    static final String HIPS = "hips";
    /** Chest. */
    static final String TORSO = "torso";
    /** Head. */
    static final String HEAD = "head";
    /** Forearm that holds the weapon. */
    static final String FOREARM = "forearm-near";
    /** Hand that holds the weapon, and turns with it. */
    static final String WEAPON_HAND = "hand-near";
    /** Hand that holds the shield, and turns with it. */
    static final String SHIELD_HAND = "hand-far";
    /** Shin of the front leg. */
    static final String SHIN = "shin-far";
    /** Foot of the front leg. */
    static final String FOOT = "foot-far";
    /** Turn of the chest about the spine: its joint is moved {@link Turn#SCALE} pixels along X for a turn of 1. */
    static final String TURN = "turn";
    /** Place of a cut head on the body. */
    static final String NECK = "stump-neck";
    /** Place of a cut arm on the body. */
    static final String ELBOW = "stump-elbow";
    /** Place of a cut leg on the body. */
    static final String KNEE = "stump-knee";

    /**
     * Private constructor.
     */
    private Bones()
    {
        super();
    }
}
