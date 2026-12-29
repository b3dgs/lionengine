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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeWindowAppearance;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.showcase.bog.app.BogAndBone;
import com.b3dgs.lionengine.showcase.coast.app.CopperCoast;
import com.b3dgs.lionengine.showcase.colonnade.MoonlitColonnade;
import com.b3dgs.lionengine.showcase.fell.app.CrimsonFell;
import com.b3dgs.lionengine.showcase.hollow.app.GrimHollow;
import com.b3dgs.lionengine.showcase.meadow.app.FoxHop;
import com.b3dgs.lionengine.showcase.nebula.app.StarMoth;
import com.b3dgs.lionengine.showcase.rally.app.NeonRally;
import com.b3dgs.lionengine.showcase.reef.app.PearlPuff;
import com.b3dgs.lionengine.showcase.ridge.app.WindfallRidge;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link GameIcon} and of the title and the icon set by {@link DesktopLauncher}: each game has its own 64 by
 * 64 icon, set with its title on a platform with a window, a platform without one left alone (REQ-PLATFORM-003,
 * ADR-0187).
 */
final class GameIconTest
{
    /** Side of the icons, in pixels. */
    private static final int SIDE = 64;
    /** A class of each game. */
    private static final List<Class<?>> GAMES = List.of(NeonRally.class,
                                                        PearlPuff.class,
                                                        FoxHop.class,
                                                        StarMoth.class,
                                                        GrimHollow.class,
                                                        BogAndBone.class,
                                                        MoonlitColonnade.class,
                                                        CopperCoast.class,
                                                        CrimsonFell.class,
                                                        WindfallRidge.class);

    /**
     * Creates a headless platform.
     *
     * @return The platform.
     */
    private static HeadlessPlatform create()
    {
        return new HeadlessPlatform(SIDE,
                                    SIDE,
                                    new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, List.of()),
                                    new Log().getSink());
    }

    /**
     * Creates the test.
     */
    GameIconTest()
    {
        super();
    }

    /**
     * Each game has a 64 by 64 icon, transparent in its rounded corner and opaque in its middle, unlike the others and
     * the engine icon.
     */
    @Test
    void testIcons()
    {
        final List<int[]> seen = new ArrayList<>();
        seen.add(WindowIcon.getEngineIcon().getPixels());
        for (final Class<?> game : GAMES)
        {
            final WindowIcon icon = GameIcon.load(game);
            final int[] pixels = icon.getPixels();

            assertEquals(SIDE, icon.getWidth(), game.getName());
            assertEquals(SIDE, icon.getHeight(), game.getName());
            assertEquals(0, pixels[0] >>> 24, game.getName());
            assertEquals(0xFF, pixels[SIDE * SIDE / 2 + SIDE / 2] >>> 24, game.getName());
            for (final int[] other : seen)
            {
                assertNotEquals(Arrays.hashCode(other), Arrays.hashCode(pixels), game.getName());
            }
            seen.add(pixels);
        }
    }

    /**
     * A package without icon is refused.
     */
    @Test
    void testMissing()
    {
        assertThrows(ResourceException.class, () -> GameIcon.load(GameIconTest.class));
    }

    /**
     * The launch sets the title and the icon of the options on a platform with a window, and leaves a platform without one alone.
     */
    @Test
    void testSetIcon()
    {
        final HeadlessPlatform platform = create();
        final FakeWindowAppearance appearance = new FakeWindowAppearance();
        platform.setCapability(WindowAppearance.class, appearance);
        final WindowIcon icon = GameIcon.load(GAMES.get(0));

        final LaunchOptions options = DesktopLauncher.createOptions(NeonRally.TITLE,
                                                                    platform.getLogicalWidth(),
                                                                    platform.getLogicalHeight(),
                                                                    icon);
        final RecordingBackend renderer = new RecordingBackend();
        new GameLaunch(options, platform, renderer, System::nanoTime);

        assertEquals("Neon Rally", appearance.getTitle());
        assertSame(icon, appearance.getIcon());
        final HeadlessPlatform bare = create();
        assertDoesNotThrow(() -> new GameLaunch(options, bare, renderer, System::nanoTime));
    }
}
