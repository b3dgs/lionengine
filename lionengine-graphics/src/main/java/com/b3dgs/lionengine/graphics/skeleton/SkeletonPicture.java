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
package com.b3dgs.lionengine.graphics.skeleton;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * An attachment of a slot: the picture it shows, a frame of a sprite sheet with its pivot (REQ-SKEL-001, ADR-0501).
 *
 * <p>
 * The sheet is named by its id in the {@link SheetGroup} given to the figure, usually the key of its definition file.
 * The pivot is the point of the picture laid on the joint of the bone, in pixels from the top-left corner of the frame;
 * it may lie outside the frame. The picture is drawn in the axes of the bone: at a rotation of {@code 0} it is seen as
 * it is drawn in the sheet. Immutable and thread-safe.
 * </p>
 *
 * @param sheet The id of the sheet (never {@code null}).
 * @param frame The frame, a cell of the sheet (zero or positive).
 * @param pivotX The horizontal pivot in pixels from the left edge of the frame (finite), or {@link #SHEET_PIVOT}.
 * @param pivotY The vertical pivot in pixels from the top edge of the frame (finite), or {@link #SHEET_PIVOT}.
 * @since 11.0.0
 */
public record SkeletonPicture(ResourceKey sheet, int frame, double pivotX, double pivotY)
{
    /** Value of a pivot that is the one of the sheet: not a number. */
    public static final double SHEET_PIVOT = Double.NaN;

    /**
     * Checks a pivot.
     *
     * @param pivot The pivot.
     * @throws IllegalArgumentException If the pivot is infinite.
     */
    private static void checkPivot(double pivot)
    {
        if (Double.isInfinite(pivot))
        {
            throw new IllegalArgumentException("Pivot must be finite, or the one of the sheet: " + pivot);
        }
    }

    /**
     * Creates an attachment.
     *
     * @param sheet The id of the sheet (never {@code null}).
     * @param frame The frame, a cell of the sheet (zero or positive).
     * @param pivotX The horizontal pivot in pixels from the left edge of the frame (finite), or {@link #SHEET_PIVOT}.
     * @param pivotY The vertical pivot in pixels from the top edge of the frame (finite), or {@link #SHEET_PIVOT}.
     * @throws IllegalArgumentException If the sheet is {@code null}, the frame is negative, or a pivot is infinite.
     */
    public SkeletonPicture
    {
        Checks.notNull(sheet, "Sheet");
        Checks.notNegative(frame, "Frame");
        checkPivot(pivotX);
        checkPivot(pivotY);
    }

    /**
     * Creates an attachment with the pivot of its sheet.
     *
     * @param sheet The id of the sheet (never {@code null}).
     * @param frame The frame, a cell of the sheet (zero or positive).
     * @throws IllegalArgumentException If the sheet is {@code null} or the frame is negative.
     */
    public SkeletonPicture(ResourceKey sheet, int frame)
    {
        this(sheet, frame, SHEET_PIVOT, SHEET_PIVOT);
    }
}
