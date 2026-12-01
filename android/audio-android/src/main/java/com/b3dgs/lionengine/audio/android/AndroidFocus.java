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
package com.b3dgs.lionengine.audio.android;

import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;

/**
 * Audio focus of the application through the {@code AudioManager}: a request for {@code AUDIOFOCUS_GAIN} with the
 * attributes of the track, through {@code AudioFocusRequest} from API 26 and the stream request of API 8 below, and
 * its changes given to an {@link AndroidFocusListener} on the main thread (ADR-0126).
 *
 * <p>
 * A gain of any kind is a gain; a loss for good, for a while, or with ducking allowed is a loss: the backend holds its
 * output rather than lowering it, the platform ducking it itself from API 26 without telling.
 * </p>
 */
final class AndroidFocus implements AudioManager.OnAudioFocusChangeListener
{
    /** The audio manager. */
    private final AudioManager manager;
    /** The attributes of the track. */
    private final AudioAttributes attributes;
    /** The listener of the changes, {@code null} before the first request. */
    private AndroidFocusListener listener;
    /** The request of API 26 and later, built at the first request, {@code null} before or below API 26. */
    private Object request;

    /**
     * Creates the focus.
     *
     * @param manager The audio manager.
     * @param attributes The attributes of the track.
     */
    AndroidFocus(AudioManager manager, AudioAttributes attributes)
    {
        this.manager = manager;
        this.attributes = attributes;
    }

    /**
     * Requests the focus.
     *
     * @param focusListener The listener of the later changes.
     * @return {@code true} if granted.
     */
    boolean request(AndroidFocusListener focusListener)
    {
        synchronized (this)
        {
            listener = focusListener;
        }
        final int result;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        {
            if (request == null)
            {
                final AudioFocusRequest.Builder builder = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN);
                request = builder.setAudioAttributes(attributes).setOnAudioFocusChangeListener(this).build();
            }
            result = manager.requestAudioFocus((AudioFocusRequest) request);
        }
        else
        {
            result = requestStream();
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    /**
     * Gives the focus up.
     */
    void abandon()
    {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        {
            if (request != null)
            {
                manager.abandonAudioFocusRequest((AudioFocusRequest) request);
            }
        }
        else
        {
            abandonStream();
        }
    }

    @Override
    public void onAudioFocusChange(int focusChange)
    {
        final AndroidFocusListener current;
        synchronized (this)
        {
            current = listener;
        }
        if (current != null)
        {
            current.onFocusChanged(focusChange > 0);
        }
    }

    /**
     * Requests the focus for the music stream, the stream of the game usage, below API 26.
     *
     * @return The result of the request.
     */
    @SuppressWarnings("deprecation")
    private int requestStream()
    {
        // Deprecated from API 26 only, where the request above replaces it; the only request below API 26.
        return manager.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
    }

    /**
     * Gives the focus up, below API 26.
     */
    @SuppressWarnings("deprecation")
    private void abandonStream()
    {
        // Deprecated from API 26 only, where the request above replaces it; the only call below API 26.
        manager.abandonAudioFocus(this);
    }
}
