package mcsrstats.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MatchDetail(
        int id,
        String seedType,
        String bastionType,
        boolean forfeited,
        boolean decayed,
        List<UserProfile> players,
        List<Timeline> timelines) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Timeline(String uuid, String type, long time) {   // time in MILLISECONDS
    }
}