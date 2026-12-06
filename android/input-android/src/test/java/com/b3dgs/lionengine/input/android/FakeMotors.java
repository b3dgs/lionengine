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
package com.b3dgs.lionengine.input.android;

/**
 * Fake motors of the JVM tests: record the last rumble started, zeros once stopped (REQ-IN-007, ADR-0202).
 */
final class FakeMotors implements Motors
{
    /** Intensity of the heavy motor, {@code 0} when stopped. */
    private double low;
    /** Intensity of the light motor, {@code 0} when stopped. */
    private double high;
    /** Duration, {@code 0} when stopped. */
    private long millis;
    /** Number of stops. */
    private int stops;

    /**
     * Creates stopped motors.
     */
    FakeMotors()
    {
        super();
    }

    /**
     * Returns the intensity of the heavy motor.
     *
     * @return The intensity, {@code 0} when stopped.
     */
    double getLow()
    {
        return low;
    }

    /**
     * Returns the intensity of the light motor.
     *
     * @return The intensity, {@code 0} when stopped.
     */
    double getHigh()
    {
        return high;
    }

    /**
     * Returns the duration of the rumble running.
     *
     * @return The milliseconds, {@code 0} when stopped.
     */
    long getMillis()
    {
        return millis;
    }

    /**
     * Returns the number of stops.
     *
     * @return The number of calls to {@link #stop()}.
     */
    int getStops()
    {
        return stops;
    }

    @Override
    public boolean isAvailable()
    {
        return true;
    }

    @Override
    public void start(double low, double high, long millis)
    {
        this.low = low;
        this.high = high;
        this.millis = millis;
    }

    @Override
    public void stop()
    {
        low = 0.0;
        high = 0.0;
        millis = 0L;
        stops++;
    }
}
