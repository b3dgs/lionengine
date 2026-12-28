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
package com.b3dgs.lionengine.resources.web;

import java.io.IOException;

/**
 * Where {@link WebFiles} reads its files: the server of the page, or a test.
 */
@FunctionalInterface
interface FileSource
{
    /**
     * Reads a file, the calling Java thread waiting for it.
     *
     * @param path The path of the file under the folder.
     * @return Its content.
     * @throws IOException If the server does not give it.
     */
    byte[] read(String path) throws IOException;
}
