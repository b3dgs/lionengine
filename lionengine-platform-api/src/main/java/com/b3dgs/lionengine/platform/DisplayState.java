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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Display state shared by the platform implementations: the request in force, the display mode in effect, the surface
 * size, the attached render backend, the supported screen modes, the display modes, the window bounds, the display
 * listeners, and the resolution of the request into its effective result and presentation geometry (ADR-0006, ADR-0046,
 * ADR-0060, ADR-0061, ADR-0102, ADR-0144, ADR-0451, ADR-0459, REQ-DISPLAY-001, REQ-DISPLAY-002, REQ-DISPLAY-003,
 * REQ-DISPLAY-004, REQ-DISPLAY-007, REQ-DISPLAY-008, REQ-DISPLAY-011, REQ-DISPLAY-012, REQ-FILTER-002).
 *
 * <p>
 * A platform creates its state with the display mode in effect and the {@link DisplayModePolicy} of its monitor,
 * declares what it offers with {@link #setSupported(Set)} and {@link #setDisplayModes(List)}, then gives its requests
 * to {@link #apply(DisplayRequest)}. It realizes {@link #getScreenMode()}, {@link #getTarget()} and
 * {@link #getWindowSize()} on its window, and tells the state what the system did: the display mode in effect with
 * {@link #setCurrent(DisplayMode)}, the surface size with {@link #resize(int, int)}. The state resolves its request
 * again by itself at each of these changes, so {@link #getResult()} and {@link #getGeometry()} are always up to date.
 * </p>
 *
 * <p>
 * The resolution applies the screen-mode fallback (ADR-0006): {@code FULL_SCREEN} to {@code FULL_WINDOW} then
 * {@code WINDOWED}, {@code WINDOWED} to {@code FULL_WINDOW} then {@code FULL_SCREEN}, {@code FULL_WINDOW} to
 * {@code WINDOWED} then {@code FULL_SCREEN}; the window size within the bounds set with
 * {@link #setWindowBounds(int, int)}, or the one the system gives on a platform whose windows the game cannot size
 * ({@link #setFixedWindowSize(int, int)}); the scaling fallback ({@code INTEGER} to {@code FIT}); and the output
 * filters: the effective filters are those the attached backend supports, in the order requested, without {@code NONE},
 * the others being replaced or skipped. Each difference is explained in the reason of the result, joined by
 * {@code "; "}, in this order: the screen mode, a display mode that is not available, as
 * {@code "Display mode 800x600 75Hz 32bits not available, 800x600 60Hz 32bits used"}, the window size, as
 * {@code "Window size 4000x3000 larger than the screen, 1920x1040 used"}, why the display mode was not changed
 * ({@link DisplayModePolicy}), the scaling, the filters, then the vertical synchronization, as
 * {@code "Vertical synchronization ON not supported, OFF used"}. The scaling never changes the logical frame, which
 * only {@link #setLogicalSize(LogicalSize)} switches (ADR-0451).
 * </p>
 *
 * <p>
 * The platform posts each applied result to the display listeners with {@link #post(Inbox)}. Runtime thread only.
 * Not thread-safe. Contains no frontend type, so it holds for every platform.
 * </p>
 *
 * @since 11.0.0
 */
public final class DisplayState
{
    /** Separator of the reasons. */
    private static final String SEPARATOR = "; ";
    /** Reason of the scaling fallback. */
    private static final String REASON_INTEGER = "INTEGER scaling falls back to FIT: the surface is smaller than the "
                                                 + "logical frame";
    /** Start of the reason of a window size not applied. */
    private static final String REASON_WINDOW_SIZE = "Window size ";
    /** Middle of the reason of a window size reduced to the window bounds. */
    private static final String REASON_TOO_LARGE = " larger than the screen, ";
    /** Reason of a value not supported, between the requested and the effective one. */
    private static final String REASON_NOT_SUPPORTED = " not supported, ";
    /** End of the reason of a value replaced by another one. */
    private static final String REASON_USED = " used";
    /** Start of the reason of a display mode not applied. */
    private static final String REASON_DISPLAY_MODE = "Display mode ";
    /** Middle of the reason of a display mode or a window size not applied. */
    private static final String REASON_NOT_AVAILABLE = " not available, ";
    /** Reason of a display mode requested outside {@code FULL_SCREEN}, the desktop mode set back. */
    private static final String REASON_DESKTOP = "Display mode change needs FULL_SCREEN, the desktop mode is kept";
    /** Reason of a display mode requested outside {@code FULL_SCREEN}, no mode asked for. */
    private static final String REASON_CURRENT = "Display mode change needs FULL_SCREEN, the current mode is kept";
    /** Reason of a display mode change refused by the system. */
    private static final String REASON_REFUSED = "Display mode change refused by the system, the current mode is kept";
    /** Middle of the reason of a display mode the system did not set. */
    private static final String REASON_NOT_APPLIED = " not applied by the system, ";
    /** End of the reason of a display mode the system did not set. */
    private static final String REASON_IN_EFFECT = " in effect";
    /** Name of the vertical synchronization, in the message of a check and in a reason. */
    private static final String VERTICAL_SYNC_NAME = "Vertical synchronization";
    /** Fallback order after {@link ScreenMode#FULL_SCREEN} (ADR-0006). */
    private static final ScreenMode[] AFTER_FULL_SCREEN =
    {
        ScreenMode.FULL_WINDOW, ScreenMode.WINDOWED
    };
    /** Fallback order after {@link ScreenMode#WINDOWED} (ADR-0006). */
    private static final ScreenMode[] AFTER_WINDOWED =
    {
        ScreenMode.FULL_WINDOW, ScreenMode.FULL_SCREEN
    };
    /** Fallback order after {@link ScreenMode#FULL_WINDOW} (ADR-0006). */
    private static final ScreenMode[] AFTER_FULL_WINDOW =
    {
        ScreenMode.WINDOWED, ScreenMode.FULL_SCREEN
    };
    /** Name of the argument in the message of a check. */
    private static final String LOGICAL_SIZE_NAME = "Logical size";
    /** Name of the argument in the message of a check. */
    private static final String CURRENT_DISPLAY_MODE_NAME = "Current display mode";

    /**
     * Formats a window size for a reason: {@code "1920x1040"}.
     *
     * @param size The window size (never {@code null}).
     * @return The text.
     */
    private static String format(WindowSize size)
    {
        return size.width() + "x" + size.height();
    }

    /** Display modes offered by the platform. */
    private final DisplayModes displayModes = new DisplayModes();
    /** Output filters of the attached render backend. */
    private final FilterSelection filters = new FilterSelection();
    /** Logical frame width given at creation, the window width of a request without window size. */
    private final int initialWidth;
    /** Logical frame height given at creation, the window height of a request without window size. */
    private final int initialHeight;
    /** Who changes the display mode. */
    private final DisplayModePolicy policy;
    /** Display mode in effect at the creation. */
    private final DisplayMode desktop;
    /** Current logical frame width in pixels. */
    private int logicalWidth;
    /** Current logical frame height in pixels. */
    private int logicalHeight;
    /** Surface width in device pixels. */
    private int surfaceWidth;
    /** Surface height in device pixels. */
    private int surfaceHeight;
    /** Largest window content width in device pixels. */
    private int maxWindowWidth = Integer.MAX_VALUE;
    /** Largest window content height in device pixels. */
    private int maxWindowHeight = Integer.MAX_VALUE;
    /** Window size the system gives, {@code null} if the platform sizes its windows. */
    private WindowSize fixedWindowSize;
    /** Display listeners, in the order they were added; replaced, never modified, so a delivery keeps its own. */
    private DisplayListener[] listeners = PlatformListeners.NO_DISPLAY_LISTENER;
    /** Screen modes the platform supports, never empty. */
    private Set<ScreenMode> supported = EnumSet.allOf(ScreenMode.class);
    /** The only vertical synchronization of the platform, {@code null} if the game chooses. */
    private VerticalSync fixedVerticalSync;
    /** Display mode in effect. */
    private DisplayMode current;
    /** Request in force, {@code null} until the first one. */
    private DisplayRequest request;
    /** {@code true} once the platform realized the request. */
    private boolean realized;
    /** Last result, {@code null} until the first request. */
    private EffectiveResult result;
    /** Last presentation geometry, {@code null} until the first request. */
    private PresentationGeometry geometry;

    /**
     * Creates a state whose surface has the logical frame size, without request: every screen mode is supported and no
     * display mode is offered until the platform sets them, before its first request.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param policy Who changes the display mode of the monitor (never {@code null}).
     * @param current The display mode in effect, the desktop mode of {@link DisplayModePolicy#DESKTOP} (never
     *            {@code null}).
     * @throws IllegalArgumentException If a size is not positive, or {@code policy} or {@code current} is {@code null}.
     */
    public DisplayState(int logicalWidth, int logicalHeight, DisplayModePolicy policy, DisplayMode current)
    {
        Checks.positive(logicalWidth, logicalHeight, LOGICAL_SIZE_NAME);
        Checks.notNull(policy, "Display mode policy");
        Checks.notNull(current, CURRENT_DISPLAY_MODE_NAME);
        initialWidth = logicalWidth;
        initialHeight = logicalHeight;
        this.policy = policy;
        this.current = current;
        desktop = current;
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        surfaceWidth = logicalWidth;
        surfaceHeight = logicalHeight;
    }

    /**
     * Sets the screen modes the platform supports (ADR-0060), all of them by default; takes effect at the next change
     * of the state, usually the first request.
     *
     * @param modes The supported modes, at least one; copied (never {@code null}).
     * @throws IllegalArgumentException If the set is {@code null} or empty.
     */
    public void setSupported(Set<ScreenMode> modes)
    {
        if (modes == null || modes.isEmpty())
        {
            throw new IllegalArgumentException("At least one screen mode must be supported");
        }
        supported = EnumSet.copyOf(modes);
    }

    /**
     * Sets the only vertical synchronization of a platform where the game cannot choose it (ADR-0525): the game chooses
     * by default; takes effect at the next change of the state, usually the first request.
     *
     * @param sync {@link VerticalSync#ON} or {@link VerticalSync#OFF} (never {@code null}).
     * @throws IllegalArgumentException If {@code sync} is {@code null} or {@link VerticalSync#DEFAULT}.
     */
    public void setFixedVerticalSync(VerticalSync sync)
    {
        Checks.notNull(sync, VERTICAL_SYNC_NAME);
        if (sync == VerticalSync.DEFAULT)
        {
            throw new IllegalArgumentException("A fixed vertical synchronization is ON or OFF");
        }
        fixedVerticalSync = sync;
    }

    /**
     * Sets the display modes the platform offers (ADR-0061): copied in the given order, duplicates removed, the first
     * occurrence kept; takes effect at the next change of the state, usually the first request. On an imaginary
     * monitor ({@link DisplayModePolicy#VIRTUAL}) whose mode in effect is not among them, the first one is in effect
     * from the next request on.
     *
     * @param modes The display modes (never {@code null}, not empty, no {@code null} element).
     * @throws IllegalArgumentException If {@code modes} is {@code null}, empty or holds {@code null}.
     */
    public void setDisplayModes(List<DisplayMode> modes)
    {
        displayModes.set(modes);
    }

    /**
     * Sets the request in force, resolved at once with the display mode in effect: the platform then realizes
     * {@link #getScreenMode()}, {@link #getTarget()} and {@link #getWindowSize()}, and gives the mode the system set to
     * {@link #setCurrent(DisplayMode)}.
     *
     * @param request The request (never {@code null}).
     * @throws IllegalArgumentException If {@code request} is {@code null}.
     */
    public void apply(DisplayRequest request)
    {
        Checks.notNull(request, "Display request");
        this.request = request;
        realized = false;
        if (policy == DisplayModePolicy.VIRTUAL)
        {
            final List<DisplayMode> offered = displayModes.get();
            if (!offered.isEmpty() && !offered.contains(current))
            {
                current = offered.get(0);
            }
            current = selectDisplayMode(request.displayMode());
        }
        resolve();
    }

    /**
     * Sets the display mode in effect, once the platform realized the request in force or when the system changed it.
     *
     * @param mode The display mode in effect (never {@code null}).
     * @return {@code true} if the result, the surface or the geometry changed, to be announced with
     *         {@link #post(Inbox)}.
     * @throws IllegalArgumentException If {@code mode} is {@code null}.
     */
    public boolean setCurrent(DisplayMode mode)
    {
        Checks.notNull(mode, CURRENT_DISPLAY_MODE_NAME);
        current = mode;
        realized = true;
        return resolve();
    }

    /**
     * Sets the surface size.
     *
     * @param width The surface width in device pixels (not negative).
     * @param height The surface height in device pixels (not negative).
     * @return {@code true} if the surface, the result or the geometry changed, to be announced with
     *         {@link #post(Inbox)}; {@code false} before the first request.
     * @throws IllegalArgumentException If a size is negative.
     */
    public boolean resize(int width, int height)
    {
        if (width < 0 || height < 0)
        {
            throw new IllegalArgumentException("Negative surface size: " + width + 'x' + height);
        }
        final boolean changed = width != surfaceWidth || height != surfaceHeight;
        surfaceWidth = width;
        surfaceHeight = height;
        final boolean resolved = resolve();
        return request != null && (changed || resolved);
    }

    /**
     * Switches the logical frame size (ADR-0451, REQ-DISPLAY-012): accepted when each side fits in the larger of the
     * surface and the logical frame given at creation, refused otherwise, the current size being kept. The window size
     * of a request without one stays the logical frame size given at creation.
     *
     * @param size The requested logical size (never {@code null}).
     * @return The logical size applied: {@code size} when accepted, the current size when refused.
     * @throws IllegalArgumentException If {@code size} is {@code null}.
     */
    public LogicalSize setLogicalSize(LogicalSize size)
    {
        Checks.notNull(size, LOGICAL_SIZE_NAME);
        final boolean fitsWidth = size.width() <= Math.max(surfaceWidth, initialWidth);
        if (fitsWidth && size.height() <= Math.max(surfaceHeight, initialHeight))
        {
            logicalWidth = size.width();
            logicalHeight = size.height();
            resolve();
            return size;
        }
        return new LogicalSize(logicalWidth, logicalHeight);
    }

    /**
     * Sets the largest content a {@link ScreenMode#WINDOWED} window can have on the monitor (ADR-0102), not bounded
     * by default.
     *
     * @param width The largest content width in device pixels (positive).
     * @param height The largest content height in device pixels (positive).
     * @return {@code true} if the effective window size changed, to be realized by the platform; {@code false} before
     *         the first request.
     * @throws IllegalArgumentException If a size is not positive.
     */
    public boolean setWindowBounds(int width, int height)
    {
        Checks.positive(width, height, "Window size");
        final EffectiveResult previous = result;
        maxWindowWidth = width;
        maxWindowHeight = height;
        resolve();
        return previous != null && !previous.effective().windowSize().equals(getWindowSize());
    }

    /**
     * Sets the window size the system gives to a {@link ScreenMode#WINDOWED} window, on a platform whose windows the
     * game cannot size, such as a phone (ADR-0144): every request then resolves to it, and a different requested size
     * is reported as {@code "Window size 640x480 not available, 1080x2205 used"}. Not set by default; the platform
     * calls it again when the system changes the size.
     *
     * @param width The window content width in device pixels (positive).
     * @param height The window content height in device pixels (positive).
     * @return {@code true} if the result changed, to be announced with {@link #post(Inbox)}; {@code false} before the
     *         first request.
     * @throws IllegalArgumentException If a size is not positive.
     */
    public boolean setFixedWindowSize(int width, int height)
    {
        Checks.positive(width, height, "Fixed window size");
        fixedWindowSize = new WindowSize(width, height);
        return resolve();
    }

    /**
     * Sets the render backend that implements the output filters.
     *
     * @param backend The backend (never {@code null}).
     */
    public void setBackend(RenderBackend backend)
    {
        filters.setBackend(backend);
        resolve();
    }

    /**
     * Adds a display listener, for {@link Platform#addDisplayListener(DisplayListener)}.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If the listener is {@code null}.
     */
    public void addListener(DisplayListener listener)
    {
        Checks.notNull(listener, "Display listener");
        listeners = PlatformListeners.added(listeners, listener);
    }

    /**
     * Removes a display listener, for {@link Platform#removeDisplayListener(DisplayListener)}; no effect if it was not
     * added.
     *
     * @param listener The listener.
     */
    public void removeListener(DisplayListener listener)
    {
        listeners = PlatformListeners.removed(listeners, listener);
    }

    /**
     * Posts the current result to the inbox (ADR-0060): at its delivery, on the runtime thread, the listeners added by
     * then are called in order with it, over a snapshot, so a listener added or removed during the delivery takes
     * effect after it. Called by the platform at the frame boundary where it applies a request, and after a change it
     * is told of ({@link #resize(int, int)}, {@link #setCurrent(DisplayMode)}, {@link #setFixedWindowSize(int, int)}).
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @return {@code true} if the inbox accepted the event; the result stays readable either way.
     */
    public boolean post(Inbox inbox)
    {
        final EffectiveResult posted = result;
        return inbox.post(() ->
        {
            final DisplayListener[] snapshot = listeners;
            for (final DisplayListener listener : snapshot)
            {
                listener.onDisplayChanged(posted);
            }
        });
    }

    /**
     * Tells whether the platform supports a screen mode.
     *
     * @param mode The screen mode (never {@code null}).
     * @return {@code true} if supported.
     * @throws IllegalArgumentException If the mode is {@code null}.
     */
    public boolean isSupported(ScreenMode mode)
    {
        Checks.notNull(mode, "Screen mode");
        return supported.contains(mode);
    }

    /**
     * Tells whether the platform supports a vertical synchronization (ADR-0525).
     *
     * @param sync The vertical synchronization (never {@code null}).
     * @return {@code true} if supported, always for {@link VerticalSync#DEFAULT}.
     * @throws IllegalArgumentException If {@code sync} is {@code null}.
     */
    public boolean isVerticalSyncSupported(VerticalSync sync)
    {
        Checks.notNull(sync, VERTICAL_SYNC_NAME);
        return sync == VerticalSync.DEFAULT || fixedVerticalSync == null || sync == fixedVerticalSync;
    }

    /**
     * Returns the screen mode applied for a requested one: the requested mode if supported, otherwise the first
     * supported mode of its fallback order (ADR-0006).
     *
     * @param requested The requested mode (never {@code null}).
     * @return The effective mode, always a supported one.
     */
    ScreenMode selectScreenMode(ScreenMode requested)
    {
        ScreenMode selected = requested;
        if (!supported.contains(requested))
        {
            final ScreenMode[] order = switch (requested)
            {
                case FULL_SCREEN -> AFTER_FULL_SCREEN;
                case WINDOWED -> AFTER_WINDOWED;
                case FULL_WINDOW -> AFTER_FULL_WINDOW;
            };
            selected = order[supported.contains(order[0]) ? 0 : 1];
        }
        return selected;
    }

    /**
     * Selects the offered display mode nearest to a requested one (ADR-0061).
     *
     * @param requested The requested display mode, {@code null} to keep the one in effect.
     * @return The selected display mode, the one in effect if none is requested or offered.
     */
    DisplayMode selectDisplayMode(DisplayMode requested)
    {
        return displayModes.select(requested, current);
    }

    /**
     * Returns the window size applied for a requested one (ADR-0102, ADR-0144): the fixed window size if the platform
     * set one; otherwise the logical frame size given at creation if none is requested (ADR-0451), or the requested
     * size with each side reduced to the window bounds.
     *
     * @param requested The requested window size, {@code null} for the logical frame size.
     * @return The effective window size (never {@code null}).
     */
    WindowSize selectWindowSize(WindowSize requested)
    {
        final WindowSize selected;
        if (fixedWindowSize != null)
        {
            selected = fixedWindowSize;
        }
        else if (requested == null)
        {
            selected = new WindowSize(initialWidth, initialHeight);
        }
        else if (requested.width() <= maxWindowWidth && requested.height() <= maxWindowHeight)
        {
            selected = requested;
        }
        else
        {
            selected = new WindowSize(Math.min(requested.width(), maxWindowWidth),
                                      Math.min(requested.height(), maxWindowHeight));
        }
        return selected;
    }

    /**
     * Resolves the request in force into the result and the geometry; does nothing before the first request.
     *
     * @return {@code true} if the result or the geometry changed.
     */
    private boolean resolve()
    {
        if (request == null)
        {
            return false;
        }
        final StringJoiner reasons = new StringJoiner(SEPARATOR);
        final ScreenMode screenMode = selectScreenMode(request.screenMode());
        if (screenMode != request.screenMode())
        {
            reasons.add(request.screenMode() + REASON_NOT_SUPPORTED + screenMode + REASON_USED);
        }
        if (isModeMissed())
        {
            reasons.add(REASON_DISPLAY_MODE + DisplayModes.format(request.displayMode()) + REASON_NOT_AVAILABLE
                        + DisplayModes.format(current) + REASON_USED);
        }
        final WindowSize windowSize = selectWindowSize(request.windowSize());
        addWindowReason(reasons, windowSize);
        addModeReason(reasons);
        final ScalingPolicy scaling = PresentationGeometry.getApplied(request.scalingPolicy(),
                                                                      logicalWidth,
                                                                      logicalHeight,
                                                                      surfaceWidth,
                                                                      surfaceHeight);
        if (scaling != request.scalingPolicy())
        {
            reasons.add(REASON_INTEGER);
        }
        final List<OutputFilter> chain = filters.select(request.filters(), reasons);
        final VerticalSync sync = getVerticalSync();
        if (!isVerticalSyncSupported(request.verticalSync()))
        {
            reasons.add(VERTICAL_SYNC_NAME + ' ' + request.verticalSync() + REASON_NOT_SUPPORTED + sync + REASON_USED);
        }
        final String reason = reasons.toString();
        final DisplayRequest effective = new DisplayRequest(screenMode, current, windowSize, scaling, chain, sync);
        return update(new EffectiveResult(request, effective, !reason.isEmpty(), reason),
                      PresentationGeometry.of(scaling, logicalWidth, logicalHeight, surfaceWidth, surfaceHeight));
    }

    /**
     * Keeps a new resolution.
     *
     * @param resolved The result.
     * @param presented The presentation geometry.
     * @return {@code true} if one of them differs from the previous one.
     */
    private boolean update(EffectiveResult resolved, PresentationGeometry presented)
    {
        final boolean changed = !resolved.equals(result) || !presented.equals(geometry);
        result = resolved;
        geometry = presented;
        return changed;
    }

    /**
     * Tells whether the request in force has a display mode that the mode in effect does not match.
     *
     * @return {@code true} if the requested mode is missed.
     */
    private boolean isModeMissed()
    {
        return request.displayMode() != null && !DisplayModes.matches(request.displayMode(), current);
    }

    /**
     * Adds the reason of a window size that differs from the requested one, if any.
     *
     * @param reasons The reasons, completed.
     * @param effective The effective window size.
     */
    private void addWindowReason(StringJoiner reasons, WindowSize effective)
    {
        final WindowSize size = request.windowSize();
        if (size != null && !effective.equals(size))
        {
            final String why = fixedWindowSize == null ? REASON_TOO_LARGE : REASON_NOT_AVAILABLE;
            reasons.add(REASON_WINDOW_SIZE + format(size) + why + format(effective) + REASON_USED);
        }
    }

    /**
     * Adds the reason why the display mode was not changed, if any.
     *
     * @param reasons The reasons, completed.
     */
    private void addModeReason(StringJoiner reasons)
    {
        final DisplayMode target = getTarget();
        final boolean kept = target == null || target.equals(current);
        if (policy == DisplayModePolicy.SYSTEM && !kept)
        {
            reasons.add(REASON_DISPLAY_MODE + DisplayModes.format(target) + REASON_NOT_APPLIED
                        + DisplayModes.format(current) + REASON_IN_EFFECT);
        }
        else if (policy != DisplayModePolicy.VIRTUAL && isModeMissed())
        {
            addMissedReason(reasons, kept);
        }
    }

    /**
     * Adds the reason why the mode in effect does not match the requested one, if the screen mode or a refusal of the
     * system explains it.
     *
     * @param reasons The reasons, completed.
     * @param kept {@code true} if the mode in effect is the one to realize.
     */
    private void addMissedReason(StringJoiner reasons, boolean kept)
    {
        if (getScreenMode() != ScreenMode.FULL_SCREEN)
        {
            reasons.add(policy == DisplayModePolicy.DESKTOP ? REASON_DESKTOP : REASON_CURRENT);
        }
        else if (realized && !kept)
        {
            reasons.add(REASON_REFUSED);
        }
    }

    /**
     * Returns the request in force.
     *
     * @return The request.
     * @throws IllegalStateException If no request was applied.
     */
    private DisplayRequest getRequest()
    {
        if (request == null)
        {
            throw new IllegalStateException("No display request applied");
        }
        return request;
    }

    /**
     * Returns the display mode the platform must realize for the request in force: in {@link ScreenMode#FULL_SCREEN}
     * the offered mode nearest to the request, or the one in effect if none is requested; in the other screen modes, as
     * the {@link DisplayModePolicy} tells, the desktop mode, none or the one in effect.
     *
     * @return The display mode, {@code null} if the platform must ask for none.
     * @throws IllegalStateException If no request was applied.
     */
    public DisplayMode getTarget()
    {
        final boolean fullScreen = getScreenMode() == ScreenMode.FULL_SCREEN;
        return switch (policy)
        {
            case DESKTOP -> fullScreen ? selectDisplayMode(request.displayMode()) : desktop;
            case SYSTEM -> fullScreen ? selectDisplayMode(request.displayMode()) : null;
            case VIRTUAL -> current;
        };
    }

    /**
     * Returns the screen mode the platform must realize for the request in force.
     *
     * @return The effective screen mode, a supported one (never {@code null}).
     * @throws IllegalStateException If no request was applied.
     */
    public ScreenMode getScreenMode()
    {
        return selectScreenMode(getRequest().screenMode());
    }

    /**
     * Returns the window size the platform must realize for the request in force.
     *
     * @return The effective window size in device pixels, used in {@link ScreenMode#WINDOWED} (never {@code null}).
     * @throws IllegalStateException If no request was applied.
     */
    public WindowSize getWindowSize()
    {
        return selectWindowSize(getRequest().windowSize());
    }

    /**
     * Returns the vertical synchronization the platform must realize for the request in force.
     *
     * @return {@link VerticalSync#ON} or {@link VerticalSync#OFF}.
     * @throws IllegalStateException If no request was applied.
     */
    public VerticalSync getVerticalSync()
    {
        VerticalSync sync = getRequest().verticalSync();
        if (fixedVerticalSync != null)
        {
            sync = fixedVerticalSync;
        }
        else if (sync == VerticalSync.DEFAULT)
        {
            sync = VerticalSync.ON;
        }
        return sync;
    }

    /**
     * Returns the display mode in effect.
     *
     * @return The mode given last to {@link #setCurrent(DisplayMode)}, the one given at creation before (never
     *         {@code null}).
     */
    public DisplayMode getDisplayMode()
    {
        return current;
    }

    /**
     * Returns the display modes the platform offers.
     *
     * @return The display modes, unmodifiable, in the order set, empty until set.
     */
    public List<DisplayMode> getDisplayModes()
    {
        return displayModes.get();
    }

    /**
     * Returns the current logical frame width.
     *
     * @return The width in pixels (positive).
     */
    public int getLogicalWidth()
    {
        return logicalWidth;
    }

    /**
     * Returns the current logical frame height.
     *
     * @return The height in pixels (positive).
     */
    public int getLogicalHeight()
    {
        return logicalHeight;
    }

    /**
     * Returns the surface width.
     *
     * @return The surface width in device pixels.
     */
    public int getSurfaceWidth()
    {
        return surfaceWidth;
    }

    /**
     * Returns the surface height.
     *
     * @return The surface height in device pixels.
     */
    public int getSurfaceHeight()
    {
        return surfaceHeight;
    }

    /**
     * Returns the effective result of the request in force.
     *
     * @return The result, {@code null} before the first request.
     */
    public EffectiveResult getResult()
    {
        return result;
    }

    /**
     * Returns the presentation geometry.
     *
     * @return The geometry, {@code null} before the first request.
     */
    public PresentationGeometry getGeometry()
    {
        return geometry;
    }
}
