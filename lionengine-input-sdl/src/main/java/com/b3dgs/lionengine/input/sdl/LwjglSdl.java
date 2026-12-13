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
package com.b3dgs.lionengine.input.sdl;

import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.sdl.SDL_GamepadAxisEvent;
import org.lwjgl.sdl.SDL_GamepadButtonEvent;
import org.lwjgl.sdl.SDL_GamepadDeviceEvent;

/**
 * The SDL calls of the adapter, through the SDL3 bindings of LWJGL (ADR-0121).
 *
 * <p>
 * Only the gamepad subsystem is initialized, never the video: no window is created and the gamepad thread is the one
 * that pumps the SDL events (on Linux and Windows the main thread of SDL is the one that initializes its video, and no
 * thread does). The event structure is allocated once, outside the Java heap, and read with the static accessors of
 * LWJGL, so reading an event allocates nothing. Refused when the gamepads of SDL are already initialized in the
 * process: two adapters would share one event queue.
 * </p>
 *
 * <p>
 * The two calls the gamepad thread makes in its loop, {@code SDL_WaitEventTimeout} and {@code SDL_RumbleGamepad}, are
 * the LWJGL bindings: on a Java 21 runtime, and on a later one started with {@code -Djdk.util.jar.version=21}, LWJGL
 * makes them through its JNI methods, with primitive arguments and results, so that a call allocates nothing, compiled
 * or not (ADR-0030, ADR-0393; {@code SdlGamepadsNativeTest}).
 * </p>
 */
final class LwjglSdl implements SdlBackend
{
    /** Mask of a byte read as unsigned. */
    private static final int UNSIGNED = 0xFF;

    /** Reused SDL event, allocated by {@link #init()}, freed by {@link #quit()}. */
    private SDL_Event sdlEvent;
    /** Address of {@link #sdlEvent}. */
    private long sdlEventAddress;

    /**
     * Creates the calls; SDL is initialized by {@link #init()}.
     */
    LwjglSdl()
    {
        super();
    }

    @Override
    public void init()
    {
        if (SDLInit.SDL_WasInit(SDLInit.SDL_INIT_GAMEPAD) != 0)
        {
            throw new IllegalStateException("SDL gamepads already initialized in this process");
        }
        if (!SDLInit.SDL_Init(SDLInit.SDL_INIT_GAMEPAD))
        {
            throw new IllegalStateException("SDL_Init failed: " + SDLError.SDL_GetError());
        }
        sdlEvent = SDL_Event.calloc();
        sdlEventAddress = sdlEvent.address();
    }

    @Override
    public boolean poll(SdlEvent event, int timeoutMillis)
    {
        final boolean read = SDLEvents.SDL_WaitEventTimeout(sdlEvent, timeoutMillis);
        if (read)
        {
            final long address = sdlEventAddress;
            switch (SDL_Event.ntype(address))
            {
                case SDLEvents.SDL_EVENT_GAMEPAD_ADDED ->
                    event.set(SdlEvent.ADDED, SDL_GamepadDeviceEvent.nwhich(address), 0, 0);
                case SDLEvents.SDL_EVENT_GAMEPAD_REMOVED ->
                    event.set(SdlEvent.REMOVED, SDL_GamepadDeviceEvent.nwhich(address), 0, 0);
                case SDLEvents.SDL_EVENT_GAMEPAD_BUTTON_DOWN, SDLEvents.SDL_EVENT_GAMEPAD_BUTTON_UP ->
                    event.set(SdlEvent.BUTTON,
                              SDL_GamepadButtonEvent.nwhich(address),
                              SDL_GamepadButtonEvent.nbutton(address) & UNSIGNED,
                              SDL_GamepadButtonEvent.ndown(address) ? 1 : 0);
                case SDLEvents.SDL_EVENT_GAMEPAD_AXIS_MOTION ->
                    event.set(SdlEvent.AXIS,
                              SDL_GamepadAxisEvent.nwhich(address),
                              SDL_GamepadAxisEvent.naxis(address) & UNSIGNED,
                              SDL_GamepadAxisEvent.nvalue(address));
                default -> event.set(SdlEvent.OTHER, 0, 0, 0);
            }
        }
        return read;
    }

    @Override
    public long open(int id)
    {
        return SDLGamepad.SDL_OpenGamepad(id);
    }

    @Override
    public boolean canRumble(long handle)
    {
        final int properties = SDLGamepad.SDL_GetGamepadProperties(handle);
        return properties != 0
               && SDLProperties.SDL_GetBooleanProperty(properties,
                                                       SDLGamepad.SDL_PROP_GAMEPAD_CAP_RUMBLE_BOOLEAN,
                                                       false);
    }

    @Override
    public void rumble(long handle, int low, int high, int millis)
    {
        SDLGamepad.SDL_RumbleGamepad(handle, (short) low, (short) high, millis);
    }

    @Override
    public void close(long handle)
    {
        SDLGamepad.SDL_CloseGamepad(handle);
    }

    @Override
    public void quit()
    {
        sdlEvent.free();
        sdlEvent = null;
        sdlEventAddress = 0L;
        SDLInit.SDL_Quit();
    }
}
