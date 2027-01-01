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
package com.b3dgs.lionengine.showcase.launcher.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of the command that opens a page on each desktop system.
 */
final class DesktopBrowserTest
{
    /**
     * Creates the test.
     */
    DesktopBrowserTest()
    {
        super();
    }

    /**
     * Each system has its command, the address as its last argument.
     */
    @Test
    void testCommand()
    {
        assertEquals(List.of("rundll32", "url.dll,FileProtocolHandler", Game.PAGE),
                     DesktopBrowser.getCommand("Windows 11", Game.PAGE));
        assertEquals(List.of("/usr/bin/open", Game.PAGE), DesktopBrowser.getCommand("Mac OS X", Game.PAGE));
        assertEquals(List.of("xdg-open", Game.PAGE), DesktopBrowser.getCommand("Linux", Game.PAGE));
    }
}
