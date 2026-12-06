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
package com.b3dgs.lionengine.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * A listener recording its calls as {@code focused:<id>}, {@code activated:<id>}, {@code changed:<id>} and
 * {@code back:<id of the first widget of the page>} texts.
 */
final class Recorder implements UiListener
{
    /** The calls, in order. */
    private final List<String> calls = new ArrayList<>();

    /**
     * Creates a listener without calls.
     */
    Recorder()
    {
        super();
    }

    /**
     * Returns the calls and forgets them.
     *
     * @return The calls since the last read, in order.
     */
    List<String> take()
    {
        final List<String> taken = List.copyOf(calls);
        calls.clear();
        return taken;
    }

    @Override
    public void onFocused(Widget widget)
    {
        calls.add("focused:" + widget.getId());
    }

    @Override
    public void onActivated(Widget widget)
    {
        calls.add("activated:" + widget.getId());
    }

    @Override
    public void onChanged(Widget widget)
    {
        calls.add("changed:" + widget.getId());
    }

    @Override
    public void onBack(Page page)
    {
        calls.add("back:" + page.getWidgets().get(0).getId());
    }
}
