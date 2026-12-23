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
package com.b3dgs.lionengine.editor;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * The result of a tool of the agent server (editor-agents.md, "The tools", ADR-0415): a text content, JSON written on
 * one line, then PNG image contents, marked as an error when the tool refused. The tool {@code playtest} gives its
 * report then its pictures (ADR-0421).
 *
 * @param text The text, {@code null} for an image alone.
 * @param images The PNG bytes of the images in base64, in order, after the text (never {@code null}).
 * @param error {@code true} if the tool refused: the text says why.
 * @param notes The notes for the agent, each a text after the images: a file changed on the disk (never {@code null}).
 */
record ToolResult(String text, List<String> images, boolean error, List<String> notes)
{
    /**
     * Adds notes to the result.
     *
     * @param added The notes.
     * @return The result with these notes.
     */
    ToolResult withNotes(List<String> added)
    {
        return new ToolResult(text, images, error, List.copyOf(added));
    }

    /**
     * Creates the result of a text.
     *
     * @param text The text.
     * @return The result.
     */
    static ToolResult text(String text)
    {
        return new ToolResult(text, List.of(), false, List.of());
    }

    /**
     * Creates the result of a refusal.
     *
     * @param message Why.
     * @return The result, marked as an error.
     */
    static ToolResult refused(String message)
    {
        return new ToolResult(message, List.of(), true, List.of());
    }

    /**
     * Creates the result of an image.
     *
     * @param png The PNG bytes.
     * @return The result.
     */
    static ToolResult image(byte[] png)
    {
        return new ToolResult(null, List.of(Base64.getEncoder().encodeToString(png)), false, List.of());
    }

    /**
     * Creates the result of a text followed by images.
     *
     * @param text The text.
     * @param pngs The PNG bytes of the images, in order.
     * @return The result.
     */
    static ToolResult text(String text, List<byte[]> pngs)
    {
        final List<String> images = new ArrayList<>();
        for (final byte[] png : pngs)
        {
            images.add(Base64.getEncoder().encodeToString(png));
        }
        return new ToolResult(text, List.copyOf(images), false, List.of());
    }
}
