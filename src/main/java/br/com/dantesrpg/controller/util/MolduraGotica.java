package br.com.dantesrpg.controller.util;

import java.util.Locale;
import java.util.List;
import java.util.Arrays;

import javafx.beans.binding.Bindings;
import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TabPane;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.Pane;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;

/** Moldura vetorial decorativa que acompanha o painel sem participar do layout. */
public final class MolduraGotica {
    private static final Object CHAVE_MOLDURA = new Object();
    private static final String CANTO = "M 2 2 Q 8 6 12 2 L 12 7 Q 16 9 22 7 L 18 11 "
            + "C 11 11 10 16 11 22 L 7 18 Q 9 13 7 12 L 2 12 Q 6 8 2 2 Z";

    private MolduraGotica() { }

    public static void aplicarEmDescendentes(Parent raiz, String... classes) {
        if (raiz instanceof Pane painel && Arrays.stream(classes).anyMatch(painel.getStyleClass()::contains))
            aplicar(painel);
        // Antes do primeiro CSS, conteúdos de controles ainda não pertencem à skin.
        if (raiz instanceof ScrollPane scroll) {
            if (scroll.getContent() instanceof Parent conteudo) aplicarEmDescendentes(conteudo, classes);
            return;
        }
        if (raiz instanceof TabPane abas) {
            abas.getTabs().forEach(aba -> {
                if (aba.getContent() instanceof Parent conteudo) aplicarEmDescendentes(conteudo, classes);
            });
            return;
        }
        if (raiz instanceof TitledPane painel) {
            if (painel.getContent() instanceof Parent conteudo) aplicarEmDescendentes(conteudo, classes);
            return;
        }
        for (Node filho : List.copyOf(raiz.getChildrenUnmodifiable())) {
            if (filho instanceof Parent parent) aplicarEmDescendentes(parent, classes);
        }
    }

    public static void aplicar(Pane painel) {
        if (painel.getProperties().putIfAbsent(CHAVE_MOLDURA, Boolean.TRUE) != null) return;
        painel.getStyleClass().add("ornate-card");
        Group moldura = new Group();
        moldura.setManaged(false);
        moldura.setMouseTransparent(true);
        moldura.getStyleClass().add("ornate-card-decoration");

        SVGPath contorno = new SVGPath();
        contorno.getStyleClass().add("ornate-frame-line");
        contorno.contentProperty().bind(Bindings.createStringBinding(() -> {
            double w = painel.getWidth(), h = painel.getHeight();
            if (w < 48 || h < 48) return "";
            return String.format(Locale.ROOT,
                    "M 24 8 H %.2f L %.2f 6 L %.2f 8 H %.2f Q %.2f 8 %.2f 24 "
                    + "V %.2f Q %.2f %.2f %.2f %.2f H %.2f L %.2f %.2f L %.2f %.2f "
                    + "H 24 Q 8 %.2f 8 %.2f V 24 Q 8 8 24 8 Z",
                    w/2-8, w/2, w/2+8, w-24, w-8, w-8,
                    h-24, w-8, h-8, w-24, h-8, w/2+8, w/2, h-3, w/2-8, h-8,
                    h-8, h-24);
        }, painel.widthProperty(), painel.heightProperty()));
        SVGPath interior = new SVGPath();
        interior.getStyleClass().add("ornate-frame-inner");
        interior.contentProperty().bind(Bindings.createStringBinding(() -> {
            double w = painel.getWidth(), h = painel.getHeight();
            if (w < 48 || h < 48) return "";
            return String.format(Locale.ROOT,
                    "M 28 12 H %.2f Q %.2f 12 %.2f 28 V %.2f Q %.2f %.2f %.2f %.2f "
                    + "H 28 Q 12 %.2f 12 %.2f V 28 Q 12 12 28 12 Z",
                    w-28, w-12, w-12, h-28, w-12, h-12, w-28, h-12, h-12, h-28);
        }, painel.widthProperty(), painel.heightProperty()));
        moldura.getChildren().addAll(contorno, interior);
        for (int x : new int[]{1, -1}) for (int y : new int[]{1, -1}) {
            SVGPath canto = new SVGPath();
            canto.setContent(CANTO);
            canto.getStyleClass().add("ornate-frame-metal");
            canto.getTransforms().add(new Scale(x, y, 0, 0));
            if (x > 0) canto.setTranslateX(3);
            else canto.translateXProperty().bind(painel.widthProperty().subtract(3));
            if (y > 0) canto.setTranslateY(3);
            else canto.translateYProperty().bind(painel.heightProperty().subtract(3));
            moldura.getChildren().add(canto);
        }
        painel.getChildren().add(moldura);
    }
}
