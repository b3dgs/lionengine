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
package com.b3dgs.lionengine.audio.javasound;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioBackendContract;
import com.b3dgs.lionengine.audio.mixer.ManualOutput;

/**
 * Binding of the {@link AudioBackendContract} suite on the {@link JavaSoundBackend} with its mixing thread, on a
 * {@link ManualOutput} instead of the line, headless (ADR-0045, ADR-0070, REQ-AUDIO-002, REQ-AUDIO-009).
 *
 * <p>
 * The ends are posted from the mixing thread and the streams are pulled on it, as on the line; only the device is
 * replaced, so that the suite runs in every build.
 * </p>
 */
final class JavaSoundBackendThreadContractTest extends AudioBackendContract
{
    /** The output of the backend of the running test. */
    private ManualOutput output;

    @Override
    protected AudioBackend createBackend(InboxSpy inbox)
    {
        output = new ManualOutput(JavaSoundBackend.BUFFER_FRAMES);
        final AudioBackend backend = new JavaSoundBackend(inbox, JavaSoundBackend.DEFAULT_MAX_VOICES, output);
        output.awaitFirstWrite();
        return backend;
    }

    @Override
    protected void advance(AudioBackend backend, int frames)
    {
        output.advanceFrames(frames);
    }
}
