package mcsrstats.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mcsrstats.model.MatchInfo;
import mcsrstats.model.UserProfile;
import mcsrstats.model.PlayerStats;
import mcsrstats.stats.MatchFilter;
import mcsrstats.stats.StatsCalculator;
import mcsrstats.model.MatchDetail;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class ApiClient {

    private static final String BASE_URL = "https://api.mcsrranked.com";

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    public UserProfile getUser(String name) throws IOException, InterruptedException {
        JsonNode data = get("/users/" + encode(name));
        // Convert JSON to a readable type
        return mapper.treeToValue(data, UserProfile.class);
    }

    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 50;

    // Fixes the 100 game limit set by the API, now allows unlimited games
    private List<MatchInfo> getPage(String name, int page) throws IOException, InterruptedException {
        JsonNode data = get("/users/" + encode(name) + "/matches?count=" + PAGE_SIZE
                + "&page=" + page + "&type=2");
        return mapper.readerForListOf(MatchInfo.class).readValue(data);
    }

    // gets the most recent X matches, max pages and matches limited by the API
    public List<MatchInfo> getMatches(String name, int total) throws IOException, InterruptedException {
        List<MatchInfo> all = new ArrayList<>();
        for (int page = 0; page < MAX_PAGES && all.size() < total; page++) {
            List<MatchInfo> batch = getPage(name, page);
            all.addAll(batch);
            if (batch.size() < PAGE_SIZE) {
                break;   // no more matches to get
            }
        }
        return all.size() > total ? new ArrayList<>(all.subList(0, total)) : all;
    }


    public List<MatchInfo> getMatchesSince(String name, int days) throws IOException, InterruptedException {
        long cutoff = Instant.now().getEpochSecond() - days * 86400L;
        List<MatchInfo> all = new ArrayList<>();
        for (int page = 0; page < MAX_PAGES; page++) {
            List<MatchInfo> batch = getPage(name, page);
            all.addAll(batch);
            if (batch.size() < PAGE_SIZE) {
                break;   // No more Matches to get
            }
            if (batch.get(batch.size() - 1).date() < cutoff) {
                break;   // No more Matches to get
            }
        }
        return all;
    }
    public MatchDetail getMatchDetail(int id) throws IOException, InterruptedException {
        JsonNode data = get("/matches/" + id);
        return mapper.treeToValue(data, MatchDetail.class);
    }

    // Requests the data
    private JsonNode get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 429) {
            throw new IOException("Rate limited, try again in a few minutes");
        }

        JsonNode root = mapper.readTree(response.body());
        if (!"success".equals(root.path("status").asText())) {
            throw new IOException(root.path("data").asText("Request failed"));
        }
        return root.path("data");
    }

    private String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

}