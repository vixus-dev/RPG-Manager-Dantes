package br.com.dantesrpg.controller.hud;

import javafx.beans.value.ObservableDoubleValue;
import javafx.scene.Group;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.SVGPath;

/** Arte vetorial do card ALTER. Compartilha o relógio e o descarte do card. */
public final class AlterCardRenderer {
    private final Group aura;
    private final Group barras;
    private final Group retrato;
    private final Group particulas = new Group();
    private final ObservableDoubleValue fase;

    public AlterCardRenderer(Group aura, Group barras, Group retrato, ObservableDoubleValue fase) {
        this.aura = aura;
        this.barras = barras;
        this.retrato = retrato;
        this.fase = fase;
        criarArte();
        fase.addListener((obs, antes, depois) -> atualizarParticulas());
    }

    private void criarArte() {
        aura.getChildren().add(caminho("M 45 10 L 80 45 L 45 80 L 10 45 Z M 83 40 H 264 M 83 63 H 252", "alter-aura"));
        aura.getChildren().add(particulas);
        // O interior permanece aberto para HP, escudos, MP e seus textos reais.
        barras.getChildren().addAll(
                caminho("M 81 31 H 260 L 278 27 L 266 39 L 258 53 H 79 Z M 83 34 H 265 L 254 50 H 81 Z M 80 55 H 255 L 260 51 L 247 72 L 242 68 H 80 Z M 81 57 H 252 L 245 67 H 81 Z", "alter-metal"),
                caminho("M 83 34 H 265 L 254 50 H 81 Z M 81 57 H 252 L 245 67 H 81 Z", "alter-resource-window"),
                caminho("M 88 31 H 257 L 270 30 M 86 53 H 256 L 264 40 M 86 55 H 252 M 86 70 H 242 L 250 58", "alter-metal-highlight"),
                caminho("M 94 32 L 108 35 L 115 32 M 138 32 L 147 37 L 155 35 L 164 40 M 147 37 L 141 43 M 186 51 L 196 46 L 201 48 L 215 41 M 232 33 L 239 39 L 250 36 L 267 30 M 239 39 L 237 46 M 100 68 L 118 62 L 131 65 L 141 59 M 217 68 L 229 62 L 242 63", "alter-cracks"),
                caminho("M 263 31 L 272 29 L 267 34 Z M 250 55 L 258 52 L 252 60 Z", "alter-blade-tip"),
                caminho("M 96 5 H 255 L 263 17 L 255 28 H 96 Z", "alter-name-backdrop"));
        retrato.getChildren().addAll(
                caminho("M 45 1 L 50 12 L 55 16 L 52 20 L 78 39 L 82 32 L 86 45 L 79 57 L 77 51 L 53 76 L 56 79 L 49 83 L 45 89 L 40 81 L 33 77 L 36 73 L 13 53 L 7 57 L 3 43 L 9 32 L 10 41 L 35 17 L 38 12 L 42 10 Z M 45 12 L 78 45 L 45 78 L 12 45 Z", "alter-metal"),
                caminho("M 45 12 L 78 45 L 45 78 L 12 45 Z", "alter-portrait-window"),
                caminho("M 45 4 L 44 12 L 15 41 M 7 38 L 8 47 L 36 74 M 46 85 L 51 78 L 79 49 M 82 37 L 81 44 L 54 19", "alter-metal-highlight"),
                caminho("M 34 19 L 39 21 L 40 28 M 42 10 L 45 15 L 43 20 M 12 38 L 17 44 L 13 50 L 22 57 M 70 37 L 76 42 L 73 48 L 79 52 M 37 69 L 42 73 L 40 79 M 52 74 L 49 70 L 53 65", "alter-cracks"),
                caminho("M 18 30 Q 8 33 5 22 Q 2 43 18 50 L 24 51 L 17 43 L 13 36 Z M 70 58 Q 83 53 87 39 Q 89 60 65 68 L 69 61 L 62 64 Z", "alter-metal"),
                caminho("M 8 29 Q 7 39 17 45 M 84 49 Q 79 60 67 64", "alter-cracks"),
                caminho("M 45 78 L 50 82 L 45 88 L 40 82 Z", "alter-seal"));
        for (int i = 0; i < 28; i++) {
            javafx.scene.shape.Shape p = i % 4 == 0
                    ? new Polygon(0, -1.8, 1.2, 0, 0, 1.8, -1.2, 0)
                    : new Circle(i % 3 == 0 ? 1.05 : 0.65);
            p.getStyleClass().add(i % 3 == 0 ? "alter-violet-mote" : "alter-ember");
            particulas.getChildren().add(p);
        }
        atualizarParticulas();
    }

    private SVGPath caminho(String desenho, String estilo) {
        SVGPath path = new SVGPath();
        path.setContent(desenho);
        path.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        path.getStyleClass().add(estilo);
        return path;
    }

    private void atualizarParticulas() {
        if (!aura.isVisible()) return;
        for (int i = 0; i < particulas.getChildren().size(); i++) {
            var p = particulas.getChildren().get(i);
            double t = (fase.doubleValue() + i * 0.137) % 1;
            if (i < 16) {
                double angulo = 2 * Math.PI * (t + i / 16.0);
                // Órbitas elípticas ao redor do retrato e dos trilhos, sem cobrir os textos.
                p.setTranslateX(i < 8 ? 45 + 42 * Math.cos(angulo) : 173 + 99 * Math.cos(angulo));
                p.setTranslateY(i < 8 ? 45 + 40 * Math.sin(angulo) : 49 + 25 * Math.sin(angulo));
                p.setOpacity(0.35 + 0.5 * Math.pow(Math.sin(Math.PI * t), 2));
            } else {
                p.setTranslateX(12 + (i * 31 % 254) + 5 * Math.sin(t * Math.PI * 2));
                p.setTranslateY(76 - t * 68);
                p.setOpacity(Math.sin(Math.PI * t) * 0.85);
            }
            p.setRotate(t * 180 + i * 17);
        }
    }

    public void setAtivo(boolean ativo) {
        aura.setVisible(ativo);
        barras.setVisible(ativo);
        retrato.setVisible(ativo);
        if (ativo) atualizarParticulas();
    }
}
