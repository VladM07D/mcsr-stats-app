package mcsrstats;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class App extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(App.class.getResource("main.fxml"));
        stage.setTitle("MCSR Ranked Stats Viewer");
        stage.setScene(new Scene(loader.load(), 600, 450));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}