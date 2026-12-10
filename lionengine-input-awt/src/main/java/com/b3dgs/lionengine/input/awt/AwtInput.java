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
package com.b3dgs.lionengine.input.awt;

import java.awt.Canvas;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;

/**
 * Keyboard, mouse buttons, mouse wheel and mouse position of the AWT platform, as one {@link InputDevice} (REQ-IN-002,
 * REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-009, ADR-0033, ADR-0035, ADR-0040, ADR-0046, ADR-0097, ADR-0098, ADR-0099,
 * ADR-0351).
 *
 * <p>
 * Created with the platform, which must have the {@link AwtSurface} capability ({@code platform-awt}), and the inbox of
 * the loop, before the start: it registers its key, mouse, mouse motion, mouse wheel and focus listeners on the canvas
 * of the surface and turns off the focus traversal keys of the canvas, so that {@code TAB} reaches the game. AWT calls
 * the listeners on its event thread; they map the AWT key codes (by virtual key code and location) and mouse buttons 1
 * to 3 to engine codes, drop the others, and post the presses and releases to the inbox with reused events ({@link
 * DeviceEvents}, at most {@link DeviceEvents#DEFAULT_CAPACITY} waiting for one delivery). Key repeat is not posted.
 * Their delivery, on the runtime thread, applies them to the attached {@link InputState}. The mouse is pointer {@code
 * 0}: its position is posted in device pixels of the canvas (AWT units times the scale of its graphics configuration)
 * when it moves, is dragged or enters the canvas, and converted at delivery to logical-frame pixels with the inverse of
 * the platform's current presentation geometry ({@link Platform#getPresentationGeometry()}), flagged outside beyond the
 * presented frame; leaving the canvas flags it outside at its last position (ADR-0098). When the canvas loses the
 * focus, which happens when its window loses it, every key and button held is released, with released edges at the next
 * step; a key still held counts from its next press (ADR-0099). It is the built-in device of the desktop: index {@code
 * 0}, always connected; a desktop gamepad needs a recorded dependency (ADR-0035).
 * </p>
 *
 * <p>
 * Mouse wheel (ADR-0351): a turn is posted with {@link DeviceEvents#wheel(double)} from its precise rotation
 * ({@link java.awt.event.MouseWheelEvent#getPreciseWheelRotation()}, positive toward the player), so each whole notch
 * is a press and a release of {@link com.b3dgs.lionengine.input.PointerButton#WHEEL_DOWN} or
 * {@link com.b3dgs.lionengine.input.PointerButton#WHEEL_UP}, and the fractions of a smooth wheel or a touchpad add up.
 * AWT gives no direction apart from this rotation: a horizontal turn that a system sends as a wheel event counts as a
 * vertical one.
 * </p>
 *
 * <p>
 * Threads: the constructor on the application thread, before the platform starts; {@link #attach(InputState)},
 * {@link #detach()}, {@link #isAttached()}, {@link #isAttachedTo(InputState)} and {@link #isConnected()} on the runtime
 * thread, or before the start; {@link #getIndex()} and {@link #getDroppedCount()} from any thread. The listeners stay
 * registered for the life of the canvas.
 * </p>
 *
 * @since 11.0.0
 */
public final class AwtInput implements InputDevice
{
    /** Events of the device. */
    private final DeviceEvents events;

    /**
     * Creates the keyboard and mouse of a platform, detached, and registers their listeners on its canvas.
     *
     * @param platform The platform, with the {@link AwtSurface} capability (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or the platform has no {@link AwtSurface}.
     */
    public AwtInput(Platform platform, Inbox inbox)
    {
        if (platform == null)
        {
            throw new IllegalArgumentException("Platform must not be null");
        }
        if (!platform.hasCapability(AwtSurface.class))
        {
            throw new IllegalArgumentException("Platform without AWT surface: " + platform);
        }
        events = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY, new AwtPointer(platform));
        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        final AwtListener listener = new AwtListener(canvas, events);
        canvas.setFocusTraversalKeysEnabled(false);
        canvas.addKeyListener(listener);
        canvas.addMouseListener(listener);
        canvas.addMouseMotionListener(listener);
        canvas.addMouseWheelListener(listener);
        canvas.addFocusListener(listener);
    }

    /**
     * Returns the number of presses and releases dropped because too many waited for one delivery.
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
