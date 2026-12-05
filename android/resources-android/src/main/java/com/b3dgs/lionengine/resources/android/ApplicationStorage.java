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
package com.b3dgs.lionengine.resources.android;

import android.content.Context;

import com.b3dgs.lionengine.resources.file.FileStorageProvider;

/**
 * The application storage of an Android game: the writable provider of the private files folder of the application,
 * where the game keeps its settings, save slots and bindings (ADR-0032, ADR-0189, ADR-0192, REQ-SAVE-004).
 *
 * <p>
 * The folder is {@code Context.getFilesDir()}: private to the application, not visible to other applications, and
 * removed with the application. The provider is the {@link FileStorageProvider} of {@code resources-file}, the same
 * code as on the desktop, with its atomic replace (a temporary file beside the target, forced to the device, then
 * renamed onto it), its reserved {@code .part} suffix and its threading rules: writing and deleting run on the runtime
 * thread only. A game usually saves through a {@code SaveStore} of {@code resources} over this provider, at its
 * checkpoints and on the background event of the platform, within the 200 ms the platform waits before it parks the
 * loop (ADR-0147).
 * </p>
 *
 * @since 11.0.0
 */
public final class ApplicationStorage
{
    /**
     * Gives the provider of the private files folder of the application, {@code Context.getFilesDir()}.
     *
     * <p>
     * Each call gives a new provider of the same folder; the providers keep no state but their root, so a game may
     * create one and keep it. The context may be any context of the application (an activity, the application itself):
     * they share the files folder.
     * </p>
     *
     * @param context The context of the application (never {@code null}); the provider keeps only its files folder.
     * @return The provider of the files folder.
     * @throws IllegalArgumentException If {@code context} is {@code null}, or if the files folder is not available
     *             (the system gave none, or it is not a folder and cannot be created).
     */
    public static FileStorageProvider forFilesFolder(Context context)
    {
        if (context == null)
        {
            throw new IllegalArgumentException("Missing context");
        }
        return new FileStorageProvider(context.getFilesDir());
    }

    /**
     * Private constructor.
     */
    private ApplicationStorage()
    {
        throw new UnsupportedOperationException();
    }
}
