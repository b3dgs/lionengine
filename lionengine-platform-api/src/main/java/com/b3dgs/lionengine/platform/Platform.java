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
package com.b3dgs.lionengine.platform;

import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * The platform object: window or surface, loop thread, lifecycle and focus events, capabilities and display state
 * (ADR-0008, ADR-0018, ADR-0020, ADR-0031, ADR-0040, ADR-0046, ADR-0121, ADR-0146, ADR-0451, ADR-0459, REQ-FE-001,
 * REQ-RT-008, REQ-PLATFORM-002).
 *
 * <p>
 * The application creates the platform with its configuration (logical frame size, initial display request, log
 * sink), wires its modules explicitly (nothing is discovered), then calls {@link #start(LoopDriver, Inbox)}.
 * Implementations: {@code platform-awt} and {@code platform-lwjgl} on desktop, {@code platform-android}, and the
 * headless platform of {@code test-support}.
 * </p>
 *
 * <p>
 * Threads: before the start, every method, {@link #start(LoopDriver, Inbox)} included, is called on the thread that
 * creates the platform; once started, on the runtime thread. The platform's own threads only post
 * {@link PlatformEvent}s to the inbox and call {@link com.b3dgs.lionengine.LoopControl} requests.
 * </p>
 *
 * @since 11.0.0
 */
public interface Platform
{
    /**
     * Returns a capability of this platform, a typed contract defined in an {@code *-api} module or in the
     * implementation module (for example {@code AwtSurface}). Comparing class literals is not reflection.
     *
     * @param <T> The capability type.
     * @param type The capability type (never {@code null}).
     * @return The capability, {@code null} if this platform does not support it.
     */
    <T> T getCapability(Class<T> type);

    /**
     * Tells whether this platform supports a capability.
     *
     * @param type The capability type (never {@code null}).
     * @return {@code true} if {@link #getCapability(Class)} returns a capability for this type.
     */
    default boolean hasCapability(Class<?> type)
    {
        return getCapability(type) != null;
    }

    /**
     * Creates the window or surface and runs the loop on the thread this platform requires, by calling
     * {@link LoopDriver#iterate()} while the loop runs. Whether this call returns at once or blocks until the loop
     * stops is documented by each implementation.
     *
     * @param driver The game loop (never {@code null}).
     * @param inbox The inbox of the loop, to which platform events are posted (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the platform is already started.
     */
    void start(LoopDriver driver, Inbox inbox);

    /**
     * Attaches the render backend, before the start (ADR-0020, ADR-0046): the platform asks it which output filters it
     * implements, and skips and reports the others in its effective result. Attaching another backend replaces the
     * previous one. Without a backend, no filter is applied and this is reported.
     *
     * @param backend The render backend (never {@code null}).
     * @throws IllegalArgumentException If {@code backend} is {@code null}.
     * @throws IllegalStateException If the platform is started.
     */
    void attach(RenderBackend backend);

    /**
     * Returns the loading worker pool owned by this platform: 2 workers on desktop and 1 on Android by default,
     * {@code 0} meaning synchronous.
     *
     * @return The worker pool (never {@code null}).
     */
    WorkerPool getWorkerPool();

    /**
     * Adds a close listener; one listener returning {@code false} vetoes a close request. A listener added during a
     * delivery takes effect after it.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    void addCloseListener(CloseListener listener);

    /**
     * Removes a close listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void removeCloseListener(CloseListener listener);

    /**
     * Adds a display listener, called on the runtime thread at the inbox delivery that follows each applied display
     * request, and each change of the surface size, of the presentation geometry or of the effective result
     * (ADR-0060, ADR-0459). Listeners are called in the order they were added; a listener added or removed during a
     * delivery takes effect after it. Nothing is delivered before the start.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    void addDisplayListener(DisplayListener listener);

    /**
     * Removes a display listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void removeDisplayListener(DisplayListener listener);

    /**
     * Adds a focus listener, called on the runtime thread at the inbox delivery of each
     * {@link PlatformEvent.Kind#FOCUS_GAINED} and {@link PlatformEvent.Kind#FOCUS_LOST} event of this platform
     * (ADR-0121). Listeners are called in the order they were added; a listener added or removed during a delivery
     * takes effect after it. Nothing is delivered before the start.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    void addFocusListener(FocusListener listener);

    /**
     * Removes a focus listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void removeFocusListener(FocusListener listener);

    /**
     * Adds a lifecycle listener, called on the runtime thread at the inbox delivery of each
     * {@link PlatformEvent.Kind#BACKGROUND} and {@link PlatformEvent.Kind#FOREGROUND} event of this platform, once the
     * platform applied it: the loop paused on the background, resumed on the foreground (ADR-0146, REQ-PLATFORM-002).
     * Listeners are called in the order they were added; a listener added or removed during a delivery takes effect
     * after it (REQ-RT-002). Nothing is delivered before the start, and a platform posts a foreground event only
     * after a background event.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    void addLifecycleListener(LifecycleListener listener);

    /**
     * Removes a lifecycle listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void removeLifecycleListener(LifecycleListener listener);

    /**
     * Tells whether the platform can apply a screen mode (ADR-0060). The answer does not change while the platform
     * lives, and at least one mode is supported. A request for another mode falls back following the order of
     * ADR-0006, reported in the effective result.
     *
     * @param mode The screen mode (never {@code null}).
     * @return {@code true} if the platform applies this mode.
     * @throws IllegalArgumentException If {@code mode} is {@code null}.
     */
    boolean isSupported(ScreenMode mode);

    /**
     * Tells whether the platform can apply a vertical synchronization (ADR-0525). The answer does not change while the
     * platform lives; {@link VerticalSync#DEFAULT} is always supported. A request for another one is applied as
     * {@link VerticalSync#DEFAULT}, reported in the effective result.
     *
     * @param sync The vertical synchronization (never {@code null}).
     * @return {@code true} if the platform applies it.
     * @throws IllegalArgumentException If {@code sync} is {@code null}.
     */
    boolean isVerticalSyncSupported(VerticalSync sync);

    /**
     * Returns the display modes of the default monitor this platform can select (ADR-0043, ADR-0061). The list does
     * not change while the platform lives, holds at least one mode and no duplicate. A requested display mode that is
     * not listed is replaced by the nearest listed one (ADR-0006), reported in the effective result.
     *
     * @return The display modes, unmodifiable, in the order the system reports them (never {@code null}, never
     *         empty).
     */
    List<DisplayMode> getDisplayModes();

    /**
     * Requests display settings. Never blocks the update step and never throws for a missing capability: the change
     * is applied at the next frame boundary, best effort, and its {@link EffectiveResult} is delivered through the
     * inbox to the display listeners; an unsupported screen mode falls back, and a display mode that is not listed is
     * replaced by the nearest listed one (ADR-0006, ADR-0060, ADR-0061). A second request before the frame boundary
     * replaces the first: to change one setting, start from {@link #getDisplayRequest()}, which gives the first
     * (ADR-0459).
     *
     * @param request The requested settings (never {@code null}).
     * @throws IllegalArgumentException If {@code request} is {@code null}.
     */
    void apply(DisplayRequest request);

    /**
     * Returns the last request given, at the creation or to {@link #apply(DisplayRequest)}, applied already or not: the
     * settings the player asked for, which a settings menu copies with one value changed (ADR-0459).
     *
     * @return The last request (never {@code null}).
     */
    DisplayRequest getDisplayRequest();

    /**
     * Returns the effective result of the last applied request; a request still waiting for its frame boundary is not
     * in it yet ({@link #getDisplayRequest()}).
     *
     * @return The current effective result (never {@code null}).
     */
    EffectiveResult getEffectiveResult();

    /**
     * Returns where the logical frame is currently presented on the output surface.
     *
     * @return The current presentation geometry (never {@code null}).
     */
    PresentationGeometry getPresentationGeometry();

    /**
     * Switches the logical frame size, between two scenes, without recreating the platform (ADR-0451,
     * REQ-DISPLAY-012). Applied at once, on the runtime thread: {@link #getLogicalWidth()}, {@link #getLogicalHeight()}
     * and the {@link #getPresentationGeometry() presentation geometry} (so the pointer and touch mapping) follow it,
     * and the render backend presents its next frame at that size, with its output filters and capture. The window, the
     * display mode, the screen mode and the requested display settings do not change: a {@link ScreenMode#WINDOWED}
     * request without window size keeps the window of the logical frame size given at creation.
     *
     * <p>
     * A size is accepted when it fits in the larger of the surface and the logical frame given at creation, side by
     * side; a larger size is refused and the current size is kept, so a game learns from the answer which frame to
     * draw. The surface is that of the opened window from the first iteration of the loop on, so the first scene can
     * ask when it is entered (ADR-0459). When the size changes, the effective result is posted to the display
     * listeners. Call it between two frames: in the update step, or in the render callback before the frame is written
     * into its command buffer, which the game then sizes to the applied size ({@link
     * com.b3dgs.lionengine.render.CommandBuffer#resize(int, int)}), so that no frame mixes both sizes.
     * </p>
     *
     * @param size The requested logical size (never {@code null}).
     * @return The logical size applied: {@code size} when accepted, the current size when refused (never
     *         {@code null}).
     * @throws IllegalArgumentException If {@code size} is {@code null}.
     * @since 11.0.0
     */
    LogicalSize setLogicalSize(LogicalSize size);

    /**
     * Returns the width of the logical frame: the size given at creation, or the last one applied by
     * {@link #setLogicalSize(LogicalSize)}.
     *
     * @return The logical frame width in pixels (positive).
     */
    int getLogicalWidth();

    /**
     * Returns the height of the logical frame: the size given at creation, or the last one applied by
     * {@link #setLogicalSize(LogicalSize)}.
     *
     * @return The logical frame height in pixels (positive).
     */
    int getLogicalHeight();

    /**
     * Returns the width of the output surface.
     *
     * @return The surface width in device pixels (not negative).
     */
    int getSurfaceWidth();

    /**
     * Returns the height of the output surface.
     *
     * @return The surface height in device pixels (not negative).
     */
    int getSurfaceHeight();
}
