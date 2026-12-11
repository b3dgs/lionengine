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
package com.b3dgs.lionengine.editor.inspector;

/**
 * The kind of a row of the inspector model, which tells the component that shows it (desktop-editor.md, "Widgets by
 * kind", ADR-0362): one kind per parameter type, a group and a registered object apart, plus the group of
 * alternatives, the row of an inspector an extension registers and the read-only row.
 *
 * @since 11.0.0
 */
public enum RowKind
{
    /** An {@code INTEGER}: a spinner of its step, a slider beside it with both bounds. */
    INTEGER,
    /** A {@code LONG}: a spinner of its step, a slider beside it with both bounds. */
    LONG,
    /** A {@code REAL}: a spinner of its step, its text with the decimals of the step, a slider with both bounds. */
    REAL,
    /** A {@code RANGE}: one field and a range toggle for a number, two fields for an array; its rows the two items. */
    RANGE,
    /** A {@code BOOLEAN}: a check box. */
    BOOLEAN,
    /** A {@code CHOICE}: a combo box of its values. */
    CHOICE,
    /** A {@code TEXT}: a text field with its length bounds. */
    TEXT,
    /** A {@code RESOURCE_KEY}: a text field and the list of the files under the resource root of the document. */
    RESOURCE_KEY,
    /** A {@code REGISTRY_ID}: a text field. */
    REGISTRY_ID,
    /** A {@code COLOR}: a swatch and its text {@code #RRGGBB} or {@code #AARRGGBB}. */
    COLOR,
    /** An {@code OBJECT} with a schema: its rows the rows of its members. */
    GROUP,
    /** An {@code OBJECT} registered, such as a trait: its rows the rows of the schema of its id. */
    REGISTERED,
    /** A {@code LIST}: its rows one per element; add, remove, move. */
    LIST,
    /** A {@code MAP}: its rows one per entry; add, remove, rename. */
    MAP,
    /** A {@code UNION}: a combo box of its forms; its row the value in the form written. */
    UNION,
    /** A {@code VALUE}: a multi-line JSON text. */
    VALUE,
    /** A group of alternatives: radio buttons of its alternatives; its rows the members of the one written. */
    ALTERNATIVES,
    /** The value shown by the inspector an extension registers for its schema or its type. */
    CUSTOM,
    /** A registered object whose id has no schema: shown, never changed. */
    READ_ONLY
}
