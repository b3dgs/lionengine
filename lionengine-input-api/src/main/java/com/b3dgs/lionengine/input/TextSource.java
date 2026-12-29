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
package com.b3dgs.lionengine.input;

/**
 * What the system of a keyboard knows beside its keys, asked by {@link DeviceEvents} when the player presses the
 * shortcut of the clipboard, for the author of an adapter (REQ-IN-021, ADR-0593). Called on the platform thread of the
 * device, during {@link DeviceEvents#press(int)}.
 *
 * @since 11.0.0
 */
public interface TextSource
{
    /**
     * Returns what a key types under the layout of the player, so that the shortcuts follow the letters.
     *
     * @param code The input code of a key, never one that is not defined.
     * @return The character as {@link InputDevice#getKeyCharacter(int)} gives it, {@code null} if not known: the code
     *         is then taken as the letter.
     */
    String getKeyCharacter(int code);

    /**
     * Returns the text to paste.
     *
     * @return The text of the clipboard, {@code null} if it holds none, or if the player types no text now.
     */
    String getClipboardText();
}
