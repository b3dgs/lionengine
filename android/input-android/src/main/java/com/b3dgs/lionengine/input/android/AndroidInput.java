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

import android.content.Context;
import android.hardware.input.InputManager;
import android.view.View;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.AdapterDevice;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.CloseListener;
import com.b3dgs.lionengine.platform.android.AndroidInputListener;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;

/**
 * Keys, touches and gamepads of the Android platform: the keys and touches as one {@link InputDevice}, and one device
 * per gamepad slot (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-007, ADR-0035, ADR-0040, ADR-0046, ADR-0097,
 * ADR-0098, ADR-0099, ADR-0122, ADR-0202, ADR-0351, ADR-0465, ADR-0472).
 *
 * <p>
 * Created with the platform and the inbox of the loop, on the main thread, in the {@code onCreate} of the activity,
 * before the start: it registers an {@link AndroidInputListener} on the platform, which gives it the key, touch and
 * generic motion events and the window focus of the surface on the main thread, a {@link CloseListener} for the back
 * key, and follows the gamepads of the system while the surface is attached to its window. Events are posted to the
 * inbox with reused events ({@link DeviceEvents}, at most {@link DeviceEvents#DEFAULT_CAPACITY} per device waiting for
 * one delivery); their delivery, on the runtime thread, applies them to the attached {@link InputState}. Nothing is
 * allocated per event.
 * </p>
 *
 * <p>
 * Keys: the key of a keyboard maps by its Android key code to the engine key at the same position on a US layout,
 * unless the keyboard layout chosen in the system maps the keys again ({@link Key}, ADR-0465): the letters, digits,
 * function keys, arrows, editing keys, the left and right modifiers, the punctuation and the numeric keypad
 * (ADR-0351); key repeat is not posted; a key without engine code (media, volume,
 * {@code MENU}) is passed on to the system. The back key, or the back callback from API 33, is {@link Key#BACK}, a
 * press then a release, and stays the close request of the platform unless the state this device is attached to binds
 * {@link Key#BACK}: a game that binds it plays it as a key and stops the loop itself to quit, a game that does not
 * quits on it.
 * </p>
 *
 * <p>
 * Touches: each touch takes the lowest free pointer index in {@code [0, }{@link InputState#POINTERS}{@code )} for as
 * long as it lasts (a touch beyond the tenth is ignored until it ends); its position, in device pixels of the surface,
 * is converted at delivery to logical-frame pixels with the inverse of the platform's current presentation geometry,
 * flagged outside beyond the presented frame; when the touch ends, the pointer keeps its last position flagged outside.
 * Pointer {@code 0} is also {@link PointerButton#LEFT}, so a tap is a click. No mouse wheel is read (ADR-0351): a
 * scroll ({@code ACTION_SCROLL}) gives no {@link PointerButton#WHEEL_UP} or {@link PointerButton#WHEEL_DOWN}, and a
 * pinch is no input code.
 * </p>
 *
 * <p>
 * Gamepads: {@link #getGamepadCount()} slots, one per device index after this device, slot {@code s} being the device
 * of index {@code s + 1} ({@link #getGamepad(int)}), created detached and disconnected. A plugged gamepad takes the
 * lowest free slot and keeps it while it stays connected: the attached state gets {@link InputState#wasConnected(int)}
 * and, when it is unplugged, {@link InputState#wasDisconnected(int)} after the release of what it held. Its buttons are
 * the {@link GamepadButton} at the same position of the standard layout, its sticks, triggers and hat the {@link
 * GamepadAxis} and the D-pad, which is also read from the directional keys of the gamepads that send them. The triggers
 * are read from their axes; a gamepad that has none and sends its triggers as keys ({@code BUTTON_L2} and {@code
 * BUTTON_R2}) gives {@code 1} while the key is down and {@code 0} otherwise (ADR-0472).
 * </p>
 *
 * <p>
 * Focus loss: when the window loses the focus, every key and button held by this device and the gamepads is released,
 * with released edges at the next step, and the axes go back to {@code 0}; the pointer positions are kept. This device
 * is index {@code 0}, always connected.
 * </p>
 *
 * <p>
 * Rumble (REQ-IN-007, ADR-0202): this device rumbles with the vibrator of the phone, and each gamepad slot with the
 * vibrators of its gamepad, only when the manifest of the game declares {@code android.permission.VIBRATE}: without
 * it, {@link #canRumble()} is {@code false} and the requests are ignored. A gamepad with two vibrators (API 31 and
 * later) gives the heavy intensity to the first and the light one to the second; a single vibrator, the phone's or a
 * gamepad's, takes the larger of the two, as an amplitude from {@code 1} to {@code 255} when it controls its amplitude,
 * at its default strength otherwise. A request reaches the system at once; it is ignored while the window does not have
 * the input focus, whose loss stops every rumble; a disconnection stops the rumble of its gamepad, a detachment the
 * rumble of its device. The system allocates one effect per request.
 * </p>
 *
 * <p>
 * Threads: the constructor and the Android events on the main thread; {@link #attach(InputState)}, {@link #detach()},
 * {@link #isAttached()}, {@link #isAttachedTo(InputState)} and {@link #isConnected()} on the runtime thread, or before
 * the start; the rumble methods on the runtime thread; {@link #getIndex()}, {@link #getGamepad(int)},
 * {@link #getGamepadCount()} and {@link #getDroppedCount()} from any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class AndroidInput extends AdapterDevice implements Gamepads
{
    /**
     * Creates the routing of the events of a platform to the devices.
     *
     * @param platform The platform.
     * @param inbox The inbox of the loop.
     * @return The routing.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    private static AndroidRouter createRouter(AndroidPlatform platform, Inbox inbox)
    {
        if (platform == null)
        {
            throw new IllegalArgumentException("Platform must not be null");
        }
        final MotorSource motors = new AndroidMotorSource(platform.getView().getContext());
        final DeviceEvents events = new DeviceEvents(inbox, new AndroidPointer(platform));
        final AndroidGamepads gamepads = new AndroidGamepads(inbox, motors, AndroidListener::hasTriggerAxes);
        return new AndroidRouter(events, gamepads, motors.getPhone());
    }

    /** Routing of the Android events. */
    private final AndroidRouter router;

    /**
     * Creates the keys, touches and gamepads of a platform, detached, and registers their listeners. Main thread,
     * before the start of the platform.
     *
     * @param platform The platform (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If not called on the main thread.
     */
    public AndroidInput(AndroidPlatform platform, Inbox inbox)
    {
        this(platform, createRouter(platform, inbox));
    }

    /**
     * Creates the device of a routing and registers its listeners on the platform.
     *
     * @param platform The platform.
     * @param router The routing of the Android events.
     */
    private AndroidInput(AndroidPlatform platform, AndroidRouter router)
    {
        super(router.getKeys());
        this.router = router;
        router.getKeys().setTextSource(new AndroidTextSource(this, platform));
        platform.addInputListener(new AndroidListener(router));
        platform.addCloseListener(router);
        final View view = platform.getView();
        final InputManager manager = (InputManager) view.getContext().getSystemService(Context.INPUT_SERVICE);
        final AndroidHotPlug hotPlug = new AndroidHotPlug(manager, router.getGamepads());
        view.addOnAttachStateChangeListener(hotPlug);
        if (view.isAttachedToWindow())
        {
            hotPlug.register();
        }
    }

    @Override
    public int getGamepadCount()
    {
        return AndroidGamepads.SLOTS;
    }

    @Override
    public InputDevice getGamepad(int slot)
    {
        return router.getGamepads().getDevice(slot);
    }

    /**
     * Returns the number of events dropped because too many waited for one delivery, by this device and the gamepads.
     *
     * @return The number of dropped events since the creation (zero or more).
     */
    @Override
    public long getDroppedCount()
    {
        return super.getDroppedCount() + router.getGamepads().getDroppedCount();
    }

    @Override
    public void attach(InputState state)
    {
        super.attach(state);
        router.setState(state);
    }

    @Override
    public void share(InputState state)
    {
        super.share(state);
        router.addState(state);
    }

    @Override
    public void detach(InputState state)
    {
        super.detach(state);
        router.removeState(state);
    }

    @Override
    public void detach()
    {
        super.detach();
        router.setState(null);
        router.getPhone().stop();
    }

    @Override
    public boolean canRumble()
    {
        return router.getPhone().isAvailable();
    }

    @Override
    public void rumble(double low, double high, double seconds)
    {
        super.rumble(low, high, seconds);
        if (router.getGamepads().isFocused())
        {
            AndroidGamepads.start(router.getPhone(), low, high, seconds);
        }
    }

    @Override
    public void stopRumble()
    {
        router.getPhone().stop();
    }
}
