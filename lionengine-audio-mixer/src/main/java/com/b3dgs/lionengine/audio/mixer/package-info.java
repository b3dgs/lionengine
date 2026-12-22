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

/**
 * Software mixer shared by the audio backends: {@link com.b3dgs.lionengine.audio.mixer.SoftwareMixer} mixes the voices
 * of the backend SPI into one 16-bit stereo output, {@link com.b3dgs.lionengine.audio.mixer.MixLoop} runs it on the
 * mixing thread of a backend into a {@link com.b3dgs.lionengine.audio.mixer.MixOutput}, and
 * {@link com.b3dgs.lionengine.audio.mixer.MixedBackend} is the shell those backends extend (ADR-0070, ADR-0126,
 * ADR-0464, REQ-AUDIO-002).
 *
 * <p>
 * Shared code (Java 21, dexed on Android, ADR-0044): {@code audio-javasound} writes it to a Java Sound line on the
 * desktop, {@code audio-android} to an {@code AudioTrack}. It depends on {@code audio-api} only and uses no output
 * library.
 * </p>
 */
package com.b3dgs.lionengine.audio.mixer;
