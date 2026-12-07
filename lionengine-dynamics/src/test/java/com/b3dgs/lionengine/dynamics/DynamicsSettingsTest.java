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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link DynamicsSettings}: defaults, setters and validation (REQ-DYN-002, ADR-0227).
 */
final class DynamicsSettingsTest
{
    /**
     * New settings have the documented defaults.
     */
    @Test
    void testDefaults()
    {
        final DynamicsSettings settings = new DynamicsSettings();

        assertEquals(DynamicsSettings.DEFAULT_GRAVITY_X, settings.getGravityX());
        assertEquals(DynamicsSettings.DEFAULT_GRAVITY_Y, settings.getGravityY());
        assertEquals(DynamicsSettings.DEFAULT_VELOCITY_ITERATIONS, settings.getVelocityIterations());
        assertEquals(DynamicsSettings.DEFAULT_POSITION_ITERATIONS, settings.getPositionIterations());
        assertEquals(DynamicsSettings.DEFAULT_SLOP, settings.getSlop());
        assertEquals(DynamicsSettings.DEFAULT_CORRECTION_FACTOR, settings.getCorrectionFactor());
        assertEquals(DynamicsSettings.DEFAULT_RESTITUTION_THRESHOLD, settings.getRestitutionThreshold());
        assertEquals(DynamicsSettings.DEFAULT_TILE_FRICTION, settings.getTileFriction());
        assertEquals(DynamicsSettings.DEFAULT_TILE_RESTITUTION, settings.getTileRestitution());
        assertEquals(0.6, settings.getTileFriction());
        assertEquals(0.0, settings.getTileRestitution());
        assertEquals(DynamicsSettings.DEFAULT_SLEEP_TIME, settings.getSleepTime());
        assertEquals(DynamicsSettings.DEFAULT_SLEEP_SPEED, settings.getSleepSpeed());
        assertEquals(DynamicsSettings.DEFAULT_SLEEP_SPIN, settings.getSleepSpin());
        assertEquals(0.5, settings.getSleepTime());
        assertEquals(0.01, settings.getSleepSpeed());
        assertEquals(2.0, settings.getSleepSpin());
        assertTrue(settings.isSleepEnabled());
        assertEquals(DynamicsSettings.DEFAULT_PUSH_FORCE, settings.getPushForce());
        assertEquals(500.0, settings.getPushForce());
    }

    /**
     * The setters keep their values; the bounds are accepted.
     */
    @Test
    void testSetters()
    {
        final DynamicsSettings settings = new DynamicsSettings();

        settings.setGravity(1.0, -2.0);
        settings.setIterations(1, 0);
        settings.setSlop(0.0);
        settings.setCorrectionFactor(1.0);
        settings.setRestitutionThreshold(0.0);
        settings.setTileFriction(0.3);
        settings.setTileRestitution(0.4);
        settings.setSleep(0.0, 0.0, 0.0);
        settings.setSleepEnabled(false);
        settings.setPushForce(0.0);

        assertEquals(1.0, settings.getGravityX());
        assertEquals(-2.0, settings.getGravityY());
        assertEquals(1, settings.getVelocityIterations());
        assertEquals(0, settings.getPositionIterations());
        assertEquals(0.0, settings.getSlop());
        assertEquals(1.0, settings.getCorrectionFactor());
        assertEquals(0.0, settings.getRestitutionThreshold());
        assertEquals(0.3, settings.getTileFriction());
        assertEquals(0.4, settings.getTileRestitution());
        assertEquals(0.0, settings.getSleepTime());
        assertEquals(0.0, settings.getSleepSpeed());
        assertEquals(0.0, settings.getSleepSpin());
        assertFalse(settings.isSleepEnabled());
        assertEquals(0.0, settings.getPushForce());
    }

    /**
     * A value out of range is refused and leaves the settings unchanged.
     */
    @Test
    void testRefused()
    {
        final DynamicsSettings settings = new DynamicsSettings();

        assertThrows(IllegalArgumentException.class, () -> settings.setGravity(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> settings.setGravity(0.0, Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> settings.setIterations(0, 1));
        assertThrows(IllegalArgumentException.class, () -> settings.setIterations(1, -1));
        assertThrows(IllegalArgumentException.class, () -> settings.setSlop(-0.001));
        assertThrows(IllegalArgumentException.class, () -> settings.setCorrectionFactor(0.0));
        assertThrows(IllegalArgumentException.class, () -> settings.setCorrectionFactor(1.5));
        assertThrows(IllegalArgumentException.class, () -> settings.setCorrectionFactor(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> settings.setRestitutionThreshold(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> settings.setTileFriction(-1.0));
        assertThrows(IllegalArgumentException.class, () -> settings.setTileRestitution(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> settings.setSleep(-1.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> settings.setSleep(0.0, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> settings.setSleep(0.0, 0.0, -2.0));
        assertThrows(IllegalArgumentException.class, () -> settings.setPushForce(-1.0));
        assertThrows(IllegalArgumentException.class, () -> settings.setPushForce(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> settings.setPushForce(Double.POSITIVE_INFINITY));

        assertEquals(DynamicsSettings.DEFAULT_GRAVITY_Y, settings.getGravityY());
        assertEquals(DynamicsSettings.DEFAULT_VELOCITY_ITERATIONS, settings.getVelocityIterations());
        assertEquals(DynamicsSettings.DEFAULT_SLOP, settings.getSlop());
        assertEquals(DynamicsSettings.DEFAULT_CORRECTION_FACTOR, settings.getCorrectionFactor());
        assertEquals(DynamicsSettings.DEFAULT_SLEEP_TIME, settings.getSleepTime());
        assertEquals(DynamicsSettings.DEFAULT_SLEEP_SPEED, settings.getSleepSpeed());
        assertEquals(DynamicsSettings.DEFAULT_SLEEP_SPIN, settings.getSleepSpin());
        assertEquals(DynamicsSettings.DEFAULT_PUSH_FORCE, settings.getPushForce());
    }
}
