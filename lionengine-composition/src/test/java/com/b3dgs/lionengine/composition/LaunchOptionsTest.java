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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.resources.FileStorageProvider;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Tests {@link LaunchOptions}: the usual values, one value changed at a time and the refusals (ADR-0487).
 */
final class LaunchOptionsTest
{
    /** Title of the options. */
    private static final String TITLE = "Game";
    /** Logical width. */
    private static final int WIDTH = 32;
    /** Logical height. */
    private static final int HEIGHT = 16;

    /** Options under test. */
    private final LaunchOptions options = LaunchOptions.of(TITLE, WIDTH, HEIGHT);

    /**
     * Creates the test.
     */
    LaunchOptionsTest()
    {
        super();
    }

    /**
     * The usual options: a window of the logical size, the default loop, no saves, no shader file.
     */
    @Test
    void testUsual()
    {
        assertEquals(TITLE, options.title());
        assertNull(options.icon());
        assertEquals(new LogicalSize(WIDTH, HEIGHT), options.size());
        assertEquals(DisplayRequest.of(ScreenMode.WINDOWED), options.display());
        assertSame(LoopConfig.DEFAULT, options.loop());
        assertNull(options.storage());
        assertFalse(options.shaders().exists(new ResourceKey("shaders/any.frag")));
        assertNotNull(options.log());
    }

    /**
     * Each method changes one value and keeps the others.
     */
    @Test
    void testChanges()
    {
        final WindowIcon icon = WindowIcon.getEngineIcon();
        final DisplayRequest display = DisplayRequest.of(ScreenMode.FULL_WINDOW);
        final LoopConfig loop = LoopConfig.DEFAULT.withMaxFrameRate(50);
        final Resources shaders = new Resources(new MemoryProvider());
        final Log log = new Log();
        final LaunchOptions changed = options.withIcon(icon)
                                             .withDisplay(display)
                                             .withLoop(loop)
                                             .withUpdateRate(50)
                                             .withStorage("my-game")
                                             .withShaders(shaders)
                                             .withLog(log);

        assertEquals(new LaunchOptions(TITLE,
                                       icon,
                                       new LogicalSize(WIDTH, HEIGHT),
                                       display,
                                       loop.withUpdateRate(50),
                                       "my-game",
                                       shaders,
                                       log),
                     changed);
        assertEquals(options, changed.withIcon(null)
                                     .withDisplay(options.display())
                                     .withLoop(LoopConfig.DEFAULT)
                                     .withStorage(null)
                                     .withShaders(options.shaders())
                                     .withLog(options.log()));
    }

    /**
     * A missing value and a wrong size are refused.
     */
    @Test
    void testMissing()
    {
        final Log log = new Log();
        final Resources shaders = options.shaders();
        final LogicalSize size = options.size();
        final DisplayRequest display = options.display();
        assertThrows(IllegalArgumentException.class, () -> LaunchOptions.of(null, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> LaunchOptions.of(TITLE, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new LaunchOptions(TITLE, null, null, display, LoopConfig.DEFAULT, null, shaders, log));
        assertThrows(IllegalArgumentException.class,
                     () -> new LaunchOptions(TITLE, null, size, display, null, null, shaders, log));
        assertThrows(IllegalArgumentException.class, () -> options.withDisplay(null));
        assertThrows(IllegalArgumentException.class, () -> options.withLoop(null));
        assertThrows(IllegalArgumentException.class, () -> options.withUpdateRate(0));
        assertThrows(IllegalArgumentException.class, () -> options.withShaders(null));
        assertThrows(IllegalArgumentException.class, () -> options.withLog(null));
    }

    /**
     * The name of the saves follows the rule of the folder of the desktop on every front-end.
     */
    @Test
    void testStorageName()
    {
        final String longest = "a".repeat(FileStorageProvider.MAX_GAME_ID_LENGTH);
        final String tooLong = longest + "a";

        assertEquals(longest, options.withStorage(longest).storage());
        assertThrows(IllegalArgumentException.class, () -> options.withStorage(tooLong));
        assertThrows(IllegalArgumentException.class, () -> options.withStorage(""));
        assertThrows(IllegalArgumentException.class, () -> options.withStorage("My game"));
        assertThrows(IllegalArgumentException.class, () -> options.withStorage("../game"));
    }
}
