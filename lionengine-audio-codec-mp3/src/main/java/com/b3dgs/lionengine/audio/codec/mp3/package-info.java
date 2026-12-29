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
 * MP3 decoding in Java, on every platform: {@link com.b3dgs.lionengine.audio.codec.mp3.Mp3Decoder} decodes {@code .mp3}
 * files entirely or by streaming, for the short sounds and the long sounds of {@code audio-api} (ADR-0596,
 * REQ-AUDIO-002).
 *
 * <p>
 * The decoder is code of the engine, without a library: the steps of the standard (ISO/IEC 11172-3 and 13818-3), one
 * class each, and the Huffman tables as minimp3 packs them (public domain). Shared code (Java 21, dexed on Android,
 * ADR-0044): the same samples on every platform. One package: its classes are the steps of one decoding, and only the
 * decoder is public. The game registers it explicitly (ADR-0020).
 * </p>
 */
package com.b3dgs.lionengine.audio.codec.mp3;
