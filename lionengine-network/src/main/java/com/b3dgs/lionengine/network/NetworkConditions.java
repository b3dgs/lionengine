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
package com.b3dgs.lionengine.network;

/**
 * Simulated network conditions applied by a {@link ConditionedTransport} to the datagrams it receives (REQ-NET-002,
 * REQ-NET-017, ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * Each received datagram is lost with the probability {@code loss}; otherwise it is delayed by a duration drawn
 * uniformly in {@code [latency - jitter, latency + jitter]} (at least {@code 0}), released after the next datagram
 * with the probability {@code reordering}, and delivered twice with the probability {@code duplication}.
 * {@link ConditionedTransport} states the exact rules. The same conditions, seed included, applied to the same
 * datagrams at the same times give the same result.
 * </p>
 *
 * <p>
 * {@link #PERFECT} changed by the {@code withXxx} methods names the values of a link:
 * {@code NetworkConditions.PERFECT.withLatency(0.05, 0.01).withLoss(0.02).withSeed(42L)}. Immutable and thread-safe.
 * </p>
 *
 * @param latency The one-way delay added to each datagram, in seconds, finite, at least {@code 0}.
 * @param jitter The largest deviation of a delay from the latency, in seconds, finite, at least {@code 0}.
 * @param loss The probability that a datagram is lost, in {@code [0, 1]}.
 * @param duplication The probability that a datagram is delivered twice, in {@code [0, 1]}.
 * @param reordering The probability that a datagram is released after the next one, in {@code [0, 1]}.
 * @param seed The seed of the random source of the conditions; any value.
 * @since 11.0.0
 */
public record NetworkConditions(double latency, double jitter, double loss, double duplication, double reordering,
                                long seed)
{
    /** A perfect link: no delay, no loss, no duplication, no reordering, the seed {@code 0}. */
    public static final NetworkConditions PERFECT = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);

    /** Error message of an invalid duration. */
    private static final String ERROR_DURATION = "Duration not finite or negative: ";
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Error message of an invalid probability. */
    private static final String ERROR_RATIO = "Probability out of [0, 1]: ";

    /**
     * Tells whether a value is a duration: finite and at least {@code 0}.
     *
     * @param value The value.
     * @return {@code true} if valid.
     */
    private static boolean isDuration(double value)
    {
        return Double.isFinite(value) && value >= 0.0;
    }

    /**
     * Tells whether a value is a probability: in {@code [0, 1]}, not NaN.
     *
     * @param value The value.
     * @return {@code true} if valid.
     */
    private static boolean isRatio(double value)
    {
        return value >= 0.0 && value <= 1.0;
    }

    /**
     * Creates conditions.
     *
     * @param latency The one-way delay added to each datagram, in seconds, finite, at least {@code 0}.
     * @param jitter The largest deviation of a delay from the latency, in seconds, finite, at least {@code 0}.
     * @param loss The probability that a datagram is lost, in {@code [0, 1]}.
     * @param duplication The probability that a datagram is delivered twice, in {@code [0, 1]}.
     * @param reordering The probability that a datagram is released after the next one, in {@code [0, 1]}.
     * @param seed The seed of the random source of the conditions; any value.
     * @throws IllegalArgumentException If a duration is negative or not finite, or a probability is out of
     *             {@code [0, 1]} or NaN.
     */
    public NetworkConditions
    {
        if (!isDuration(latency) || !isDuration(jitter))
        {
            throw new IllegalArgumentException(ERROR_DURATION + latency + SEPARATOR + jitter);
        }
        if (!isRatio(loss) || !isRatio(duplication) || !isRatio(reordering))
        {
            throw new IllegalArgumentException(ERROR_RATIO + loss + SEPARATOR + duplication + SEPARATOR + reordering);
        }
    }

    /**
     * Returns the conditions with another delay.
     *
     * @param newLatency The one-way delay added to each datagram, in seconds, finite, at least {@code 0}.
     * @param newJitter The largest deviation of a delay from the latency, in seconds, finite, at least {@code 0}.
     * @return The conditions, the other values kept.
     * @throws IllegalArgumentException If a duration is negative or not finite.
     */
    public NetworkConditions withLatency(double newLatency, double newJitter)
    {
        return new NetworkConditions(newLatency, newJitter, loss, duplication, reordering, seed);
    }

    /**
     * Returns the conditions with another loss.
     *
     * @param newLoss The probability that a datagram is lost, in {@code [0, 1]}.
     * @return The conditions, the other values kept.
     * @throws IllegalArgumentException If out of {@code [0, 1]} or NaN.
     */
    public NetworkConditions withLoss(double newLoss)
    {
        return new NetworkConditions(latency, jitter, newLoss, duplication, reordering, seed);
    }

    /**
     * Returns the conditions with another duplication.
     *
     * @param newDuplication The probability that a datagram is delivered twice, in {@code [0, 1]}.
     * @return The conditions, the other values kept.
     * @throws IllegalArgumentException If out of {@code [0, 1]} or NaN.
     */
    public NetworkConditions withDuplication(double newDuplication)
    {
        return new NetworkConditions(latency, jitter, loss, newDuplication, reordering, seed);
    }

    /**
     * Returns the conditions with another reordering.
     *
     * @param newReordering The probability that a datagram is released after the next one, in {@code [0, 1]}.
     * @return The conditions, the other values kept.
     * @throws IllegalArgumentException If out of {@code [0, 1]} or NaN.
     */
    public NetworkConditions withReordering(double newReordering)
    {
        return new NetworkConditions(latency, jitter, loss, duplication, newReordering, seed);
    }

    /**
     * Returns the conditions with another seed, for a second transport under the same conditions.
     *
     * @param newSeed The seed of the random source of the conditions; any value.
     * @return The conditions, the other values kept.
     */
    public NetworkConditions withSeed(long newSeed)
    {
        return new NetworkConditions(latency, jitter, loss, duplication, reordering, newSeed);
    }
}
