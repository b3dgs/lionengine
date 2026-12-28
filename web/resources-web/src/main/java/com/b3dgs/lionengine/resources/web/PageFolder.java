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

import org.teavm.jso.JSBody;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.typedarrays.ArrayBuffer;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * Folder of the server beside the page.
 */
final class PageFolder implements FileSource
{
    /**
     * Asks the server for a file.
     *
     * @param folder The folder, relative to the page.
     * @param path The path of the file under it.
     * @return Its content, later, {@code null} if the server does not give it.
     */
    @JSBody(params =
    {
        "folder", "path"
    }, script = """
        var url = folder + '/' + path.split('/').map(encodeURIComponent).join('/');
        return fetch(url).then(function(response) {
            return response.ok ? response.arrayBuffer() : null;
        }).catch(function() {
            return null;
        });
        """)
    private static native JSPromise<ArrayBuffer> fetch(String folder, String path);

    /** Folder, relative to the page. */
    private final String folder;

    /**
     * Creates the folder.
     *
     * @param folder The folder, relative to the page.
     */
    PageFolder(String folder)
    {
        super();
        this.folder = folder;
    }

    @Override
    public byte[] read(String path) throws IOException
    {
        final ArrayBuffer content = fetch(folder, path).await();
        if (content == null)
        {
            throw new IOException("Not given by the server: " + folder + '/' + path);
        }
        return new Int8Array(content).copyToJavaArray();
    }
}
