package mcsrstats.stats;

import mcsrstats.model.MatchInfo;

import java.time.Instant;
import java.util.List;

public class MatchFilter {

    // keeps only matches from the last X days
    public static List<MatchInfo> lastDays(List<MatchInfo> matches, int days) {
        long cutoff = Instant.now().getEpochSecond() - days * 86400L;
        return matches.stream()
                .filter(m -> m.date() >= cutoff)
                .toList();
    }

    // keeps only the most recent X matches
    public static List<MatchInfo> lastGames(List<MatchInfo> matches, int count) {
        return matches.stream()
                .limit(count)
                .toList();
    }
}