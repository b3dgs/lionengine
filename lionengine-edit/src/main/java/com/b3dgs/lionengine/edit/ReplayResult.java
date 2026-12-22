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
package com.b3dgs.lionengine.edit;

import java.util.List;
import java.util.Objects;

/**
 * The result of {@link Journal#replay(java.util.Collection)}: one entry per group of the journal, in order, each
 * applied, skipped or refused, with its reason (ADR-0332 decision 5, REQ-EDIT-007, ADR-0345).
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReplayResult
{
    /** The entries, in the order of the groups; unmodifiable. */
    private final List<Entry> entries;
    /** Number of groups applied. */
    private final int applied;
    /** Number of groups skipped. */
    private final int skipped;

    /**
     * Creates a result. {@link Journal#replay(java.util.Collection)} creates one; a front-end that replays groups one
     * by one, with a check of its own before each (the scope of a player, ADR-0410), reports them in one result this
     * way.
     *
     * @param entries The entries, in the order of the groups of the journal (never {@code null}, no {@code null}
     *            entry); copied.
     * @throws IllegalArgumentException If {@code entries} is {@code null} or holds {@code null}.
     */
    public ReplayResult(List<Entry> entries)
    {
        if (entries == null || entries.stream().anyMatch(Objects::isNull))
        {
            throw new IllegalArgumentException("Entries must not be null nor hold null");
        }
        this.entries = List.copyOf(entries);
        int appliedCount = 0;
        int skippedCount = 0;
        for (final Entry entry : this.entries)
        {
            if (entry.status() == Status.APPLIED)
            {
                appliedCount++;
            }
            else if (entry.status() == Status.SKIPPED)
            {
                skippedCount++;
            }
        }
        applied = appliedCount;
        skipped = skippedCount;
    }

    /**
     * Returns the entries.
     *
     * @return One entry per group of the journal, in order; unmodifiable (never {@code null}).
     */
    public List<Entry> getEntries()
    {
        return entries;
    }

    /**
     * Returns the number of groups applied.
     *
     * @return The number of entries {@link Status#APPLIED}.
     */
    public int getApplied()
    {
        return applied;
    }

    /**
     * Returns the number of groups skipped.
     *
     * @return The number of entries {@link Status#SKIPPED}.
     */
    public int getSkipped()
    {
        return skipped;
    }

    /**
     * Returns the number of groups refused.
     *
     * @return The number of entries {@link Status#REFUSED}.
     */
    public int getRefused()
    {
        return entries.size() - applied - skipped;
    }

    /**
     * Tells whether every group was applied.
     *
     * @return {@code true} if no group was skipped or refused.
     */
    public boolean isComplete()
    {
        return applied == entries.size();
    }

    /**
     * What became of a group.
     *
     * @since 11.0.0
     */
    public enum Status
    {
        /** The group was applied to its document. */
        APPLIED,
        /** The group was not applied: its base differs and it has no test, or one of its tests failed. */
        SKIPPED,
        /** The group was refused: its document is not given, a rule of an operation or the check of the format. */
        REFUSED
    }

    /**
     * The report of one group.
     *
     * @param index The index of the group in the journal, from {@code 0}.
     * @param document The resource key of the document the group names.
     * @param revision The revision of the document the group was applied to, as the journal records it: reported,
     *            never compared.
     * @param status What became of the group.
     * @param reason Why the group was skipped or refused, such as {@code the base differs and a test failed at /drag}
     *            or the message of the refusal of the check; empty when applied.
     * @param refusal What the document or the check of its format threw, with its location in the file, for a group
     *            {@link Status#REFUSED} by them: a {@link com.b3dgs.lionengine.DefinitionException} or a
     *            {@link com.b3dgs.lionengine.resources.ResourceException}; {@code null} otherwise.
     * @since 11.0.0
     */
    public record Entry(int index,
                        String document,
                        int revision,
                        Status status,
                        String reason,
                        RuntimeException refusal)
    {
        /**
         * Creates the report of a group that no exception refused.
         *
         * @param index The index of the group in the journal, from {@code 0}.
         * @param document The resource key of the document the group names.
         * @param revision The revision the journal records.
         * @param status What became of the group.
         * @param reason Why the group was skipped or refused; empty when applied.
         */
        public Entry(int index, String document, int revision, Status status, String reason)
        {
            this(index, document, revision, status, reason, null);
        }
    }
}
