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
package com.b3dgs.lionengine.input.web;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.AdapterDevice;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.PointerConversion;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.web.WebPlatform;

/**
 * Keys, mouse, touches and gamepads of the web platform: the keys, the mouse and the touches as one
 * {@link InputDevice}, and one device per gamepad slot (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-008,
 * REQ-PLATFORM-009, ADR-0545).
 *
 * <p>
 * Created before the start of the loop. The mouse is pointer {@code 0}; so is the first finger, which is the left
 * button too, the next ones being the next pointers. The keys are named by their place on the keyboard; the game gets
 * every key while the canvas has the focus, but the browser keeps its own shortcuts ({@code Ctrl}, {@code Alt} and the
 * system key with another one, {@code F5}, {@code F11}, {@code F12}). A gamepad is one with the standard mapping of the
 * browser, which tells it once a button is pressed; its motors turn where the browser drives them. The loss of the
 * focus releases everything. {@link #getKeyCharacter(int)} knows every key in a browser that tells the layout of the
 * keyboard, and the keys already pressed in the others. The on-screen keyboard and the input method type and compose
 * while the text entry of the platform is started (ADR-0550), and what the player pastes comes with them (ADR-0593).
 * </p>
 *
 * @since 11.0.0
 */
public final class WebInput extends AdapterDevice implements Gamepads, AutoCloseable
{
    /**
     * Told the character of each key.
     */
    @JSFunctor
    private interface LayoutListener extends JSObject
    {
        /**
         * Called for a key.
         *
         * @param name The name of its place.
         * @param text The character it types.
         */
        void onKey(String name, String text);
    }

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
     * Asks the browser for the layout of the keyboard, where it tells it.
     *
     * @param listener Told each key, later.
     */
    @JSBody(params = "listener", script = """
        if (navigator.keyboard && navigator.keyboard.getLayoutMap) {
            navigator.keyboard.getLayoutMap().then(function(layout) {
                layout.forEach(function(text, name) {
                    listener(name, text);
                });
            }, function() { });
        }
        """)
    private static native void readLayout(LayoutListener listener);

    /**
     * Creates the events of the keys, the mouse and the touches, once the arguments are checked.
     *
     * @param platform The platform.
     * @param inbox The inbox of the loop.
     * @return The events.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    private static DeviceEvents createEvents(WebPlatform platform, Inbox inbox)
    {
        Checks.notNull(platform, "Platform");
        return new DeviceEvents(inbox, new Conversion(platform));
    }

    /** Platform. */
    private final WebPlatform platform;
    /** Characters of the keys. */
    private final KeyLabels labels = new KeyLabels();
    /** Gamepads. */
    private final WebGamepads gamepads;
    /** Listener of the platform. */
    private final WebRouter router;

    /**
     * Creates the devices and listens to the platform.
     *
     * @param platform The platform (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public WebInput(WebPlatform platform, Inbox inbox)
    {
        this(platform, inbox, createEvents(platform, inbox));
    }

    /**
     * Creates the devices over the events of the keys, the mouse and the touches.
     *
     * @param platform The platform.
     * @param inbox The inbox of the loop.
     * @param events The events.
     */
    private WebInput(WebPlatform platform, Inbox inbox, DeviceEvents events)
    {
        super(events);
        this.platform = platform;
        events.setTextSource(new WebTextSource(this));
        gamepads = new WebGamepads(inbox, new BrowserPads());
        router = new WebRouter(events, gamepads, labels);
        platform.addInputListener(router);
        readLayout(labels::learn);
    }

    @Override
    public int getGamepadCount()
    {
        return WebGamepads.SLOTS;
    }

    @Override
    public InputDevice getGamepad(int slot)
    {
        return gamepads.getDevice(slot);
    }

    @Override
    public String getKeyCharacter(int code)
    {
        // Checks the code.
        InputCodes.getShortName(code);
        return labels.get(code);
    }

    @Override
    public long getDroppedCount()
    {
        return super.getDroppedCount() + gamepads.getDroppedCount();
    }

    /**
     * Stops listening to the platform.
     */
    @Override
    public void close()
    {
        platform.removeInputListener(router);
    }
}
