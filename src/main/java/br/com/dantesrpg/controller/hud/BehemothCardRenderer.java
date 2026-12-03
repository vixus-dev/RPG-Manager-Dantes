package br.com.dantesrpg.controller.hud;

import javafx.beans.value.ObservableDoubleValue;
import javafx.scene.Group;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.SVGPath;

/** Pedra facetada e fragmentos suspensos, no mesmo relógio e ciclo de vida do card. */
public final class BehemothCardRenderer {
    private final Group barras;
    private final Group retrato;
    private final Group fragmentos;
    private final ObservableDoubleValue fase;

    public BehemothCardRenderer(Group barras, Group retrato, Group fragmentos, ObservableDoubleValue fase) {
        this.barras = barras;
        this.retrato = retrato;
        this.fragmentos = fragmentos;
        this.fase = fase;
        criarRetrato();
        criarBarras();
        criarFragmentos();
        fase.addListener((obs, antes, depois) -> atualizarFragmentos());
    }

    private void criarRetrato() {
        retrato.getChildren().add(caminho(
                "M 45 1 L 55 14 L 61 13 L 77 31 L 80 30 L 89 45 L 80 57 L 80 63 L 62 77 L 56 78 L 45 89 L 33 78 L 27 79 L 12 61 L 11 55 L 1 45 L 12 31 L 12 26 L 31 12 L 36 12 Z "
                        + "M 45 11 L 79 45 L 45 79 L 11 45 Z", "behemoth-stone"));
        // Blocos independentes, com faces iluminadas e laterais escuras.
        for (int lado = 0; lado < 4; lado++) {
            Group blocos = new Group();
            for (int i = 0; i < 4; i++) {
                double t = i / 4.0;
                double u = (i + 1) / 4.0;
                double irregular = i % 2 == 0 ? 2 : -1;
                blocos.getChildren().add(pedra(
                        45 + 43 * t, 2 + 43 * t + irregular,
                        45 + 43 * u, 2 + 43 * u,
                        45 + 34 * u, 11 + 34 * u,
                        45 + 34 * t, 11 + 34 * t));
            }
            for (int i = 0; i < 3; i++) {
                blocos.getChildren().add(rocha(54 + i * 14, 11 + i * 14,
                        7 + i % 2, 4.5 + i % 2, 45));
            }
            // O pivot é explícito para não depender dos bounds irregulares das pedras.
            blocos.getTransforms().add(new javafx.scene.transform.Rotate(lado * 90, 45, 45));
            retrato.getChildren().add(blocos);
        }
        retrato.getChildren().addAll(
                caminho("M 45 11 L 79 45 L 45 79 L 11 45 Z", "behemoth-inlay"),
                caminho("M 30 13 L 33 19 L 29 23 M 12 35 L 17 40 L 14 47 L 20 52 M 73 29 L 71 35 L 78 39 M 60 75 L 56 70 L 51 72 L 48 79", "behemoth-fissure"),
                caminho("M 64 15 L 68 2 L 73 8 L 71 23 Z M 74 26 L 82 13 L 83 24 L 78 31 Z M 21 25 L 14 16 L 15 28 Z M 45 79 L 50 83 L 45 89 L 40 83 Z", "behemoth-crystal"),
                caminho("M 68 4 L 68 16 L 64 15 Z M 81 16 L 78 28 L 75 26 Z M 45 81 L 45 87 L 42 83 Z", "behemoth-crystal-light"));
    }

    private void criarBarras() {
        for (double y : new double[]{25, 47}) {
            Group moldura = new Group();
            moldura.getChildren().add(caminho(
                    "M 93 -3 L 114 -4 L 136 -2 L 155 -4 L 181 -3 L 201 -5 L 221 -3 L 244 -4 L 260 -3 L 274 -7 L 272 5 L 269 16 L 261 22 L 241 21 L 220 23 L 199 21 L 178 22 L 156 21 L 131 23 L 109 21 L 93 21 Z "
                            + "M 96 0 H 257 L 266 2 L 263 14 L 257 18 H 96 Z", "behemoth-stone"));
            double x = 94;
            for (int i = 0; i < 10; i++) {
                double fim = i == 9 ? 260 : x + 14 + (i * 7 % 9);
                double relevo = i % 3 == 0 ? 1.5 : 0;
                moldura.getChildren().addAll(
                        pedra(x, -3 - relevo, fim - 3, -4, fim, 0, x + 2, 0),
                        pedra(x, 18, fim, 18, fim - 2, 22, x + 3, 21 + relevo));
                if (i % 3 == 0) {
                    moldura.getChildren().add(rocha(x + 7, -2.5, 7, 2.4, i % 2 == 0 ? -8 : 8));
                }
                if (i % 3 == 1) {
                    moldura.getChildren().add(rocha(x + 7, 20.5, 6, 2.1, -8));
                }
                x = fim;
            }
            moldura.getChildren().addAll(
                    pedra(264, 0, 274, -7, 271, 7, 266, 10),
                    pedra(266, 10, 271, 7, 266, 19, 257, 22),
                    caminho("M 96 0 H 257 L 266 2 L 263 14 L 257 18 H 96", "behemoth-inlay"),
                    caminho("M 116 -3 L 120 -1 L 119 1 M 185 21 L 189 19 L 195 21 M 267 1 L 269 -3", "behemoth-fissure"));
            moldura.setTranslateY(y);
            barras.getChildren().add(moldura);
        }
        barras.getChildren().addAll(
                caminho("M 99 2 H 252 L 258 11 L 253 21 H 98 Z", "behemoth-name-backdrop"),
                caminho("M 263 65 L 271 59 L 269 70 L 260 75 Z M 253 68 L 261 65 L 258 75 Z", "behemoth-crystal"),
                caminho("M 269 61 L 264 71 L 264 66 Z", "behemoth-crystal-light"));
    }

    private void criarFragmentos() {
        double[][] posicoes = {{7, 19}, {4, 64}, {21, 7}, {84, 9}, {88, 74},
                {33, 85}, {105, 82}, {157, 17}, {222, 79}, {276, 13}, {276, 64}};
        for (int i = 0; i < posicoes.length; i++) {
            double tamanho = i % 3 == 0 ? 3.4 : 2.2;
            Group p = rocha(0, 0, tamanho, tamanho * .8, 0);
            p.setLayoutX(posicoes[i][0]);
            p.setLayoutY(posicoes[i][1]);
            fragmentos.getChildren().add(p);
        }
    }

    private Group rocha(double x, double y, double largura, double altura, double angulo) {
        Group pedra = new Group(
                poligono("behemoth-rock", -largura, -.2 * altura, -.6 * largura, -.9 * altura,
                        .3 * largura, -altura, largura, -.1 * altura, .6 * largura, .8 * altura,
                        -.4 * largura, altura, -.9 * largura, .4 * altura),
                poligono("behemoth-rock-light", -largura, -.2 * altura, -.6 * largura, -.9 * altura,
                        .3 * largura, -altura, .1 * largura, -.1 * altura, -.5 * largura, .3 * altura),
                poligono("behemoth-rock-shadow", .3 * largura, -altura, largura, -.1 * altura,
                        .6 * largura, .8 * altura, -.4 * largura, altura, .1 * largura, -.1 * altura));
        pedra.setLayoutX(x);
        pedra.setLayoutY(y);
        pedra.setRotate(angulo);
        return pedra;
    }

    private Group pedra(double ax, double ay, double bx, double by,
                        double cx, double cy, double dx, double dy) {
        double mx = (ax + bx + cx + dx) / 4;
        double my = (ay + by + cy + dy) / 4;
        return new Group(poligono("behemoth-stone", ax, ay, bx, by, cx, cy, dx, dy),
                poligono("behemoth-facet-light", ax, ay, bx, by, mx, my, dx, dy),
                poligono("behemoth-facet-shadow", bx, by, cx, cy, dx, dy, mx, my));
    }

    private Polygon poligono(String estilo, double... pontos) {
        Polygon p = new Polygon(pontos);
        p.getStyleClass().add(estilo);
        return p;
    }

    private SVGPath caminho(String desenho, String estilo) {
        SVGPath p = new SVGPath();
        p.setContent(desenho);
        p.setFillRule(FillRule.EVEN_ODD);
        p.getStyleClass().add(estilo);
        return p;
    }

    private void atualizarFragmentos() {
        if (!fragmentos.isVisible()) return;
        for (int i = 0; i < fragmentos.getChildren().size(); i++) {
            var p = fragmentos.getChildren().get(i);
            double angulo = 2 * Math.PI * (fase.doubleValue() + i * .137);
            p.setTranslateY(2.2 * Math.sin(angulo));
            p.setTranslateX(.8 * Math.cos(angulo));
            p.setRotate(i * 31 + 9 * Math.sin(angulo));
        }
    }

    public void setAtivo(boolean ativo) {
        barras.setVisible(ativo);
        retrato.setVisible(ativo);
        fragmentos.setVisible(ativo);
        if (ativo) atualizarFragmentos();
    }
}
