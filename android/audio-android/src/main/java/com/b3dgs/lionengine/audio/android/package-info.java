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
 * Android audio backend: {@link com.b3dgs.lionengine.audio.android.AndroidAudioBackend} mixes the voices of the
 * engine with the software mixer of {@code audio-mixer} into one streaming {@code AudioTrack}, on its own thread, and
 * holds the audio focus of the application while its output plays (ADR-0022, ADR-0033, ADR-0037, ADR-0126,
 * REQ-AUDIO-001 to REQ-AUDIO-003); Android library module of the Gradle build under {@code android/}.
 */
package com.b3dgs.lionengine.audio.android;
