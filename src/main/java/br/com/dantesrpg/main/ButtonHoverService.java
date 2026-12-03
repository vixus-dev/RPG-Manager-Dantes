package br.com.dantesrpg.main;

import javafx.animation.ScaleTransition;
import javafx.collections.ListChangeListener;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.MouseEvent;
import javafx.stage.Window;
import javafx.util.Duration;

/** Feedback de cursor para botões de todas as janelas da aplicação. */
final class ButtonHoverService {
    private static final Object INSTALLED = new Object();
    private static final Object TRANSITION = new Object();
    private static final ListChangeListener<Window> LISTENER = change -> {
        while (change.next()) change.getAddedSubList().forEach(ButtonHoverService::install);
    };

    private ButtonHoverService() { }

    static void install() {
        Window.getWindows().forEach(ButtonHoverService::install);
        Window.getWindows().addListener(LISTENER);
    }

    static void uninstall() { Window.getWindows().removeListener(LISTENER); }

    private static void install(Window window) {
        install(window.getScene());
        window.sceneProperty().addListener((obs, oldScene, scene) -> install(scene));
    }

    private static void install(Scene scene) {
        if (scene == null || scene.getProperties().putIfAbsent(INSTALLED, Boolean.TRUE) != null) return;
        scene.addEventFilter(MouseEvent.MOUSE_ENTERED_TARGET, event -> {
            if (event.getTarget() instanceof Button button && !button.isDisabled()) animate(button, 1.025);
        });
        scene.addEventFilter(MouseEvent.MOUSE_EXITED_TARGET, event -> {
            if (event.getTarget() instanceof Button button) animate(button, 1.0);
        });
    }

    private static void animate(Button button, double scale) {
        Object previous = button.getProperties().get(TRANSITION);
        if (previous instanceof ScaleTransition transition) transition.stop();
        ScaleTransition transition = new ScaleTransition(Duration.millis(180), button);
        transition.setToX(scale);
        transition.setToY(scale);
        button.getProperties().put(TRANSITION, transition);
        transition.play();
    }
}
