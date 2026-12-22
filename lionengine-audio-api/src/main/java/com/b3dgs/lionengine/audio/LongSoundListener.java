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
package com.b3dgs.lionengine.audio;

/**
 * Listener of the end of a long sound, set on its handle with {@link LongSound#setListener(LongSoundListener)}
 * (ADR-0018, ADR-0068, ADR-0072, ADR-0464, REQ-AUDIO-008).
 *
 * <p>
 * Called on the runtime thread, at the inbox delivery of the end of the voice, whoever plays the sound: the game with
 * {@link Audio#play(LongSound)} or a {@link Playlist}, before the playlist goes on. A sound that the game stops or
 * releases, by itself, by its voice or with its playlist, does not call it.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface LongSoundListener
{
    /**
     * Notifies that the sound ended: it played to its end, its {@link LongSound#fadeOut(double)} reached silence, or
     * its stream failed. It no longer plays, so the listener may play it again or release it.
     *
     * @param sound The sound.
     * @param failure The failure that ended it, {@code null} at a normal end: a {@link
     *            com.b3dgs.lionengine.resources.ResourceException} if its resource could not be read, or an {@link
     *            AudioDecodingException} whose message starts with the key of the sound.
     */
    void onEnded(LongSound sound, RuntimeException failure);
}
