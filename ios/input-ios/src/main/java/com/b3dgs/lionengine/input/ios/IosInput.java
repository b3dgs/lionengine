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
package com.b3dgs.lionengine.input.ios;

import org.robovm.apple.foundation.NSNotificationCenter;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.gamecontroller.GCController;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.AdapterDevice;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.PointerConversion;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ios.IosPlatform;

/**
 * Keys, touches and gamepads of the iOS platform: the keys of a hardware keyboard and the touches as one
 * {@link InputDevice}, and one device per gamepad slot (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-008,
 * REQ-PLATFORM-008, ADR-0543).
 *
 * <p>
 * Created on the main thread before the start of the loop. The first finger is pointer {@code 0} and the left button,
 * the next ones the next pointers. A gamepad is one with the extended profile of iOS (two sticks, shoulders and
 * triggers): it takes the lowest free slot when it connects, and is read before each iteration. The loss of the focus
 * releases everything. No device rumbles, and a held key types its character once. The on-screen keyboard and
 * the input method type and compose while the text entry of the platform is started (ADR-0550).
 * </p>
 *
 * @since 11.0.0
 */
public final class IosInput extends AdapterDevice implements Gamepads, AutoCloseable
{
    /**
     * Conversion of the pointers with the presentation geometry of the platform.
     */
    private static final class Conversion implements PointerConversion
    {
        /** Platform. */
        private final Platform platform;

        /**
         * Creates the conversion.
         *
         * @param platform The platform.
         */
        Conversion(Platform platform)
        {
            super();
            this.platform = platform;
        }

        @Override
        public boolean contains(double deviceX, double deviceY)
        {
            return platform.getPresentationGeometry().contains(deviceX, deviceY);
        }

        @Override
        public double toLogicalX(double deviceX)
        {
            return platform.getPresentationGeometry().toLogicalX(deviceX);
        }

        @Override
        public double toLogicalY(double deviceY)
        {
            return platform.getPresentationGeometry().toLogicalY(deviceY);
        }
    }

    /**
     * Creates the events of the keys and touches, once the arguments are checked.
     *
     * @param platform The platform.
     * @param inbox The inbox of the loop.
     * @return The events.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    private static DeviceEvents createEvents(IosPlatform platform, Inbox inbox)
    {
        Checks.notNull(platform, "Platform");
        return new DeviceEvents(inbox, new Conversion(platform));
    }

    /** Platform. */
    private final IosPlatform platform;
    /** Gamepads. */
    private final IosGamepads gamepads;
    /** Listener of the platform. */
    private final IosRouter router;
    /** Observers of the connections. */
    private final NSObject[] observers;

    /**
     * Creates the devices and listens to the platform and to the gamepads.
     *
     * @param platform The platform (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public IosInput(IosPlatform platform, Inbox inbox)
    {
        this(platform, inbox, createEvents(platform, inbox));
    }

    /**
     * Creates the devices over the events of the keys and touches.
     *
     * @param platform The platform.
     * @param inbox The inbox of the loop.
     * @param events The events of the keys and touches.
     */
    private IosInput(IosPlatform platform, Inbox inbox, DeviceEvents events)
    {
        super(events);
        this.platform = platform;
        gamepads = new IosGamepads(inbox);
        router = new IosRouter(events, gamepads);
        platform.addInputListener(router);
        observers = new NSObject[]
        {
            GCController.Notifications.observeDidConnect(this::connect),
            GCController.Notifications.observeDidDisconnect(gamepads::disconnect)
        };
        for (final GCController controller : GCController.getControllers())
        {
            connect(controller);
        }
    }

    /**
     * Gives a slot to a gamepad with the extended profile.
     *
     * @param controller The gamepad.
     */
    private void connect(GCController controller)
    {
        if (controller.getExtendedGamepad() != null)
        {
            gamepads.connect(controller, new ControllerPad(controller.getExtendedGamepad()));
        }
    }

    @Override
    public int getGamepadCount()
    {
        return IosGamepads.SLOTS;
    }

    @Override
    public InputDevice getGamepad(int slot)
    {
        return gamepads.getDevice(slot);
    }

    @Override
    public long getDroppedCount()
    {
        return super.getDroppedCount() + gamepads.getDroppedCount();
    }

    /**
     * Stops listening to the platform and to the gamepads.
     */
    @Override
    public void close()
    {
        platform.removeInputListener(router);
        for (final NSObject observer : observers)
        {
            NSNotificationCenter.getDefaultCenter().removeObserver(observer);
        }
    }
}
