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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;

/**
 * Tests of {@link Projectile}: its settings, their refusals, the end of a step by priority and the reset of its type
 * (REQ-STD-025, ADR-0428).
 */
final class ProjectileTest
{
    /**
     * A new projectile has no speed, is not aimed, hits the tiles and has no effect; the settings are kept.
     */
    @Test
    void testSettings()
    {
        final Projectile projectile = new Projectile();
        assertEquals(0.0, projectile.getSpeed());
        assertFalse(projectile.isAimed());
        assertTrue(projectile.isHittingTiles());
        assertNull(projectile.getEffect());

        projectile.setSpeed(4.0);
        projectile.setAimed(true);
        projectile.setHittingTiles(false);
        projectile.setEffect("boom");

        assertEquals(4.0, projectile.getSpeed());
        assertTrue(projectile.isAimed());
        assertFalse(projectile.isHittingTiles());
        assertEquals("boom", projectile.getEffect());
        projectile.setEffect(null);
        assertNull(projectile.getEffect());
    }

    /**
     * A speed that is not positive and finite and an empty effect are refused.
     */
    @Test
    void testRefusals()
    {
        final Projectile projectile = new Projectile();
        assertThrows(IllegalArgumentException.class, () -> projectile.setSpeed(0.0));
        assertThrows(IllegalArgumentException.class, () -> projectile.setSpeed(-1.0));
        assertThrows(IllegalArgumentException.class, () -> projectile.setSpeed(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> projectile.setSpeed(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> projectile.setEffect(""));
        assertEquals(0.0, projectile.getSpeed());
    }

    /**
     * The end of a step is an object hit, then a tile touched when the tiles end it, then the end of the life; the
     * lowest object is kept; clearing the step forgets them.
     */
    @Test
    void testEnd()
    {
        final Projectile projectile = new Projectile();
        assertNull(projectile.getEnd(false));
        assertEquals(ProjectileEnd.EXPIRED, projectile.getEnd(true));

        projectile.touch();
        assertEquals(ProjectileEnd.HIT_TILE, projectile.getEnd(true));
        projectile.setHittingTiles(false);
        assertNull(projectile.getEnd(false));

        projectile.hit(7L);
        projectile.hit(9L);
        projectile.hit(5L);
        assertEquals(ProjectileEnd.HIT_OBJECT, projectile.getEnd(true));
        assertEquals(5L, projectile.getHit());

        projectile.clearStep();
        assertEquals(World.NO_OBJECT, projectile.getHit());
        assertNull(projectile.getEnd(false));
    }

    /**
     * The type creates projectiles in their reset state and resets them on removal.
     */
    @Test
    void testType()
    {
        final Projectile projectile = Projectile.TYPE.create();
        projectile.setSpeed(2.0);
        projectile.setAimed(true);
        projectile.setHittingTiles(false);
        projectile.setEffect("spark");
        projectile.hit(3L);
        projectile.touch();

        Projectile.TYPE.reset(projectile);

        assertEquals(0.0, projectile.getSpeed());
        assertFalse(projectile.isAimed());
        assertTrue(projectile.isHittingTiles());
        assertNull(projectile.getEffect());
        assertNull(projectile.getEnd(false));
    }
}
