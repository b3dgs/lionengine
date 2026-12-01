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
package com.b3dgs.lionengine.examples.multiplayer;

/**
 * Outcome of a {@link RelevanceExample} run.
 *
 * @param serverBalls The balls of the server.
 * @param viewBalls The proxies of the viewer at the end of the view phase.
 * @param ballsInView The balls of the server within the view at that time.
 * @param proxiesCreated The proxies the viewer's factory created during the run: a ball entering the view again is
 *            created again.
 * @param reported The snapshots the server reported too large while the limit was one fragment.
 * @param reportedLimit The largest snapshot the viewer received within that limit, in bytes.
 * @param finalBalls The proxies of the viewer at the end, once every ball is relevant.
 * @param converged {@code true} if, once the server stopped its balls, the viewer held every ball at its exact
 *            position.
 * @param minimaps The minimaps the viewer received.
 * @param minimapBalls The balls counted by the last minimap.
 * @param dropped The deltas the viewer dropped for lack of baseline.
 * @since 11.0.0
 */
public record RelevanceResult(int serverBalls,
                              int viewBalls,
                              int ballsInView,
                              int proxiesCreated,
                              int reported,
                              int reportedLimit,
                              int finalBalls,
                              boolean converged,
                              int minimaps,
                              int minimapBalls,
                              int dropped)
{
    // Plain value.
}
