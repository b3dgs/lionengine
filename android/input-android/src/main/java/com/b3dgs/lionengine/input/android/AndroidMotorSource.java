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

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.InputDevice;

/**
 * The motors of the system: the vibrators of the gamepads and the vibrator of the phone, given only when the manifest
 * of the game declares {@code android.permission.VIBRATE} (REQ-IN-007, ADR-0202).
 *
 * <p>
 * A gamepad has, from API 31, the vibrators of its {@link VibratorManager}, one or two; below API 31, the single
 * vibrator of its {@link InputDevice}. The phone has its default {@link Vibrator}. The permission is read once, at the
 * creation: a normal permission is granted at the installation and never asked at run time.
 * </p>
 */
final class AndroidMotorSource implements MotorSource
{
    /** Context of the application. */
    private final Context context;
    /** Whether the game may vibrate. */
    private final boolean allowed;

    /**
     * Creates the source.
     *
     * @param context The context of the surface.
     */
    AndroidMotorSource(Context context)
    {
        this.context = context;
        allowed = context.checkSelfPermission(Manifest.permission.VIBRATE) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public Motors getGamepad(int id)
    {
        final InputDevice device = InputDevice.getDevice(id);
        Motors motors = Motors.NONE;
        if (allowed && device != null)
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            {
                final VibratorManager manager = device.getVibratorManager();
                if (manager.getVibratorIds().length > 0)
                {
                    motors = new ManagerMotors(manager);
                }
            }
            else
            {
                motors = VibratorMotors.of(getVibrator(device));
            }
        }
        return motors;
    }

    @Override
    public Motors getPhone()
    {
        return allowed ? VibratorMotors.of(context.getSystemService(Vibrator.class)) : Motors.NONE;
    }

    /**
     * Returns the vibrator of a gamepad below API 31, where it is the only way to it; from API 31 the vibrators come
     * from {@link InputDevice#getVibratorManager()}.
     *
     * @param device The gamepad.
     * @return Its vibrator.
     */
    @SuppressWarnings("deprecation")
    private static Vibrator getVibrator(InputDevice device)
    {
        return device.getVibrator();
    }
}
