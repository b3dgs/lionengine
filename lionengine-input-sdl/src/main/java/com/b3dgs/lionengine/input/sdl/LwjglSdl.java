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

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandleProxies;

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
 * The two calls the gamepad thread makes in its loop, {@code SDL_WaitEventTimeout} and {@code SDL_RumbleGamepad}, do
 * not go through the LWJGL bindings: on JDK 25 these make each call through the foreign function API and wrap the
 * function address in a new {@link MemorySegment} per call, an object only the escape analysis of the C2 compiler
 * removes, when it inlines the whole call (ADR-0206). They are bound once by {@link #init()} to downcall handles of the
 * function addresses LWJGL resolved, with the pointers passed as 64-bit integers, so that a call allocates nothing,
 * compiled or not (ADR-0030).
 * </p>
 */
final class LwjglSdl implements SdlBackend
{
    /** Mask of a byte read as unsigned. */
    private static final int UNSIGNED = 0xFF;
    /** Error of a system whose pointers are not 64-bit integers. */
    private static final String ERROR_POINTER = "Pointers of 64 bits expected, found bytes: ";

    /**
     * Binds a native function to a call that allocates nothing: its address is wrapped once, the arguments and the
     * result are primitives. The downcall handle is a restricted method of the JDK, allowed by the native access that
     * LWJGL needs already ({@code --enable-native-access}, ADR-0121).
     *
     * @param <T> The type of the call.
     * @param type The interface of the call, of one method.
     * @param function The address of the native function.
     * @param descriptor The signature of the native function.
     * @return The call.
     */
    @SuppressWarnings("restricted")
    private static <T> T bind(Class<T> type, long function, FunctionDescriptor descriptor)
    {
        return MethodHandleProxies.asInterfaceInstance(type,
                                                       Linker.nativeLinker()
                                                             .downcallHandle(MemorySegment.ofAddress(function),
                                                                             descriptor));
    }

    /** Reused SDL event, allocated by {@link #init()}, freed by {@link #quit()}. */
    private SDL_Event sdlEvent;
    /** Address of {@link #sdlEvent}. */
    private long sdlEventAddress;
    /** {@code SDL_WaitEventTimeout}, bound by {@link #init()}. */
    private WaitEvent waitEvent;
    /** {@code SDL_RumbleGamepad}, bound by {@link #init()}. */
    private Rumble rumbleGamepad;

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
        if (ValueLayout.ADDRESS.byteSize() != Long.BYTES)
        {
            throw new IllegalStateException(ERROR_POINTER + ValueLayout.ADDRESS.byteSize());
        }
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
        waitEvent = bind(WaitEvent.class,
                         SDLEvents.Functions.WaitEventTimeout,
                         FunctionDescriptor.of(ValueLayout.JAVA_BOOLEAN, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT));
        rumbleGamepad = bind(Rumble.class,
                             SDLGamepad.Functions.RumbleGamepad,
                             FunctionDescriptor.of(ValueLayout.JAVA_BOOLEAN,
                                                   ValueLayout.JAVA_LONG,
                                                   ValueLayout.JAVA_SHORT,
                                                   ValueLayout.JAVA_SHORT,
                                                   ValueLayout.JAVA_INT));
    }

    @Override
    public boolean poll(SdlEvent event, int timeoutMillis)
    {
        final boolean read = waitEvent.call(sdlEventAddress, timeoutMillis);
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
        rumbleGamepad.call(handle, (short) low, (short) high, millis);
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
        waitEvent = null;
        rumbleGamepad = null;
        SDLInit.SDL_Quit();
    }

    /**
     * {@code bool SDL_WaitEventTimeout(SDL_Event *event, Sint32 timeoutMS)}. Public as {@link MethodHandleProxies}
     * requires, out of reach outside the package with its enclosing class.
     */
    @FunctionalInterface
    public interface WaitEvent
    {
        /**
         * Waits for the next SDL event, at most a given time, and removes it from the queue.
         *
         * @param event The address of the event structure to fill.
         * @param timeoutMillis The longest wait, in milliseconds.
         * @return {@code true} if an event was read, {@code false} if none came in time.
         */
        boolean call(long event, int timeoutMillis);
    }

    /**
     * {@code bool SDL_RumbleGamepad(SDL_Gamepad *gamepad, Uint16 low, Uint16 high, Uint32 durationMS)}. Public as
     * {@link MethodHandleProxies} requires, out of reach outside the package with its enclosing class.
     */
    @FunctionalInterface
    public interface Rumble
    {
        /**
         * Starts the rumble of a gamepad, replacing the one running.
         *
         * @param gamepad The address of the opened gamepad.
         * @param low The intensity of the heavy motor, the 16 bits read as unsigned.
         * @param high The intensity of the light motor, the 16 bits read as unsigned.
         * @param millis The duration, in milliseconds.
         * @return {@code true} if SDL started it, {@code false} if the gamepad cannot rumble.
         */
        boolean call(long gamepad, short low, short high, int millis);
    }
}
