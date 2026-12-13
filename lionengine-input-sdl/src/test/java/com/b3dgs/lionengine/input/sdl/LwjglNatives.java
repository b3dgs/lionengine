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

import java.util.Locale;

import org.junit.jupiter.api.Assumptions;
import org.lwjgl.system.Platform;

/**
 * Tells whether LWJGL ships its natives for the system the tests run on, for the tests that load them (ADR-0395).
 *
 * <p>
 * LWJGL publishes one archive of natives per operating system and architecture, each holding its libraries under
 * {@code <system>/<architecture>/org/lwjgl/}, and the engine modules depend on every archive it publishes. It
 * publishes none for some systems the engine runs on with the AWT platform: Linux x86. A test that needs the real
 * natives calls {@link #assume()} first, so that it is skipped there and nowhere else: the check reads the class path,
 * never a list of systems, and a system whose natives fail to load still fails its tests.
 * </p>
 *
 * @since 11.0.0
 */
public final class LwjglNatives
{
    /**
     * Returns the path of the core library of LWJGL for this system in its archive of natives.
     *
     * @return The resource path, for example {@code linux/x64/org/lwjgl/liblwjgl.so}.
     */
    public static String getPath()
    {
        return Platform.get().getName().toLowerCase(Locale.ROOT)
               + "/"
               + Platform.getArchitecture().name().toLowerCase(Locale.ROOT)
               + "/org/lwjgl/"
               + System.mapLibraryName(Platform.mapLibraryNameBundled("lwjgl"));
    }

    /**
     * Tells whether the natives of LWJGL for this operating system and architecture are on the class path.
     *
     * @return {@code true} if LWJGL ships them, {@code false} if it publishes no natives for this system.
     */
    public static boolean isShipped()
    {
        return LwjglNatives.class.getClassLoader().getResource(getPath()) != null;
    }

    /**
     * Skips the calling test when LWJGL ships no natives for this system.
     *
     * @throws org.opentest4j.TestAbortedException If LWJGL ships no natives for this system.
     */
    public static void assume()
    {
        Assumptions.assumeTrue(isShipped(), () -> "LWJGL ships no natives for this system: no " + getPath());
    }

    /**
     * Not instantiable.
     */
    private LwjglNatives()
    {
        throw new UnsupportedOperationException();
    }
}
