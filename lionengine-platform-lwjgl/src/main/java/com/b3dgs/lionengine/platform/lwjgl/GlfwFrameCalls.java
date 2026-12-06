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
package com.b3dgs.lionengine.platform.lwjgl;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandleProxies;

import org.lwjgl.glfw.GLFW;

/**
 * The GLFW calls of each frame, {@code glfwPollEvents}, {@code glfwWindowShouldClose} and {@code glfwSwapBuffers},
 * bound once to downcall handles (ADR-0207).
 *
 * <p>
 * They do not go through the LWJGL bindings: on JDK 25 these make each call through the foreign function API and wrap
 * the function address in a new {@link MemorySegment} per call, an object only the escape analysis of the C2 compiler
 * removes, when it inlines the whole call (ADR-0206). The calls are bound to the function addresses LWJGL resolved,
 * with the window passed as a 64-bit integer, so that a frame allocates nothing, compiled or not (ADR-0030). The
 * thread that initialized GLFW only.
 * </p>
 */
final class GlfwFrameCalls
{
    /** Error of a system whose pointers are not 64-bit integers. */
    private static final String ERROR_POINTER = "Pointers of 64 bits expected, found bytes: ";

    /**
     * Binds a native function to a call that allocates nothing: its address is wrapped once, the arguments and the
     * result are primitives. The downcall handle is a restricted method of the JDK, allowed by the native access that
     * LWJGL needs already ({@code --enable-native-access}, ADR-0124).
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

    /** {@code glfwPollEvents}. */
    private final PollEvents pollEvents;
    /** {@code glfwWindowShouldClose}. */
    private final WindowShouldClose windowShouldClose;
    /** {@code glfwSwapBuffers}. */
    private final SwapBuffers swapBuffers;

    /**
     * Binds the calls; the GLFW library is loaded, GLFW need not be initialized.
     *
     * @throws IllegalStateException If the pointers of the system are not 64-bit integers.
     */
    GlfwFrameCalls()
    {
        if (ValueLayout.ADDRESS.byteSize() != Long.BYTES)
        {
            throw new IllegalStateException(ERROR_POINTER + ValueLayout.ADDRESS.byteSize());
        }
        pollEvents = bind(PollEvents.class, GLFW.Functions.PollEvents, FunctionDescriptor.ofVoid());
        windowShouldClose = bind(WindowShouldClose.class,
                                 GLFW.Functions.WindowShouldClose,
                                 FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG));
        swapBuffers = bind(SwapBuffers.class,
                           GLFW.Functions.SwapBuffers,
                           FunctionDescriptor.ofVoid(ValueLayout.JAVA_LONG));
    }

    /**
     * Handles the pending window events, GLFW calling the callbacks of the windows.
     */
    void pollEvents()
    {
        pollEvents.call();
    }

    /**
     * Returns the close flag of a window.
     *
     * @param window The window handle.
     * @return {@code true} if the close flag is set.
     */
    boolean windowShouldClose(long window)
    {
        return windowShouldClose.call(window) != GLFW.GLFW_FALSE;
    }

    /**
     * Shows the frame drawn in a window.
     *
     * @param window The window handle.
     */
    void swapBuffers(long window)
    {
        swapBuffers.call(window);
    }

    /**
     * {@code void glfwPollEvents(void)}. Public as {@link MethodHandleProxies} requires, out of reach outside the
     * package with its enclosing class.
     */
    @FunctionalInterface
    public interface PollEvents
    {
        /**
         * Handles the pending window events.
         */
        void call();
    }

    /**
     * {@code int glfwWindowShouldClose(GLFWwindow *window)}. Public as {@link MethodHandleProxies} requires, out of
     * reach outside the package with its enclosing class.
     */
    @FunctionalInterface
    public interface WindowShouldClose
    {
        /**
         * Returns the close flag of a window.
         *
         * @param window The address of the window.
         * @return {@code GLFW_TRUE} if the flag is set, {@code GLFW_FALSE} otherwise.
         */
        int call(long window);
    }

    /**
     * {@code void glfwSwapBuffers(GLFWwindow *window)}. Public as {@link MethodHandleProxies} requires, out of reach
     * outside the package with its enclosing class.
     */
    @FunctionalInterface
    public interface SwapBuffers
    {
        /**
         * Swaps the front and back buffers of a window.
         *
         * @param window The address of the window.
         */
        void call(long window);
    }
}
