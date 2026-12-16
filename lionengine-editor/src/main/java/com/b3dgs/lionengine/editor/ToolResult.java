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

import java.util.Base64;

/**
 * The result of a tool of the agent server (editor-agents.md decision 3, ADR-0415): a text content, JSON written on
 * one line, or a PNG image content, marked as an error when the tool refused.
 *
 * @param text The text, {@code null} for an image.
 * @param image The PNG bytes of an image in base64, {@code null} for a text.
 * @param error {@code true} if the tool refused: the text says why.
 */
record ToolResult(String text, String image, boolean error)
{
    /**
     * Creates the result of a text.
     *
     * @param text The text.
     * @return The result.
     */
    static ToolResult text(String text)
    {
        return new ToolResult(text, null, false);
    }

    /**
     * Creates the result of a refusal.
     *
     * @param message Why.
     * @return The result, marked as an error.
     */
    static ToolResult refused(String message)
    {
        return new ToolResult(message, null, true);
    }

    /**
     * Creates the result of an image.
     *
     * @param png The PNG bytes.
     * @return The result.
     */
    static ToolResult image(byte[] png)
    {
        return new ToolResult(null, Base64.getEncoder().encodeToString(png), false);
    }
}
