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
package com.b3dgs.lionengine.platform;

import java.util.ArrayList;
import java.util.List;

/**
 * Fake system cursor for the tests of the code that hides the cursor of the system: it keeps the value and records
 * every request in order (ADR-0045, ADR-0277). Register it on a headless platform as the capability
 * {@link SystemCursor}.
 *
 * @since 11.0.0
 */
public final class FakeSystemCursor implements SystemCursor
{
    /** Values given, in order. */
    private final List<Boolean> requests = new ArrayList<>();
    /** Visible flag. */
    private boolean visible = true;

    /**
     * Creates a visible cursor with no request recorded.
     */
    public FakeSystemCursor()
    {
        super();
    }

    /**
     * Returns the values given to {@link #setVisible(boolean)}, in order, those that changed nothing included.
     *
     * @return A copy of the values given, empty until the first request.
     */
    public List<Boolean> getRequests()
    {
        return new ArrayList<>(requests);
    }

    @Override
    public void setVisible(boolean visible)
    {
        requests.add(Boolean.valueOf(visible));
        this.visible = visible;
    }

    @Override
    public boolean isVisible()
    {
        return visible;
    }
}
