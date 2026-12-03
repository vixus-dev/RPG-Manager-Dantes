package br.com.dantesrpg.controller.hud;

import javafx.beans.property.DoubleProperty;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;

/** Overlay vetorial: invasão pelas bordas, fissuras vermelhas e energia percorrendo os veios. */
public final class CorrupcaoBarRenderer extends Group {
    private final Polygon recorte = new Polygon();
    private final DoubleProperty fase;
    private int ultimosAcumulos = -1;
    private double ultimoX, ultimaLargura;

    public CorrupcaoBarRenderer(DoubleProperty fase) {
        this.fase = fase;
        setManaged(false);
        setMouseTransparent(true);
        setClip(recorte);
        getStyleClass().add("corruption-hp-overlay");
    }

    public void atualizar(int acumulos, double x, double largura, Polygon hp) {
        recorte.getPoints().setAll(hp.getPoints());
        setVisible(acumulos > 0 && !hp.getPoints().isEmpty());
        if (acumulos == ultimosAcumulos && x == ultimoX && largura == ultimaLargura) return;
        ultimosAcumulos = acumulos;
        ultimoX = x;
        ultimaLargura = largura;
        for (var node : getChildren()) {
            if (node instanceof Path path) path.strokeDashOffsetProperty().unbind();
        }
        getChildren().clear();
        if (acumulos <= 0) return;
        double intensidade = Math.min(1, acumulos / 100.0);
        double invasao = largura * intensidade / 2;
        for (int lado = 0; lado < 2; lado++) {
            Rectangle mancha = new Rectangle(lado == 0 ? x : x + largura - invasao, 25, invasao, 18);
            Color escuro = Color.web("#25043e");
            Color profundo = Color.web("#10021e");
            mancha.setFill(new LinearGradient(lado == 0 ? 0 : 1, 0, lado == 0 ? 1 : 0, 0, true,
                    CycleMethod.NO_CYCLE, new Stop(0, profundo), new Stop(0.65, escuro),
                    new Stop(1, intensidade >= 1 ? escuro : Color.TRANSPARENT)));
            getChildren().add(mancha);
        }
        // Uma nova fissura a cada cinco acúmulos; os veios crescem continuamente entre marcos.
        int fissuras = Math.min(20, acumulos / 5);
        for (int i = 0; i < fissuras; i++) {
            boolean esquerda = i % 2 == 0;
            double origem = esquerda ? x : x + largura;
            double direcao = esquerda ? 1 : -1;
            double y = 27 + ((i * 7) % 14);
            double comprimento = invasao * (0.60 + (i % 3) * 0.19);
            double[] pontos = {origem, y, origem + direcao * comprimento * 0.23, y + 3,
                    origem + direcao * comprimento * 0.43, y - 2,
                    origem + direcao * comprimento * 0.70, y + 2,
                    origem + direcao * comprimento, y - 3};
            adicionarVeio(pontos, intensidade, i);
            if (acumulos >= 20) {
                adicionarVeio(new double[]{pontos[4], pontos[5], pontos[4] + direcao * 5, y + 6,
                        pontos[4] + direcao * comprimento * 0.26, y + 9}, intensidade * 0.75, i + 3);
            }
        }
    }

    private void adicionarVeio(double[] pontos, double intensidade, int indice) {
        Path sombra = caminho(pontos, "corruption-crack-shadow");
        sombra.setStrokeWidth(1.7 + intensidade * 1.2);
        Path vermelho = caminho(pontos, "corruption-crack-red");
        vermelho.setStrokeWidth(0.65 + intensidade * 0.9);
        Path energia = caminho(pontos, "corruption-crack-energy");
        energia.setStrokeWidth(0.55 + intensidade * 0.6);
        energia.getStrokeDashArray().setAll(2.5, 19.5);
        energia.strokeDashOffsetProperty().bind(fase.multiply(-88).add(indice * 4.7));
        getChildren().addAll(sombra, vermelho, energia);
    }

    private Path caminho(double[] pontos, String estilo) {
        Path path = new Path(new MoveTo(pontos[0], pontos[1]));
        for (int j = 2; j < pontos.length; j += 2) path.getElements().add(new LineTo(pontos[j], pontos[j + 1]));
        path.getStyleClass().add(estilo);
        return path;
    }
}
