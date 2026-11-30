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
 * Parses and formats IP address literals, without any name lookup (REQ-NET-002, ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * IPv4: exactly four decimal parts from {@code 0} to {@code 255} separated by dots, with no sign, space or leading
 * zero ({@code 010} is refused, since some parsers read it as octal). IPv6 (RFC 4291 section 2.2): eight groups of one
 * to four hexadecimal digits of either case separated by colons, where one {@code ::} stands for one or more groups of
 * zeros and the last two groups may be written as an IPv4 literal; no brackets and no zone index. Formatting follows
 * RFC 5952: lower case, no leading zero, and the longest run of at least two zero groups (the first one on a tie)
 * written {@code ::}.
 * </p>
 */
final class IpLiterals
{
    /** Bytes of an IPv4 address. */
    static final int IPV4_BYTES = 4;
    /** Bytes of an IPv6 address. */
    static final int IPV6_BYTES = 16;

    /** Groups of 16 bits of an IPv6 address. */
    private static final int GROUPS = 8;
    /** Bytes of a group. */
    private static final int GROUP_BYTES = 2;
    /** Most digits of an IPv4 part. */
    private static final int DECIMAL_DIGITS = 3;
    /** Most digits of an IPv6 group. */
    private static final int HEX_DIGITS = 4;
    /** Radix of an IPv4 part. */
    private static final int DECIMAL = 10;
    /** Radix of an IPv6 group. */
    private static final int HEX = 16;
    /** Bits of a byte. */
    private static final int BYTE_BITS = 8;
    /** Mask of a byte, also the largest IPv4 part. */
    private static final int BYTE_MASK = 0xFF;
    /** Index of the IPv4 address in an IPv4-mapped IPv6 address, after ten zero bytes and two {@code 0xFF}. */
    private static final int MAPPED_IPV4 = 12;
    /** Gap standing for groups of zeros. */
    private static final String GAP = "::";
    /** Marker of an invalid value or count. */
    private static final int INVALID = -1;

    /**
     * Parses an IPv4 or IPv6 literal.
     *
     * @param literal The literal (never {@code null}).
     * @return The address, {@value #IPV4_BYTES} or {@value #IPV6_BYTES} bytes, or {@code null} if the text is not a
     *         literal.
     */
    static byte[] parse(String literal)
    {
        byte[] ip = null;
        if (literal.indexOf(':') >= 0)
        {
            ip = parseIpv6(literal);
        }
        else
        {
            final byte[] ipv4 = new byte[IPV4_BYTES];
            if (parseIpv4(literal, 0, literal.length(), ipv4, 0))
            {
                ip = ipv4;
            }
        }
        return ip;
    }

    /**
     * Formats an address as its literal.
     *
     * @param ip The address, {@value #IPV4_BYTES} or {@value #IPV6_BYTES} bytes.
     * @return The literal, dotted decimal for IPv4, RFC 5952 for IPv6.
     */
    static String format(byte[] ip)
    {
        final StringBuilder text = new StringBuilder();
        if (ip.length == IPV4_BYTES)
        {
            formatIpv4(ip, text);
        }
        else
        {
            formatIpv6(ip, text);
        }
        return text.toString();
    }

    /**
     * Tells whether an address is an IPv4-mapped IPv6 address ({@code ::ffff:a.b.c.d}).
     *
     * @param ip The address.
     * @return {@code true} if it has {@value #IPV6_BYTES} bytes, ten zero bytes then two {@code 0xFF}.
     */
    static boolean isMapped(byte[] ip)
    {
        boolean mapped = ip.length == IPV6_BYTES
                         && ip[MAPPED_IPV4 - 1] == (byte) BYTE_MASK
                         && ip[MAPPED_IPV4 - GROUP_BYTES] == (byte) BYTE_MASK;
        for (int i = 0; mapped && i < MAPPED_IPV4 - GROUP_BYTES; i++)
        {
            mapped = ip[i] == 0;
        }
        return mapped;
    }

    /**
     * Parses an IPv4 literal from a part of a text.
     *
     * @param text The text.
     * @param from The index of the first character.
     * @param to The index after the last character.
     * @param target The array receiving the {@value #IPV4_BYTES} bytes, undefined when invalid.
     * @param offset The index of the first byte in {@code target}.
     * @return {@code true} if the part is a valid IPv4 literal.
     */
    private static boolean parseIpv4(String text, int from, int to, byte[] target, int offset)
    {
        boolean valid = true;
        int index = from;
        for (int part = 0; valid && part < IPV4_BYTES; part++)
        {
            final int stop = find(text, '.', index, to);
            final int value = decimal(text, index, stop);
            final boolean last = part == IPV4_BYTES - 1;
            valid = value != INVALID && last == (stop == to);
            target[offset + part] = (byte) value;
            index = stop + 1;
        }
        return valid;
    }

    /**
     * Parses an IPv6 literal.
     *
     * @param text The text.
     * @return The {@value #IPV6_BYTES} bytes, or {@code null} if invalid.
     */
    private static byte[] parseIpv6(String text)
    {
        final int length = text.length();
        final int gap = text.indexOf(GAP);
        final int[] head = new int[GROUPS];
        final int[] tail = new int[GROUPS];
        byte[] ip = null;
        if (gap < 0)
        {
            if (groups(text, 0, length, true, head) == GROUPS)
            {
                ip = toBytes(head, GROUPS, tail, 0);
            }
        }
        else if (text.indexOf(GAP, gap + 1) < 0)
        {
            final int headCount = groups(text, 0, gap, false, head);
            final int tailCount = groups(text, gap + GAP.length(), length, true, tail);
            if (headCount != INVALID && tailCount != INVALID && headCount + tailCount < GROUPS)
            {
                ip = toBytes(head, headCount, tail, tailCount);
            }
        }
        return ip;
    }

    /**
     * Parses the groups of a part of an IPv6 literal separated by colons.
     *
     * @param text The text.
     * @param from The index of the first character.
     * @param to The index after the last character.
     * @param end {@code true} if the part ends the literal, so that its last group may be an IPv4 literal.
     * @param target The groups parsed.
     * @return The number of groups, {@code 0} for an empty part, or {@value #INVALID} if invalid.
     */
    private static int groups(String text, int from, int to, boolean end, int[] target)
    {
        int count = 0;
        int index = from;
        boolean more = from < to;
        while (more && count != INVALID)
        {
            final int stop = find(text, ':', index, to);
            count = group(text, index, stop, end && stop == to, target, count);
            more = stop < to;
            index = stop + 1;
        }
        return count;
    }

    /**
     * Parses one group of an IPv6 literal, or the IPv4 literal of its last two groups.
     *
     * @param text The text.
     * @param from The index of the first character.
     * @param to The index after the last character.
     * @param last {@code true} if the group ends the literal.
     * @param target The groups parsed.
     * @param count The groups already parsed.
     * @return The groups parsed with this one, or {@value #INVALID} if invalid.
     */
    private static int group(String text, int from, int to, boolean last, int[] target, int count)
    {
        int next = INVALID;
        if (find(text, '.', from, to) < to)
        {
            final byte[] ipv4 = new byte[IPV4_BYTES];
            if (last && count <= GROUPS - GROUP_BYTES && parseIpv4(text, from, to, ipv4, 0))
            {
                target[count] = pair(ipv4, 0);
                target[count + 1] = pair(ipv4, GROUP_BYTES);
                next = count + GROUP_BYTES;
            }
        }
        else
        {
            final int value = hex(text, from, to);
            if (value != INVALID && count < GROUPS)
            {
                target[count] = value;
                next = count + 1;
            }
        }
        return next;
    }

    /**
     * Returns the index of a character in a part of a text.
     *
     * @param text The text.
     * @param c The character.
     * @param from The index of the first character.
     * @param to The index after the last character.
     * @return The index of the first {@code c} in the part, or {@code to} if none.
     */
    private static int find(String text, char c, int from, int to)
    {
        final int found = text.indexOf(c, from);
        return found < 0 || found > to ? to : found;
    }

    /**
     * Parses a decimal IPv4 part: one to three digits, no leading zero, at most {@code 255}.
     *
     * @param text The text.
     * @param from The index of the first character.
     * @param to The index after the last character.
     * @return The value, or {@value #INVALID} if invalid.
     */
    private static int decimal(String text, int from, int to)
    {
        final int length = to - from;
        int value = INVALID;
        if (length > 0 && length <= DECIMAL_DIGITS && (length == 1 || text.charAt(from) != '0'))
        {
            value = digits(text, from, to, DECIMAL);
            if (value > BYTE_MASK)
            {
                value = INVALID;
            }
        }
        return value;
    }

    /**
     * Parses a hexadecimal IPv6 group: one to four digits.
     *
     * @param text The text.
     * @param from The index of the first character.
     * @param to The index after the last character.
     * @return The value, or {@value #INVALID} if invalid.
     */
    private static int hex(String text, int from, int to)
    {
        final int length = to - from;
        int value = INVALID;
        if (length > 0 && length <= HEX_DIGITS)
        {
            value = digits(text, from, to, HEX);
        }
        return value;
    }

    /**
     * Parses ASCII digits of a radix.
     *
     * @param text The text.
     * @param from The index of the first character.
     * @param to The index after the last character.
     * @param radix The radix, {@value #DECIMAL} or {@value #HEX}.
     * @return The value, or {@value #INVALID} if a character is not a digit of the radix.
     */
    private static int digits(String text, int from, int to, int radix)
    {
        int value = 0;
        for (int i = from; i < to && value != INVALID; i++)
        {
            final int digit = digit(text.charAt(i));
            value = digit < 0 || digit >= radix ? INVALID : value * radix + digit;
        }
        return value;
    }

    /**
     * Returns the value of an ASCII hexadecimal digit; other characters, such as non-ASCII digits, are refused.
     *
     * @param c The character.
     * @return The value, from {@code 0} to {@code 15}, or {@value #INVALID}.
     */
    private static int digit(char c)
    {
        int digit = INVALID;
        if (c >= '0' && c <= '9')
        {
            digit = c - '0';
        }
        else if (c >= 'a' && c <= 'f')
        {
            digit = c - 'a' + DECIMAL;
        }
        else if (c >= 'A' && c <= 'F')
        {
            digit = c - 'A' + DECIMAL;
        }
        return digit;
    }

    /**
     * Returns two bytes as a 16-bit group.
     *
     * @param bytes The bytes.
     * @param index The index of the high byte.
     * @return The group.
     */
    private static int pair(byte[] bytes, int index)
    {
        return ((bytes[index] & BYTE_MASK) << BYTE_BITS) | (bytes[index + 1] & BYTE_MASK);
    }

    /**
     * Returns the bytes of an IPv6 address from the groups before and after its gap.
     *
     * @param head The groups before the gap.
     * @param headCount The number of groups before the gap.
     * @param tail The groups after the gap.
     * @param tailCount The number of groups after the gap; the groups between are zeros.
     * @return The {@value #IPV6_BYTES} bytes.
     */
    private static byte[] toBytes(int[] head, int headCount, int[] tail, int tailCount)
    {
        final byte[] ip = new byte[IPV6_BYTES];
        for (int i = 0; i < headCount; i++)
        {
            put(ip, i, head[i]);
        }
        for (int i = 0; i < tailCount; i++)
        {
            put(ip, GROUPS - tailCount + i, tail[i]);
        }
        return ip;
    }

    /**
     * Writes a group into the bytes of an IPv6 address.
     *
     * @param ip The bytes.
     * @param group The index of the group.
     * @param value The value of the group.
     */
    private static void put(byte[] ip, int group, int value)
    {
        ip[group * GROUP_BYTES] = (byte) (value >>> BYTE_BITS);
        ip[group * GROUP_BYTES + 1] = (byte) value;
    }

    /**
     * Formats an IPv4 address in dotted decimal.
     *
     * @param ip The {@value #IPV4_BYTES} bytes.
     * @param text The text receiving the literal.
     */
    private static void formatIpv4(byte[] ip, StringBuilder text)
    {
        for (int i = 0; i < IPV4_BYTES; i++)
        {
            if (i > 0)
            {
                text.append('.');
            }
            text.append(ip[i] & BYTE_MASK);
        }
    }

    /**
     * Formats an IPv6 address as RFC 5952 states.
     *
     * @param ip The {@value #IPV6_BYTES} bytes.
     * @param text The text receiving the literal.
     */
    private static void formatIpv6(byte[] ip, StringBuilder text)
    {
        final int[] groups = new int[GROUPS];
        for (int i = 0; i < GROUPS; i++)
        {
            groups[i] = pair(ip, i * GROUP_BYTES);
        }
        final int start = longestZeros(groups);
        final int end = start == INVALID ? INVALID : zerosEnd(groups, start);
        int i = 0;
        while (i < GROUPS)
        {
            if (i == start)
            {
                text.append(GAP);
                i = end;
            }
            else
            {
                if (i > 0 && i != end)
                {
                    text.append(':');
                }
                text.append(Integer.toHexString(groups[i]));
                i++;
            }
        }
    }

    /**
     * Returns the start of the longest run of at least two zero groups, the first one on a tie.
     *
     * @param groups The groups.
     * @return The index of its first group, or {@value #INVALID} if no such run exists.
     */
    private static int longestZeros(int[] groups)
    {
        int best = INVALID;
        int bestLength = 1;
        int i = 0;
        while (i < GROUPS)
        {
            final int end = zerosEnd(groups, i);
            if (end - i > bestLength)
            {
                best = i;
                bestLength = end - i;
            }
            i = Math.max(end, i + 1);
        }
        return best;
    }

    /**
     * Returns the end of a run of zero groups.
     *
     * @param groups The groups.
     * @param from The index of the first group of the run.
     * @return The index of the first non-zero group from {@code from}, or the number of groups.
     */
    private static int zerosEnd(int[] groups, int from)
    {
        int end = from;
        while (end < GROUPS && groups[end] == 0)
        {
            end++;
        }
        return end;
    }

    /**
     * Private constructor.
     */
    private IpLiterals()
    {
        throw new UnsupportedOperationException();
    }
}
