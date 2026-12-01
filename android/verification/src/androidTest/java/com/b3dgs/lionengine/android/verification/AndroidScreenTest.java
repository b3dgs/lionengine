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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Screen modes and display modes of the Android platform on a device (ADR-0144, REQ-DISPLAY-001 to REQ-DISPLAY-003,
 * REQ-DISPLAY-008, REQ-DISPLAY-011): every screen mode supported and realized at a frame boundary, the windowed one
 * showing the system bars (a smaller surface) with the window size the system gives, the full-screen ones hiding them;
 * the display modes of the device listed with the mode in effect among them; a mode requested in {@code FULL_SCREEN}
 * replaced by the nearest listed one and the mode in effect reported; a mode requested outside {@code FULL_SCREEN}
 * reported as kept; each applied request posted to the display listener.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidScreenTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Frames presented after a change before it is checked. */
    private static final int SETTLE = 4;
    /** A display mode no device lists. */
    private static final DisplayMode MISSING = new DisplayMode(1, 1, 999, DisplayMode.UNKNOWN);

    /**
     * Creates a request without window size, scaled to fit, without filter.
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
     * Fills the frame: a white square.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    private static void fill(TextureStore textures, CommandBuffer commands)
    {
        commands.add(textures.create(1, 1, new int[]
        {
            0xFFFFFFFF
        }), 0, 0, 1, 1).position(8.0F, 8.0F).scale(8.0F, 8.0F);
    }

    /**
     * Applies a request and waits until its screen mode is in effect and a few frames were presented after it.
     *
     * @param game The game.
     * @param request The request.
     * @return {@code true} if the request was applied before the limit.
     */
    private static boolean applyAndWait(SurfaceGame game, DisplayRequest request)
    {
        final int posted = game.posted.size();
        game.apply(request);
        final boolean applied = SurfaceGame.waitFor(() -> game.posted.size() > posted
                                                          && request.equals(game.result.requested()));
        final int frames = game.frames.get();
        return applied && SurfaceGame.waitFor(() -> game.frames.get() >= frames + SETTLE);
    }

    /**
     * Tells whether the window size of the effective result is the surface size.
     *
     * @param game The game.
     * @return {@code true} if the window size is the size of the surface.
     */
    private static boolean isWindowSize(SurfaceGame game)
    {
        final WindowSize size = game.result.effective().windowSize();
        return size.width() == game.surfaceWidth && size.height() == game.surfaceHeight;
    }

    /**
     * Describes the surface and the result of the game, for the message of a failed check.
     *
     * @param game The game.
     * @return The surface size and the effective result.
     */
    private static String describe(SurfaceGame game)
    {
        return "Surface " + game.surfaceWidth + 'x' + game.surfaceHeight + ", " + game.result;
    }

    /**
     * Creates the test.
     */
    public AndroidScreenTest()
    {
        super();
    }

    /**
     * Every screen mode is supported and kept: {@code WINDOWED} shows the system bars, so the surface is smaller than
     * in {@code FULL_WINDOW}, and its window size is the surface the system gives; {@code FULL_SCREEN} hides them again.
     */
    @Test
    public void testScreenModes()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH,
                                                 HEIGHT,
                                                 request(ScreenMode.FULL_WINDOW, null),
                                                 AndroidScreenTest::fill);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            for (final ScreenMode mode : ScreenMode.values())
            {
                assertTrue(mode.name(), game.platform.isSupported(mode));
            }
            assertEquals(ScreenMode.FULL_WINDOW, game.result.effective().screenMode());
            final int fullWidth = game.surfaceWidth;
            final int fullHeight = game.surfaceHeight;

            assertTrue(applyAndWait(game, request(ScreenMode.WINDOWED, null)));
            final int fullArea = fullWidth * fullHeight;
            final boolean smaller = SurfaceGame.waitFor(() -> game.surfaceWidth * game.surfaceHeight < fullArea);
            assertTrue(describe(game) + " not smaller than " + fullWidth + 'x' + fullHeight, smaller);
            assertTrue(describe(game), SurfaceGame.waitFor(() -> isWindowSize(game)));
            final EffectiveResult windowed = game.result;
            assertEquals(ScreenMode.WINDOWED, windowed.effective().screenMode());
            assertFalse(windowed.reason(), windowed.degraded());

            final DisplayRequest small = new DisplayRequest(ScreenMode.WINDOWED,
                                                            null,
                                                            new WindowSize(WIDTH, HEIGHT),
                                                            ScalingPolicy.FIT,
                                                            List.of());
            assertTrue(applyAndWait(game, small));
            assertTrue(game.result.reason(), game.result.reason().startsWith("Window size 64x48 not available, "));

            assertTrue(applyAndWait(game, request(ScreenMode.FULL_SCREEN, null)));
            final boolean full = SurfaceGame.waitFor(() -> game.surfaceWidth == fullWidth
                                                           && game.surfaceHeight == fullHeight);
            assertTrue(describe(game) + " not " + fullWidth + 'x' + fullHeight, full);
            assertEquals(ScreenMode.FULL_SCREEN, game.result.effective().screenMode());
            assertFalse(game.result.reason(), game.result.degraded());
        }
    }

    /**
     * The display modes are those of the device, the mode in effect among them; in {@code FULL_SCREEN} a mode no device
     * lists is replaced by the nearest listed one and the mode in effect reported; outside {@code FULL_SCREEN} the mode
     * is kept with its reason.
     */
    @Test
    public void testDisplayModes()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH,
                                                 HEIGHT,
                                                 request(ScreenMode.FULL_SCREEN, null),
                                                 AndroidScreenTest::fill);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final List<DisplayMode> modes = game.platform.getDisplayModes();
            assertFalse(modes.isEmpty());
            final DisplayMode current = game.result.effective().displayMode();
            assertTrue(current + " not in " + modes, modes.contains(current));
            assertFalse(game.result.reason(), game.result.degraded());

            assertTrue(applyAndWait(game, request(ScreenMode.FULL_SCREEN, MISSING)));
            final EffectiveResult replaced = game.result;
            assertTrue(replaced.reason(), replaced.reason().startsWith("Display mode 1x1 999Hz 0bits not available, "));
            assertTrue(modes.contains(replaced.effective().displayMode()));

            assertTrue(applyAndWait(game, request(ScreenMode.FULL_WINDOW, MISSING)));
            assertTrue(game.result.reason(),
                       game.result.reason().endsWith("Display mode change needs FULL_SCREEN, the current mode is kept"));
            assertTrue(modes.contains(game.result.effective().displayMode()));
        }
    }
}
