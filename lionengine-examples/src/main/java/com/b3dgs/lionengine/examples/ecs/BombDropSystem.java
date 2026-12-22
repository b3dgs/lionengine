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
package com.b3dgs.lionengine.examples.ecs;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitStorage;

/**
 * A game-defined system: drops bombs of an object file from left to right, one per step, each placed where it is
 * dropped (REQ-ECS-008, REQ-RT-007, REQ-DOC-001, ADR-0463).
 *
 * <p>
 * {@link ObjectDefinition#create()} gives a pending object whose traits already hold the values of the file; the
 * system places it before the flush that makes it appear: {@link TraitStorage#getStaged(long)} returns the
 * {@link Spot} the definition added, waiting for that flush. A second {@link TraitStorage#add(long)} would replace the
 * trait of the file and lose its values. Nothing is allocated while the world has room.
 * </p>
 *
 * @since 11.0.0
 */
public final class BombDropSystem implements GameSystem
{
    /** Distance between two bombs, in meters. */
    public static final double SPACING = 2.0;

    /** The definition of a bomb. */
    private final ObjectDefinition bomb;
    /** The spot storage of the world. */
    private final TraitStorage<Spot> spots;
    /** Bombs to drop. */
    private final int count;
    /** Bombs dropped. */
    private int dropped;

    /**
     * Creates the system.
     *
     * @param bomb The definition of a bomb, whose file has a spot ({@link ObjectDefinitionExample#BOMB}).
     * @param spots The spot storage of the world.
     * @param count Bombs to drop, one per step.
     */
    public BombDropSystem(ObjectDefinition bomb, TraitStorage<Spot> spots, int count)
    {
        this.bomb = bomb;
        this.spots = spots;
        this.count = count;
    }

    @Override
    public void update(double stepSeconds)
    {
        if (dropped < count)
        {
            final Spot spot = spots.getStaged(bomb.create());
            spot.set(dropped * SPACING, spot.getY());
            dropped++;
        }
    }
}
