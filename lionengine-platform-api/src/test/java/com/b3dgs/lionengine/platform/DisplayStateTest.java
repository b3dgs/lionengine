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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.HqxRules;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Test {@link DisplayState}: scaling fallback, filter selection and geometry shared by the platforms (ADR-0006,
 * ADR-0046, ADR-0451, REQ-DISPLAY-007, REQ-DISPLAY-008, REQ-DISPLAY-012, REQ-FILTER-002).
 */
final class DisplayStateTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 180;
    /** Display mode in effect at the creation. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);
    /** Smaller display mode. */
    private static final DisplayMode SMALL = new DisplayMode(1280, 720, 60, 32);
    /** Smaller display mode at another refresh rate. */
    private static final DisplayMode FAST = new DisplayMode(1280, 720, 75, 32);
    /** Offered display modes. */
    private static final List<DisplayMode> MODES = List.of(MODE, FAST, SMALL);

    /**
     * Creates the state of an imaginary monitor offering no display mode.
     *
     * @return The state, without request.
     */
    private static DisplayState state()
    {
        return new DisplayState(WIDTH, HEIGHT, DisplayModePolicy.VIRTUAL, MODE);
    }

    /**
     * Creates the state of a monitor offering {@link #MODES}, in {@link #MODE}.
     *
     * @param policy Who changes the display mode.
     * @param request The initial request.
     * @return The state.
     */
    private static DisplayState state(DisplayModePolicy policy, DisplayRequest request)
    {
        final DisplayState state = new DisplayState(WIDTH, HEIGHT, policy, MODE);
        state.setDisplayModes(MODES);
        state.apply(request);
        return state;
    }

    /**
     * Creates a request without filter, scaled with {@code FIT}.
     *
     * @param screenMode The screen mode.
     * @param displayMode The display mode, {@code null} for none.
     * @return The request.
     */
    private static DisplayRequest request(ScreenMode screenMode, DisplayMode displayMode)
    {
        return new DisplayRequest(screenMode, displayMode, null, ScalingPolicy.FIT, List.of());
    }

    /**
     * Creates a request.
     *
     * @param policy The scaling policy.
     * @param filters The filters.
     * @return The request.
     */
    private static DisplayRequest request(ScalingPolicy policy, OutputFilter... filters)
    {
        return new DisplayRequest(ScreenMode.WINDOWED, null, null, policy, List.of(filters));
    }

    /**
     * Creates a backend implementing only the given filter, besides {@code NONE}.
     *
     * @param supported The supported filter.
     * @return The backend.
     */
    private static RenderBackend backend(OutputFilter supported)
    {
        return new RenderBackend()
        {
            @Override
            public TextureStore getTextureStore()
            {
                return null;
            }

            @Override
            public boolean prepare(OutputFilter filter)
            {
                return isSupported(filter);
            }

            @Override
            public boolean isSupported(OutputFilter filter)
            {
                return OutputFilter.NONE.equals(filter) || supported.equals(filter);
            }

            @Override
            public void register(CustomFilter filter)
            {
                // No custom filter in this test.
            }

            @Override
            public void registerHqx(HqxRules rules)
            {
                // HQ2X and HQ3X stay unsupported in this test.
            }

            @Override
            public List<FilterParameter> getParameters(OutputFilter filter)
            {
                return Collections.emptyList();
            }

            @Override
            public void setParameter(OutputFilter filter, String name, float value)
            {
                throw new IllegalArgumentException("No parameter in this test: " + name);
            }

            @Override
            public float getParameter(OutputFilter filter, String name)
            {
                throw new IllegalArgumentException("No parameter in this test: " + name);
            }

            @Override
            public void present(CommandBuffer commands)
            {
                // Nothing to draw.
            }
        };
    }

    /**
     * Nothing is resolved before the first request, whatever changes, and the surface starts at the logical frame size.
     */
    @Test
    void testInitial()
    {
        final DisplayState state = state();

        assertNull(state.getResult());
        assertNull(state.getGeometry());
        assertEquals(WIDTH, state.getSurfaceWidth());
        assertEquals(HEIGHT, state.getSurfaceHeight());
        assertSame(MODE, state.getDisplayMode());
        assertThrows(IllegalStateException.class, state::getScreenMode);
        assertThrows(IllegalStateException.class, state::getWindowSize);

        assertFalse(state.resize(1, 1));
        assertFalse(state.setCurrent(SMALL));
        assertFalse(state.setWindowBounds(1, 1));
        assertFalse(state.setFixedWindowSize(1, 1));
        assertNull(state.getResult());
    }

    /**
     * A sound request is not degraded, and the geometry is the scaling of the surface.
     */
    @Test
    void testResolve()
    {
        final DisplayState state = state();
        state.resize(WIDTH * 2, HEIGHT * 2);

        state.apply(request(ScalingPolicy.INTEGER));

        assertFalse(state.getResult().degraded());
        assertEquals("", state.getResult().reason());
        assertEquals(ScalingPolicy.INTEGER, state.getResult().effective().scalingPolicy());
        assertEquals(new PresentationGeometry(0, 0, WIDTH * 2, HEIGHT * 2, 2.0, 2.0), state.getGeometry());
    }

    /**
     * A logical size switch is accepted within the larger of the surface and the creation size, refused beyond, and
     * the window of a request without window size keeps the creation size (ADR-0451, REQ-DISPLAY-012).
     */
    @Test
    void testLogicalSize()
    {
        final DisplayState state = state();
        state.resize(WIDTH * 2, HEIGHT * 2);
        final LogicalSize large = new LogicalSize(WIDTH * 2, HEIGHT * 2);

        assertEquals(large, state.setLogicalSize(large));
        state.apply(request(ScalingPolicy.INTEGER));

        assertEquals(WIDTH * 2, state.getLogicalWidth());
        assertEquals(HEIGHT * 2, state.getLogicalHeight());
        assertEquals(new WindowSize(WIDTH, HEIGHT), state.getResult().effective().windowSize());
        assertEquals(new PresentationGeometry(0, 0, WIDTH * 2, HEIGHT * 2, 1.0, 1.0), state.getGeometry());
        assertEquals(large, state.setLogicalSize(new LogicalSize(WIDTH * 2 + 1, HEIGHT)));
        assertEquals(large, state.setLogicalSize(new LogicalSize(WIDTH, HEIGHT * 2 + 1)));

        state.resize(0, 0);
        final LogicalSize initial = new LogicalSize(WIDTH, HEIGHT);
        assertEquals(initial, state.setLogicalSize(initial));
        assertEquals(initial, state.setLogicalSize(large));
        assertThrows(IllegalArgumentException.class, () -> state.setLogicalSize(null));
    }

    /**
     * An {@code INTEGER} request on a surface smaller than the frame falls back to {@code FIT} and is explained after
     * the reason of the display mode.
     */
    @Test
    void testIntegerFallback()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          SMALL,
                                                          null,
                                                          ScalingPolicy.INTEGER,
                                                          List.of());
        final DisplayState state = state(DisplayModePolicy.DESKTOP, request);

        assertTrue(state.resize(WIDTH / 2, HEIGHT / 2));

        assertTrue(state.getResult().degraded());
        assertEquals(ScalingPolicy.FIT, state.getResult().effective().scalingPolicy());
        assertEquals("Display mode 1280x720 60Hz 32bits not available, 1920x1080 60Hz 32bits used; "
                     + "Display mode change needs FULL_SCREEN, the desktop mode is kept; "
                     + "INTEGER scaling falls back to FIT: the surface is smaller than the logical frame",
                     state.getResult().reason());
    }

    /**
     * The reasons are joined with one separator, whichever comes first (regression: the emptiness test of the reasons
     * called {@code CharSequence.isEmpty()}, missing on Android below API 35).
     */
    @Test
    void testReasonsJoined()
    {
        final DisplayState state = state();
        state.resize(WIDTH / 2, HEIGHT / 2);

        state.apply(request(ScalingPolicy.INTEGER, OutputFilter.CRT));
        assertEquals("INTEGER scaling falls back to FIT: the surface is smaller than the logical frame; "
                     + "Output filters not applied: no render backend attached",
                     state.getResult().reason());

        state.apply(request(ScalingPolicy.FIT, OutputFilter.CRT));
        assertEquals("Output filters not applied: no render backend attached", state.getResult().reason());

        state.apply(request(ScalingPolicy.FIT));
        assertFalse(state.getResult().degraded());
        assertEquals("", state.getResult().reason());
    }

    /**
     * Without backend a filter is not applied, once; {@code NONE} is never a reason.
     */
    @Test
    void testFilterWithoutBackend()
    {
        final DisplayState state = state();

        state.apply(request(ScalingPolicy.FIT, OutputFilter.NONE));
        assertFalse(state.getResult().degraded());

        state.apply(request(ScalingPolicy.FIT, OutputFilter.HQ2X, OutputFilter.CRT));

        assertTrue(state.getResult().effective().filters().isEmpty());
        assertEquals("Output filters not applied: no render backend attached", state.getResult().reason());
    }

    /**
     * With a backend, a supported filter is kept, a missing post filter is skipped and named; {@code NONE} is not
     * listed.
     */
    @Test
    void testFilterWithBackend()
    {
        final DisplayState state = state();
        state.setBackend(backend(OutputFilter.BILINEAR));

        state.apply(request(ScalingPolicy.FIT, OutputFilter.BILINEAR, OutputFilter.CRT));

        assertEquals(List.of(OutputFilter.BILINEAR), state.getResult().effective().filters());
        assertTrue(state.getResult().degraded());
        assertEquals("Output filter not implemented by the render backend, skipped: lionengine:crt",
                     state.getResult().reason());

        state.apply(request(ScalingPolicy.FIT, OutputFilter.NONE, OutputFilter.CRT));

        assertTrue(state.getResult().effective().filters().isEmpty());
        assertEquals("Output filter not implemented by the render backend, skipped: lionengine:crt",
                     state.getResult().reason());
    }

    /**
     * A missing scaling filter falls back along its order to the first one the backend implements, reported in the
     * chain order: {@code HQ2X} to bilinear, then to {@code NONE}; a custom scaling filter to {@code NONE} (ADR-0006,
     * ADR-0062).
     */
    @Test
    void testFilterFallback()
    {
        final DisplayState state = state();
        final OutputFilter custom = new OutputFilter("game:sharp", FilterKind.SCALING);
        final OutputFilter glow = new OutputFilter("game:glow", FilterKind.POST);
        state.setBackend(backend(OutputFilter.BILINEAR));

        state.apply(request(ScalingPolicy.FIT, OutputFilter.HQ2X, OutputFilter.CRT));

        assertEquals(List.of(OutputFilter.BILINEAR), state.getResult().effective().filters());
        assertEquals("Output filter lionengine:hq2x not implemented by the render backend, lionengine:bilinear used; "
                     + "Output filter not implemented by the render backend, skipped: lionengine:crt",
                     state.getResult().reason());

        state.setBackend(backend(glow));
        state.apply(request(ScalingPolicy.FIT, OutputFilter.HQ2X, glow));

        assertEquals(List.of(glow), state.getResult().effective().filters());
        assertEquals("Output filter lionengine:hq2x not implemented by the render backend, lionengine:none used",
                     state.getResult().reason());

        state.apply(request(ScalingPolicy.FIT, custom));

        assertTrue(state.getResult().effective().filters().isEmpty());
        assertEquals("Output filter game:sharp not implemented by the render backend, lionengine:none used",
                     state.getResult().reason());

        state.setBackend(backend(OutputFilter.HQ2X));
        state.apply(request(ScalingPolicy.FIT, OutputFilter.HQ2X));

        assertEquals(List.of(OutputFilter.HQ2X), state.getResult().effective().filters());
        assertFalse(state.getResult().degraded());
    }

    /**
     * An unsupported screen mode falls back to the first supported mode of its order, reported first among the
     * reasons, before the display mode that needs {@code FULL_SCREEN} (ADR-0006, ADR-0060).
     */
    @Test
    void testPlatformModes()
    {
        final DisplayState state = new DisplayState(WIDTH, HEIGHT, DisplayModePolicy.DESKTOP, MODE);
        state.setDisplayModes(MODES);
        state.setSupported(EnumSet.of(ScreenMode.WINDOWED));

        state.apply(request(ScreenMode.FULL_SCREEN, new DisplayMode(800, 600, 75, 32)));

        assertEquals(ScreenMode.FULL_SCREEN, state.getResult().requested().screenMode());
        assertEquals(ScreenMode.WINDOWED, state.getResult().effective().screenMode());
        assertEquals(ScreenMode.WINDOWED, state.getScreenMode());
        assertSame(MODE, state.getTarget());
        assertEquals(MODE, state.getResult().effective().displayMode());
        assertTrue(state.getResult().degraded());
        assertEquals("FULL_SCREEN not supported, WINDOWED used; "
                     + "Display mode 800x600 75Hz 32bits not available, 1920x1080 60Hz 32bits used; "
                     + "Display mode change needs FULL_SCREEN, the desktop mode is kept",
                     state.getResult().reason());

        state.apply(request(ScreenMode.WINDOWED, new DisplayMode(1920, 1080, 0, 0)));

        assertFalse(state.getResult().degraded(), "An unknown requested value is no degradation");
        assertEquals(MODE, state.getResult().effective().displayMode());
    }

    /**
     * Each requested mode falls back in the order of ADR-0006, to the first supported one; a supported mode is kept.
     */
    @Test
    void testFallbackOrders()
    {
        final DisplayState state = state();

        assertEquals(ScreenMode.FULL_SCREEN, state.selectScreenMode(ScreenMode.FULL_SCREEN));
        state.setSupported(EnumSet.of(ScreenMode.WINDOWED, ScreenMode.FULL_WINDOW));
        assertEquals(ScreenMode.FULL_WINDOW, state.selectScreenMode(ScreenMode.FULL_SCREEN));
        state.setSupported(EnumSet.of(ScreenMode.FULL_WINDOW, ScreenMode.FULL_SCREEN));
        assertEquals(ScreenMode.FULL_WINDOW, state.selectScreenMode(ScreenMode.WINDOWED));
        state.setSupported(EnumSet.of(ScreenMode.FULL_SCREEN));
        assertEquals(ScreenMode.FULL_SCREEN, state.selectScreenMode(ScreenMode.WINDOWED));
        assertEquals(ScreenMode.FULL_SCREEN, state.selectScreenMode(ScreenMode.FULL_WINDOW));
        state.setSupported(EnumSet.of(ScreenMode.WINDOWED, ScreenMode.FULL_SCREEN));
        assertEquals(ScreenMode.WINDOWED, state.selectScreenMode(ScreenMode.FULL_WINDOW));
        state.setSupported(EnumSet.of(ScreenMode.WINDOWED));
        assertEquals(ScreenMode.WINDOWED, state.selectScreenMode(ScreenMode.FULL_SCREEN));
        assertTrue(state.isSupported(ScreenMode.WINDOWED));
        assertFalse(state.isSupported(ScreenMode.FULL_WINDOW));
        final EnumSet<ScreenMode> none = EnumSet.noneOf(ScreenMode.class);
        assertThrows(IllegalArgumentException.class, () -> state.setSupported(none));
        assertThrows(IllegalArgumentException.class, () -> state.setSupported(null));
        assertThrows(IllegalArgumentException.class, () -> state.isSupported(null));
    }

    /**
     * The posted result reaches the listeners added by its delivery, in order; a listener added during the delivery
     * is called from the next one; a removed listener is not called.
     */
    @Test
    void testListeners()
    {
        final DisplayState state = state();
        final List<String> calls = new ArrayList<>();
        final InboxSpy inbox = new InboxSpy();
        final DisplayListener second = result -> calls.add("second " + result.effective().scalingPolicy());
        state.addListener(result ->
        {
            calls.add("first " + result.effective().scalingPolicy());
            state.addListener(second);
        });
        final DisplayListener removed = result -> calls.add("removed");
        state.addListener(removed);
        state.removeListener(removed);
        state.apply(request(ScalingPolicy.FIT));

        assertTrue(state.post(inbox));
        state.apply(request(ScalingPolicy.STRETCH));
        inbox.deliverAll();
        assertEquals(List.of("first FIT"), calls);
        state.post(inbox);
        inbox.deliverAll();

        assertEquals(List.of("first FIT", "first STRETCH", "second STRETCH"), calls);
        assertThrows(IllegalArgumentException.class, () -> state.addListener(null));
    }

    /**
     * With the policy {@code DESKTOP}, the target in {@code FULL_SCREEN} is the offered mode nearest to the request,
     * the current refresh rate kept when the request does not give one; the result reports the mode in effect once the
     * platform realized it, and the refusal of the system when it differs; the target is the desktop mode elsewhere
     * (ADR-0061).
     */
    @Test
    void testDesktopPolicy()
    {
        final DisplayState state = state(DisplayModePolicy.DESKTOP,
                                         request(ScreenMode.FULL_SCREEN, new DisplayMode(1300, 700, 0, 0)));
        assertEquals(SMALL, state.getTarget());
        assertEquals("Display mode 1300x700 0Hz 0bits not available, 1920x1080 60Hz 32bits used",
                     state.getResult().reason());

        assertTrue(state.setCurrent(SMALL));
        assertEquals(SMALL, state.getDisplayMode());
        assertEquals(SMALL, state.getResult().effective().displayMode());
        assertEquals("Display mode 1300x700 0Hz 0bits not available, 1280x720 60Hz 32bits used",
                     state.getResult().reason());
        assertFalse(state.setCurrent(SMALL));

        state.apply(request(ScreenMode.FULL_SCREEN, FAST));
        assertEquals(FAST, state.getTarget());
        state.setCurrent(SMALL);
        assertEquals("Display mode 1280x720 75Hz 32bits not available, 1280x720 60Hz 32bits used; "
                     + "Display mode change refused by the system, the current mode is kept",
                     state.getResult().reason());

        state.apply(request(ScreenMode.FULL_SCREEN, null));
        assertEquals(SMALL, state.getTarget());
        assertFalse(state.getResult().degraded());

        state.apply(request(ScreenMode.WINDOWED, null));
        assertEquals(MODE, state.getTarget());
        state.setCurrent(MODE);
        assertFalse(state.getResult().degraded());
        assertEquals(MODE, state.getResult().effective().displayMode());
        assertThrows(IllegalArgumentException.class, () -> state.setCurrent(null));
        assertThrows(IllegalArgumentException.class, () -> state.apply(null));
    }

    /**
     * With the policy {@code SYSTEM}, a mode is asked for in {@code FULL_SCREEN} only, and the reason tells the mode
     * asked for and the one in effect while they differ (ADR-0061, ADR-0144).
     */
    @Test
    void testSystemPolicy()
    {
        final DisplayState state = state(DisplayModePolicy.SYSTEM, request(ScreenMode.FULL_SCREEN, FAST));
        assertEquals(FAST, state.getTarget());
        assertEquals("Display mode 1280x720 75Hz 32bits not available, 1920x1080 60Hz 32bits used; "
                     + "Display mode 1280x720 75Hz 32bits not applied by the system, 1920x1080 60Hz 32bits in effect",
                     state.getResult().reason());

        assertTrue(state.setCurrent(FAST));
        assertFalse(state.getResult().degraded());

        state.apply(request(ScreenMode.FULL_WINDOW, SMALL));
        assertNull(state.getTarget());
        assertEquals("Display mode 1280x720 60Hz 32bits not available, 1280x720 75Hz 32bits used; "
                     + "Display mode change needs FULL_SCREEN, the current mode is kept",
                     state.getResult().reason());

        state.apply(request(ScreenMode.WINDOWED, null));
        assertNull(state.getTarget());
        assertFalse(state.getResult().degraded());
    }

    /**
     * With the policy {@code VIRTUAL}, the offered mode nearest to a request is in effect at once in every screen mode;
     * a mode in effect that is no longer offered gives way to the first one at the next request.
     */
    @Test
    void testVirtualPolicy()
    {
        final DisplayState state = state(DisplayModePolicy.VIRTUAL, request(ScreenMode.WINDOWED, FAST));
        assertEquals(FAST, state.getDisplayMode());
        assertEquals(FAST, state.getTarget());
        assertFalse(state.getResult().degraded());

        state.apply(request(ScreenMode.WINDOWED, new DisplayMode(1280, 800, 0, 0)));
        assertEquals("Display mode 1280x800 0Hz 0bits not available, 1280x720 75Hz 32bits used",
                     state.getResult().reason());

        state.setDisplayModes(List.of(SMALL, MODE));
        assertEquals(FAST, state.getResult().effective().displayMode());
        state.apply(request(ScreenMode.WINDOWED, null));
        assertEquals(SMALL, state.getResult().effective().displayMode());
    }

    /**
     * A resize is a change to announce when the surface, the result or the geometry changes, and only then (ADR-0459).
     */
    @Test
    void testResizeChange()
    {
        final DisplayState state = state();
        state.apply(request(ScalingPolicy.FIT));
        final EffectiveResult result = state.getResult();

        assertTrue(state.resize(WIDTH * 2, HEIGHT * 2));
        assertEquals(result, state.getResult());
        assertFalse(state.resize(WIDTH * 2, HEIGHT * 2));
        assertTrue(state.resize(WIDTH * 2 + 1, HEIGHT * 2), "The surface changed, not the geometry");
        assertThrows(IllegalArgumentException.class, () -> state.resize(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> state.resize(1, -1));
    }

    /**
     * The window size is the logical frame size when none is requested, the requested size within the bounds, and is
     * reduced to the bounds with its reason otherwise; bounds must be positive (ADR-0102).
     */
    @Test
    void testWindowSize()
    {
        final DisplayState state = state();
        assertEquals(new WindowSize(WIDTH, HEIGHT), state.selectWindowSize(null));
        final WindowSize large = new WindowSize(4000, 3000);
        assertEquals(large, state.selectWindowSize(large));

        state.setWindowBounds(1920, 1040);
        assertEquals(new WindowSize(1920, 1040), state.selectWindowSize(large));
        assertEquals(new WindowSize(1920, 900), state.selectWindowSize(new WindowSize(4000, 900)));
        assertEquals(new WindowSize(WIDTH, HEIGHT), state.selectWindowSize(new WindowSize(WIDTH, HEIGHT)));

        state.apply(new DisplayRequest(ScreenMode.WINDOWED, null, large, ScalingPolicy.FIT, List.of()));
        assertTrue(state.getResult().degraded());
        assertEquals("Window size 4000x3000 larger than the screen, 1920x1040 used", state.getResult().reason());
        assertEquals(new WindowSize(1920, 1040), state.getResult().effective().windowSize());

        state.apply(request(ScalingPolicy.FIT));
        assertFalse(state.getResult().degraded());
        assertEquals(new WindowSize(WIDTH, HEIGHT), state.getResult().effective().windowSize());
        assertThrows(IllegalArgumentException.class, () -> state.setWindowBounds(0, 1));
        assertThrows(IllegalArgumentException.class, () -> state.setWindowBounds(1, 0));
    }

    /**
     * New window bounds are a change to realize only when they change the effective window size (ADR-0102).
     */
    @Test
    void testWindowBoundsChange()
    {
        final DisplayState state = state();
        state.apply(new DisplayRequest(ScreenMode.WINDOWED,
                                       null,
                                       new WindowSize(1280, 720),
                                       ScalingPolicy.FIT,
                                       List.of()));

        assertFalse(state.setWindowBounds(1920, 1040));
        assertTrue(state.setWindowBounds(1000, 700));
        assertFalse(state.setWindowBounds(1000, 700));
        assertEquals(new WindowSize(1000, 700), state.getWindowSize());
        assertEquals("Window size 1280x720 larger than the screen, 1000x700 used", state.getResult().reason());
    }

    /**
     * A fixed window size replaces every requested one, the logical frame size included; a different requested size is
     * reported as not available; the bounds no longer apply; a new fixed size replaces the previous one (ADR-0144).
     */
    @Test
    void testFixedWindowSize()
    {
        final DisplayState state = state();
        state.setWindowBounds(100, 100);
        state.setFixedWindowSize(1080, 2205);
        assertEquals(new WindowSize(1080, 2205), state.selectWindowSize(null));
        assertEquals(new WindowSize(1080, 2205), state.selectWindowSize(new WindowSize(640, 480)));

        final List<OutputFilter> none = List.of();
        state.apply(new DisplayRequest(ScreenMode.WINDOWED, null, new WindowSize(640, 480), ScalingPolicy.FIT, none));
        assertTrue(state.getResult().degraded());
        assertEquals("Window size 640x480 not available, 1080x2205 used", state.getResult().reason());
        assertEquals(new WindowSize(1080, 2205), state.getResult().effective().windowSize());

        final WindowSize given = new WindowSize(1080, 2205);
        state.apply(new DisplayRequest(ScreenMode.WINDOWED, null, given, ScalingPolicy.FIT, none));
        assertFalse(state.getResult().degraded());
        state.apply(request(ScalingPolicy.FIT));
        assertFalse(state.getResult().degraded());
        assertEquals(new WindowSize(1080, 2205), state.getResult().effective().windowSize());

        state.setFixedWindowSize(2205, 1080);
        assertEquals(new WindowSize(2205, 1080), state.selectWindowSize(null));
        assertThrows(IllegalArgumentException.class, () -> state.setFixedWindowSize(0, 1));
        assertThrows(IllegalArgumentException.class, () -> state.setFixedWindowSize(1, -1));
        assertEquals(new WindowSize(2205, 1080), state.selectWindowSize(null));
    }

    /**
     * Resolves a full-window request of a 640 by 360 frame for a surface, as a platform does at each resize.
     *
     * @param state The state.
     * @param request The request.
     * @param width The surface width.
     * @param height The surface height.
     * @return The geometry resolved for the surface.
     */
    private static PresentationGeometry resize(DisplayState state, DisplayRequest request, int width, int height)
    {
        state.resize(width, height);
        state.apply(request);
        return state.getGeometry();
    }

    /**
     * Regression (the frame drawn at its own size on a phone, ADR-0317): a full-window {@code FIT} request made while
     * the surface is still empty, as on Android before the GL surface exists, is scaled to fill each surface the
     * platform reports afterwards, keeping the aspect and centering the remainder: the landscape phone, the same phone
     * held upright, back to landscape, and half of a split screen; the touches map back with the same scale and offset.
     */
    @Test
    void testFullWindowFillsEachSurface()
    {
        final DisplayState state = new DisplayState(640, 360, DisplayModePolicy.VIRTUAL, MODE);
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          new WindowSize(1280, 720),
                                                          ScalingPolicy.FIT,
                                                          List.of());

        assertEquals(new PresentationGeometry(0, 0, 0, 0, 1.0, 1.0), resize(state, request, 0, 0));
        assertFalse(state.getResult().degraded(), state.getResult().reason());

        final PresentationGeometry landscape = resize(state, request, 2400, 1080);
        assertEquals(new PresentationGeometry(240, 0, 1920, 1080, 3.0, 3.0), landscape);
        assertEquals(0.0, landscape.toLogicalX(240.0));
        assertEquals(320.0, landscape.toLogicalX(1200.0));
        assertEquals(180.0, landscape.toLogicalY(540.0));
        assertFalse(landscape.contains(239.0, 540.0));

        final PresentationGeometry upright = resize(state, request, 1080, 2400);
        assertEquals(new PresentationGeometry(0, 896, 1080, 608, 1.6875, 1.6875), upright);
        assertEquals(320.0, upright.toLogicalX(540.0));
        assertEquals(0.0, upright.toLogicalY(896.0));

        assertEquals(landscape, resize(state, request, 2400, 1080));
        assertEquals(new PresentationGeometry(0, 202, 1200, 675, 1.875, 1.875), resize(state, request, 1200, 1080));
        assertFalse(state.getResult().degraded(), state.getResult().reason());
        assertEquals(ScalingPolicy.FIT, state.getResult().effective().scalingPolicy());
    }

    /**
     * The cause of the defect of ADR-0317: {@code INTEGER} takes the largest whole factor, so a 640
     * by 360 frame stays at its own size on a phone held upright (1080 pixels wide, less than twice the frame) and on
     * half of a split screen, while it fills a landscape phone; the contract of ADR-0006 is kept, the frame being no
     * larger than the surface.
     */
    @Test
    void testIntegerKeepsTheFrameSizeBelowTwice()
    {
        final DisplayState state = new DisplayState(640, 360, DisplayModePolicy.VIRTUAL, MODE);
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.INTEGER,
                                                          List.of());

        assertEquals(new PresentationGeometry(240, 0, 1920, 1080, 3.0, 3.0), resize(state, request, 2400, 1080));
        assertEquals(new PresentationGeometry(220, 1020, 640, 360, 1.0, 1.0), resize(state, request, 1080, 2400));
        assertEquals(new PresentationGeometry(280, 360, 640, 360, 1.0, 1.0), resize(state, request, 1200, 1080));
        assertFalse(state.getResult().degraded(), state.getResult().reason());
        assertEquals(ScalingPolicy.INTEGER, state.getResult().effective().scalingPolicy());
    }

    /**
     * The vertical synchronization asked is in effect where the game chooses, on by default; a platform with a fixed
     * one keeps it, with a reason unless the request leaves the choice to it (ADR-0525).
     */
    @Test
    void testVerticalSync()
    {
        final DisplayRequest request = DisplayRequest.of(ScreenMode.WINDOWED);
        final DisplayState free = state(DisplayModePolicy.DESKTOP, request);
        assertEquals(VerticalSync.ON, free.getResult().effective().verticalSync());
        free.apply(request.withVerticalSync(VerticalSync.OFF));
        assertEquals(VerticalSync.OFF, free.getVerticalSync());
        assertFalse(free.getResult().degraded());
        for (final VerticalSync sync : VerticalSync.values())
        {
            assertTrue(free.isVerticalSyncSupported(sync));
        }

        final DisplayState fixed = state();
        fixed.setFixedVerticalSync(VerticalSync.OFF);
        fixed.apply(request);
        assertEquals(VerticalSync.OFF, fixed.getResult().effective().verticalSync());
        assertFalse(fixed.getResult().degraded());
        fixed.apply(request.withVerticalSync(VerticalSync.ON));
        assertEquals(VerticalSync.OFF, fixed.getVerticalSync());
        assertTrue(fixed.getResult().degraded());
        assertEquals("Vertical synchronization ON not supported, OFF used", fixed.getResult().reason());
        assertTrue(fixed.isVerticalSyncSupported(VerticalSync.DEFAULT));
        assertTrue(fixed.isVerticalSyncSupported(VerticalSync.OFF));
        assertFalse(fixed.isVerticalSyncSupported(VerticalSync.ON));
    }

    /**
     * A missing vertical synchronization is refused, and a fixed one is on or off.
     */
    @Test
    void testInvalidVerticalSync()
    {
        final DisplayState state = state();
        assertThrows(IllegalArgumentException.class, () -> state.setFixedVerticalSync(null));
        assertThrows(IllegalArgumentException.class, () -> state.setFixedVerticalSync(VerticalSync.DEFAULT));
        assertThrows(IllegalArgumentException.class, () -> state.isVerticalSyncSupported(null));
        assertThrows(IllegalStateException.class, state::getVerticalSync);
    }

    /**
     * A window size must be positive.
     */
    @Test
    void testInvalidWindowSize()
    {
        assertThrows(IllegalArgumentException.class, () -> new WindowSize(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new WindowSize(1, -1));
    }

    /**
     * A logical frame must have a positive size.
     */
    @Test
    void testInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new DisplayState(0, HEIGHT, DisplayModePolicy.VIRTUAL, MODE));
        assertThrows(IllegalArgumentException.class, () -> new DisplayState(WIDTH, -1, DisplayModePolicy.VIRTUAL, MODE));
        assertThrows(IllegalArgumentException.class, () -> new DisplayState(WIDTH, HEIGHT, null, MODE));
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayState(WIDTH, HEIGHT, DisplayModePolicy.VIRTUAL, null));
    }
}
