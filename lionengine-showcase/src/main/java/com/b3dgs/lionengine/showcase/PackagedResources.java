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

import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The resources of a game whose files are packaged with its classes (ADR-0104, ADR-0112, ADR-0140).
 *
 * <p>
 * A {@link ClassPathProvider} rooted at the folder of the game of the class given ({@link #folder(Class)}) serves every
 * file under its resource key, the path of the file relative to that folder, so that the image cache and the sound
 * caches read them as any other resource and no file is listed. A second provider, rooted at the folder
 * {@value #COMMON}, serves the files shared by every game, such as the common strings files ({@link GameStrings}), for
 * the keys the folder of the game does not have.
 * Shared by the games of the showcase.
 * </p>
 *
 * @since 11.0.0
 */
public final class PackagedResources
{
    /** The folder of the files shared by every game, in the class path. */
    public static final String COMMON = "com/b3dgs/lionengine/showcase/common";

    /** The sub-package of the application classes of a game: scenes, drawing, sounds, input, launcher. */
    public static final String APPLICATION = "app";

    /**
     * Returns the folder of the files of the game of a class, in the class path: the folder of its package, or, for a
     * class of the application sub-package {@value #APPLICATION} of a game, the folder of the package of the game, one
     * level up, where its rules and its files are.
     *
     * @param owner A class of the game.
     * @return The folder, with {@code /} separators.
     */
    public static String folder(Class<?> owner)
    {
        // The package from the class name: Class.getPackageName() is not on Android before API 34, where this class is
        // compiled with the shared game code (ADR-0145).
        final String name = owner.getName();
        final String ownPackage = name.substring(0, Math.max(0, name.lastIndexOf('.')));
        final String suffix = '.' + APPLICATION;
        final String game = ownPackage.endsWith(suffix) ? ownPackage.substring(0, ownPackage.length() - suffix.length())
                                                        : ownPackage;
        return game.replace('.', '/');
    }

    /**
     * Creates the resources of the files packaged with the game of a class.
     *
     * @param owner A class of the game, whose class loader reads the files.
     * @return The resources, served by a class-path provider rooted at {@link #folder(Class)}, then by one rooted at
     *         the common folder.
     */
    public static Resources create(Class<?> owner)
    {
        final ClassLoader loader = owner.getClassLoader();
        return new Resources(new ClassPathProvider(loader, folder(owner)), new ClassPathProvider(loader, COMMON));
    }

    /**
     * Private constructor.
     */
    private PackagedResources()
    {
        throw new UnsupportedOperationException();
    }
}
