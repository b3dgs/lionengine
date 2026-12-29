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

/**
 * Joint stereo of a granule: middle and side, and intensity, brought back to left and right (ISO/IEC 11172-3, 2.4.3.4.9
 * and 13818-3, 2.4.3.2).
 */
final class JointStereo
{
    /** Directions of MPEG-1; a higher one is none. */
    private static final int POSITIONS_1 = 7;
    /** Directions of MPEG-2 and 2.5; a higher one is none. */
    private static final int POSITIONS_2 = 64;
    /** Direction of the center of MPEG-1. */
    private static final int CENTER_1 = 3;
    /** Part of the left channel for each direction of MPEG-1; the right one has the rest. */
    private static final double[] LEFT =
    {
        0.0, 0.2113248654051871, 0.3660254037844386, 0.5, 0.6339745962155614, 0.7886751345948129, 1.0
    };
    /** Square root of 2. */
    private static final double ROOT = Math.sqrt(2.0);

    /** The last band of each window whose right channel is not silent. */
    private final int[] lastBands = new int[ScaleBands.WINDOWS];

    /**
     * Creates the stereo.
     */
    JointStereo()
    {
        super();
    }

    /**
     * Brings a granule to left and right.
     *
     * @param header The header of the frame.
     * @param granule The side information of the right channel.
     * @param factors The scale factors of the right channel.
     * @param left The values of the first channel.
     * @param right The values of the second channel.
     */
    void process(FrameHeader header, Granule granule, ScaleFactors factors, double[] left, double[] right)
    {
        final int[] widths = granule.getBands().widths();
        final boolean intensity = header.isIntensity();
        if (intensity)
        {
            findLastBands(granule.getBands(), right);
            setLastPositions(granule.getBands(), factors, header.isMpeg1() ? CENTER_1 : 0);
        }
        final int positions = header.isMpeg1() ? POSITIONS_1 : POSITIONS_2;
        int start = 0;
        for (int band = 0; band < widths.length; band++)
        {
            final int end = start + widths[band];
            if (intensity && band > lastBands[band % ScaleBands.WINDOWS] && factors.getPosition(band) < positions)
            {
                spread(header, granule, factors.getPosition(band), left, right, start, end);
            }
            else if (header.isMiddleSide())
            {
                addSide(left, right, start, end);
            }
            start = end;
        }
    }

    /**
     * Finds the last bands whose right channel is not silent: one per window of short blocks, else the same for all.
     *
     * @param bands The bands.
     * @param right The values of the right channel.
     */
    private void findLastBands(ScaleBands bands, double[] right)
    {
        for (int i = 0; i < lastBands.length; i++)
        {
            lastBands[i] = -1;
        }
        int last = -1;
        int index = 0;
        for (int band = 0; band < bands.widths().length; band++)
        {
            final int end = index + bands.widths()[band];
            boolean silent = true;
            while (index < end)
            {
                silent &= Math.abs(right[index]) <= 0.0;
                index++;
            }
            if (!silent)
            {
                last = band;
                lastBands[band % lastBands.length] = band;
            }
        }
        if (bands.longBands() > 0)
        {
            for (int i = 0; i < lastBands.length; i++)
            {
                lastBands[i] = last;
            }
        }
    }

    /**
     * Gives the last band, which has no scale factor, the direction of the band before it.
     *
     * @param bands The bands.
     * @param factors The scale factors of the right channel.
     * @param center The direction when the band before it has none.
     */
    private void setLastPositions(ScaleBands bands, ScaleFactors factors, int center)
    {
        final int windows = bands.shortBands() == 0 ? 1 : ScaleBands.WINDOWS;
        for (int window = 0; window < windows; window++)
        {
            final int band = bands.widths().length - windows + window;
            final int previous = band - windows;
            factors.setPosition(band, lastBands[window] >= previous ? center : factors.getPosition(previous));
        }
    }

    /**
     * Spreads the only channel of a band to both.
     *
     * @param header The header of the frame.
     * @param granule The side information of the right channel.
     * @param position The direction.
     * @param left The values of the left channel, those of the band first.
     * @param right The values of the right channel, set.
     * @param start The index of the first value.
     * @param end The index after the last value.
     */
    private static void spread(FrameHeader header,
                               Granule granule,
                               int position,
                               double[] left,
                               double[] right,
                               int start,
                               int end)
    {
        double leftGain = header.isMiddleSide() ? ROOT : 1.0;
        double rightGain = leftGain;
        if (header.isMpeg1())
        {
            leftGain *= LEFT[position];
            rightGain *= LEFT[LEFT.length - 1 - position];
        }
        else
        {
            final double ratio = Powers.quarter(-(position + 1 >> 1 << (granule.getScaleSizes() & 1)));
            if ((position & 1) == 0)
            {
                rightGain *= ratio;
            }
            else
            {
                leftGain *= ratio;
            }
        }
        for (int i = start; i < end; i++)
        {
            right[i] = left[i] * rightGain;
            left[i] *= leftGain;
        }
    }

    /**
     * Brings the middle and the side of a band to left and right.
     *
     * @param left The values of the middle, then of the left channel.
     * @param right The values of the side, then of the right channel.
     * @param start The index of the first value.
     * @param end The index after the last value.
     */
    private static void addSide(double[] left, double[] right, int start, int end)
    {
        for (int i = start; i < end; i++)
        {
            final double middle = left[i];
            final double side = right[i];
            left[i] = middle + side;
            right[i] = middle - side;
        }
    }
}
