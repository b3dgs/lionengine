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

import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * What a blow throws, one particle file each.
 */
enum SprayKind
{
    /** The sparks of steel on steel. */
    SPARKS("sparks", null, 160, true),
    /** The embers of a special blow that lands. */
    EMBERS("embers", null, 80, true),
    /** The glints among them. */
    GLINTS("glints", Art.GLINTS, 32, true),
    /** The flash of a blow on a shield or on a weapon. */
    FLASH("flash", Art.BURSTS, 8, true),
    /** The flash of a parry or of a clash. */
    GREAT_FLASH("great-flash", Art.BURSTS, 4, true),
    /** The dust of a step. */
    STEP_DUST("step-dust", Art.PUFFS, 16, false),
    /** The dust of a landing and of a fall. */
    DUST("dust", Art.PUFFS, 32, false),
    /** A splash of blood on the ground. */
    SPLASH("splash", Art.SPLASHES, 8, false),
    /** The splinters of a shield of the left army. */
    CHIPS_LEFT("chips-crimson", Art.CHIPS_LEFT, 120, false, -0.15, 0.06),
    /** The splinters of a shield of the right army. */
    CHIPS_RIGHT("chips-azure", Art.CHIPS_RIGHT, 120, false, -0.15, 0.06),
    /** The rim and the boss of a shield that breaks. */
    IRON("iron", Art.CHIPS_LEFT, 24, false, -0.15, 0.06),
    /** The drops of blood. */
    BLOOD("blood", Art.BLOOD, 256, false, -0.16, 0.07),
    /** The clots among them. */
    CLOTS("clots", Art.BLOOD, 64, false, -0.16, 0.07);

    /** Particle file. */
    private final ResourceKey file;
    /** Sheet, {@code null} for points of light. */
    private final ResourceKey sheet;
    /** Particles at once. */
    private final int capacity;
    /** {@code true} for what gives its own light. */
    private final boolean light;
    /** Nearest line of the ground its particles fall on, in meters from that of the soldiers. */
    private final double near;
    /** Farthest line. */
    private final double far;

    /**
     * Creates a kind that does not fall on the ground.
     *
     * @param name The start of the name of its file.
     * @param sheet Its sheet, {@code null} for points of light.
     * @param capacity The particles at once.
     * @param light {@code true} for what gives its own light.
     */
    SprayKind(String name, ResourceKey sheet, int capacity, boolean light)
    {
        this(name, sheet, capacity, light, ParticleEmitter.NO_GROUND, ParticleEmitter.NO_GROUND);
    }

    /**
     * Creates a kind that falls across the depth of the ground.
     *
     * @param name The start of the name of its file.
     * @param sheet Its sheet, {@code null} for points of light.
     * @param capacity The particles at once.
     * @param light {@code true} for what gives its own light.
     * @param near The nearest line it falls on, in meters from the ground of the soldiers.
     * @param far The farthest line.
     */
    SprayKind(String name, ResourceKey sheet, int capacity, boolean light, double near, double far)
    {
        file = Art.key(name + "-spray");
        this.sheet = sheet;
        this.capacity = capacity;
        this.light = light;
        this.near = near;
        this.far = far;
    }

    /**
     * Returns the splinters of an army.
     *
     * @param side The army.
     * @return The kind.
     */
    static SprayKind getChips(Side side)
    {
        return side == Side.LEFT ? CHIPS_LEFT : CHIPS_RIGHT;
    }

    /**
     * Returns the particle file.
     *
     * @return The key of the file.
     */
    ResourceKey getFile()
    {
        return file;
    }

    /**
     * Returns the sheet.
     *
     * @return The key of the sheet, {@code null} for points of light.
     */
    ResourceKey getSheet()
    {
        return sheet;
    }

    /**
     * Returns the particles at once.
     *
     * @return The number.
     */
    int getCapacity()
    {
        return capacity;
    }

    /**
     * Tells whether it gives its own light.
     *
     * @return {@code false} for what takes the light of the hour.
     */
    boolean isLight()
    {
        return light;
    }

    /**
     * Returns the nearest line of the ground.
     *
     * @return The height, in meters from the ground of the soldiers; {@link ParticleEmitter#NO_GROUND} for what does
     *         not fall.
     */
    double getNear()
    {
        return near;
    }

    /**
     * Returns the farthest line of the ground.
     *
     * @return The height, in meters from the ground of the soldiers; {@link ParticleEmitter#NO_GROUND} for what does
     *         not fall.
     */
    double getFar()
    {
        return far;
    }
}
