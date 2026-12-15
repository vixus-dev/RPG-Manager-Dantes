package br.com.dantesrpg.controller.map;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

/**
 * Overlay radial (rosa dos ventos) exibido ao clicar com o botão direito em um peão,
 * permitindo escolher a direção para a qual o peão deve virar ou iniciar o movimento livre.
 */
public final class RosaDosVentosOverlay extends Pane {

    private record DirecaoConfig(String sigla, String nome, double anguloTela) {}

    private static final List<DirecaoConfig> DIRECOES = List.of(
            new DirecaoConfig("N", "Norte", 0.0),
            new DirecaoConfig("NE", "Nordeste", 45.0),
            new DirecaoConfig("L", "Leste", 90.0),
            new DirecaoConfig("SE", "Sudeste", 135.0),
            new DirecaoConfig("S", "Sul", 180.0),
            new DirecaoConfig("SO", "Sudoeste", 225.0),
            new DirecaoConfig("O", "Oeste", 270.0),
            new DirecaoConfig("NO", "Noroeste", 315.0)
    );

    private static final double RAIO_ANEL = 80.0;
    private static final double RAIO_BOTOES = 58.0;
    private static final double TAMANHO_BOTAO = 34.0;
    private static final double TAMANHO_CENTRO = 38.0;

    private final StackPane disco = new StackPane();
    private final List<Button> botoesDirecao = new ArrayList<>();
    private final Button botaoMoverCentro = new Button();

    private DoubleConsumer aoSelecionarDirecao;
    private Runnable aoSelecionarMover;

    public RosaDosVentosOverlay() {
        getStyleClass().add("rosa-ventos-backdrop");
        setVisible(false);
        setManaged(false);
        setPickOnBounds(false);

        construirDisco();
        getChildren().add(disco);

        setFocusTraversable(true);
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                fechar();
                e.consume();
            }
        });
    }

    private void construirDisco() {
        disco.getStyleClass().add("rosa-ventos-disco");
        disco.setPrefSize(RAIO_ANEL * 2, RAIO_ANEL * 2);
        disco.setMinSize(RAIO_ANEL * 2, RAIO_ANEL * 2);
        disco.setMaxSize(RAIO_ANEL * 2, RAIO_ANEL * 2);
        disco.setPickOnBounds(false);

        Circle anelExterno = new Circle(RAIO_ANEL);
        anelExterno.getStyleClass().add("rosa-ventos-anel");
        anelExterno.setMouseTransparent(true);

        Circle anelInterno = new Circle(RAIO_BOTOES - 14.0);
        anelInterno.getStyleClass().add("rosa-ventos-anel-interno");
        anelInterno.setMouseTransparent(true);

        disco.getChildren().addAll(anelExterno, anelInterno);

        for (DirecaoConfig dir : DIRECOES) {
            Button btn = criarBotaoDirecao(dir);
            double rad = Math.toRadians(dir.anguloTela());
            double offsetX = Math.sin(rad) * RAIO_BOTOES;
            double offsetY = -Math.cos(rad) * RAIO_BOTOES;
            btn.setTranslateX(offsetX);
            btn.setTranslateY(offsetY);
            botoesDirecao.add(btn);
            disco.getChildren().add(btn);
        }

        configurarBotaoCentro();
        disco.getChildren().add(botaoMoverCentro);
    }

    private Button criarBotaoDirecao(DirecaoConfig dir) {
        Button btn = new Button();
        btn.getStyleClass().add("rosa-ventos-botao");
        btn.setPrefSize(TAMANHO_BOTAO, TAMANHO_BOTAO);
        btn.setMinSize(TAMANHO_BOTAO, TAMANHO_BOTAO);
        btn.setMaxSize(TAMANHO_BOTAO, TAMANHO_BOTAO);
        btn.setCursor(Cursor.HAND);
        btn.setAccessibleText("Virar para " + dir.nome());
        btn.setTooltip(new Tooltip("Virar para " + dir.nome() + " (" + dir.sigla() + ")"));

        SVGPath seta = new SVGPath();
        seta.setContent("M 0 -6 L 4.5 4 L 0 1.5 L -4.5 4 Z");
        seta.getStyleClass().add("rosa-ventos-seta");
        seta.setRotate(dir.anguloTela());

        Label sigla = new Label(dir.sigla());
        sigla.getStyleClass().add("rosa-ventos-rotulo");

        StackPane conteudo = new StackPane(seta, sigla);
        conteudo.setAlignment(Pos.CENTER);
        seta.setTranslateY(-5.5);
        sigla.setTranslateY(6.0);
        btn.setGraphic(conteudo);

        btn.setOnAction(e -> {
            DoubleConsumer callback = aoSelecionarDirecao;
            fechar();
            if (callback != null) {
                callback.accept(dir.anguloTela());
            }
        });
        btn.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> {
            if (e.getButton() == MouseButton.SECONDARY) {
                e.consume();
            }
        });
        return btn;
    }

    private void configurarBotaoCentro() {
        botaoMoverCentro.getStyleClass().add("rosa-ventos-centro");
        botaoMoverCentro.setPrefSize(TAMANHO_CENTRO, TAMANHO_CENTRO);
        botaoMoverCentro.setMinSize(TAMANHO_CENTRO, TAMANHO_CENTRO);
        botaoMoverCentro.setMaxSize(TAMANHO_CENTRO, TAMANHO_CENTRO);
        botaoMoverCentro.setCursor(Cursor.HAND);
        botaoMoverCentro.setAccessibleText("Mover peão livremente");
        botaoMoverCentro.setTooltip(new Tooltip("Pegar peão para mover livremente"));

        SVGPath iconeMover = new SVGPath();
        iconeMover.setContent("M 0 -8 L 3 -5 L 1 -5 L 1 -1 L 5 -1 L 5 -3 L 8 0 L 5 3 L 5 1 L 1 1 L 1 5 L 3 5 L 0 8 L -3 5 L -1 5 L -1 1 L -5 1 L -5 3 L -8 0 L -5 -3 L -5 -1 L -1 -1 L -1 -5 L -3 -5 Z");
        iconeMover.getStyleClass().add("rosa-ventos-icone-centro");
        botaoMoverCentro.setGraphic(iconeMover);

        botaoMoverCentro.setOnAction(e -> {
            Runnable callback = aoSelecionarMover;
            fechar();
            if (callback != null) {
                callback.run();
            }
        });
    }

    /**
     * Exibe a rosa dos ventos centralizada na posição informada (coordenadas locais deste overlay).
     */
    public void abrir(double localX, double localY, Double anguloAtualTela,
                      DoubleConsumer aoSelecionarDirecao, Runnable aoSelecionarMover) {
        this.aoSelecionarDirecao = aoSelecionarDirecao;
        this.aoSelecionarMover = aoSelecionarMover;

        posicionarEDestacar(localX, localY, anguloAtualTela);

        setVisible(true);
        setManaged(true);
        toFront();
        requestFocus();

        disco.setOpacity(0.0);
        disco.setScaleX(0.84);
        disco.setScaleY(0.84);
        FadeTransition fade = new FadeTransition(Duration.millis(150), disco);
        fade.setFromValue(0.0);
        fade.setToValue(1.0);
        ScaleTransition scale = new ScaleTransition(Duration.millis(150), disco);
        scale.setFromX(0.84);
        scale.setFromY(0.84);
        scale.setToX(1.0);
        scale.setToY(1.0);
        new ParallelTransition(fade, scale).play();
    }

    /** Atualiza posição e destaque direcional enquanto a rosa dos ventos já estiver aberta. */
    public void reposicionar(double localX, double localY, Double anguloAtualTela) {
        if (!isVisible()) {
            return;
        }
        posicionarEDestacar(localX, localY, anguloAtualTela);
    }

    private void posicionarEDestacar(double localX, double localY, Double anguloAtualTela) {
        atualizarDestaqueAtual(anguloAtualTela);
        Point2D centro = calcularCentroClamped(localX, localY);
        disco.setLayoutX(centro.getX() - RAIO_ANEL);
        disco.setLayoutY(centro.getY() - RAIO_ANEL);
    }

    private Point2D calcularCentroClamped(double localX, double localY) {
        double largura = getWidth() > 0 ? getWidth()
                : (getParent() instanceof javafx.scene.layout.Region reg && reg.getWidth() > 0 ? reg.getWidth() : 400.0);
        double altura = getHeight() > 0 ? getHeight()
                : (getParent() instanceof javafx.scene.layout.Region reg && reg.getHeight() > 0 ? reg.getHeight() : 400.0);
        double margemX = Math.min(RAIO_ANEL + 8.0, largura / 2.0);
        double margemY = Math.min(RAIO_ANEL + 8.0, altura / 2.0);
        double cx = Math.max(margemX, Math.min(largura - margemX, localX));
        double cy = Math.max(margemY, Math.min(altura - margemY, localY));
        return new Point2D(cx, cy);
    }

    public void fechar() {
        if (!isVisible()) {
            return;
        }
        setVisible(false);
        setManaged(false);
        aoSelecionarDirecao = null;
        aoSelecionarMover = null;
    }

    public Point2D calcularCentroLocalDeScene(double sceneX, double sceneY) {
        return sceneToLocal(sceneX, sceneY);
    }

    private void atualizarDestaqueAtual(Double anguloAtualTela) {
        for (int i = 0; i < DIRECOES.size(); i++) {
            Button btn = botoesDirecao.get(i);
            btn.getStyleClass().remove("rosa-ventos-botao-ativo");
            if (anguloAtualTela != null) {
                double diff = Math.abs((((DIRECOES.get(i).anguloTela() - anguloAtualTela) % 360.0) + 540.0) % 360.0 - 180.0);
                if (diff <= 22.5) {
                    btn.getStyleClass().add("rosa-ventos-botao-ativo");
                }
            }
        }
    }
}
