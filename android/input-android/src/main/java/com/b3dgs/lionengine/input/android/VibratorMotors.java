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

import android.annotation.SuppressLint;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * One vibrator, of the phone or of a gamepad before API 31, driven as motors: it turns at the larger intensity of the
 * two (REQ-IN-007, ADR-0202).
 *
 * <p>
 * The intensity becomes an amplitude from {@code 1} to {@code 255} when the vibrator controls its amplitude, its
 * default strength otherwise. Any thread: {@link Vibrator} is a system service.
 * </p>
 *
 * <p>
 * The game declares {@code android.permission.VIBRATE}, not this library: {@link AndroidMotorSource} creates these
 * motors only once the permission is granted, hence the lint check of the permission left out here.
 * </p>
 */
@SuppressLint("MissingPermission")
final class VibratorMotors implements Motors
{
    /** Largest amplitude of a vibration. */
    static final int AMPLITUDE = 255;

    /**
     * Returns the motors of a vibrator.
     *
     * @param vibrator The vibrator, {@code null} if none.
     * @return The motors, {@link Motors#NONE} if there is no vibrator.
     */
    static Motors of(Vibrator vibrator)
    {
        return vibrator != null && vibrator.hasVibrator() ? new VibratorMotors(vibrator) : Motors.NONE;
    }

    /**
     * Returns the amplitude of an intensity.
     *
     * @param intensity The intensity, in {@code (0, 1]}.
     * @param control Whether the vibrator controls its amplitude.
     * @return The amplitude, in {@code [1, 255]}, or {@link VibrationEffect#DEFAULT_AMPLITUDE} without control.
     */
    static int toAmplitude(double intensity, boolean control)
    {
        return control ? (int) Math.max(1L, Math.round(intensity * AMPLITUDE)) : VibrationEffect.DEFAULT_AMPLITUDE;
    }

    /** The vibrator. */
    private final Vibrator vibrator;
    /** Whether it controls its amplitude. */
    private final boolean control;

    /**
     * Creates the motors.
     *
     * @param vibrator The vibrator, which has a vibrator.
     */
    private VibratorMotors(Vibrator vibrator)
    {
        this.vibrator = vibrator;
        control = vibrator.hasAmplitudeControl();
    }

    @Override
    public boolean isAvailable()
    {
        return true;
    }

    @Override
    public void start(double low, double high, long millis)
    {
        vibrator.vibrate(VibrationEffect.createOneShot(millis, toAmplitude(Math.max(low, high), control)));
    }

    @Override
    public void stop()
    {
        vibrator.cancel();
    }
}
