package br.com.dantesrpg.controller.editor;

import br.com.dantesrpg.controller.map.render3d.MotorAnimacao3D;
import javafx.animation.AnimationTimer;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.AmbientLight;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;

/**
 * Mesa giratória 3D reutilizável do editor: exibe um {@link Node} 3D centralizado, normalizado
 * e em rotação contínua. O usuário pode arrastar para girar manualmente.
 *
 * <p>A animação só consome quadros enquanto a janela está visível e o visualizador está
 * visível na árvore de cena (por exemplo, abas inativas ficam pausadas). Chame
 * {@link #parar()} ao descartar o visualizador.
 */
public final class Visualizador3D extends StackPane {
    private static final double RAIO_NORMALIZADO = 0.5;
    private static final double CAMPO_DE_VISAO = 28.0;
    private static final double MARGEM = 1.28;
    private static final long PAUSA_APOS_ARRASTE_NS = 1_600_000_000L;

    private final Rotate giro = new Rotate(25, Rotate.Y_AXIS);
    private final Rotate inclinacao = new Rotate(-14, Rotate.X_AXIS);
    private final Scale escala = new Scale(1, 1, 1, 0, 0, 0);
    private final Group raizConteudo = new Group();
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final SubScene cena;
    private final double velocidadeGrausPorSegundo;
    private final AnimationTimer relogio;
    private final MotorAnimacao3D motorAnimacoes = new MotorAnimacao3D();

    private final boolean animarSomenteEmHover;
    private long ultimoQuadro;
    private long pausadoAte;
    private double ultimoMouseX;
    private boolean temConteudo;
    private boolean arrastandoMouse;
    private boolean quadroInicialRenderizado;

    public Visualizador3D(double largura, double altura, double velocidadeGrausPorSegundo, Color luzDestaque) {
        this(largura, altura, velocidadeGrausPorSegundo, luzDestaque, false);
    }

    public Visualizador3D(double largura, double altura, double velocidadeGrausPorSegundo, Color luzDestaque,
            boolean modoMiniaturaCard) {
        this.velocidadeGrausPorSegundo = velocidadeGrausPorSegundo;
        this.animarSomenteEmHover = modoMiniaturaCard;
        getStyleClass().add("viewer3d");
        setMinSize(0, 0);
        setPrefSize(largura, altura);
        setAlignment(Pos.CENTER);

        if (!Platform.isSupported(ConditionalFeature.SCENE3D)) {
            Label aviso = new Label("3D indisponível");
            aviso.getStyleClass().add("viewer3d-aviso");
            getChildren().add(aviso);
            cena = null;
            relogio = null;
            return;
        }

        Group inclinado = new Group();
        inclinado.getTransforms().add(inclinacao);
        Group girando = new Group();
        girando.getTransforms().add(giro);
        raizConteudo.getTransforms().add(escala);
        girando.getChildren().add(raizConteudo);
        inclinado.getChildren().add(girando);

        AmbientLight ambiente = new AmbientLight(Color.gray(0.56));
        PointLight chave = new PointLight(Color.gray(0.92));
        chave.setTranslateX(-1.3);
        chave.setTranslateY(-1.7);
        chave.setTranslateZ(-2.2);
        PointLight contraluz = new PointLight(luzDestaque == null ? Color.gray(0.4) : luzDestaque.deriveColor(0, 1, 0.9, 1));
        contraluz.setTranslateX(1.6);
        contraluz.setTranslateY(-0.6);
        contraluz.setTranslateZ(1.4);

        Group raiz3D = new Group(inclinado, ambiente, chave, contraluz);
        cena = new SubScene(raiz3D, largura, altura, true,
                modoMiniaturaCard ? SceneAntialiasing.DISABLED : SceneAntialiasing.BALANCED);
        cena.setFill(Color.TRANSPARENT);
        cena.setCamera(camera);
        cena.setManaged(false);
        cena.widthProperty().bind(widthProperty());
        cena.heightProperty().bind(heightProperty());
        camera.setNearClip(0.05);
        camera.setFarClip(50);
        camera.setFieldOfView(CAMPO_DE_VISAO);
        widthProperty().addListener((obs, anterior, atual) -> ajustarCamera());
        heightProperty().addListener((obs, anterior, atual) -> ajustarCamera());
        ajustarCamera();
        getChildren().add(cena);

        setCursor(Cursor.OPEN_HAND);
        setOnMousePressed(evento -> {
            arrastandoMouse = true;
            ultimoMouseX = evento.getSceneX();
            setCursor(Cursor.CLOSED_HAND);
        });
        setOnMouseDragged(evento -> {
            double delta = evento.getSceneX() - ultimoMouseX;
            ultimoMouseX = evento.getSceneX();
            giro.setAngle(giro.getAngle() + delta * 0.9);
            pausadoAte = System.nanoTime() + PAUSA_APOS_ARRASTE_NS;
        });
        setOnMouseReleased(evento -> {
            arrastandoMouse = false;
            setCursor(Cursor.OPEN_HAND);
        });

        relogio = new AnimationTimer() {
            @Override
            public void handle(long agora) {
                if (ultimoQuadro == 0) {
                    ultimoQuadro = agora;
                    return;
                }
                double segundos = Math.min(0.1, (agora - ultimoQuadro) / 1_000_000_000.0);
                ultimoQuadro = agora;
                if (!temConteudo || !visivelNaArvore()) {
                    return;
                }
                if (animarSomenteEmHover && quadroInicialRenderizado && !isHover() && !arrastandoMouse && agora >= pausadoAte) {
                    return;
                }
                quadroInicialRenderizado = true;
                if (motorAnimacoes.temAnimacoes()) {
                    motorAnimacoes.avancar(Math.min(segundos, 0.05));
                }
                if (agora < pausadoAte) {
                    return;
                }
                giro.setAngle((giro.getAngle() + velocidadeGrausPorSegundo * segundos) % 360.0);
            }
        };
        sceneProperty().addListener((obs, anterior, atual) -> {
            if (atual == null) {
                relogio.stop();
                ultimoQuadro = 0;
            } else {
                relogio.start();
            }
        });
        if (getScene() != null) {
            relogio.start();
        }
    }

    /** Substitui o modelo exibido. Aceita {@code null} para limpar. */
    public void setConteudo(Node modelo) {
        motorAnimacoes.limpar();
        raizConteudo.getChildren().clear();
        temConteudo = false;
        quadroInicialRenderizado = false;
        if (cena == null || modelo == null) {
            return;
        }
        Group suporte = new Group(modelo);
        raizConteudo.getChildren().setAll(suporte);
        Bounds limites = suporte.getBoundsInLocal();
        if (limites.isEmpty() || limites.getWidth() <= 0 && limites.getHeight() <= 0) {
            return;
        }
        double centroX = (limites.getMinX() + limites.getMaxX()) / 2.0;
        double centroY = (limites.getMinY() + limites.getMaxY()) / 2.0;
        double centroZ = (limites.getMinZ() + limites.getMaxZ()) / 2.0;
        suporte.setTranslateX(-centroX);
        suporte.setTranslateY(-centroY);
        suporte.setTranslateZ(-centroZ);

        double metadeVertical = limites.getHeight() / 2.0;
        double raioHorizontal = Math.hypot(limites.getWidth(), limites.getDepth()) / 2.0;
        double maior = Math.max(Math.max(metadeVertical, raioHorizontal), 0.0001);
        double fator = RAIO_NORMALIZADO / maior;
        escala.setX(fator);
        escala.setY(fator);
        escala.setZ(fator);
        motorAnimacoes.registrar(modelo, 0.0);
        if (motorAnimacoes.temAnimacoes()) {
            motorAnimacoes.aplicarTempo(0.0);
        }
        temConteudo = true;
    }

    /** Interrompe a animação e libera o conteúdo; o visualizador não deve ser reutilizado. */
    public void parar() {
        if (relogio != null) {
            relogio.stop();
        }
        motorAnimacoes.limpar();
        raizConteudo.getChildren().clear();
        temConteudo = false;
    }

    /** Define o ângulo inicial, útil para variar visualizadores lado a lado. */
    public void setAnguloInicial(double graus) {
        giro.setAngle(graus);
    }

    private void ajustarCamera() {
        double largura = Math.max(1, getWidth() > 0 ? getWidth() : getPrefWidth());
        double altura = Math.max(1, getHeight() > 0 ? getHeight() : getPrefHeight());
        double proporcao = largura / altura;
        double metadeNecessaria = RAIO_NORMALIZADO * MARGEM / Math.min(1.0, proporcao);
        double distancia = metadeNecessaria / Math.tan(Math.toRadians(CAMPO_DE_VISAO / 2.0));
        camera.setTranslateZ(-distancia);
    }

    private boolean visivelNaArvore() {
        if (getScene() == null || getScene().getWindow() == null || !getScene().getWindow().isShowing()) {
            return false;
        }
        for (Node no = this; no != null; no = no.getParent()) {
            if (!no.isVisible()) {
                return false;
            }
        }
        return true;
    }
}
