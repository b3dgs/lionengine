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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.IdentityHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.WheelDeviceContract;
import com.b3dgs.lionengine.platform.lwjgl.LwjglInputListener;

/**
 * Binds the {@link WheelDeviceContract} to {@link GlfwInput} over a fake of the input listener hook of the LWJGL
 * platform, without natives nor display: the platform wheel events are the scrolls GLFW gives through the hook, whose
 * vertical offset is positive away from the player (REQ-IN-009, ADR-0351).
 */
final class GlfwInputWheelTest extends WheelDeviceContract
{
    /** Listener of each device created. */
    private final Map<InputDevice, LwjglInputListener> listeners = new IdentityHashMap<>();

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        final GlfwInputFixtures.Hook hook = new GlfwInputFixtures.Hook();
        final GlfwInput input = new GlfwInput(GlfwInputFixtures.platform(), inbox, hook, GlfwInputFixtures.NAMES);
        listeners.put(input, hook.getListener());
        return input;
    }

    @Override
    protected void wheel(InputDevice device, double notches)
    {
        listeners.get(device).onScroll(0.0, -notches);
    }

    /**
     * A horizontal scroll gives no notch.
     */
    @Test
    void testHorizontalDropped()
    {
        final Action left = new Action(0, "left", ActionKind.DIGITAL);
        final InboxSpy inbox = new InboxSpy();
        final InputState state = new InputState(new BindingsBuilder().bind(left, PointerButton.WHEEL_UP)
                                                                     .bind(left, PointerButton.WHEEL_DOWN)
                                                                     .build());
        final InputDevice device = createDevice(inbox);
        device.attach(state);

        listeners.get(device).onScroll(-2.0, 0.0);
        inbox.deliverAll();
        state.advance();
        assertFalse(state.wasPressed(left));

        listeners.get(device).onScroll(-2.0, 1.0);
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasPressed(left));
        assertEquals(PointerButton.WHEEL_UP, state.getPressedCode());
    }
}
