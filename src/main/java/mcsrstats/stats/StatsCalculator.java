package mcsrstats.stats;

import mcsrstats.model.MatchInfo;
import mcsrstats.model.PlayerStats;
import mcsrstats.model.UserProfile;

import java.util.List;

public class StatsCalculator {

    public static PlayerStats calculate(UserProfile user, List<MatchInfo> matches) {
        int wins = 0, losses = 0, draws = 0, forfeits = 0;
        int timedWins = 0;
        long totalWinTime = 0;
        long best = Long.MAX_VALUE;

        for (MatchInfo match : matches) {
            if (match.forfeited()) {
                forfeits++;
            }

            // Checks for draw
            if (match.result() == null || match.result().uuid() == null) {
                draws++;
                continue;
            }

            boolean won = match.result().uuid().equals(user.uuid());


            if (match.forfeited() && won) {
                continue;
            }

            if (won) {
                wins++;
                Long time = match.result().time();
                if (time != null) {
                    timedWins++;
                    totalWinTime += time;
                    best = Math.min(best, time);
                }
            } else {
                losses++;
            }
        }

        int games = matches.size();
        int decided = wins + losses;
        double winRate = decided == 0 ? 0 : wins * 100.0 / decided;
        long avg = timedWins == 0 ? 0 : totalWinTime / timedWins;
        long bestTime = timedWins == 0 ? 0 : best;

        return new PlayerStats(user.nickname(), games, wins, losses, draws,
                forfeits, winRate, avg, bestTime);
    }

    // turns milliseconds into minutes : seconds
    public static String formatTime(long ms) {
        long totalSeconds = ms / 1000;
        return String.format("%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }
}