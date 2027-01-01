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

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Opens a page in the browser of the player on the desktop, with the command of the system: {@code java.awt.Desktop}
 * would start AWT beside the window of GLFW, which macOS refuses, and knows few desktops of Linux.
 */
final class DesktopBrowser
{
    /**
     * Returns the command that opens a page.
     *
     * @param system The name of the system, the property {@code os.name}.
     * @param page The address of the page.
     * @return The command and its arguments.
     */
    static List<String> getCommand(String system, String page)
    {
        final String name = system.toLowerCase(Locale.ROOT);
        final List<String> command;
        if (name.startsWith("windows"))
        {
            command = List.of("rundll32", "url.dll,FileProtocolHandler", page);
        }
        else if (name.startsWith("mac"))
        {
            command = List.of("/usr/bin/open", page);
        }
        else
        {
            command = List.of("xdg-open", page);
        }
        return command;
    }

    /**
     * Opens a page. Nothing happens on a system without a browser.
     *
     * @param page The address of the page.
     */
    static void open(String page)
    {
        try
        {
            final ProcessBuilder builder = new ProcessBuilder(getCommand(System.getProperty("os.name"), page));
            builder.redirectErrorStream(true);
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            builder.start();
        }
        catch (final IOException exception)
        {
            System.getLogger(DesktopBrowser.class.getName())
                  .log(System.Logger.Level.WARNING, "No browser to open " + page, exception);
        }
    }

    /**
     * Private constructor.
     */
    private DesktopBrowser()
    {
        throw new UnsupportedOperationException();
    }
}
