package mcsrstats;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import mcsrstats.api.ApiClient;
import mcsrstats.model.MatchDetail;
import mcsrstats.model.MatchInfo;
import mcsrstats.model.PlayerStats;
import mcsrstats.model.UserProfile;
import mcsrstats.stats.ImprovementAnalyzer;
import mcsrstats.stats.MatchFilter;
import mcsrstats.stats.StatsCalculator;

import java.util.ArrayList;
import java.util.List;

public class MainController {

    @FXML private TextField nameField;
    @FXML private ChoiceBox<String> modeBox;
    @FXML private TextField amountField;
    @FXML private Button searchButton;
    @FXML private Label statusLabel;
    @FXML private TextArea outputArea;

    private final ApiClient client = new ApiClient();

    @FXML
    private void initialize() {
        modeBox.getItems().addAll("Last X games", "Last X days");
        modeBox.setValue("Last X games");
    }

    @FXML
    private void onSearch() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            statusLabel.setText("Enter a player name.");
            return;
        }

        int amount;
        try {
            amount = Integer.parseInt(amountField.getText().trim());
            if (amount <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            statusLabel.setText("Amount must be a positive number.");
            return;
        }

        boolean byDays = "Last X days".equals(modeBox.getValue());

        searchButton.setDisable(true);
        statusLabel.setText("Loading...");
        outputArea.clear();

        // Stops window freezing
        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                UserProfile user = client.getUser(name);

                List<MatchInfo> selected = byDays
                        ? MatchFilter.lastDays(client.getMatchesSince(name, amount), amount)
                        : client.getMatches(name, amount);

                PlayerStats stats = StatsCalculator.calculate(user, selected);

                // tips need the detailed match data, capped to protect the rate limit
                List<MatchDetail> details = new ArrayList<>();
                for (MatchInfo match : selected.subList(0, Math.min(selected.size(), 100))) {
                    details.add(client.getMatchDetail(match.id()));
                }
                List<String> tips = ImprovementAnalyzer.getTips(user, details);

                return formatStats(user, stats) + formatTips(tips);
            }
        };

        task.setOnSucceeded(e -> {
            outputArea.setText(task.getValue());
            statusLabel.setText("Done.");
            searchButton.setDisable(false);
        });

        task.setOnFailed(e -> {
            statusLabel.setText("Error: " + task.getException().getMessage());
            searchButton.setDisable(false);
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private String formatStats(UserProfile user, PlayerStats stats) {
        String elo = user.eloRate() == null ? "Unranked" : String.valueOf(user.eloRate());
        String rank = user.eloRank() == null ? "-" : "#" + user.eloRank();

        return user.nickname() + "\n"
                + "Elo: " + elo + "   Rank: " + rank + "\n\n"
                + "Games: " + stats.games() + "\n"
                + "Record: " + stats.wins() + "W " + stats.losses() + "L " + stats.draws() + "D\n"
                + "Win rate: " + String.format("%.1f", stats.winRate()) + "%\n"
                + "Forfeits: " + stats.forfeits() + "\n"
                + "Average win time: " + StatsCalculator.formatTime(stats.avgWinTimeMs()) + "\n"
                + "Best time: " + StatsCalculator.formatTime(stats.bestTimeMs()) + "\n";
    }

    private String formatTips(List<String> tips) {
        if (tips.isEmpty()) {
            return "\nNot enough data for tips yet. Try more games.\n";
        }
        StringBuilder sb = new StringBuilder("\nAreas to improve (vs opponents):\n");
        for (String tip : tips) {
            sb.append(tip).append("\n");
        }
        return sb.toString();
    }
}