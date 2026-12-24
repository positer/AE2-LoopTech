package com.example.ae2lightoptimizer.crafting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.ChannelSummary;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.EndpointKey;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.MemberCandidate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PatternBroadcastChannelsTest {
    @Test
    void endpointKeyRoundTripsWithAndWithoutSide() {
        var block = new EndpointKey("minecraft:overworld", 12, 64, -8, "");
        assertEquals(block, EndpointKey.decode(block.encode()));
        assertEquals("12,64,-8", block.coords());

        var part = new EndpointKey("minecraft:the_end", -3, 128, 7, "north");
        assertEquals(part, EndpointKey.decode(part.encode()));
        assertEquals("-3,128,7 (north)", part.coords());

        assertNull(EndpointKey.decode(""));
        assertNull(EndpointKey.decode("broken"));
        assertNull(EndpointKey.decode("overworld|x|2|3|"));
    }

    @Test
    void buildsFlattenedViewportRowsAndClampsScroll() {
        var channels = List.of(
                new ChannelSummary(1, "Channel #1", 2, 3, 2, 10, false),
                new ChannelSummary(2, "Channel #2", 0, 0, 0, 0, true));
        var rows = PatternBroadcastChannels.buildViewportRows(channels);

        assertEquals(5, rows.size());
        assertTrue(rows.get(0).header());
        assertEquals(1, rows.get(0).channelId());
        assertFalse(rows.get(1).header());
        assertEquals(0, rows.get(1).rowInChannel());
        assertFalse(rows.get(2).header());
        assertEquals(1, rows.get(2).rowInChannel());
        assertTrue(rows.get(3).header());
        assertEquals(2, rows.get(3).channelId());
        assertFalse(rows.get(4).header());
        assertEquals(0, rows.get(4).rowInChannel());

        assertEquals(3, PatternBroadcastChannels.firstViewportRowOfChannel(rows, 2));
        assertEquals(0, PatternBroadcastChannels.clampScroll(-5, 5, 5));
        assertEquals(0, PatternBroadcastChannels.clampScroll(3, 5, 5));
        assertEquals(4, PatternBroadcastChannels.clampScroll(10, 9, 5));
    }

    @Test
    void sortsUnboundCandidatesFirstThenCurrentOtherAndForeignBroadcaster() {
        var raw = List.of(
                new MemberCandidate("k1", "Alpha", "1,1,1", "overworld", "", "ae2:pattern_provider", true,
                        PatternBroadcastChannels.OTHER_BROADCASTER, 9),
                new MemberCandidate("k2", "Beta", "2,2,2", "overworld", "", "ae2:pattern_provider", true,
                        PatternBroadcastChannels.SELF_OTHER_CHANNEL, 2),
                new MemberCandidate("k3", "Gamma", "3,3,3", "overworld", "", "ae2:pattern_provider", true,
                        PatternBroadcastChannels.CURRENT_CHANNEL, 1),
                new MemberCandidate("k4", "Delta", "4,4,4", "overworld", "", "extendedae:ex_pattern_provider", false,
                        PatternBroadcastChannels.UNBOUND, 0),
                new MemberCandidate("k5", "Epsilon", "5,5,5", "overworld", "", "ae2ve:me_pattern_assembly", true,
                        PatternBroadcastChannels.UNBOUND, 0));

        var sorted = PatternBroadcastChannels.filterAndSort(raw, "", false);
        assertEquals(List.of("k5", "k4", "k3", "k2", "k1"),
                sorted.stream().map(MemberCandidate::encodedKey).toList());

        var unboundOnly = PatternBroadcastChannels.filterAndSort(raw, "", true);
        assertEquals(List.of("k5", "k4"),
                unboundOnly.stream().map(MemberCandidate::encodedKey).toList());

        var query = PatternBroadcastChannels.filterAndSort(raw, "ae2ve", false);
        assertEquals(List.of("k5"),
                query.stream().map(MemberCandidate::encodedKey).toList());
    }

    @Test
    void dispatchesRoundRobinAndSkipsBusyMembers() {
        var members = List.of("A", "B", "C");
        Set<String> busy = new HashSet<>(Set.of("B"));

        var r1 = PatternBroadcastChannels.dispatchRoundRobin(members, 0, m -> !busy.contains(m));
        assertTrue(r1.pushed());
        assertEquals(1, r1.nextCursor());

        var r2 = PatternBroadcastChannels.dispatchRoundRobin(members, r1.nextCursor(), m -> !busy.contains(m));
        assertTrue(r2.pushed());
        assertEquals(0, r2.nextCursor());

        var r3 = PatternBroadcastChannels.dispatchRoundRobin(members, 0, m -> false);
        assertFalse(r3.pushed());
        assertEquals(0, r3.nextCursor());

        assertEquals(List.of("A", "B"), PatternBroadcastChannels.page(members, 0, 2));
        assertEquals(List.of("C"), PatternBroadcastChannels.page(members, 1, 2));
        assertEquals(List.of(), PatternBroadcastChannels.page(members, 2, 2));
    }

    @Test
    void normalizesChannelNamesAndEnforcesMaxLength() {
        assertEquals("", PatternBroadcastChannels.normalizeChannelName(null));
        assertEquals("", PatternBroadcastChannels.normalizeChannelName(""));
        assertEquals("", PatternBroadcastChannels.normalizeChannelName("   \t\r\n  "));
        assertEquals("熔炉 产线#1", PatternBroadcastChannels.normalizeChannelName("  熔炉 产线\n\t#1  "));
        assertEquals("熔炉 产线", PatternBroadcastChannels.normalizeChannelName("  熔炉 产线\r\n"));

        String longAscii = "A".repeat(60);
        String truncatedAscii = PatternBroadcastChannels.normalizeChannelName(longAscii);
        assertEquals(PatternBroadcastChannels.MAX_CHANNEL_NAME_LENGTH, truncatedAscii.codePointCount(0, truncatedAscii.length()));
        assertEquals("A".repeat(48), truncatedAscii);

        String emoji = "\uD83D\uDD27"; // wrench code point (surrogate pair)
        String truncatedEmoji = PatternBroadcastChannels.normalizeChannelName(emoji.repeat(55));
        assertEquals(PatternBroadcastChannels.MAX_CHANNEL_NAME_LENGTH,
                truncatedEmoji.codePointCount(0, truncatedEmoji.length()));
        assertEquals(PatternBroadcastChannels.MAX_CHANNEL_NAME_LENGTH * 2, truncatedEmoji.length());
        for (int i = 0; i < truncatedEmoji.length(); i++) {
            if (Character.isHighSurrogate(truncatedEmoji.charAt(i))) {
                assertTrue(i + 1 < truncatedEmoji.length() && Character.isLowSurrogate(truncatedEmoji.charAt(i + 1)));
                i++;
            } else {
                assertFalse(Character.isLowSurrogate(truncatedEmoji.charAt(i)));
            }
        }
    }

    @Test
    void collapsesRepeatedWhitespaceBeforeTruncatingChannelNames() {
        assertEquals("A B", PatternBroadcastChannels.normalizeChannelName("  A     B  "));
        String spaced = "A" + " ".repeat(20) + "B".repeat(60);
        String normalized = PatternBroadcastChannels.normalizeChannelName(spaced);
        assertEquals("A " + "B".repeat(46), normalized);
        assertEquals(PatternBroadcastChannels.MAX_CHANNEL_NAME_LENGTH, normalized.codePointCount(0, normalized.length()));
    }
}
