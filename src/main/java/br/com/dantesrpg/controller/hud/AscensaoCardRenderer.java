package br.com.dantesrpg.controller.hud;

import javafx.scene.Group;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;

/** Moldura da Ascensão. A arte deixa os preenchimentos de HP, MP e escudos intactos. */
public final class AscensaoCardRenderer {
    private final Group barras;
    private final Group retrato;
    private final Group asas;

    public AscensaoCardRenderer(Group barras, Group retrato, Group asas) {
        this.barras = barras;
        this.retrato = retrato;
        this.asas = asas;
        criarAsas();
        criarRetrato();
        criarBarras();
    }

    private void criarAsas() {
        for (boolean direita : new boolean[]{false, true}) {
            Group asa = new Group();
            asa.getStyleClass().add("ascensao-wing");
            asa.getChildren().add(caminho(
                    "M 32 76 Q 3 67 2 20 Q 12 35 31 39 L 37 65 Z", "ascensao-wing-base"));
            for (String pena : new String[]{
                    "M 28 55 Q 7 44 4 9 Q 14 28 30 33 Q 36 41 28 55 Z",
                    "M 27 61 Q 5 54 1 25 Q 14 41 29 41 Q 34 48 27 61 Z",
                    "M 28 66 Q 6 63 1 39 Q 14 51 30 48 Q 34 57 28 66 Z",
                    "M 30 71 Q 10 72 3 52 Q 17 60 32 55 Q 36 64 30 71 Z",
                    "M 34 76 Q 17 80 8 64 Q 22 69 36 63 Q 40 70 34 76 Z",
                    "M 39 79 Q 26 85 17 74 Q 29 77 40 70 Z"}) {
                asa.getChildren().add(caminho(pena, "ascensao-feather"));
            }
            asa.getChildren().addAll(
                    caminho("M 27 63 Q 13 53 9 33 Q 17 42 30 45 L 35 59 Z M 31 70 Q 21 66 16 55 Q 26 60 35 58 Z", "ascensao-gold-feather"),
                    caminho("M 12 29 Q 17 43 26 51 M 8 44 Q 15 54 25 58 M 11 59 Q 21 67 30 66", "ascensao-feather-vein"));
            if (direita) asa.getTransforms().add(new Scale(-1, 1, 45, 0));
            asas.getChildren().add(asa);
        }
    }

    private void criarRetrato() {
        Ellipse halo = new Ellipse(45, 6, 22, 4);
        halo.setId("ascensaoHalo");
        halo.getStyleClass().add("ascensao-halo");
        retrato.getChildren().addAll(
                halo,
                caminho("M 45 11 L 79 45 L 45 79 L 11 45 Z", "ascensao-portrait-rim"),
                caminho("M 45 14 L 76 45 L 45 76 L 14 45 Z", "ascensao-portrait-inlay"),
                caminho("M 32 24 Q 26 14 36 15 Q 34 21 40 19 M 58 24 Q 64 14 54 15 Q 56 21 50 19 M 22 57 Q 17 66 29 65 M 68 57 Q 73 66 61 65", "ascensao-filigree"),
                caminho("M 45 10 L 50 17 L 45 24 L 40 17 Z M 45 75 L 50 81 L 45 87 L 40 81 Z", "ascensao-gem"),
                caminho("M 45 12 L 45 21 L 42 17 Z M 45 77 L 45 84 L 42 81 Z", "ascensao-gem-light"),
                caminho("M 17 15 L 18 18 L 21 19 L 18 20 L 17 23 L 16 20 L 13 19 L 16 18 Z M 76 70 L 77 73 L 80 74 L 77 75 L 76 78 L 75 75 L 72 74 L 75 73 Z", "ascensao-star"));
    }

    private void criarBarras() {
        barras.getChildren().addAll(
                caminho("M 94 24 H 257 C 265 24 269 28 269 34 C 269 40 265 44 257 44 H 94 Z M 94 46 H 257 C 265 46 269 50 269 56 C 269 62 265 66 257 66 H 94 Z", "ascensao-resource-rim"),
                caminho("M 99 26 H 257 Q 264 26 266 32 M 99 48 H 257 Q 264 48 266 54", "ascensao-resource-inlay"),
                caminho("M 257 24 Q 270 21 277 12 Q 276 23 265 30 Z M 264 30 Q 274 27 279 21 Q 278 32 267 36 Z M 265 36 Q 274 35 278 30 Q 275 41 262 43 Z M 258 46 Q 270 43 276 37 Q 275 48 265 52 Z M 265 52 Q 274 50 278 45 Q 277 56 267 58 Z M 264 58 Q 272 59 276 54 Q 273 64 259 65 Z", "ascensao-feather"),
                caminho("M 258 25 Q 272 23 275 17 M 264 32 Q 272 30 276 26 M 264 39 Q 271 38 274 35 M 260 48 Q 269 46 273 42 M 265 55 Q 272 54 275 50 M 262 62 Q 269 62 272 59", "ascensao-feather-vein"),
                caminho("M 94 24 L 101 24 L 96 29 Z M 94 44 L 101 44 L 96 39 Z M 94 46 L 101 46 L 96 51 Z M 94 66 L 101 66 L 96 61 Z", "ascensao-gold-feather"));
    }

    private static SVGPath caminho(String desenho, String estilo) {
        SVGPath path = new SVGPath();
        path.setContent(desenho);
        path.getStyleClass().add(estilo);
        return path;
    }

    public void setAtivo(boolean ativo) {
        barras.setVisible(ativo);
        retrato.setVisible(ativo);
        asas.setVisible(ativo);
    }
}
