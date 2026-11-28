package mcsrstats.model;

public record PlayerStats(
        String nickname,
        int games,
        int wins,
        int losses,
        int draws,
        int forfeits,
        double winRate,      // percent
        long avgWinTimeMs,   // average completion time of wins
        long bestTimeMs) {   // fastest win
}