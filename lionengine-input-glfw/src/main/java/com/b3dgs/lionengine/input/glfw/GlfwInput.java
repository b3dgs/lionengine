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
package com.b3dgs.lionengine.input.glfw;

import java.util.function.Consumer;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglInputListener;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;

/**
 * Keyboard, mouse buttons, mouse wheel and mouse position of the LWJGL platform, as one {@link InputDevice}
 * (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-009, REQ-IN-010, ADR-0035, ADR-0040, ADR-0046, ADR-0097,
 * ADR-0098, ADR-0099, ADR-0129, ADR-0351).
 *
 * <p>
 * Created with the {@link LwjglPlatform} and the inbox of the loop, before the start: it adds an input listener to the
 * platform ({@link LwjglPlatform#addInputListener(LwjglInputListener)}), which GLFW calls on the loop thread while the
 * window events are handled, at the start of each frame. The keys map by their GLFW key token, a position on a US
 * keyboard whatever its layout, with the left and right {@code SHIFT}, {@code CONTROL} and {@code ALT} apart; the keys
 * of the numeric keypad but its add and subtract keys, and those without an engine code, are dropped, and a key held
 * down is pressed once (the repeats are not posted). Mouse buttons 1 to 3 of GLFW are {@code LEFT}, {@code RIGHT} and
 * {@code MIDDLE}, the others are dropped. The presses and releases are posted to the inbox with reused events ({@link
 * DeviceEvents}, at most {@link DeviceEvents#DEFAULT_CAPACITY} waiting for one delivery) and applied to the attached
 * {@link InputState} at their delivery, at the start of the iteration of the same frame. The mouse is pointer {@code
 * 0}: its position is posted in device pixels of the surface when the cursor moves over the window (entering it
 * included, and outside it while a button is held where the system reports it), and converted at delivery to
 * logical-frame pixels with the inverse of the platform's current presentation geometry ({@link
 * Platform#getPresentationGeometry()}), flagged outside beyond the presented frame; leaving the window flags it outside
 * at its last position (ADR-0098). When the window loses the focus, every key and button held is released, with
 * released edges at the next step; a key still held counts from its next press (ADR-0099). It is the built-in device of
 * the desktop: index {@code 0}, always connected; the gamepads come from {@code input-sdl} beside it. The cursor is the
 * system one; typed characters are not read.
 * </p>
 *
 * <p>
 * Mouse wheel (ADR-0351): the vertical scroll GLFW reports is posted with {@link DeviceEvents#wheel(double)}, its sign
 * turned so that positive is toward the player, so each whole notch is a press and a release of
 * {@link com.b3dgs.lionengine.input.PointerButton#WHEEL_DOWN} or
 * {@link com.b3dgs.lionengine.input.PointerButton#WHEEL_UP}, and the fractions of a smooth wheel or a touchpad add
 * up; the horizontal scroll is dropped.
 * </p>
 *
 * <p>
 * Threads: the constructor on the thread that created the platform, before the start; {@link #attach(InputState)},
 * {@link #detach()}, {@link #isAttached()}, {@link #isAttachedTo(InputState)} and {@link #isConnected()} on the runtime
 * thread, which is that thread too, or before the start; {@link #getIndex()} and {@link #getDroppedCount()} from any
 * thread. The listener stays added for the life of the platform.
 * </p>
 *
 * @since 11.0.0
 */
public final class GlfwInput implements InputDevice
{
    /** Message of a missing platform. */
    private static final String ERROR_PLATFORM = "Platform must not be null";

    /**
     * Returns the hook of a platform: the addition of an input listener.
     *
     * @param platform The platform.
     * @return The hook.
     * @throws IllegalArgumentException If {@code platform} is {@code null}.
     */
    private static Consumer<LwjglInputListener> hook(LwjglPlatform platform)
    {
        if (platform == null)
        {
            throw new IllegalArgumentException(ERROR_PLATFORM);
        }
        return platform::addInputListener;
    }

    /** Events of the device. */
    private final DeviceEvents events;

    /**
     * Creates the keyboard and mouse of a platform, detached, and adds their listener to the platform.
     *
     * @param platform The LWJGL platform (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public GlfwInput(LwjglPlatform platform, Inbox inbox)
    {
        this(platform, inbox, hook(platform));
    }

    /**
     * Creates the keyboard and mouse over a hook, for the tests.
     *
     * @param platform The platform of the presentation geometry (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @param hook The addition of an input listener, called once.
     * @throws IllegalArgumentException If {@code platform} or {@code inbox} is {@code null}.
     */
    GlfwInput(Platform platform, Inbox inbox, Consumer<LwjglInputListener> hook)
    {
        if (platform == null)
        {
            throw new IllegalArgumentException(ERROR_PLATFORM);
        }
        events = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY, new GlfwPointer(platform));
        hook.accept(new GlfwListener(events));
    }

    /**
     * Returns the number of events dropped because too many waited for one delivery.
     *
     * @return The number of dropped events since the creation (zero or more).
     */
    public long getDroppedCount()
    {
        return events.getDroppedCount();
    }

    @Override
    public void attach(InputState state)
    {
        events.attach(state);
    }

    @Override
    public void detach()
    {
        events.detach();
    }

    @Override
    public boolean isAttached()
    {
        return events.isAttached();
    }

    @Override
    public boolean isAttachedTo(InputState state)
    {
        return events.isAttachedTo(state);
    }

    @Override
    public int getIndex()
    {
        return events.getIndex();
    }

    @Override
    public boolean isConnected()
    {
        return events.isConnected();
    }
}
