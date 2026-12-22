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

/**
 * Resources: keys, ordered providers, opening and lifecycle of media-agnostic resources, the resource exception, the
 * saves of a game and the loader of its strings files; decoded caches belong to the consuming modules.
 *
 * <p>
 * The providers of the engine are here, as none needs a library nor a platform (ADR-0457): the files under a root
 * folder, read ({@link com.b3dgs.lionengine.resources.FileProvider}) or written with an atomic replace
 * ({@link com.b3dgs.lionengine.resources.FileStorageProvider}), the entries of a ZIP archive
 * ({@link com.b3dgs.lionengine.resources.ArchiveProvider}), the files packaged with the classes
 * ({@link com.b3dgs.lionengine.resources.ClassPathProvider}), the memory
 * ({@link com.b3dgs.lionengine.resources.MemoryProvider}) and the streams of the application
 * ({@link com.b3dgs.lionengine.resources.StreamProvider}). Only the provider of the Android assets is in its own
 * module, {@code resources-android}.
 * </p>
 */
package com.b3dgs.lionengine.resources;
