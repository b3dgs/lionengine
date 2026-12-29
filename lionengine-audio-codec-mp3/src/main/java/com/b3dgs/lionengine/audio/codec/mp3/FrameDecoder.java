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
package com.b3dgs.lionengine.audio.codec.mp3;

import java.util.Arrays;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * Decoder of the frames of a stream, in order: the side information, the main data that may start in the frames
 * before, the values of each channel, the stereo and the synthesis.
 */
final class FrameDecoder
{
    /** Most frames of sound of a frame of data, on each channel: two granules. */
    static final int MAX_SAMPLES = 2 * FrameHeader.GRANULE;

    /** Most bytes kept from the frames before. */
    private static final int MAX_KEPT = 511;
    /** Shift of bytes to bits. */
    private static final int BYTE_SHIFT = 3;
    /** Bits of the start of the main data of MPEG-1. */
    private static final int START_BITS_1 = 9;
    /** Bits of the start of the main data of MPEG-2 and 2.5. */
    private static final int START_BITS_2 = 8;
    /** Bits without meaning in the side information of MPEG-1, mono then stereo. */
    private static final int[] PRIVATE_BITS_1 =
    {
        5, 3
    };
    /** Bits that tell the scale factors kept from the first granule. */
    private static final int REUSED_BITS = 4;

    /** The bits of the side information. */
    private final BitReader side = new BitReader();
    /** The bits of the main data. */
    private final BitReader main = new BitReader();
    /** The main data: the end of the frames before, then the current one. */
    private final byte[] data = new byte[MAX_KEPT + FrameHeader.MAX_FRAME + BitReader.SLACK];
    /** The side information, by granule and channel. */
    private final Granule[][] granules;
    /** The scale factors kept by each channel. */
    private final int[] reused = new int[PcmFormat.STEREO];
    /** The scale factors of each channel. */
    private final ScaleFactors[] factors;
    /** The quantized values of a channel. */
    private final int[] quantized = new int[FrameHeader.GRANULE];
    /** The values of each channel. */
    private final double[][] values;
    /** The joint stereo. */
    private final JointStereo stereo = new JointStereo();
    /** The hybrid synthesis of each channel. */
    private final HybridSynthesis[] hybrids;
    /** The samples of the subbands of a channel. */
    private final double[] subbands = new double[FrameHeader.GRANULE];
    /** The polyphase synthesis of each channel. */
    private final PolyphaseSynthesis[] polyphases;
    /** The samples of the last frame, interleaved. */
    private final short[] samples;
    /** The bytes of main data. */
    private int size;
    /** {@code true} once a frame was decoded. */
    private boolean started;

    /**
     * Creates a decoder.
     *
     * @param format The format of the frames.
     */
    FrameDecoder(PcmFormat format)
    {
        super();

        final int channels = format.channels();
        granules = new Granule[2][channels];
        factors = new ScaleFactors[channels];
        values = new double[channels][FrameHeader.GRANULE];
        hybrids = new HybridSynthesis[channels];
        polyphases = new PolyphaseSynthesis[channels];
        samples = new short[MAX_SAMPLES * channels];
        for (int channel = 0; channel < channels; channel++)
        {
            granules[0][channel] = new Granule(format.sampleRate());
            granules[1][channel] = new Granule(format.sampleRate());
            factors[channel] = new ScaleFactors();
            hybrids[channel] = new HybridSynthesis();
            polyphases[channel] = new PolyphaseSynthesis();
        }
    }

    /**
     * Returns the samples of the last frame decoded.
     *
     * @return The samples, interleaved, set again by each frame.
     */
    short[] getSamples()
    {
        return samples;
    }

    /**
     * Decodes a frame.
     *
     * <p>
     * The first frames of a file cut from a longer one may need main data of frames that are not there: they are
     * silent.
     * </p>
     *
     * @param header The header.
     * @param frame The data holding the frame.
     * @param offset The index of the header.
     * @return The number of frames of sound.
     * @throws AudioDecodingException If the frame does not decode.
     */
    int decode(FrameHeader header, byte[] frame, int offset)
    {
        final int sideStart = offset + FrameHeader.SIZE + header.getChecksum();
        final int mainStart = sideStart + header.getSideLength();
        final int frameEnd = offset + header.getLength();
        check(mainStart <= frameEnd, "frame shorter than its side information");
        side.reset(frame, sideStart << BYTE_SHIFT);
        final int before = readSide(header);
        final int kept = Math.min(size, MAX_KEPT);
        System.arraycopy(data, size - kept, data, 0, kept);
        System.arraycopy(frame, mainStart, data, kept, frameEnd - mainStart);
        size = kept + frameEnd - mainStart;
        final boolean complete = before <= kept;
        check(complete || !started, "main data missing");
        if (complete)
        {
            main.reset(data, kept - before << BYTE_SHIFT);
            decodeGranules(header);
            started = true;
        }
        else
        {
            Arrays.fill(samples, (short) 0);
        }
        return header.getGranules() * FrameHeader.GRANULE;
    }

    /**
     * Checks the data.
     *
     * @param valid The result of the check.
     * @param message The defect.
     * @throws AudioDecodingException If the data is not valid.
     */
    private static void check(boolean valid, String message)
    {
        if (!valid)
        {
            throw new AudioDecodingException(FrameReader.ERROR_CORRUPT + message);
        }
    }

    /**
     * Reads the side information.
     *
     * @param header The header.
     * @return The bytes of main data that are in the frames before.
     * @throws AudioDecodingException If it is not valid.
     */
    private int readSide(FrameHeader header)
    {
        final int channels = header.getChannels();
        final int before;
        if (header.isMpeg1())
        {
            before = side.read(START_BITS_1);
            side.skip(PRIVATE_BITS_1[channels - 1]);
            for (int channel = 0; channel < channels; channel++)
            {
                reused[channel] = side.read(REUSED_BITS);
            }
        }
        else
        {
            before = side.read(START_BITS_2);
            side.skip(channels);
        }
        for (int granule = 0; granule < header.getGranules(); granule++)
        {
            for (int channel = 0; channel < channels; channel++)
            {
                check(granules[granule][channel].read(side, header.isMpeg1()), "side information");
            }
        }
        return before;
    }

    /**
     * Decodes the granules of a frame.
     *
     * @param header The header.
     * @throws AudioDecodingException If a granule does not decode.
     */
    private void decodeGranules(FrameHeader header)
    {
        final int channels = header.getChannels();
        for (final ScaleFactors channel : factors)
        {
            channel.reset();
        }
        for (int granule = 0; granule < header.getGranules(); granule++)
        {
            final Granule[] sides = granules[granule];
            for (int channel = 0; channel < channels; channel++)
            {
                decodeValues(header, granule, channel);
            }
            if (header.isMiddleSide() || header.isIntensity())
            {
                stereo.process(header, sides[1], factors[1], values[0], values[1]);
            }
            for (int channel = 0; channel < channels; channel++)
            {
                hybrids[channel].process(sides[channel], header.getSampleRate(), values[channel], subbands);
                polyphases[channel].process(subbands,
                                            samples,
                                            granule * FrameHeader.GRANULE * channels + channel,
                                            channels);
            }
        }
    }

    /**
     * Decodes the values of a channel in a granule.
     *
     * @param header The header.
     * @param granule The granule.
     * @param channel The channel.
     * @throws AudioDecodingException If they do not decode.
     */
    private void decodeValues(FrameHeader header, int granule, int channel)
    {
        final Granule current = granules[granule][channel];
        final ScaleFactors scale = factors[channel];
        final boolean intensity = header.isIntensity();
        final boolean middleSide = header.isMiddleSide();
        final int end = main.getPosition() + current.getLength();
        check(end <= size << BYTE_SHIFT, "main data past the frame");
        if (header.isMpeg1())
        {
            scale.read1(main, current, granule == 0 ? 0 : reused[channel], middleSide);
        }
        else
        {
            scale.read2(main, current, intensity && channel == 1, middleSide);
        }
        check(main.getPosition() <= end && HuffmanDecoder.decode(main, end, current, quantized), "Huffman codes");
        int index = 0;
        final int[] widths = current.getBands().widths();
        for (int band = 0; band < widths.length; band++)
        {
            final double gain = scale.getGain(band);
            for (int i = 0; i < widths[band]; i++)
            {
                values[channel][index] = quantized[index] == 0 ? 0.0 : Powers.value(quantized[index]) * gain;
                index++;
            }
        }
    }
}
