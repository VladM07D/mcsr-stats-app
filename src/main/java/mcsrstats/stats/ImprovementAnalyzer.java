package mcsrstats.stats;

import mcsrstats.model.MatchDetail;
import mcsrstats.model.UserProfile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ImprovementAnalyzer {

    private static final int MIN_SAMPLES = 3;                  // Minimum for tips to show up
    private static final long MAX_SPLIT_DIFF_MS = 90_000;      // Most likely a death, ignore

    private enum Kind { OVERWORLD, BASTION, NONE }

    private record Split(String name, String start, String end, Kind kind) {
    }

    // List of all the splits, their start and end (for time calculation), and type (only for first 3 splits, others none)
    private static final List<Split> SPLITS = List.of(
            new Split("Overworld", "start", "story.enter_the_nether", Kind.OVERWORLD),
            new Split("Finding the bastion", "story.enter_the_nether", "nether.find_bastion", Kind.BASTION),
            new Split("Bastion to fortress", "nether.find_bastion", "nether.find_fortress", Kind.BASTION),
            new Split("Fortress to blind travel", "nether.find_fortress", "projectelo.timeline.blind_travel", Kind.NONE),
            new Split("Blind to stronghold", "projectelo.timeline.blind_travel", "story.follow_ender_eye", Kind.NONE),
            new Split("Stronghold Nav", "story.follow_ender_eye", "story.enter_the_end", Kind.NONE),
            new Split("End fight", "story.enter_the_end", "projectelo.timeline.dragon_death", Kind.NONE)
    );

    private static class Group {
        final String split;
        final String label;
        long total;
        int count;

        Group(String split, String label) {
            this.split = split;
            this.label = label;
        }



        double average() {
            return (double) total / count;
        }


        // Tip format
        String describe() {
            return label.isEmpty() ? split : split + " on " + label;
        }
    }

    // 1 tip per 10 games, max 5
    public static int tipCount(int games) {
        return Math.max(1, Math.min(5, games / 10));
    }


    // Figures out which tips are shown, split, type (if needed), time lost on average, over how many games
    public static List<String> getTips(UserProfile user, List<MatchDetail> details) {
        Map<String, Group> groups = new HashMap<>();

        for (MatchDetail match : details) {
            if (match.forfeited() || match.decayed()) {
                continue;
            }
            String opponent = opponentUuid(match, user.uuid());
            if (opponent == null) {
                continue;
            }

            Map<String, Long> mine = events(match, user.uuid());
            Map<String, Long> theirs = events(match, opponent);

            for (Split split : SPLITS) {
                Long myTime = splitTime(mine, split);
                Long oppTime = splitTime(theirs, split);
                if (myTime == null || oppTime == null) {
                    continue;
                }

                long diff = myTime - oppTime;   // positive = you were slower
                if (Math.abs(diff) > MAX_SPLIT_DIFF_MS) {
                    continue;   // Omits deaths in seeds
                }

                String label = label(match, split);
                Group group = groups.computeIfAbsent(split.name() + "|" + label,
                        k -> new Group(split.name(), label));
                group.total += diff;
                group.count++;
            }
        }

        // keep only the worst seed type for each split, so tips cover different splits
        Map<String, Group> worstPerSplit = new HashMap<>();
        for (Group group : groups.values()) {
            if (group.count < MIN_SAMPLES || group.average() <= 0) {
                continue;
            }
            Group current = worstPerSplit.get(group.split);
            if (current == null || group.average() > current.average()) {
                worstPerSplit.put(group.split, group);
            }
        }

        List<Group> ranked = new ArrayList<>(worstPerSplit.values());
        ranked.sort(Comparator.comparingDouble(Group::average).reversed());

        List<String> tips = new ArrayList<>();
        int limit = tipCount(details.size());
        for (int i = 0; i < ranked.size() && i < limit; i++) {
            Group g = ranked.get(i);
            tips.add(String.format("%d. %s: %.1fs slower than opponents on average (%d games)",
                    i + 1, g.describe(), g.average() / 1000.0, g.count));
        }
        return tips;
    }

    private static String opponentUuid(MatchDetail match, String myUuid) {
        for (UserProfile player : match.players()) {
            if (!player.uuid().equals(myUuid)) {
                return player.uuid();
            }
        }
        return null;
    }

    // First player achieves a split
    private static Map<String, Long> events(MatchDetail match, String uuid) {
        Map<String, Long> map = new HashMap<>();
        map.put("start", 0L);
        if (match.timelines() == null) {
            return map;
        }
        for (MatchDetail.Timeline t : match.timelines()) {
            if (uuid.equals(t.uuid())) {
                map.merge(t.type(), t.time(), Long::min);
            }
        }
        return map;
    }

    // Calculates how long the split it
    private static Long splitTime(Map<String, Long> events, Split split) {
        Long begin = events.get(split.start());
        Long end = events.get(split.end());
        if (begin == null || end == null || end <= begin) {
            return null;
        }
        return end - begin;
    }

    // Looks for overworld and bastion type (other splits don't have a type in the same manner)
    private static String label(MatchDetail match, Split split) {
        return switch (split.kind()) {
            case OVERWORLD -> cleanText(match.seedType()) + " seeds";
            case BASTION -> cleanText(match.bastionType()) + " bastions";
            case NONE -> "";
        };
    }

    // Makes seed types more readable (BURIED_TREASURE -> Buried Treasure)
    private static String cleanText(String text) {
        if (text == null || text.isEmpty()) {
            return "Unknown";
        }
        StringBuilder sb = new StringBuilder();
        for (String word : text.toLowerCase().split("_")) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }
}