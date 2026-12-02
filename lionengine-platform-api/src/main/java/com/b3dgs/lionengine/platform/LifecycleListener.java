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

/**
 * Observes the application going to the background and coming back to the foreground on a {@link Platform}: called
 * on the runtime thread, at the inbox delivery of each {@link PlatformEvent.Kind#BACKGROUND} and
 * {@link PlatformEvent.Kind#FOREGROUND} event the platform posts, once the platform applied the event: the loop is
 * paused on the background and resumed on the foreground (ADR-0018, ADR-0031, ADR-0146, REQ-PLATFORM-002).
 *
 * <p>
 * A game pauses its audio (the background audio pause of {@code composition}), saves its state or ends a network
 * session when the application goes to the background. The two events reach the listeners in the order they happened,
 * each once: {@code true} is told only after {@code false}, never at the start. On Android the background is told
 * before the activity's {@code onPause} returns, unless the loop could not deliver it in time (ADR-0146).
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface LifecycleListener
{
    /**
     * Called when the application goes to the background or comes back to the foreground.
     *
     * @param foreground {@code false} when the application went to the background, {@code true} when it came back.
     */
    void onForegroundChanged(boolean foreground);
}
