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
package com.b3dgs.lionengine.ui.file;

import com.b3dgs.lionengine.ui.Widget;

/**
 * Creates the widget of an entry of a file of pages, of the kind it was read with.
 */
@FunctionalInterface
interface WidgetMaker
{
    /**
     * Creates a widget.
     *
     * @param id The id of the widget.
     * @param label The label, its key replaced.
     * @param pages The pages being created, which give the pages the buttons open and what the game brings.
     * @return A new widget, in no page.
     * @throws IllegalArgumentException If the game does not give what the widget needs.
     */
    Widget create(String id, String label, PagesBuilder pages);
}
