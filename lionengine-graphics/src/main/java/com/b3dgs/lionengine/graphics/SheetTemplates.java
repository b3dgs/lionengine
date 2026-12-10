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
package com.b3dgs.lionengine.graphics;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * Reading of the {@code templates} of a sprite sheet definition: named color mappings from key colors to target
 * colors, written {@code #RRGGBB} (opaque) or {@code #AARRGGBB}, read as {@link ColorMapping} values (ADR-0026,
 * ADR-0032, ADR-0033, ADR-0057, REQ-SHEET-003, REQ-SPRITE-005).
 *
 * <p>
 * The templates are read through the map {@link SheetDefinition#TEMPLATES}: its keys are colors, which the parameter
 * checks and gives as {@code #AARRGGBB}, refusing a key color given twice in another form, and its {@code comment}
 * members are skipped (REQ-EDIT-002, ADR-0339).
 * </p>
 */
final class SheetTemplates
{
    /** Length of a color without alpha, {@code #RRGGBB}. */
    private static final int RGB_LENGTH = 7;
    /** Length of a color with alpha, {@code #AARRGGBB}. */
    private static final int ARGB_LENGTH = 9;
    /** Radix of the color digits. */
    private static final int HEXADECIMAL = 16;
    /** Alpha of a color written without alpha: opaque. */
    private static final int OPAQUE = 0xFF000000;
    /** First character of a color. */
    private static final char HASH = '#';

    /**
     * Tells whether a text is a color, {@code #RRGGBB} or {@code #AARRGGBB}.
     *
     * @param text The text.
     * @return {@code true} if it is a color.
     */
    static boolean isColor(String text)
    {
        final int length = text.length();
        boolean color = (length == RGB_LENGTH || length == ARGB_LENGTH) && text.charAt(0) == HASH;
        for (int i = 1; color && i < length; i++)
        {
            color = Character.digit(text.charAt(i), HEXADECIMAL) >= 0;
        }
        return color;
    }

    /**
     * Returns the color of a text already checked by {@link #isColor(String)}.
     *
     * @param text The text, {@code #RRGGBB} or {@code #AARRGGBB}.
     * @return The color, packed {@code 0xAARRGGBB}; opaque for {@code #RRGGBB}.
     */
    static int parseColor(String text)
    {
        final int value = (int) Long.parseLong(text.substring(1), HEXADECIMAL);
        final int color;
        if (text.length() == RGB_LENGTH)
        {
            color = OPAQUE | value;
        }
        else
        {
            color = value;
        }
        return color;
    }

    /**
     * Reads and checks the templates of a definition, if any.
     *
     * @param sheet The configuration of the definition.
     * @return The templates by name, in the order of the file, unmodifiable; empty if none.
     * @throws DefinitionException If a template is not valid: a color is not valid, or a key color is given twice.
     */
    static Map<String, ColorMapping> read(Configuration sheet)
    {
        final Map<String, ColorMapping> result = new LinkedHashMap<>();
        for (final Map.Entry<String, Map<String, Integer>> template : SheetDefinition.TEMPLATES.read(sheet)
                                                                                                .entrySet())
        {
            ColorMapping mapping = ColorMapping.NONE;
            for (final Map.Entry<String, Integer> color : template.getValue().entrySet())
            {
                mapping = mapping.with(parseColor(color.getKey()), color.getValue().intValue());
            }
            result.put(template.getKey(), mapping);
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * Private constructor.
     */
    private SheetTemplates()
    {
        throw new UnsupportedOperationException();
    }
}
