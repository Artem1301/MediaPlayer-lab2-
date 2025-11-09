package com.arde;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.media.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Optional;
import java.util.ResourceBundle;

public class MediaClass implements Initializable {

    @FXML private Label lblMediaTitle, lblTime;
    @FXML private MediaView mainMediaView;
    @FXML private ImageView audioImage;
    @FXML private Slider theVolumeSlider, progressSlider;
    @FXML private TextField urlField;
    @FXML private MenuBar menuBar;

    private MediaPlayer mediaPlayer;
    private Stage stage;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        Platform.runLater(() -> {
            if (menuBar != null && menuBar.getScene() != null) {
                stage = (Stage) menuBar.getScene().getWindow();
                bindMediaViewToScene(menuBar.getScene());
            }
        });

        if (audioImage != null) {
            audioImage.setPreserveRatio(true);
            audioImage.setSmooth(true);
        }
        if (mainMediaView != null) {
            mainMediaView.setPreserveRatio(true);
        }
    }

    /** 🔹 Відкрити файл із ПК */
    @FXML
    public void openMediaFile() {
        ensureStage();
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Media To Play");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Media Files", "*.mp4", "*.mp3", "*.wav", "*.m4a")
        );
        File file = fileChooser.showOpenDialog(stage);
        if (file != null) {
            playMedia(file.toURI().toString(), file.getName());
        }
    }

    /** 🔹 Відкрити URL (вводиться вручну через діалог) */
    @FXML
    public void openUrl() {
        TextInputDialog dialog = new TextInputDialog("");
        dialog.setTitle("Open Stream URL");
        dialog.setHeaderText("Вставте URL потокового аудіо або відео");
        dialog.setContentText("URL:");
        if (stage != null) dialog.initOwner(stage);

        Optional<String> result = dialog.showAndWait();
        result.ifPresent(url -> {
            url = url.trim();
            if (url.isEmpty()) {
                showWarning("Порожнє поле", "Введіть URL для відтворення.");
                return;
            }
            if (!(url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file:/"))) {
                showWarning("Невірний формат", "URL має починатися з http:// або https://");
                return;
            }
            try {
                new URL(url);
            } catch (MalformedURLException e) {
                showError("Невірна адреса", e.getMessage());
                return;
            }
            playMedia(url, url);
        });
    }

    /** 🔹 Основне відтворення медіа */
    private void playMedia(String source, String title) {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); mediaPlayer.dispose(); } catch (Exception ignored) {}
        }

        lblMediaTitle.setText(title != null ? title : "No title");
        try {
            Media media = new Media(source);
            mediaPlayer = new MediaPlayer(media);
            mainMediaView.setMediaPlayer(mediaPlayer);

            if (isAudioFile(source)) {
                mainMediaView.setVisible(false);
                audioImage.setVisible(true);
            } else {
                mainMediaView.setVisible(true);
                audioImage.setVisible(false);
            }

            Platform.runLater(() -> {
                Scene scene = (menuBar != null && menuBar.getScene() != null) ? menuBar.getScene() : null;
                if (scene != null) bindMediaViewToScene(scene);
            });

            theVolumeSlider.setValue(mediaPlayer.getVolume() * 100);
            theVolumeSlider.valueProperty().addListener(observable -> {
                if (mediaPlayer != null)
                    mediaPlayer.setVolume(theVolumeSlider.getValue() / 100);
            });

            mediaPlayer.currentTimeProperty().addListener((obs, oldTime, newTime) -> {
                if (!progressSlider.isValueChanging())
                    progressSlider.setValue(newTime.toSeconds());
                updateTimeLabel(newTime, mediaPlayer.getTotalDuration());
            });

            mediaPlayer.setOnReady(() -> {
                Duration total = mediaPlayer.getTotalDuration();
                if (total != null && total.greaterThan(Duration.ZERO))
                    progressSlider.setMax(total.toSeconds());
                else
                    progressSlider.setMax(0);
                updateTimeLabel(Duration.ZERO, total);
            });

            progressSlider.valueChangingProperty().addListener((obs, wasChanging, isChanging) -> {
                if (!isChanging && mediaPlayer != null)
                    mediaPlayer.seek(Duration.seconds(progressSlider.getValue()));
            });
            progressSlider.setOnMouseReleased(e -> {
                if (mediaPlayer != null)
                    mediaPlayer.seek(Duration.seconds(progressSlider.getValue()));
            });

            mediaPlayer.setOnError(() -> showError("Media Error",
                    mediaPlayer.getError() != null ? mediaPlayer.getError().getMessage() : "Unknown"));
            media.setOnError(() -> showError("Load Error",
                    media.getError() != null ? media.getError().getMessage() : "Unknown"));

            mediaPlayer.play();

        } catch (MediaException me) {
            showError("Cannot play media", me.getMessage());
        } catch (Exception e) {
            showError("Error", e.getMessage());
        }
    }

    /** 🔹 Перевірка типу файлу */
    private boolean isAudioFile(String source) {
        if (source == null) return true;
        String s = source.toLowerCase();
        if (s.endsWith(".mp4") || s.endsWith(".mkv") || s.endsWith(".avi") || s.endsWith(".webm")) return false;
        if (s.endsWith(".mp3") || s.endsWith(".wav") || s.endsWith(".m4a") || s.endsWith(".aac") || s.endsWith(".ogg")) return true;
        return !s.contains("video");
    }

    private void updateTimeLabel(Duration current, Duration total) {
        int cur = (int) current.toSeconds();
        String currentStr = formatTime(cur);
        String totalStr = (total != null && total.greaterThan(Duration.ZERO))
                ? formatTime((int) total.toSeconds())
                : "--:--";
        lblTime.setText(currentStr + " / " + totalStr);
    }

    private String formatTime(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    @FXML private void play() { if (mediaPlayer != null) mediaPlayer.play(); }
    @FXML private void pause() { if (mediaPlayer != null) mediaPlayer.pause(); }
    @FXML private void stop() { if (mediaPlayer != null) mediaPlayer.stop(); }
    @FXML private void restart() {
        if (mediaPlayer != null) {
            mediaPlayer.seek(mediaPlayer.getStartTime());
            mediaPlayer.play();
        }
    }
    @FXML private void forward() {
        if (mediaPlayer != null)
            mediaPlayer.seek(mediaPlayer.getCurrentTime().add(Duration.seconds(10)));
    }
    @FXML private void backward() {
        if (mediaPlayer != null) {
            Duration newTime = mediaPlayer.getCurrentTime().subtract(Duration.seconds(10));
            if (newTime.lessThan(Duration.ZERO)) newTime = Duration.ZERO;
            mediaPlayer.seek(newTime);
        }
    }

    private void ensureStage() {
        if (stage == null && menuBar != null && menuBar.getScene() != null)
            stage = (Stage) menuBar.getScene().getWindow();
    }

    private void showWarning(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            if (stage != null) alert.initOwner(stage);
            alert.showAndWait();
        });
    }

    private void showError(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            if (stage != null) alert.initOwner(stage);
            alert.showAndWait();
        });
    }

    private void bindMediaViewToScene(Scene scene) {
        if (scene == null || mainMediaView == null) return;
        mainMediaView.fitWidthProperty().bind(scene.widthProperty().subtract(40));
        mainMediaView.fitHeightProperty().bind(scene.heightProperty().subtract(140));
    }
}
