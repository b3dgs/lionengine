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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.physics.Track;

/**
 * Tests of {@link TrackRider}: its defaults, its settings and their validation, its place on a track, leaving it and
 * its reset (REQ-STD-022, ADR-0312).
 */
final class TrackRiderTest
{
    /**
     * A new rider rides nothing, without gravity and grip speed.
     */
    @Test
    void testDefaults()
    {
        final TrackRider rider = TrackRider.TYPE.create();

        assertEquals(0.0, rider.getGravity());
        assertEquals(0.0, rider.getGripSpeed());
        assertFalse(rider.isRiding());
        assertNull(rider.getTrack());
        assertEquals(0.0, rider.getDistance());
        assertEquals(0.0, rider.getSpeed());
        assertEquals(0.0, rider.getAngle());
        assertNotSame(rider, TrackRider.TYPE.create());
    }

    /**
     * The settings are kept.
     */
    @Test
    void testSettings()
    {
        final TrackRider rider = new TrackRider();
        rider.setGravity(-5.25);
        rider.setGripSpeed(3.0);

        assertEquals(-5.25, rider.getGravity());
        assertEquals(3.0, rider.getGripSpeed());
    }

    /**
     * A gravity that is not finite is refused, and the gravity kept.
     *
     * @param gravity The gravity.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testInvalidGravity(double gravity)
    {
        final TrackRider rider = new TrackRider();
        rider.setGravity(-1.0);

        assertThrows(IllegalArgumentException.class, () -> rider.setGravity(gravity));
        assertEquals(-1.0, rider.getGravity());
    }

    /**
     * A grip speed negative or not finite is refused, and the grip speed kept.
     *
     * @param gripSpeed The grip speed.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -1.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testInvalidGripSpeed(double gripSpeed)
    {
        final TrackRider rider = new TrackRider();
        rider.setGripSpeed(2.0);

        assertThrows(IllegalArgumentException.class, () -> rider.setGripSpeed(gripSpeed));
        assertEquals(2.0, rider.getGripSpeed());
    }

    /**
     * A rider on a track has its place, its speed and the angle of the track there; leaving clears them, the
     * settings kept.
     */
    @Test
    void testRideAndLeave()
    {
        final Track track = new Track(0.0, 0.0, 0.0).arc(1.0, 360.0);
        final TrackRider rider = new TrackRider();
        rider.setGripSpeed(3.0);
        rider.ride(track, Math.PI, -2.0);

        assertTrue(rider.isRiding());
        assertSame(track, rider.getTrack());
        assertEquals(Math.PI, rider.getDistance());
        assertEquals(-2.0, rider.getSpeed());
        assertEquals(180.0, rider.getAngle(), 1e-12);

        rider.leave();

        assertFalse(rider.isRiding());
        assertNull(rider.getTrack());
        assertEquals(0.0, rider.getDistance());
        assertEquals(0.0, rider.getSpeed());
        assertEquals(0.0, rider.getAngle());
        assertEquals(3.0, rider.getGripSpeed());
    }

    /**
     * The reset of the type brings a rider back to its defaults.
     */
    @Test
    void testReset()
    {
        final TrackRider rider = new TrackRider();
        rider.setGravity(-5.0);
        rider.setGripSpeed(1.0);
        rider.ride(new Track(0.0, 0.0, 0.0).line(1.0), 0.5, 1.0);

        TrackRider.TYPE.reset(rider);

        assertEquals(0.0, rider.getGravity());
        assertEquals(0.0, rider.getGripSpeed());
        assertFalse(rider.isRiding());
        assertEquals(0.0, rider.getDistance());
        assertEquals(0.0, rider.getSpeed());
    }
}
