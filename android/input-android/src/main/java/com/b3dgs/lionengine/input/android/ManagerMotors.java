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
import android.annotation.TargetApi;
import android.os.Build;
import android.os.CombinedVibration;
import android.os.VibrationEffect;
import android.os.VibratorManager;

/**
 * The vibrators of a gamepad from API 31, driven as motors: the first one takes the heavy intensity and the second one
 * the light intensity, a single one the larger of the two (REQ-IN-007, ADR-0202).
 *
 * <p>
 * Created only from API 31. Any thread: {@link VibratorManager} is a system service.
 * </p>
 *
 * <p>
 * The game declares {@code android.permission.VIBRATE}, not this library: {@link AndroidMotorSource} creates these
 * motors only once the permission is granted, hence the lint check of the permission left out here.
 * </p>
 */
@SuppressLint("MissingPermission")
@TargetApi(Build.VERSION_CODES.S)
final class ManagerMotors implements Motors
{
    /** The vibrators of the gamepad. */
    private final VibratorManager manager;
    /** Ids of its vibrators, at least one. */
    private final int[] ids;
    /** Whether each vibrator controls its amplitude. */
    private final boolean[] control;

    /**
     * Creates the motors.
     *
     * @param manager The vibrators of the gamepad, at least one.
     */
    ManagerMotors(VibratorManager manager)
    {
        this.manager = manager;
        ids = manager.getVibratorIds();
        control = new boolean[ids.length];
        for (int i = 0; i < ids.length; i++)
        {
            control[i] = manager.getVibrator(ids[i]).hasAmplitudeControl();
        }
    }

    @Override
    public boolean isAvailable()
    {
        return true;
    }

    @Override
    public void start(double low, double high, long millis)
    {
        final CombinedVibration.ParallelCombination vibration = CombinedVibration.startParallel();
        if (ids.length == 1)
        {
            add(vibration, 0, Math.max(low, high), millis);
        }
        else
        {
            add(vibration, 0, low, millis);
            add(vibration, 1, high, millis);
        }
        manager.vibrate(vibration.combine());
    }

    @Override
    public void stop()
    {
        manager.cancel();
    }

    /**
     * Adds the vibration of one vibrator, when its intensity is above {@code 0}.
     *
     * @param vibration The vibration of the gamepad.
     * @param index The index of the vibrator.
     * @param intensity The intensity, in {@code [0, 1]}.
     * @param millis The duration, in milliseconds.
     */
    private void add(CombinedVibration.ParallelCombination vibration, int index, double intensity, long millis)
    {
        if (intensity > 0.0)
        {
            vibration.addVibrator(ids[index],
                                  VibrationEffect.createOneShot(millis,
                                                                VibratorMotors.toAmplitude(intensity, control[index])));
        }
    }
}
