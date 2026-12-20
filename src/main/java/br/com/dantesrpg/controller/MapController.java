package br.com.dantesrpg.controller;

import br.com.dantesrpg.controller.service.SalasCombateService;
import br.com.dantesrpg.model.map.generation.salas.MapaSalas;
import br.com.dantesrpg.model.map.generation.salas.Encontros;
import br.com.dantesrpg.model.map.generation.PaletaBioma;
import br.com.dantesrpg.model.map.persistence.MapMetadata;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.resources.images.ImageCache;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.RowConstraints;
import javafx.scene.shape.ArcType;
import javafx.scene.paint.Color;
import java.util.List;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import br.com.dantesrpg.model.map.TerrainData;
import br.com.dantesrpg.model.map.TerrainData.*;
import br.com.dantesrpg.model.map.TileDefinition;
import br.com.dantesrpg.model.map.persistence.TileRegistry;
import br.com.dantesrpg.model.map.Dominio;

import java.util.HashMap;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.function.Consumer;
import javafx.scene.input.MouseEvent;

import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import br.com.dantesrpg.controller.map.AoEShapeCalculator;
import br.com.dantesrpg.controller.map.render2d.MapTokenRenderer;
import br.com.dantesrpg.controller.map.SquadModeHandler;

import javafx.embed.swing.SwingFXUtils;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.StackPane;
import javax.imageio.ImageIO;
import java.io.FileInputStream;

public class MapController {
    private SalasCombateService partidaSalas;
    private Button salvarSalas;
    private br.com.dantesrpg.model.map.EstadoMapa estadoMapaPrincipal = new br.com.dantesrpg.model.map.EstadoMapa();
    private br.com.dantesrpg.model.map.EstadoMapa estadoMapa = estadoMapaPrincipal;
    private br.com.dantesrpg.model.map.EstadoMapa estadoMapaHougou;
    private boolean visualizandoHougou;
    private Dominio hougouAtivo;
    private ToggleButton alternarTabuleiroHougou;
    private javafx.scene.layout.HBox controlesInferiorDireito;
    private final Consumer<CoordenadaMapa> ouvinteMapa = this::sincronizarEstadoMapa;
    private br.com.dantesrpg.controller.map.render2d.RenderizadorMapa2D renderizador2D;
    private br.com.dantesrpg.controller.map.render3d.RenderizadorMapa3D renderizador3D;
    private boolean visualizacao3D;
    private ToggleButton alternarVisualizacao;
    private final List<Node> controlesElevados=new ArrayList<>();
    private boolean sincronizandoCelulas;
    private final Set<CoordenadaMapa> celulasEmListenerEstilo = new HashSet<>();
    private boolean sincronizandoInteracao;
    private javafx.stage.Window janelaObservada;
    private final javafx.beans.value.ChangeListener<Boolean> ouvinteVisibilidade = (o,a,b) -> atualizarVisibilidadeJanela();
    private final Map<CoordenadaMapa, String> efeitosDesenhados = new HashMap<>();
    private final Map<CoordenadaMapa, List<Node>> nosChamaAnimada2D = new HashMap<>();
    private final javafx.animation.AnimationTimer timerAnimacaoChamas2D = new javafx.animation.AnimationTimer() {
        @Override
        public void handle(long now) {
            if (nosChamaAnimada2D.isEmpty()) {
                stop();
                return;
            }
            double t = now / 1_000_000_000.0;
            int idx = 0;
            for (List<Node> lista : nosChamaAnimada2D.values()) {
                double fase = idx++ * 0.85;
                double flicker = 0.76 + 0.24 * Math.sin(t * 9.0 + fase) * Math.cos(t * 5.3 + fase);
                double swayY = -1.8 * Math.abs(Math.sin(t * 7.2 + fase));
                double scale = 0.94 + 0.10 * Math.sin(t * 11.0 + fase);
                for (Node n : lista) {
                    n.setOpacity(Math.max(0.45, Math.min(1.0, flicker)));
                    n.setTranslateY(swayY);
                    n.setScaleX(scale);
                    n.setScaleY(scale);
                }
            }
        }
    };
    private CoordenadaMapa cursorGrade;
    private final Set<CoordenadaMapa> previewAtual = new LinkedHashSet<>();

	@FXML
	private GridPane mapGrid;
	@FXML
	private ToolBar topToolbar;
	@FXML
	private ToggleButton toggleMover;
	@FXML
	private ToggleButton toggleMirar;
	@FXML
	private ToggleGroup selectionToggleGroup;
	@FXML
	private Canvas aoeCanvas;
	@FXML
	private StackPane mapViewport;
	@FXML
	private StackPane mapContent;
	@FXML
	private ToggleButton btnMovimentoLivre;
	@FXML
	private ToggleButton btnEditorMapa;
	@FXML
	private Button btnPularSquad;
	@FXML
	private Button btnConfirmarAlvosMulti;
	@FXML
	private HBox floatingToggleBox;

	private double zoomLevel = 1.0;
	private static final double ZOOM_MIN = 0.3;
	private static final double ZOOM_MAX = 3.0;
	private static final double ZOOM_STEP = 0.1;
	private double dragAnchorX;
	private double dragAnchorY;
	private double dragAnchorHvalue;
	private double dragAnchorVvalue;
	private boolean dragOcorreu = false;

	private CombatController mainController;

	private int gridLargura;
	private int gridAltura;
	private final int CELL_SIZE = 40;

	private boolean modoSelecaoAlvo = false;
	private Habilidade habilidadeAtual;
	private boolean modoSelecaoMultipla = false;
	private int maxAlvosMultipla = 0;
	private int alvosRestantes;
	private List<Personagem> alvosSelecionadosMulti = new ArrayList<>();
	private boolean modoSelecaoMultiAoE = false;
	private int areasRestantes;
	private final List<AcaoMestreInput.AreaSelecionada> areasSelecionadasMultiAoE = new ArrayList<>();
	private Label labelContadorAlvos;

	private boolean modoMovimentoLivre = false;
	private Personagem peaoSelecionadoParaMover = null;
	private br.com.dantesrpg.controller.map.RosaDosVentosOverlay rosaDosVentosOverlay;
	private Personagem personagemRosaDosVentos = null;

	// Fallback de modo mover/mirar quando os toggles do toolbar não existem
	// (embedded).
	// Default: mirar (false), idêntico ao FXML externo onde toggleMirar começa
	// selecionado.
	private boolean moverModeEmbedded = false;

	private boolean isMoverMode() {
		return toggleMover != null ? toggleMover.isSelected() : moverModeEmbedded;
	}

	private void setMoverMode(boolean mover) {
		if (toggleMover != null)
			toggleMover.setSelected(mover);
		if (toggleMirar != null)
			toggleMirar.setSelected(!mover);
		this.moverModeEmbedded = mover;
	}

	private boolean modoSpawnInimigo = false;
	private String idMonstroEmSpawn = null;
	private boolean modoSelecaoExplosaoAmbiental = false;
	private Consumer<PontoMapa> aoSelecionarExplosaoAmbiental;
	private Runnable aoCancelarSelecaoExplosaoAmbiental;

	private boolean modoEditor = false;
	private TileDefinition editorTile = null;
	private javafx.stage.Stage editorWindowStage = null;

	// Modo Arremesso (jogador seleciona parede/inimigo adjacente com Alt+Botão Direito e arremessa com Alt+Arrastar/Clique)
	private boolean modoArremesso = false;
	private Personagem atorArremesso;
	private Personagem selecionadoParaArremesso;
	private boolean arrastandoArremesso2D = false;
	private Label bannerArremesso;
	private final List<CoordenadaMapa> marcasArremessoAtivas = new ArrayList<>();

	// Helpers (criados em initialize() e em inicializarHelpers())
	private AoEShapeCalculator aoeCalc;
	private MapTokenRenderer tokenRenderer;
	private SquadModeHandler squadHandler;

	private Personagem atorAtual;
	private Set<CoordenadaMapa> celulasAlcanceMovimento = new HashSet<>();

	private Pane[][] celulasDoGrid = new Pane[gridLargura][gridAltura];
	private boolean[][] paredesGrid = new boolean[gridLargura][gridAltura];

	private TipoTerreno[][] gridTerreno;
	private EfeitoInstance[][] gridEfeitos;
	private boolean sobreposicaoAguaTempestadeAtiva;
	private static final String ID_SOBREPOSICAO_AGUA_TEMPESTADE = "tempestade-agua-layer";

	private static final String ID_CAMADA_TERRENO_FX = "terreno-fx-layer";
	private static final String ID_CAMADA_DOMINIO_ZONA_FX = "dominio-zona-fx-layer";
	private static final String ID_CAMADA_AURA_FX = "aura-fx-layer";
	private static final String ID_CAMADA_ALCANCE_FX = "alcance-fx-layer";

	private final String CSS_ALCANCE_MOVIMENTO = "movimento-alcance";
	private final String CSS_ALCANCE_ATAQUE_MELEE = "ataque-alcance-melee";
	private final String CSS_ALCANCE_ATAQUE_RANGED = "ataque-alcance-ranged";
	private final String CSS_ALCANCE_ATAQUE_AOE = "ataque-alcance-aoe";

	// Sistema genérico de domínios
	private final Map<String, Dominio> dominiosAtivos = new HashMap<>();
	private final Map<String, List<Pane>> celulasVisuaisDominios = new HashMap<>();
	private final Map<CoordenadaMapa, Boolean> paredesOriginaisSuspensasPorDominio = new HashMap<>();
	private final Pane dominio2DOverlay = new Pane();
	private final javafx.scene.shape.Rectangle dominio2DOverlayClip = new javafx.scene.shape.Rectangle();
	private final Pane efeitosQuebra2DOverlay = new Pane();
	private final javafx.scene.shape.Rectangle efeitosQuebra2DOverlayClip = new javafx.scene.shape.Rectangle();
	private final Set<String> barreirasDestacadas = new HashSet<>();
	private String assinaturaDominios2D = "";
	private Personagem atorTurnoAtual;
	private Personagem atorTurnoVisual;

	private int cargasSpawnRestantes = 0;
	private List<Pane> celulasGuardiaoDestacadas = new ArrayList<>();
	private List<Pane> celulasVigiliaDestacadas = new ArrayList<>();
	private List<Pane> celulasHarmoniaDestacadas = new ArrayList<>();

	@FXML
	public void initialize() {
		if (selectionToggleGroup != null) {
			selectionToggleGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
				if (newToggle == null) {
					if (oldToggle != null)
						oldToggle.setSelected(true);
				} else {
					onToggleModo();
				}
			});
		}

		mapGrid.setOnMouseMoved(this::onMouseMovedNoGrid);
		configurarZoomEPan();

		squadHandler = new SquadModeHandler(this, aoeCalc,
				toggleMover, toggleMirar, celulasAlcanceMovimento);

		mapGrid.setOnMouseClicked(event -> {
			if (event.getButton() == javafx.scene.input.MouseButton.SECONDARY) {
				if (modoSpawnInimigo) {
					System.out.println("GM: Modo SPAWN cancelado.");
					mainController.notifySpawnConcluido();
					event.consume();
				}
			}
		});

		if (mapViewport != null) {
			javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
			clip.widthProperty().bind(mapViewport.widthProperty());
			clip.heightProperty().bind(mapViewport.heightProperty());
			mapViewport.setClip(clip);
		}
		if (mapContent != null && !mapContent.getChildren().contains(dominio2DOverlay)) {
			dominio2DOverlay.setMouseTransparent(true);
			dominio2DOverlay.setPickOnBounds(false);
			dominio2DOverlay.setClip(dominio2DOverlayClip);
			dominio2DOverlay.getStyleClass().add("dominio-2d-overlay");
			mapContent.getChildren().add(dominio2DOverlay);
		}
		if (mapContent != null && !mapContent.getChildren().contains(efeitosQuebra2DOverlay)) {
			efeitosQuebra2DOverlay.setMouseTransparent(true);
			efeitosQuebra2DOverlay.setPickOnBounds(false);
			efeitosQuebra2DOverlay.setClip(efeitosQuebra2DOverlayClip);
			mapContent.getChildren().add(efeitosQuebra2DOverlay);
		}
        inicializarRenderizadores();
        estadoMapa.observar(ouvinteMapa);

	}

	private void configurarZoomEPan() {
		if (mapViewport == null || mapContent == null) return;

		// Zoom com Ctrl + Scroll
		mapViewport.addEventFilter(ScrollEvent.SCROLL, event -> {
			if (!visualizacao3D && event.isControlDown()) {
				event.consume();
				double delta = event.getDeltaY();
				
				double oldZoom = zoomLevel;
				if (delta > 0) {
					zoomLevel = Math.min(ZOOM_MAX, zoomLevel + ZOOM_STEP);
				} else {
					zoomLevel = Math.max(ZOOM_MIN, zoomLevel - ZOOM_STEP);
				}
				
				double f = (zoomLevel / oldZoom) - 1;
				
				double dx = (event.getX() - (mapContent.getBoundsInParent().getWidth() / 2 + mapContent.getBoundsInParent().getMinX()));
				double dy = (event.getY() - (mapContent.getBoundsInParent().getHeight() / 2 + mapContent.getBoundsInParent().getMinY()));
				
				mapContent.setScaleX(zoomLevel);
				mapContent.setScaleY(zoomLevel);
				
				mapContent.setTranslateX(mapContent.getTranslateX() - f * dx);
				mapContent.setTranslateY(mapContent.getTranslateY() - f * dy);
			}
		});

		// Drag com botao do meio ou botao esquerdo para pan (em Modo Arremesso, Alt+Arrastar define direção do arremesso)
		mapViewport.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (visualizacao3D) return;
			if (modoArremesso && event.isAltDown() && event.isPrimaryButtonDown()) {
				dragAnchorX = event.getSceneX();
				dragAnchorY = event.getSceneY();
				arrastandoArremesso2D = false;
				dragOcorreu = false;
				return;
			}
			if (event.isMiddleButtonDown() || event.isPrimaryButtonDown()) {
				dragAnchorX = event.getSceneX();
				dragAnchorY = event.getSceneY();
				dragAnchorHvalue = mapContent.getTranslateX();
				dragAnchorVvalue = mapContent.getTranslateY();
				dragOcorreu = false;
				if (event.isMiddleButtonDown()) {
					event.consume();
				}
			}
		});

		mapViewport.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (visualizacao3D) return;
			if (modoArremesso && event.isAltDown() && event.isPrimaryButtonDown()) {
				double deltaX = event.getSceneX() - dragAnchorX;
				double deltaY = event.getSceneY() - dragAnchorY;
				if (Math.hypot(deltaX, deltaY) > 12) {
					arrastandoArremesso2D = true;
					dragOcorreu = true;
					int[] dir = quantizarDirecao8(deltaX, deltaY);
					if (dir[0] != 0 || dir[1] != 0) {
						atualizarPreviewArremessoDirecao(dir[0], dir[1]);
					}
					event.consume();
				}
				return;
			}
			if (event.isMiddleButtonDown() || event.isPrimaryButtonDown()) {
				double deltaX = event.getSceneX() - dragAnchorX;
				double deltaY = event.getSceneY() - dragAnchorY;
				
				if (Math.abs(deltaX) > 3 || Math.abs(deltaY) > 3) {
					dragOcorreu = true;
				}
				
				mapContent.setTranslateX(dragAnchorHvalue + deltaX);
				mapContent.setTranslateY(dragAnchorVvalue + deltaY);
				event.consume();
			}
		});

		mapViewport.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
			if (!visualizacao3D && arrastandoArremesso2D) {
				arrastandoArremesso2D = false;
				double deltaX = event.getSceneX() - dragAnchorX;
				double deltaY = event.getSceneY() - dragAnchorY;
				int[] dir = quantizarDirecao8(deltaX, deltaY);
				if (dir[0] != 0 || dir[1] != 0) {
					executarArremessoPorDirecao(dir[0], dir[1]);
				}
				event.consume();
			}
		});

		mapViewport.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> {
			if (modoArremesso && event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
				cancelarModoArremessoEReabrirHud();
				event.consume();
			} else if (modoSelecaoAlvo && modoSelecaoMultipla && !alvosSelecionadosMulti.isEmpty()
					&& event.getCode() == javafx.scene.input.KeyCode.ENTER) {
				confirmarSelecaoMultipla();
				publicarInteracao();
				event.consume();
			}
		});
	}

	public void zoomIn() {
        if (visualizacao3D) { renderizador3D.zoom(.85); return; }
		if (mapContent == null) return;
		zoomLevel = Math.min(ZOOM_MAX, zoomLevel + ZOOM_STEP);
		mapContent.setScaleX(zoomLevel);
		mapContent.setScaleY(zoomLevel);
	}

	public void zoomOut() {
        if (visualizacao3D) { renderizador3D.zoom(1.15); return; }
		if (mapContent == null) return;
		zoomLevel = Math.max(ZOOM_MIN, zoomLevel - ZOOM_STEP);
		mapContent.setScaleX(zoomLevel);
		mapContent.setScaleY(zoomLevel);
	}

	public void resetZoom() {
        if (visualizacao3D) { renderizador3D.restaurar(); return; }
		if (mapContent == null) return;
		zoomLevel = 1.0;
		mapContent.setScaleX(1.0);
		mapContent.setScaleY(1.0);
		mapContent.setTranslateX(0);
		mapContent.setTranslateY(0);
	}

	@FXML
	private void onZoomInClick() {
		zoomIn();
	}

	@FXML
	private void onZoomOutClick() {
		zoomOut();
	}

	@FXML
	private void onZoomResetClick() {
		resetZoom();
	}

	@FXML
	private void onMovimentoLivreClick() {
		if (mainController != null) {
			boolean ativar = !isModoMovimentoLivre();
			mainController.forEachMap(m -> m.toggleModoMovimentoLivre(ativar));
		} else {
			toggleModoMovimentoLivre(!this.modoMovimentoLivre);
		}
	}

	@FXML
	private void onEditorMapaClick() {
		if (mainController != null) {
			boolean ativar = !isModoEditor();
			mainController.forEachMap(m -> m.setModoEditor(ativar));
		} else {
			setModoEditor(!this.modoEditor);
		}
	}

	@FXML
	private void onBestiarioClick() {
		if (mainController != null) {
			// O MapController pede para o Main abrir a janela do Bestiário
			mainController.abrirJanelaBestiario();
		}
	}

	private void onMouseMovedNoGrid(MouseEvent event) {
        cursorGrade = new CoordenadaMapa((int)(event.getX()/CELL_SIZE),(int)(event.getY()/CELL_SIZE));
		if (modoSelecaoExplosaoAmbiental) {
			desenharPreviewExplosaoAmbiental(event.getX(), event.getY());
			return;
		}
		if (!modoSelecaoAlvo || isMoverMode() || habilidadeAtual == null) {
			limparCanvas();
			return;
		}
		desenharVisualAoE(event.getX(), event.getY());
	}

	private void desenharPreviewExplosaoAmbiental(double mouseX, double mouseY) {
		limparCanvas();
		if (aoeCanvas == null) {
			return;
		}

		int x = (int) (mouseX / CELL_SIZE);
		int y = (int) (mouseY / CELL_SIZE);
		if (!dentroDoGrid(x, y)) {
			return;
		}

		GraphicsContext gc = aoeCanvas.getGraphicsContext2D();
		double raio = CELL_SIZE * 1.5;
		double centroX = x * CELL_SIZE + CELL_SIZE / 2.0;
		double centroY = y * CELL_SIZE + CELL_SIZE / 2.0;
		gc.setFill(Color.rgb(235, 92, 32, 0.32));
		gc.setStroke(Color.rgb(255, 181, 54, 0.92));
		gc.setLineWidth(2);
		gc.fillOval(centroX - raio, centroY - raio, raio * 2, raio * 2);
		gc.strokeOval(centroX - raio, centroY - raio, raio * 2, raio * 2);
	}

	public void limparCanvas() {
        previewAtual.clear();
        atualizarPreview3D();
		if (aoeCanvas != null) {
			GraphicsContext gc = aoeCanvas.getGraphicsContext2D();
			gc.clearRect(0, 0, aoeCanvas.getWidth(), aoeCanvas.getHeight());
		}
	}

	private void desenharVisualAoE(double mouseX, double mouseY) {
		limparCanvas();
		if (atorAtual == null)
			return;

		boolean areasDeArma = !habilidadeAtual.getAreasAtaque().isEmpty();
		if (areasDeArma && !celulasAlcanceMovimento.contains(
				new CoordenadaMapa((int) (mouseX / CELL_SIZE), (int) (mouseY / CELL_SIZE)))) return;
        if(aoeCalc!=null)previewAtual.addAll(aoeCalc.calcularForma((int)(mouseX/CELL_SIZE),(int)(mouseY/CELL_SIZE),habilidadeAtual,atorAtual,dominiosAtivos));

		GraphicsContext gc = aoeCanvas.getGraphicsContext2D();
		gc.setFill(Color.rgb(148, 0, 211, 0.3)); // Roxo translúcido
		gc.setStroke(Color.rgb(148, 0, 211, 0.8));
		gc.setLineWidth(2);
		if (areasDeArma) {
			// Uma única malha de células, inclusive nas interseções e nos bloqueios por paredes.
			for (CoordenadaMapa celula : previewAtual) {
				gc.fillRect(celula.x() * CELL_SIZE, celula.y() * CELL_SIZE, CELL_SIZE, CELL_SIZE);
			}
			return;
		}

		double atorPixelX = (atorAtual.getPosX() * CELL_SIZE) + ((atorAtual.getTamanhoX() * CELL_SIZE) / 2.0);
		double atorPixelY = (atorAtual.getPosY() * CELL_SIZE) + ((atorAtual.getTamanhoY() * CELL_SIZE) / 2.0);

		double alcancePixels = habilidadeAtual.getAlcanceEfetivo(atorAtual) * CELL_SIZE + (CELL_SIZE / 2.0);

		TipoAlvo tipo = habilidadeAtual.getTipoAlvoEfetivo();
		if (tipo == TipoAlvo.AREA) {
			// Lógica "Cone 360": Círculo centrado no ATOR
			// TamanhoArea é considerado o Diâmetro (ex: 5 = raio 2.5)
			double raioPixels = (habilidadeAtual.getTamanhoArea() / 1.5) * CELL_SIZE;

			// Desenha o círculo em volta do ator (ignorando o mouse X/Y para o centro)
			gc.fillOval(atorPixelX - raioPixels, atorPixelY - raioPixels, raioPixels * 2, raioPixels * 2);
			gc.strokeOval(atorPixelX - raioPixels, atorPixelY - raioPixels, raioPixels * 2, raioPixels * 2);

		} else if (tipo == TipoAlvo.AREA_QUADRADA) {
			int tamanho = habilidadeAtual.getTamanhoArea(); // Ex: 3 (3x3)
			int raio = (tamanho - 1) / 2;

			// Pega a célula onde o mouse está (Snap to Grid)
			int gridX = (int) (mouseX / CELL_SIZE);
			int gridY = (int) (mouseY / CELL_SIZE);

			// Calcula o canto superior esquerdo do quadrado em pixels
			double drawX = (gridX - raio) * CELL_SIZE;
			double drawY = (gridY - raio) * CELL_SIZE;
			double drawSize = tamanho * CELL_SIZE;

			gc.fillRect(drawX, drawY, drawSize, drawSize);
			gc.strokeRect(drawX, drawY, drawSize, drawSize);

		} else if (tipo == TipoAlvo.AREA_CIRCULAR) {
			double raio = (habilidadeAtual.getTamanhoArea() / 2.0) * CELL_SIZE;
			int gridX = (int) (mouseX / CELL_SIZE);
			int gridY = (int) (mouseY / CELL_SIZE);
			double snapX = gridX * CELL_SIZE + (CELL_SIZE / 2.0);
			double snapY = gridY * CELL_SIZE + (CELL_SIZE / 2.0);

			gc.fillOval(snapX - raio, snapY - raio, raio * 2, raio * 2);
			gc.strokeOval(snapX - raio, snapY - raio, raio * 2, raio * 2);

		} else if (tipo == TipoAlvo.CONE) {
			double anguloCone = habilidadeAtual.getAnguloCone();
			double deltaX = mouseX - atorPixelX;
			double deltaY = mouseY - atorPixelY; // Y cresce para baixo na tela

			// Invertendo o Y para a matemática bater com o fillArc
			double anguloMouseGraus = Math.toDegrees(Math.atan2(-deltaY, deltaX));

			for (int desvio : habilidadeAtual.getAngulosDesvio()) {
				// Centraliza o cone no mouse
				double startAngle = anguloMouseGraus + desvio - (anguloCone / 2.0);

				gc.fillArc(atorPixelX - alcancePixels, atorPixelY - alcancePixels, alcancePixels * 2, alcancePixels * 2,
						startAngle, anguloCone, ArcType.ROUND);

				gc.strokeArc(atorPixelX - alcancePixels, atorPixelY - alcancePixels, alcancePixels * 2,
						alcancePixels * 2, startAngle, anguloCone, ArcType.ROUND);
			}
		} else if (tipo == TipoAlvo.LINHA) {
			double larguraLinha = CELL_SIZE * Math.max(1, habilidadeAtual.getTamanhoArea());
			gc.save();
			gc.translate(atorPixelX, atorPixelY);
			double deltaX = mouseX - atorPixelX;
			double deltaY = mouseY - atorPixelY;
			double angle = Math.toDegrees(Math.atan2(deltaY, deltaX));
			gc.rotate(angle);
			gc.fillRect(0, -larguraLinha / 2, alcancePixels, larguraLinha);
			gc.strokeRect(0, -larguraLinha / 2, alcancePixels, larguraLinha);
			gc.restore();

		}

		if (modoSelecaoMultiAoE && !areasSelecionadasMultiAoE.isEmpty()) {
			if (habilidadeAtual != null && habilidadeAtual.getTipoAlvoEfetivo() == TipoAlvo.AREA_CIRCULAR) {
				double raioArea = (habilidadeAtual.getTamanhoArea() / 2.0) * CELL_SIZE;
				gc.setFill(Color.rgb(255, 140, 32, 0.24));
				gc.setStroke(Color.rgb(255, 196, 84, 0.90));
				for (AcaoMestreInput.AreaSelecionada area : areasSelecionadasMultiAoE) {
					double cx = area.epicentro().x() * CELL_SIZE + CELL_SIZE / 2.0;
					double cy = area.epicentro().y() * CELL_SIZE + CELL_SIZE / 2.0;
					gc.fillOval(cx - raioArea, cy - raioArea, raioArea * 2, raioArea * 2);
					gc.strokeOval(cx - raioArea, cy - raioArea, raioArea * 2, raioArea * 2);
				}
			}
			gc.setFill(Color.rgb(255, 176, 32, 0.9));
			gc.setStroke(Color.rgb(255, 225, 150, 1.0));
			for (AcaoMestreInput.AreaSelecionada area : areasSelecionadasMultiAoE) {
				double centroX = area.epicentro().x() * CELL_SIZE + CELL_SIZE / 2.0;
				double centroY = area.epicentro().y() * CELL_SIZE + CELL_SIZE / 2.0;
				double raioMarcador = Math.max(4.0, CELL_SIZE * 0.16);
				gc.fillOval(centroX - raioMarcador, centroY - raioMarcador,
						raioMarcador * 2, raioMarcador * 2);
				gc.strokeOval(centroX - raioMarcador, centroY - raioMarcador,
						raioMarcador * 2, raioMarcador * 2);
			}
		}
	}

	private void onGridCellMouseEntered(Pane cell, int x, int y) {
		Personagem p = getPersonagemNaCelula(x, y);
		if (p != null && p.getEfeitosAtivos().containsKey("Guardião")) {
			desenharAlcanceGuardiao(x, y);
		} else {
			limparDestaqueGuardiao();
		}

		// Pálida Vigília: mostra alcance de cura (raio 5) ao passar o cursor
		if (p != null && p.getArmaEquipada() instanceof br.com.dantesrpg.model.armas.unicas.PalidaVigilia
				&& !p.getEfeitosAtivos().containsKey("CD: Pálida Vigília")) {
			desenharAlcanceVigilia(p.getPosX(), p.getPosY());
		} else {
			limparDestaqueVigilia();
		}

		// Anjo Caído V2 (Harmonia Perfeita): mostra alcance de ataque 360° (raio 2)
		if (p != null && p.getEfeitosAtivos().containsKey("Τέλεια αρμονία")) {
			desenharAlcanceHarmonia(p.getPosX(), p.getPosY());
		} else {
			limparDestaqueHarmonia();
		}

		if (!modoSelecaoAlvo || isMoverMode() || habilidadeAtual == null) {
			return;
		}

		boolean celularDiretamenteNoAlcance = celulasAlcanceMovimento.contains(new CoordenadaMapa(x, y));
		Personagem hoverTarget = getAlvoDeAtaqueNaCelula(x, y, atorAtual);
		boolean alvoNoAlcance = alvoNoAlcanceDoAtaque(hoverTarget, x, y, celularDiretamenteNoAlcance);

		if (!alvoNoAlcance) {
			if (modoSelecaoMultiAoE && !areasSelecionadasMultiAoE.isEmpty()) {
				atualizarPreviewMultiAoE(List.of());
			} else if (modoSelecaoMultipla) {
				atualizarPreviewSelecaoMultipla(null);
			} else {
				mainController.limparSelecaoDeAlvo();
				limparDestaquesPeoes();
			}
			return;
		}

		if (!habilidadeAtual.getAreasAtaque().isEmpty() && habilidadeAtual.getTipoAlvoEfetivo().isFormatoAreaComEpicentro()) {
			Map<Personagem, Double> impactos = celularDiretamenteNoAlcance
					? aoeCalc.multiplicadoresNaForma(x, y, habilidadeAtual, atorAtual, dominiosAtivos) : Map.of();
			destacarPeoesAlvo(new ArrayList<>(impactos.keySet()));
			mainController.preverImpactosArma(impactos);
			return;
		}

		switch (habilidadeAtual.getTipoAlvoEfetivo()) {
			case AREA_QUADRADA:
				if (celularDiretamenteNoAlcance) desenharPreviewQuadrado(x, y);
				break;
			case AREA:
			case AREA_CIRCULAR:
				if (celularDiretamenteNoAlcance) desenharPreviewCircular(x, y);
				break;
			case LINHA:
				if (celularDiretamenteNoAlcance) desenharPreviewLinha(x, y);
				break;
			case CONE:
				if (celularDiretamenteNoAlcance) desenharPreviewCone(x, y);
				break;
			default: // INDIVIDUAL ou MULTIPLOS
				if (hoverTarget != null
						&& (!hoverTarget.equals(atorAtual) || (habilidadeAtual != null && habilidadeAtual.afetaSiMesmo()))
						&& br.com.dantesrpg.model.combat.DomainManager.podemInteragir(atorAtual, hoverTarget, dominiosAtivos.values())) {
					if (modoSelecaoMultipla) {
						atualizarPreviewSelecaoMultipla(hoverTarget);
					} else {
						List<Personagem> lista = new ArrayList<>();
						lista.add(hoverTarget);
						mainController.alvosIdentificadosNoMapa(lista);
						destacarPeoesAlvo(lista);
					}
				} else {
					if (modoSelecaoMultipla) {
						atualizarPreviewSelecaoMultipla(null);
					} else {
						mainController.limparSelecaoDeAlvo();
						limparDestaquesPeoes();
					}
				}
				break;
		}
	}

	private void desenharAlcanceGuardiao(int centroX, int centroY) {
		desenharAlcanceHover(centroX, centroY, 3, "alcance-guardiao", celulasGuardiaoDestacadas);
	}

	private void limparDestaqueGuardiao() {
		limparDestaqueHover("alcance-guardiao", celulasGuardiaoDestacadas);
	}

	// --- PÁLIDA VIGÍLIA: Alcance de cura em área (raio 5) ---
	private void desenharAlcanceVigilia(int centroX, int centroY) {
		desenharAlcanceHover(centroX, centroY, 5, "alcance-vigilia", celulasVigiliaDestacadas);
	}

	private void limparDestaqueVigilia() {
		limparDestaqueHover("alcance-vigilia", celulasVigiliaDestacadas);
	}

	// --- ANJO CAÍDO V2 (Harmonia Perfeita): Alcance de ataque 360° (raio 2) ---
	private void desenharAlcanceHarmonia(int centroX, int centroY) {
		desenharAlcanceHover(centroX, centroY, 2, "alcance-harmonia", celulasHarmoniaDestacadas);
	}

	private void limparDestaqueHarmonia() {
		limparDestaqueHover("alcance-harmonia", celulasHarmoniaDestacadas);
	}

	/** Aplica uma classe CSS de alcance ao passar o cursor sem duplicar marcas na célula. */
	private void desenharAlcanceHover(int centroX, int centroY, int raio, String cssClass, List<Pane> destino) {
		limparDestaqueHover(cssClass, destino);
		for (int y = centroY - raio; y <= centroY + raio; y++) {
			for (int x = centroX - raio; x <= centroX + raio; x++) {
				if (dentroDoGrid(x, y) && (!paredesGrid[x][y] || (x == centroX && y == centroY))) {
					Pane cell = obterCelula(x, y);
					if (cell == null) continue;
					if (!cell.getStyleClass().contains(cssClass)) {
						cell.getStyleClass().add(cssClass);
					}
					destino.add(cell);
				}
			}
		}
	}

	private void limparDestaqueHover(String cssClass, List<Pane> origem) {
		if (origem.isEmpty())
			return;
		for (Pane cell : origem) {
			cell.getStyleClass().remove(cssClass);
		}
		origem.clear();
	}

	private void onGridCellClicked(MouseEvent event, Pane cell, int x, int y) {
        try { processarCliqueCelula(event,cell,x,y); }
        finally { publicarInteracao(); }
    }

    private void processarCliqueCelula(MouseEvent event, Pane cell, int x, int y) {
		if (dragOcorreu) {
			dragOcorreu = false;
			event.consume();
			return;
		}
		if (modoArremesso) {
			if (event.getButton() == javafx.scene.input.MouseButton.SECONDARY && event.isAltDown()) {
				selecionarAlvoParaArremesso(x, y);
				event.consume();
				return;
			}
			if (event.getButton() == javafx.scene.input.MouseButton.PRIMARY && event.isAltDown()) {
				executarArremessoPorAlvo(x, y);
				event.consume();
				return;
			}
			if (event.getButton() == javafx.scene.input.MouseButton.SECONDARY && !event.isAltDown()) {
				cancelarModoArremessoEReabrirHud();
				event.consume();
				return;
			}
			event.consume();
			return;
		}
		// 1. Botão Direito: Seleciona peão para movimento livre ou cancela seleção (e fecha rosa dos ventos)
		if (event.getButton() == javafx.scene.input.MouseButton.SECONDARY) {
			if (rosaDosVentosOverlay != null && rosaDosVentosOverlay.isVisible()) {
				rosaDosVentosOverlay.fechar();
			}
			if (modoEditor) {
				event.consume();
				return;
			}
			if (modoSelecaoExplosaoAmbiental) {
				cancelarModoSelecaoExplosaoAmbiental();
				event.consume();
				return;
			}
			if (modoSpawnInimigo) {
				System.out.println("GM: Modo SPAWN cancelado via clique na célula.");
				mainController.notifySpawnConcluido();
				event.consume();
				return;
			}

			if (peaoSelecionadoParaMover != null) {
				System.out.println("MAPA (GM): Cancelou movimento livre do peão: " + peaoSelecionadoParaMover.getNome());
				peaoSelecionadoParaMover = null;
				setCombatCursor(javafx.scene.Cursor.DEFAULT);
			} else {
				Personagem alvoNaCelula = getPersonagemNaCelula(x, y);
				if (alvoNaCelula != null) {
					peaoSelecionadoParaMover = alvoNaCelula;
					System.out.println("MAPA (GM): 'Pegou' o peão (botão direito): " + alvoNaCelula.getNome());
					setCombatCursor(javafx.scene.Cursor.CLOSED_HAND);
				} else {
					System.out.println("MAPA (GM): Clique com botão direito em célula vazia.");
				}
			}
			event.consume();
			return;
		}

		// 2. Botão Esquerdo com peão já selecionado para movimento livre: Posiciona (não abre rosa)
		if (event.getButton() == javafx.scene.input.MouseButton.PRIMARY && peaoSelecionadoParaMover != null) {
			if (rosaDosVentosOverlay != null && rosaDosVentosOverlay.isVisible()) {
				rosaDosVentosOverlay.fechar();
			}
			if (tentarCruzarBordaDominio(peaoSelecionadoParaMover, peaoSelecionadoParaMover.getPosX(),
					peaoSelecionadoParaMover.getPosY(), x, y)) {
				event.consume();
				return;
			}
			if (paredesGrid[x][y]) {
				System.out.println("MAPA (GM): Não pode soltar em parede.");
				event.consume();
				return;
			}

			int oldX = peaoSelecionadoParaMover.getPosX();
			int oldY = peaoSelecionadoParaMover.getPosY();
			// Move
			peaoSelecionadoParaMover.setPosX(x);
			peaoSelecionadoParaMover.setPosY(y);
			notificarMovimentoConcluidoNoMapa(peaoSelecionadoParaMover, oldX, oldY, x, y);

			// Atualiza visual
			if (mainController != null) {
				mainController.forEachMap(m -> m.desenharPeoes(mainController.getCombatentes()));
			} else {
				desenharPeoes(getCombatentes());
			}

			// Solta
			System.out.println("MAPA (GM): Soltou " + peaoSelecionadoParaMover.getNome() + " em (" + x + "," + y + ")");
			peaoSelecionadoParaMover = null;
			setCombatCursor(javafx.scene.Cursor.DEFAULT);
			event.consume();
			return;
		}

		// Modos Especiais
		if (modoSelecaoExplosaoAmbiental) {
			if (paredesGrid[x][y]) {
				System.out.println("MAPA: O epicentro da explosão deve ser uma célula transitável.");
				return;
			}
			Consumer<PontoMapa> seletor = aoSelecionarExplosaoAmbiental;
			if (seletor != null) {
				seletor.accept(new PontoMapa(x, y));
			}
			return;
		}

		if (modoEditor) {
			if (editorTile != null) {
				aplicarTileNoEditor(cell, editorTile, x, y);
			} else {
				System.out.println("EDITOR: Nenhum tile selecionado. Abra o catalogo e selecione um tile.");
			}
			return;
		}

		if (modoSpawnInimigo) {
			if (paredesGrid[x][y]) {
				System.out.println("MAPA (SPAWN): Parede.");
				return;
			}

			// Spawna
			mainController.resolverSpawn(idMonstroEmSpawn, x, y);

			// Decrementa Cargas
			cargasSpawnRestantes--;
			System.out.println("MAPA: Spawn realizado. Restam: " + cargasSpawnRestantes);

			if (cargasSpawnRestantes <= 0) {
				System.out.println("MAPA: Cargas de spawn esgotadas.");
				// Notifica CombatController para limpar estado global e sincronizar o outro
				// mapa
				mainController.notifySpawnConcluido();
			}
			return;
		}

		if (modoMovimentoLivre) {
			if (peaoSelecionadoParaMover == null) {
				Personagem alvoNaCelula = getPersonagemNaCelula(x, y);

				if (alvoNaCelula != null) {
					peaoSelecionadoParaMover = alvoNaCelula;
					System.out.println("MAPA (GM): 'Pegou' o peão: " + alvoNaCelula.getNome());
					mapGrid.getScene().setCursor(javafx.scene.Cursor.CLOSED_HAND);
				} else {
					System.out.println("MAPA (GM): Clique em célula vazia.");
				}
				return;
			}

			if (tentarCruzarBordaDominio(peaoSelecionadoParaMover, peaoSelecionadoParaMover.getPosX(),
					peaoSelecionadoParaMover.getPosY(), x, y)) {
				return;
			}
			if (paredesGrid[x][y]) {
				System.out.println("MAPA (GM): Não pode soltar em parede.");
				return;
			}

			int oldX = peaoSelecionadoParaMover.getPosX();
			int oldY = peaoSelecionadoParaMover.getPosY();
			// Move
			peaoSelecionadoParaMover.setPosX(x);
			peaoSelecionadoParaMover.setPosY(y);
			notificarMovimentoConcluidoNoMapa(peaoSelecionadoParaMover, oldX, oldY, x, y);

			// Atualiza visual
			if (mainController != null) {
				mainController.forEachMap(m -> m.desenharPeoes(mainController.getCombatentes()));
			} else {
				desenharPeoes(getCombatentes());
			}

			// Solta
			System.out.println("MAPA (GM): Soltou " + peaoSelecionadoParaMover.getNome() + " em (" + x + "," + y + ")");
			peaoSelecionadoParaMover = null;
			mapGrid.getScene().setCursor(javafx.scene.Cursor.OPEN_HAND);
			return;
		}

		if (rosaDosVentosOverlay != null && rosaDosVentosOverlay.isVisible()) {
			rosaDosVentosOverlay.fechar();
		}

		if (squadHandler != null && squadHandler.isModoSquad() && atorAtual != null) {
			tratarCliqueSquad(cell, x, y);
			return;
		}

		if (!modoSelecaoAlvo || atorAtual == null) {
			if (event.getButton() == javafx.scene.input.MouseButton.PRIMARY && !modoMovimentoLivre) {
				Personagem alvoNaCelula = getPersonagemNaCelula(x, y);
				if (alvoNaCelula != null) {
					abrirRosaDosVentos(alvoNaCelula, event);
					event.consume();
				}
			}
			return;
		}

		// MODO MOVER
		if (isMoverMode()) {
			if (atorAtual.getRaca() != null && !atorAtual.getRaca().podeSeMover(atorAtual)) {
				System.out.println("MAPA: " + atorAtual.getNome() + " nao pode se mover enquanto estiver em postura.");
				return;
			}
			if (tentarCruzarBordaDominio(atorAtual, atorAtual.getPosX(), atorAtual.getPosY(), x, y)) {
				return;
			}
			if (celulasAlcanceMovimento.contains(new CoordenadaMapa(x, y))) {
				// Prioridade: Saída
				if (estadoMapa.getTerreno(x,y)==TipoTerreno.SAIDA) {
					mainController.acionarTransicaoDeMapa(atorAtual);
					return;
				}
				int custoMovimento = calcularDistancia(atorAtual.getPosX(), atorAtual.getPosY(), x, y);
				if (custoMovimento < 0 || custoMovimento > atorAtual.getMovimentoRestanteTurno())
					return;


				int oldX = atorAtual.getPosX();
				int oldY = atorAtual.getPosY();
				atorAtual.setMovimentoRestanteTurno(atorAtual.getMovimentoRestanteTurno() - custoMovimento);
				atorAtual.setPosX(x);
				atorAtual.setPosY(y);
				notificarMovimentoConcluidoNoMapa(atorAtual, oldX, oldY, x, y);

				mainController.forEachMap(m -> m.desenharPeoes(mainController.getCombatentes()));

				if (mainController != null) {
					mainController.verificarInteracaoTerreno(atorAtual);
					mainController.notificarMovimentoRealizado();
				}

				if (modoSelecaoAlvo && habilidadeAtual != null) {
					setMoverMode(false);
					calcularEExibirAtaqueRange(atorAtual, habilidadeAtual);
					limparCanvas();
				} else {
					calcularEExibirMovimento(atorAtual);
				}
			}
		}
		// MODO MIRAR
		else {

			// Verifica AoE
			if (habilidadeAtual != null) {
				TipoAlvo tipo = habilidadeAtual.getTipoAlvoEfetivo();
				if (tipo == TipoAlvo.AREA || tipo.isFormatoAreaComEpicentro()
						|| tipo == TipoAlvo.LINHA || tipo == TipoAlvo.CONE) {
					selecionarAreaComEpicentro(x, y);
					return;
				}
			}

			// Verifica Single Target (Peão, Objeto ou Barreira de Domínio)
			Personagem alvo = getAlvoDeAtaqueNaCelula(x, y, atorAtual);
			boolean celularNoAlcance = celulasAlcanceMovimento.contains(new CoordenadaMapa(x, y));
			boolean alvoNoAlcance = alvoNoAlcanceDoAtaque(alvo, x, y, celularNoAlcance);

			if (alvoNoAlcance) {
				if (alvo != null
						&& (!alvo.equals(atorAtual) || (habilidadeAtual != null && habilidadeAtual.afetaSiMesmo()))
						&& br.com.dantesrpg.model.combat.DomainManager.podemInteragir(atorAtual, alvo, dominiosAtivos.values())) {
					if (atorAtual.isClone() && alvo.isClone() && atorAtual.getCriador() == alvo.getCriador()) {
						System.out.println("MAPA: Clone não pode atacar seu aliado clone!");
						return;
					}
					if (modoSelecaoMultipla) {
						boolean permiteRepetir = habilidadeAtual == null || habilidadeAtual.permiteRepetirAlvo();
						if (!permiteRepetir && alvosSelecionadosMulti.contains(alvo)) {
							alvosSelecionadosMulti.remove(alvo);
							alvosRestantes = Math.max(0, maxAlvosMultipla - alvosSelecionadosMulti.size());
							atualizarTextoContadorSelecao();
							atualizarBotaoConfirmarAlvosMulti();
							atualizarPreviewSelecaoMultipla(null);
							return;
						}
						alvosSelecionadosMulti.add(alvo);
						alvosRestantes = Math.max(0, maxAlvosMultipla - alvosSelecionadosMulti.size());
						atualizarTextoContadorSelecao();
						atualizarBotaoConfirmarAlvosMulti();
						if (alvosRestantes <= 0) {
							confirmarSelecaoMultipla();
						} else {
							atualizarPreviewSelecaoMultipla(null);
						}
					} else {
						mainController.adicionarAlvoSelecionado(alvo);
						sairModoSelecao();
					}
				}
			}
		}
	}

	private void calcularAlcanceBFS(int startX, int startY, int maxDist, String cssClass) {
		if (maxDist <= 0 || aoeCalc == null)
			return;
		limparDestaquesAlcance();

		Set<CoordenadaMapa> celulas;
		if (cssClass.equals(CSS_ALCANCE_MOVIMENTO)) {
			celulas = aoeCalc.calcularCelulasMovimento(startX, startY, maxDist, dominiosAtivos);
		} else if (habilidadeAtual != null && habilidadeAtual.ignoraParedes()) {
			celulas = aoeCalc.calcularCelulasAtaqueIgnorandoParedes(startX, startY, maxDist, dominiosAtivos);
			if (habilidadeAtual.afetaSiMesmo()) {
				celulas.add(new CoordenadaMapa(startX, startY));
			}
		} else {
			celulas = aoeCalc.calcularCelulasAtaque(startX, startY, maxDist, dominiosAtivos);
			if (habilidadeAtual != null && habilidadeAtual.afetaSiMesmo()) {
				celulas.add(new CoordenadaMapa(startX, startY));
			}
		}
		for (CoordenadaMapa c : celulas) {
			Pane cell = obterCelula(c.x(), c.y());
			if (cell != null && !cell.getStyleClass().contains(cssClass)) {
				cell.getStyleClass().add(cssClass);
			}
			celulasAlcanceMovimento.add(c);
		}
	}

	private boolean temLinhaDeVisao(int x0, int y0, int x1, int y1) {
		return aoeCalc != null && aoeCalc.temLinhaDeVisao(x0, y0, x1, y1);
	}

	private void onToggleModo() {
        if(sincronizandoInteracao)return;
		if (atorAtual == null)
			return;

		limparCanvas();

		if (isMoverMode()) {
			System.out.println("MAPA: Modo Mover (Squad/Normal).");
			calcularEExibirMovimento(atorAtual);
		} else {
			System.out.println("MAPA: Modo Mirar (Squad/Normal).");
			calcularEExibirAtaqueRange(atorAtual, habilidadeAtual);
		}
        publicarInteracao();
	}

	public void atualizarBotaoPularSquad() {
		if (btnPularSquad == null || squadHandler == null)
			return;
		boolean mostrar = squadHandler.isModoSquad();
		btnPularSquad.setVisible(mostrar);
		btnPularSquad.setManaged(mostrar);
		btnPularSquad.setDisable(!mostrar);
	}

    public void setMainController(CombatController mainController) {
        estadoMapa.desobservar(ouvinteMapa);
        this.mainController = mainController;
        estadoMapaPrincipal = mainController.getEstadoMapa();
        estadoMapa = estadoMapaPrincipal;
        estadoMapa.observar(ouvinteMapa);
        if (estadoMapa.getLargura() > 0) sincronizarEstadoMapa(null);
        sincronizarParedesDestrutiveis();
		setSobreposicaoAguaTempestadeAtiva(mainController != null
				&& mainController.isSobreposicaoAguaTempestadeAtiva());
	}

	// ========== ACESSORES PARA HELPERS (SquadModeHandler, etc.) ==========

	public Personagem getAtorAtual() {
		return atorAtual;
	}

	public void setAtorAtual(Personagem ator) {
		this.atorAtual = ator;
	}

	public Habilidade getHabilidadeAtual() {
		return habilidadeAtual;
	}

	public void setHabilidadeAtual(Habilidade hab) {
		this.habilidadeAtual = hab;
	}

	public void setModoSelecaoAlvo(boolean v) {
		this.modoSelecaoAlvo = v;
	}

	public CombatController getMainController() {
		return mainController;
	}

	public List<Personagem> getCombatentes() {
		return mainController != null ? mainController.getCombatentes() : new ArrayList<>();
	}

	public void setCombatCursor(javafx.scene.Cursor cursor) {
		if (mapGrid.getScene() != null)
			mapGrid.getScene().setCursor(cursor);
	}

	public void carregarMapaDeImagem(File mapaFile) {
		try (FileInputStream fis = new FileInputStream(mapaFile)) {
			carregarMapaDeImagem(fis, mapaFile.getName());
		} catch (Exception e) {
			System.err.println("Erro ao abrir arquivo do mapa: " + mapaFile.getName());
			e.printStackTrace();
			preencherComChaoPadrao();
		}
	}

    public void carregarMapaDeImagem(InputStream is, String nomeMapa) {
        Image imagem = new Image(is);
        if (imagem.isError()) throw new IllegalArgumentException("Não foi possível ler o mapa " + nomeMapa, imagem.getException());
        TileRegistry registro = TileRegistry.getInstance();
        TileDefinition[][] tiles = new TileDefinition[(int) imagem.getWidth()][(int) imagem.getHeight()];
        PixelReader leitor = imagem.getPixelReader();
        for (int x=0;x<tiles.length;x++) for (int y=0;y<tiles[x].length;y++) {
            int rgb = leitor.getArgb(x,y);
            tiles[x][y] = registro.getByRgb((rgb >> 16)&255,(rgb >> 8)&255,rgb&255);
        }
        carregarMapaProcedural(tiles);
    }

    public void carregarMapaProcedural(TileDefinition[][] matrizTiles) {
        iniciarGrade(matrizTiles, null);
    }

    public boolean emSalas() { return partidaSalas != null && estadoMapa == estadoMapaPrincipal; }

    public void prepararExpansao() {
        restaurarParedesOriginaisSuspensasPorDominio();
        previewAtual.clear();
        marcasArremessoAtivas.clear();
    }

    public void processarRupturas() {
        if (emSalas()) partidaSalas.processarRupturas();
    }

    public void atualizarVitoriasSalas() {
        if (emSalas()) partidaSalas.atualizarVitorias();
    }

    public void carregarSalas(MapaSalas salas, Encontros encontros) {
        iniciarGrade(PaletaBioma.matriz(salas), new SalasCombateService(this, mainController, salas, encontros));
        partidaSalas.posicionarEquipe(List.of());
        sincronizarParedesDestrutiveis();
        desenharPeoes(getCombatentes());
    }

    private void iniciarGrade(TileDefinition[][] matrizTiles, SalasCombateService partida) {
        if (partidaSalas != null) partidaSalas.encerrar();
        partidaSalas = partida;
        if (this.hougouAtivo != null || this.visualizandoHougou || this.estadoMapa != this.estadoMapaPrincipal) {
            limparEstadoHougouLocal();
        }
        estadoMapaPrincipal.carregar(matrizTiles, TileRegistry.getInstance().getDefault(),
                partida == null ? null : partida.geometria());
    }

    public br.com.dantesrpg.model.map.EstadoMapa getEstadoMapa() { return estadoMapa; }

    public br.com.dantesrpg.model.map.EstadoMapa getEstadoMapaPrincipal() { return estadoMapaPrincipal; }

    public boolean hasHougouAtivo() { return hougouAtivo != null && estadoMapaHougou != null; }

    public boolean isVisualizandoHougou() { return visualizandoHougou && hasHougouAtivo(); }

    public List<Personagem> filtrarCombatentesParaVisaoAtual(List<Personagem> combatentes) {
        if (combatentes == null || combatentes.isEmpty()) return List.of();
        if (!hasHougouAtivo()) {
            return combatentes.stream().filter(java.util.Objects::nonNull).toList();
        }
        List<Personagem> visiveis = new ArrayList<>();
        for (Personagem p : combatentes) {
            if (p == null) continue;
            boolean noHougou = hougouAtivo.contemParticipanteHougou(p);
            if (visualizandoHougou == noHougou) {
                visiveis.add(p);
            }
        }
        return visiveis;
    }

    public void ativarTabuleiroHougou(Dominio hougou, br.com.dantesrpg.model.map.EstadoMapa tabuleiroHougou) {
        if (hougou == null || tabuleiroHougou == null) {
            desativarTabuleiroHougou();
            return;
        }
        this.hougouAtivo = hougou;
        this.estadoMapaHougou = tabuleiroHougou;
        atualizarBotaoHougou();
        if (this.visualizandoHougou && this.estadoMapa == tabuleiroHougou) {
            recarregarVisualizacaoDoEstadoMapa(false);
        } else {
            definirVisualizacaoHougou(true);
        }
    }

    public void desativarTabuleiroHougou() {
        boolean haviaHougou = hasHougouAtivo() || visualizandoHougou || estadoMapa != estadoMapaPrincipal;
        limparEstadoHougouLocal();
        if (haviaHougou) {
            recarregarVisualizacaoDoEstadoMapa(false);
        }
    }

    private void limparEstadoHougouLocal() {
        if (this.estadoMapa != null) {
            this.estadoMapa.desobservar(ouvinteMapa);
        }
        this.hougouAtivo = null;
        this.estadoMapaHougou = null;
        this.visualizandoHougou = false;
        this.estadoMapa = this.estadoMapaPrincipal;
        this.estadoMapa.observar(ouvinteMapa);
        atualizarBotaoHougou();
    }

    public void definirVisualizacaoHougou(boolean verHougou) {
        boolean novoEstado = verHougou && hasHougouAtivo();
        br.com.dantesrpg.model.map.EstadoMapa destino = novoEstado ? estadoMapaHougou : estadoMapaPrincipal;
        if (this.visualizandoHougou == novoEstado && this.estadoMapa == destino) {
            atualizarBotaoHougou();
            return;
        }
        if (this.estadoMapa != null) {
            this.estadoMapa.desobservar(ouvinteMapa);
        }
        this.visualizandoHougou = novoEstado;
        this.estadoMapa = destino;
        this.estadoMapa.observar(ouvinteMapa);
        atualizarBotaoHougou();
        recarregarVisualizacaoDoEstadoMapa(false);
    }

    private void atualizarBotaoHougou() {
        if (alternarTabuleiroHougou == null) {
            return;
        }
        boolean ativo = hasHougouAtivo();
        alternarTabuleiroHougou.setVisible(ativo);
        alternarTabuleiroHougou.setManaged(ativo);
        alternarTabuleiroHougou.setDisable(!ativo);
        alternarTabuleiroHougou.setSelected(ativo && visualizandoHougou);
        alternarTabuleiroHougou.setText(visualizandoHougou ? "Hougou" : "Principal");
    }

    private void sincronizarEstadoMapa(CoordenadaMapa c) {
        if (c == null) {
            recarregarVisualizacaoDoEstadoMapa(!emSalas());
        } else {
            if (!celulasEmListenerEstilo.contains(c)) {
                sincronizarCelula(c.x(),c.y());
            }
            if(renderizador3D!=null)renderizador3D.atualizarCelula(c);
        }
    }

    private void recarregarVisualizacaoDoEstadoMapa(boolean limparDominios) {
        restaurarParedesOriginaisSuspensasPorDominio();
        if (salvarSalas != null) salvarSalas.setVisible(emSalas());
        gridLargura=estadoMapa.getLargura(); gridAltura=estadoMapa.getAltura();
        paredesGrid=estadoMapa.paredesParaConsulta(); gridTerreno=estadoMapa.terrenosParaConsulta();
        gridEfeitos=estadoMapa.efeitosParaConsulta();
        celulasAlcanceMovimento.clear(); efeitosDesenhados.clear(); nosChamaAnimada2D.clear(); timerAnimacaoChamas2D.stop(); celulasVisuaisDominios.clear();
        if (limparDominios) {
            dominiosAtivos.clear();
        }
        celulasGuardiaoDestacadas.clear(); celulasVigiliaDestacadas.clear(); celulasHarmoniaDestacadas.clear();
        mapGrid.getChildren().clear(); mapGrid.getColumnConstraints().clear(); mapGrid.getRowConstraints().clear();
        celulasDoGrid=new Pane[gridLargura][gridAltura];
        aoeCanvas.setWidth(gridLargura*CELL_SIZE); aoeCanvas.setHeight(gridAltura*CELL_SIZE);
        double larguraPx = gridLargura * CELL_SIZE;
        double alturaPx = gridAltura * CELL_SIZE;
        dominio2DOverlay.setMinSize(larguraPx, alturaPx);
        dominio2DOverlay.setPrefSize(larguraPx, alturaPx);
        dominio2DOverlay.setMaxSize(larguraPx, alturaPx);
        dominio2DOverlayClip.setWidth(larguraPx);
        dominio2DOverlayClip.setHeight(alturaPx);
        efeitosQuebra2DOverlay.setMinSize(larguraPx, alturaPx);
        efeitosQuebra2DOverlay.setPrefSize(larguraPx, alturaPx);
        efeitosQuebra2DOverlay.setMaxSize(larguraPx, alturaPx);
        efeitosQuebra2DOverlayClip.setWidth(larguraPx);
        efeitosQuebra2DOverlayClip.setHeight(alturaPx);
        efeitosQuebra2DOverlay.getChildren().clear();
        assinaturaDominios2D = "";
        limparCanvas();
        inicializarHelpers();
        renderizador2D.carregar(estadoMapa);
        if (renderizador3D!=null) renderizador3D.carregar(estadoMapa);
        if (!limparDominios) {
            reaplicarVisuaisDominiosNoGrid();
        }
        sincronizarParedesDestrutiveis();
        desenharPeoes(getCombatentes()); resetZoom();
        atualizarVisualDominiosGrau1();
    }

    private Pane obterCelula(int x,int y) {
        if(!dentroDoGrid(x,y) || celulasDoGrid==null || x>=celulasDoGrid.length
                || celulasDoGrid[x]==null || y>=celulasDoGrid[x].length)return null;
        Pane existente=celulasDoGrid[x][y];
        if(existente!=null)return existente;
        Pane cell=new Pane();celulasDoGrid[x][y]=cell;
        cell.setOnMouseClicked(e -> onGridCellClicked(e,cell,x,y));
        cell.setOnMouseEntered(e -> onGridCellMouseEntered(cell,x,y));
        cell.getStyleClass().addListener((javafx.collections.ListChangeListener<String>) change -> {
            if(sincronizandoCelulas)return;
            CoordenadaMapa coord = new CoordenadaMapa(x, y);
            // Evita re-entrância em cell.getStyleClass() enquanto ListChangeBuilder.commit() ainda está ativo.
            if(!celulasEmListenerEstilo.add(coord))return;
            try {
                List<String> marcas=new ArrayList<>(cell.getStyleClass());
                marcas.removeAll(TileRegistry.getInstance().getAllCssClasses());marcas.remove("map-cell");
                estadoMapa.definirMarcas(x,y,marcas);
                reordenarCamadasCelula2D(cell, CELL_SIZE);
            } finally {
                celulasEmListenerEstilo.remove(coord);
            }
        });
        sincronizarCelula(x,y);
        return cell;
    }

    private void prepararGrade2D() {
        if(mapGrid.getColumnConstraints().isEmpty()) {
            for(int x=0;x<gridLargura;x++)mapGrid.getColumnConstraints().add(new ColumnConstraints(CELL_SIZE));
            for(int y=0;y<gridAltura;y++)mapGrid.getRowConstraints().add(new RowConstraints(CELL_SIZE));
        }
        for(int x=0;x<gridLargura;x++)for(int y=0;y<gridAltura;y++) {
            Pane cell=obterCelula(x,y);
            if(cell.getParent()==null)mapGrid.add(cell,x,y);
        }
    }

    private void sincronizarCelula(int x,int y) {
        if (!dentroDoGrid(x,y) || celulasDoGrid[x][y]==null) return;
        if (celulasEmListenerEstilo.contains(new CoordenadaMapa(x, y))) return;
        boolean anterior=sincronizandoCelulas; sincronizandoCelulas=true;
        try {
            Pane cell=celulasDoGrid[x][y];
            List<String> classes=new ArrayList<>();
            if (estadoMapa.semSuperficie(x,y)) {
                classes.add("mapa-sem-superficie");
            } else {
                classes.add("map-cell");
                classes.add(estadoMapa.getTile(x,y).getCssClass());
                classes.addAll(estadoMapa.getMarcas(x,y));
            }
            if (!cell.getStyleClass().equals(classes)) cell.getStyleClass().setAll(classes);
            CoordenadaMapa c=new CoordenadaMapa(x,y);
            String assinaturaEfeitos = calcularAssinaturaEfeitosCelula(x, y);
            if (!assinaturaEfeitos.equals(efeitosDesenhados.get(c))) {
                efeitosDesenhados.put(c, assinaturaEfeitos);
                atualizarVisualTerreno(x,y);
            }
            sincronizarVisualFimbulwinterCelula2D(cell, x, y);
            reordenarCamadasCelula2D(cell, CELL_SIZE);
        } finally { sincronizandoCelulas=anterior; }
    }

    /**
     * Garante a ordem estrita de exibição em cada célula 2D:
     * Chão (base do Pane) -> Overlays -> Domínios -> Auras -> Movimentação/Ataque (topo).
     */
    public static void reordenarCamadasCelula2D(Pane cell, double cellSize) {
        if (cell == null) {
            return;
        }
        List<String> classesDominio = new ArrayList<>();
        List<String> classesAura = new ArrayList<>();
        List<String> classesAlcance = new ArrayList<>();
        for (String cls : cell.getStyleClass()) {
            if (cls == null) continue;
            if (cls.startsWith("zona-dominio-") || cls.startsWith("fimbulwinter-")) {
                classesDominio.add(cls);
            } else if (cls.startsWith("zona-aura-")) {
                classesAura.add(cls);
            } else if (cls.equals("movimento-alcance") || cls.startsWith("ataque-alcance-")
                    || cls.equals("alcance-guardiao") || cls.equals("alcance-vigilia")
                    || cls.equals("alvo-parede-destacada") || cls.startsWith("arremesso-")) {
                classesAlcance.add(cls);
            }
        }

        List<Node> camadaOverlays = new ArrayList<>();
        List<Node> camadaDominioImagens = new ArrayList<>();
        List<Node> outrosNos = new ArrayList<>();
        javafx.scene.layout.Region regDominio = null;
        javafx.scene.layout.Region regAura = null;
        javafx.scene.layout.Region regAlcance = null;

        for (Node n : cell.getChildren()) {
            String id = n.getId();
            if (ID_CAMADA_TERRENO_FX.equals(id) || ID_SOBREPOSICAO_AGUA_TEMPESTADE.equals(id)) {
                camadaOverlays.add(n);
            } else if (ID_CAMADA_DOMINIO_ZONA_FX.equals(id) && n instanceof javafx.scene.layout.Region r) {
                regDominio = r;
            } else if (ID_CAMADA_AURA_FX.equals(id) && n instanceof javafx.scene.layout.Region r) {
                regAura = r;
            } else if (ID_CAMADA_ALCANCE_FX.equals(id) && n instanceof javafx.scene.layout.Region r) {
                regAlcance = r;
            } else if (id != null && id.startsWith("dominio-fx-")) {
                camadaDominioImagens.add(n);
            } else {
                outrosNos.add(n);
            }
        }

        List<Node> ordenados = new ArrayList<>();
        ordenados.addAll(camadaOverlays);
        if (!classesDominio.isEmpty()) {
            if (regDominio == null) {
                regDominio = criarCamadaRegiaoCelula(ID_CAMADA_DOMINIO_ZONA_FX, cellSize);
            }
            List<String> classesRegDom = new ArrayList<>();
            classesRegDom.add(ID_CAMADA_DOMINIO_ZONA_FX);
            classesRegDom.addAll(classesDominio);
            if (!regDominio.getStyleClass().equals(classesRegDom)) {
                regDominio.getStyleClass().setAll(classesRegDom);
            }
            ordenados.add(regDominio);
        }
        ordenados.addAll(camadaDominioImagens);
        ordenados.addAll(outrosNos);

        if (!classesAura.isEmpty()) {
            if (regAura == null) {
                regAura = criarCamadaRegiaoCelula(ID_CAMADA_AURA_FX, cellSize);
            }
            List<String> classesRegAura = new ArrayList<>();
            classesRegAura.add(ID_CAMADA_AURA_FX);
            classesRegAura.addAll(classesAura);
            if (!regAura.getStyleClass().equals(classesRegAura)) {
                regAura.getStyleClass().setAll(classesRegAura);
            }
            ordenados.add(regAura);
        }

        if (!classesAlcance.isEmpty()) {
            if (regAlcance == null) {
                regAlcance = criarCamadaRegiaoCelula(ID_CAMADA_ALCANCE_FX, cellSize);
            }
            List<String> classesRegAlcance = new ArrayList<>();
            classesRegAlcance.add(ID_CAMADA_ALCANCE_FX);
            classesRegAlcance.addAll(classesAlcance);
            if (!regAlcance.getStyleClass().equals(classesRegAlcance)) {
                regAlcance.getStyleClass().setAll(classesRegAlcance);
            }
            ordenados.add(regAlcance);
        }

        if (!cell.getChildren().equals(ordenados)) {
            cell.getChildren().setAll(ordenados);
        }
    }

    private static javafx.scene.layout.Region criarCamadaRegiaoCelula(String id, double cellSize) {
        javafx.scene.layout.Region reg = new javafx.scene.layout.Region();
        reg.setId(id);
        reg.setMinSize(cellSize, cellSize);
        reg.setPrefSize(cellSize, cellSize);
        reg.setMaxSize(cellSize, cellSize);
        reg.setMouseTransparent(true);
        reg.setPickOnBounds(false);
        return reg;
    }

    private void inicializarRenderizadores() {
        renderizador2D=new br.com.dantesrpg.controller.map.render2d.RenderizadorMapa2D(mapContent,
                lista -> { prepararGrade2D(); if(tokenRenderer!=null)tokenRenderer.desenharPeoes(lista); },
                lista -> { if(tokenRenderer!=null)tokenRenderer.destacarPeoesAlvo(lista); });
        boolean suporta=javafx.application.Platform.isSupported(javafx.application.ConditionalFeature.SCENE3D);
        ToggleButton alternar=new ToggleButton("3D"); alternarVisualizacao=alternar; alternar.getStyleClass().add("mapa-vista-toggle");
        alternar.setTooltip(new javafx.scene.control.Tooltip(suporta?"Alternar entre tabuleiro 2D e 3D":"3D indisponível neste dispositivo"));
        alternar.setDisable(!suporta);
        ToggleButton alternarHougou = new ToggleButton("Principal");
        alternarTabuleiroHougou = alternarHougou;
        alternarHougou.getStyleClass().add("mapa-vista-toggle");
        alternarHougou.setTooltip(new javafx.scene.control.Tooltip("Alternar visualização entre Tabuleiro Principal e Hougou"));
        alternarHougou.setVisible(false);
        alternarHougou.setManaged(false);
        alternarHougou.setDisable(true);
        alternarHougou.setOnAction(e -> definirVisualizacaoHougou(alternarHougou.isSelected()));
        if(suporta) {
            renderizador3D=new br.com.dantesrpg.controller.map.render3d.RenderizadorMapa3D(this::clicarEm3D,this::apontarEm3D,
                    p -> mainController!=null && mainController.isPlayer(p),
                    () -> mainController != null && mainController.getEstadoCombate() != null
                            ? mainController.getEstadoCombate().getAtorAtual() : null);
            renderizador3D.configurarArremesso(this::isModoArremesso,
                    this::atualizarPreviewArremessoDirecao,
                    this::executarArremessoPorDirecao);
            renderizador3D.setAoReposicionarLegendas(this::atualizarRosaDosVentosNoMapa);
            mapViewport.getChildren().add(renderizador3D.getNode());
        }
        rosaDosVentosOverlay = new br.com.dantesrpg.controller.map.RosaDosVentosOverlay();
        rosaDosVentosOverlay.visibleProperty().addListener((o, a, visivel) -> {
            if (!visivel) {
                personagemRosaDosVentos = null;
            }
        });
        mapViewport.getChildren().add(rosaDosVentosOverlay);
        salvarSalas = new Button("Salvar salas");
        salvarSalas.getStyleClass().add("mapa-vista-toggle");
        salvarSalas.setVisible(false);
        salvarSalas.managedProperty().bind(salvarSalas.visibleProperty());
        salvarSalas.setOnAction(event -> onSalvarMapaClick());
        controlesInferiorDireito = new javafx.scene.layout.HBox(6, salvarSalas, alternarHougou, alternar);
        controlesInferiorDireito.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        controlesInferiorDireito.setPickOnBounds(false);
        controlesInferiorDireito.setMaxSize(javafx.scene.layout.Region.USE_PREF_SIZE, javafx.scene.layout.Region.USE_PREF_SIZE);
        mapViewport.getChildren().add(controlesInferiorDireito);
        StackPane.setAlignment(controlesInferiorDireito,javafx.geometry.Pos.BOTTOM_RIGHT);
        StackPane.setMargin(controlesInferiorDireito,new javafx.geometry.Insets(8));
        alternar.setOnAction(e -> definirVisualizacao3D(alternar.isSelected()));
        alternar.setSelected(suporta); definirVisualizacao3D(suporta);
        mapViewport.sceneProperty().addListener((o,anterior,nova) -> {
            if(nova==null){observarJanela(null);suspenderVisualizacao(true);return;}
            nova.windowProperty().addListener((w,antiga,janela) -> observarJanela(janela));
            observarJanela(nova.getWindow());
        });
    }

    /** Mantém comandos acima do sombreado e do roster, sem interceptar o restante do mapa. */
    public void elevarControlesSobre(StackPane destino) {
        List<Node> controles=new ArrayList<>();
        if(controlesInferiorDireito!=null)controles.add(controlesInferiorDireito);
        else if(alternarVisualizacao!=null)controles.add(alternarVisualizacao);
        if(floatingToggleBox!=null)controles.add(floatingToggleBox);
        if(renderizador3D!=null)controles.add(renderizador3D.getControles());
        for(Node controle:controles) {
            if(controle.getParent() instanceof Pane origem)origem.getChildren().remove(controle);
            destino.getChildren().add(controle);
            if(!controlesElevados.contains(controle))controlesElevados.add(controle);
        }
    }

    private void observarJanela(javafx.stage.Window janela) {
        if(janelaObservada==janela)return;
        if(janelaObservada!=null) {
            janelaObservada.showingProperty().removeListener(ouvinteVisibilidade);
            if(janelaObservada instanceof javafx.stage.Stage stage)stage.iconifiedProperty().removeListener(ouvinteVisibilidade);
        }
        janelaObservada=janela;
        if(janela!=null) {
            janela.showingProperty().addListener(ouvinteVisibilidade);
            if(janela instanceof javafx.stage.Stage stage)stage.iconifiedProperty().addListener(ouvinteVisibilidade);
        }
        atualizarVisibilidadeJanela();
    }

    private void atualizarVisibilidadeJanela() {
        suspenderVisualizacao(janelaObservada==null || !janelaObservada.isShowing()
                || janelaObservada instanceof javafx.stage.Stage stage && stage.isIconified());
    }

    public void iniciarTurnoCamera(Personagem ator) {
        this.atorTurnoAtual = ator;
        this.atorTurnoVisual = ator;
        atualizarVisualDominiosGrau1();
        if (renderizador3D != null) renderizador3D.iniciarTurno(ator);
    }

    public void encerrarTurnoVisual() {
        this.atorTurnoVisual = null;
        if (renderizador3D != null) renderizador3D.encerrarTurnoVisual();
        atualizarVisualDominiosGrau1();
    }

    public void definirVisualizacao3D(boolean valor) {
        if (rosaDosVentosOverlay != null) rosaDosVentosOverlay.fechar();
        visualizacao3D=valor && renderizador3D!=null;
        if(alternarVisualizacao!=null) {
            alternarVisualizacao.setSelected(visualizacao3D);
            alternarVisualizacao.setText(visualizacao3D ? "Vista 3D" : "Vista 2D");
        }
        renderizador2D.ativar(!visualizacao3D);
        if(renderizador3D!=null)renderizador3D.ativar(visualizacao3D);
        if(!visualizacao3D && cursorGrade!=null && habilidadeAtual!=null && modoSelecaoAlvo && !isMoverMode())
            desenharVisualAoE((cursorGrade.x()+.5)*CELL_SIZE,(cursorGrade.y()+.5)*CELL_SIZE);
        atualizarPreview3D();
        atualizarVisualDominiosGrau1();
    }

    public void sincronizarInteracaoDe(MapController origem) {
        if(origem==null || origem==this)return;
        sincronizandoInteracao=true;
        try {
            modoSelecaoAlvo=origem.modoSelecaoAlvo; habilidadeAtual=origem.habilidadeAtual; atorAtual=origem.atorAtual;
            modoSelecaoMultipla=origem.modoSelecaoMultipla; maxAlvosMultipla=origem.maxAlvosMultipla; alvosRestantes=origem.alvosRestantes;
            modoSelecaoMultiAoE=origem.modoSelecaoMultiAoE; areasRestantes=origem.areasRestantes;
            alvosSelecionadosMulti.clear();alvosSelecionadosMulti.addAll(origem.alvosSelecionadosMulti);
            areasSelecionadasMultiAoE.clear();areasSelecionadasMultiAoE.addAll(origem.areasSelecionadasMultiAoE);
            celulasAlcanceMovimento.clear();celulasAlcanceMovimento.addAll(origem.celulasAlcanceMovimento);
            modoMovimentoLivre=origem.modoMovimentoLivre;peaoSelecionadoParaMover=origem.peaoSelecionadoParaMover;
            modoSpawnInimigo=origem.modoSpawnInimigo;idMonstroEmSpawn=origem.idMonstroEmSpawn;cargasSpawnRestantes=origem.cargasSpawnRestantes;
            modoSelecaoExplosaoAmbiental=origem.modoSelecaoExplosaoAmbiental;
            aoSelecionarExplosaoAmbiental=origem.aoSelecionarExplosaoAmbiental;aoCancelarSelecaoExplosaoAmbiental=origem.aoCancelarSelecaoExplosaoAmbiental;
            setMoverMode(origem.isMoverMode());
            if(squadHandler!=null)squadHandler.sincronizarDe(origem.squadHandler);
            atualizarBotaoPularSquad();
            if(floatingToggleBox!=null){floatingToggleBox.setVisible(modoSelecaoAlvo);floatingToggleBox.setManaged(modoSelecaoAlvo);}
            if(modoSelecaoMultipla || modoSelecaoMultiAoE)criarLabelContador();else removerLabelContador();
            atualizarBotaoConfirmarAlvosMulti();
            cursorGrade=origem.cursorGrade;
            previewAtual.clear();previewAtual.addAll(origem.previewAtual);
            atualizarPreview3D();
        } finally {sincronizandoInteracao=false;}
    }

    private void publicarInteracao() {
        if(mainController!=null && !sincronizandoInteracao)mainController.forEachMap(m -> m.sincronizarInteracaoDe(this));
    }

    public void suspenderVisualizacao(boolean suspender) {
        if(renderizador3D!=null)renderizador3D.ativar(!suspender && visualizacao3D);
    }

    public void liberarRecursos() {
        if (rosaDosVentosOverlay != null) rosaDosVentosOverlay.fechar();
        observarJanela(null);
        for(Node controle:controlesElevados)
            if(controle.getParent() instanceof Pane origem)origem.getChildren().remove(controle);
        controlesElevados.clear();
        estadoMapa.desobservar(ouvinteMapa);
        if(renderizador3D!=null)renderizador3D.close();
        if(renderizador2D!=null)renderizador2D.close();
    }

    private void clicarEm3D(CoordenadaMapa c, MouseEvent evento) {
        if(c!=null && dentroDoGrid(c.x(),c.y())) onGridCellClicked(evento,obterCelula(c.x(),c.y()),c.x(),c.y());
        else {
            if(rosaDosVentosOverlay!=null)rosaDosVentosOverlay.fechar();
            if(evento.getButton()==javafx.scene.input.MouseButton.SECONDARY) {
                if(modoSelecaoExplosaoAmbiental)cancelarModoSelecaoExplosaoAmbiental();
                else if(modoSpawnInimigo && mainController!=null)mainController.notifySpawnConcluido();
                else peaoSelecionadoParaMover=null;
            }
        }
        desenharPeoes(getCombatentes());
        if(cursorGrade!=null)apontarEm3D(cursorGrade);
    }

    private void apontarEm3D(CoordenadaMapa c) {
        cursorGrade=c;
        if(c==null || !dentroDoGrid(c.x(),c.y())) {
            limparCanvas();
            exibirAreaAoRedorDoAtor();
            if (modoSelecaoAlvo && !isMoverMode()) {
                if (modoSelecaoMultipla) {
                    atualizarPreviewSelecaoMultipla(null);
                } else if (modoSelecaoMultiAoE && !areasSelecionadasMultiAoE.isEmpty()) {
                    atualizarPreviewMultiAoE(List.of());
                } else {
                    limparDestaquesPeoes();
                }
            }
            return;
        }
        onGridCellMouseEntered(null,c.x(),c.y());
        previewAtual.clear();
        if(modoSelecaoExplosaoAmbiental) {
            for(int x=c.x()-1;x<=c.x()+1;x++)for(int y=c.y()-1;y<=c.y()+1;y++)
                if(dentroDoGrid(x,y) && Math.abs(x-c.x())+Math.abs(y-c.y())<=1)previewAtual.add(new CoordenadaMapa(x,y));
        } else if(modoSelecaoAlvo && !isMoverMode() && habilidadeAtual!=null && aoeCalc!=null
                && (habilidadeAtual.getTipoAlvoEfetivo()==TipoAlvo.AREA || celulasAlcanceMovimento.contains(c))) {
            previewAtual.addAll(aoeCalc.calcularForma(c.x(),c.y(),habilidadeAtual,atorAtual,dominiosAtivos));
        }
        atualizarPreview3D();
    }

    private void abrirRosaDosVentos(Personagem alvoNaCelula, MouseEvent event) {
        if (rosaDosVentosOverlay == null || alvoNaCelula == null || event == null) {
            return;
        }
        personagemRosaDosVentos = alvoNaCelula;
        javafx.geometry.Point2D pontoScene = resolverCentroRosaDosVentosEmScene(alvoNaCelula, event);
        javafx.geometry.Point2D pontoLocal = rosaDosVentosOverlay.calcularCentroLocalDeScene(
                pontoScene.getX(), pontoScene.getY());
        Double anguloAtualTela = calcularAnguloTelaParaPersonagem(alvoNaCelula);
        rosaDosVentosOverlay.abrir(
                pontoLocal.getX(),
                pontoLocal.getY(),
                anguloAtualTela,
                anguloTela -> {
                    double direcaoMundo = converterAnguloTelaParaDirecaoMundo(anguloTela);
                    alvoNaCelula.setDirecaoMapa(direcaoMundo);
                    if (mainController != null) {
                        mainController.forEachMap(m -> m.desenharPeoes(mainController.getCombatentes()));
                    } else {
                        desenharPeoes(getCombatentes());
                    }
                },
                () -> {
                    peaoSelecionadoParaMover = alvoNaCelula;
                    System.out.println("MAPA (GM): 'Pegou' o peão (via rosa dos ventos): " + alvoNaCelula.getNome());
                    setCombatCursor(javafx.scene.Cursor.CLOSED_HAND);
                }
        );
    }

    private javafx.geometry.Point2D resolverCentroRosaDosVentosEmScene(Personagem alvo, MouseEvent event) {
        if (visualizacao3D && renderizador3D != null && alvo != null) {
            java.util.Optional<javafx.geometry.Point2D> centroImagem = renderizador3D.getCentroImagemPersonagemEmScene(alvo);
            if (centroImagem.isPresent()) {
                return centroImagem.get();
            }
        }
        return new javafx.geometry.Point2D(event.getSceneX(), event.getSceneY());
    }

    private Double calcularAnguloTelaParaPersonagem(Personagem alvo) {
        if (alvo == null || !alvo.isDirecaoDefinida()) {
            return null;
        }
        if (visualizacao3D && renderizador3D != null) {
            double anguloBase = (((alvo.getDirecaoMapa() - renderizador3D.getGiroCamera() - 180.0) % 360.0) + 360.0) % 360.0;
            if (renderizador3D.isCameraInvertidaNoPlanoXZ()) {
                return (((180.0 - anguloBase) % 360.0) + 360.0) % 360.0;
            }
            return anguloBase;
        }
        return (360.0 - alvo.getDirecaoMapa()) % 360.0;
    }

    private double converterAnguloTelaParaDirecaoMundo(double anguloTela) {
        if (visualizacao3D && renderizador3D != null) {
            double anguloPlano = renderizador3D.isCameraInvertidaNoPlanoXZ()
                    ? (180.0 - anguloTela)
                    : anguloTela;
            return renderizador3D.getGiroCamera() + 180.0 + anguloPlano;
        }
        return (360.0 - anguloTela) % 360.0;
    }

    private void atualizarRosaDosVentosNoMapa() {
        if (rosaDosVentosOverlay == null || !rosaDosVentosOverlay.isVisible()
                || personagemRosaDosVentos == null || !visualizacao3D || renderizador3D == null) {
            return;
        }
        java.util.Optional<javafx.geometry.Point2D> centroImagem =
                renderizador3D.getCentroImagemPersonagemEmScene(personagemRosaDosVentos);
        if (centroImagem.isEmpty()) {
            rosaDosVentosOverlay.fechar();
            return;
        }
        javafx.geometry.Point2D pontoLocal = rosaDosVentosOverlay.calcularCentroLocalDeScene(
                centroImagem.get().getX(), centroImagem.get().getY());
        rosaDosVentosOverlay.reposicionar(
                pontoLocal.getX(),
                pontoLocal.getY(),
                calcularAnguloTelaParaPersonagem(personagemRosaDosVentos));
    }

    private void atualizarPreview3D() {
        if (renderizador3D == null) return;
        Set<CoordenadaMapa> confirmadas = new LinkedHashSet<>();
        if (aoeCalc != null && habilidadeAtual != null && atorAtual != null) {
            for (AcaoMestreInput.AreaSelecionada area : areasSelecionadasMultiAoE) {
                CoordenadaMapa centro = area.epicentro();
                confirmadas.addAll(aoeCalc.calcularForma(centro.x(), centro.y(), habilidadeAtual, atorAtual, dominiosAtivos));
            }
        }
        renderizador3D.apresentarPreview(previewAtual, "aoe", confirmadas,
                areasSelecionadasMultiAoE.stream().map(AcaoMestreInput.AreaSelecionada::epicentro).toList());
        if (habilidadeAtual != null && atorAtual != null && modoSelecaoAlvo && !isMoverMode()) {
            Set<br.com.dantesrpg.controller.map.render3d.GeometriaTabuleiro.Mascara> mascaras = new LinkedHashSet<>();
            if (!previewAtual.isEmpty() && cursorGrade != null) adicionarMascaras(mascaras, cursorGrade);
            for (AcaoMestreInput.AreaSelecionada area : areasSelecionadasMultiAoE)
                adicionarMascaras(mascaras, area.epicentro());
            renderizador3D.apresentarMascaras(mascaras);
        }
    }

    private void adicionarMascaras(Collection<br.com.dantesrpg.controller.map.render3d.GeometriaTabuleiro.Mascara> mascaras,
            CoordenadaMapa centro) {
        if (!habilidadeAtual.getAreasAtaque().isEmpty()) return; // a união já está em previewAtual
        TipoAlvo tipo=habilidadeAtual.getTipoAlvoEfetivo();
        double atorX=atorAtual.getPosX()+atorAtual.getTamanhoX()/2.0;
        double atorY=atorAtual.getPosY()+atorAtual.getTamanhoY()/2.0;
        if (tipo==TipoAlvo.AREA || tipo==TipoAlvo.AREA_CIRCULAR) {
            double x=tipo==TipoAlvo.AREA ? Math.round(atorX-.5)+.5 : centro.x()+.5;
            double y=tipo==TipoAlvo.AREA ? Math.round(atorY-.5)+.5 : centro.y()+.5;
            double raio=Math.max(0, habilidadeAtual.getTamanhoArea()/2)+.5;
            mascaras.add(new br.com.dantesrpg.controller.map.render3d.GeometriaTabuleiro.Mascara(x,y,raio,0,2*Math.PI));
        } else if (tipo==TipoAlvo.CONE) {
            double angulo=Math.atan2(centro.y()+.5-atorY,centro.x()+.5-atorX);
            double abertura=Math.toRadians(Math.max(0,Math.min(360,habilidadeAtual.getAnguloCone())));
            double raio=Math.max(0,habilidadeAtual.getAlcanceEfetivo(atorAtual))
                    + Math.max(atorAtual.getTamanhoX(),atorAtual.getTamanhoY())/2.0;
            for (int desvio : habilidadeAtual.getAngulosDesvio())
                mascaras.add(new br.com.dantesrpg.controller.map.render3d.GeometriaTabuleiro.Mascara(
                        atorX,atorY,raio,angulo+Math.toRadians(desvio)-abertura/2,abertura));
        }
    }

    private void exibirAreaAoRedorDoAtor() {
        if (modoSelecaoAlvo && !isMoverMode() && habilidadeAtual!=null && atorAtual!=null && aoeCalc!=null
                && habilidadeAtual.getTipoAlvoEfetivo()==TipoAlvo.AREA) {
            cursorGrade=new CoordenadaMapa(atorAtual.getPosX(),atorAtual.getPosY());
            previewAtual.addAll(aoeCalc.calcularForma(cursorGrade.x(),cursorGrade.y(),habilidadeAtual,atorAtual,dominiosAtivos));
            atualizarPreview3D();
        }
    }

	private void inicializarHelpers() {
		aoeCalc = new AoEShapeCalculator(paredesGrid, gridLargura, gridAltura,
				this::getPersonagemNaCelula,
				() -> filtrarCombatentesParaVisaoAtual(mainController != null ? mainController.getCombatentes() : List.of()));
		tokenRenderer = new MapTokenRenderer(mapGrid, mainController, this::obterCelula,
				gridLargura, gridAltura, CELL_SIZE, this::estaEmAguaProfunda);
		// Recria squadHandler com a nova referência a aoeCalc
		squadHandler = new SquadModeHandler(this, aoeCalc, toggleMover, toggleMirar, celulasAlcanceMovimento);
		atualizarSobreposicaoAguaTempestade();
	}

	/** Exibe uma camada visual de água sobre todas as tiles sem alterar o terreno base. */
	public void setSobreposicaoAguaTempestadeAtiva(boolean ativa) {
		this.sobreposicaoAguaTempestadeAtiva = ativa;
		atualizarSobreposicaoAguaTempestade();
	}

    private void atualizarSobreposicaoAguaTempestade() {
        for(int x=0;x<gridLargura;x++)for(int y=0;y<gridAltura;y++) {
            List<String> marcas=new ArrayList<>(estadoMapa.getMarcas(x,y));
            marcas.remove("tempestade-agua-overlay");
            if(sobreposicaoAguaTempestadeAtiva)marcas.add("tempestade-agua-overlay");
            estadoMapa.definirMarcas(x,y,marcas);
        }
    }

	/**
	 * Aplica uma TileDefinition em uma celula do grid.
	 * Metodo central usado pelo carregamento de PNG e pelo editor.
	 */
    private void aplicarTileNaCelula(Pane cell, TileDefinition tile, int x, int y) {
        estadoMapa.aplicarTile(x,y,tile);
    }

	/**
	 * Aplica um tile no editor, limpando o estado anterior da celula.
	 */
	public void aplicarTileNoEditor(Pane cell, TileDefinition tile, int x, int y) {
		if (emSalas() && estadoMapa.foraDasSalas(x,y)) return;
		if (tile == null || !dentroDoGrid(x, y))
			return;

		if (tile.resolverCategoriaTerreno() == CategoriaTerreno.SOBREPOSICAO) {
			aplicarTileSomenteVisual(tile, x, y);
			System.out.println("EDITOR SOBREPOSIÇÃO: (" + x + "," + y + ") + " + tile.getName());
			return;
		}

		if (mainController != null) {
			// Ações lógicas de criação/remoção de paredes/objetos unificados, executadas 1 vez apenas
			if (estadoMapa.isParede(x, y)) {
				mainController.removerObjetoNoMapa(x, y);
			}
			if ("floor".equals(tile.getId())) {
				estadoMapa.limparSobreposicoes(x, y);
			}

			System.out.println("EDITOR GLOBAL: (" + x + "," + y + ") -> " + tile.getName() + " [" + tile.getId() + "]");

			// Atualiza a visualização e arrays internos do tabuleiro
			aplicarTileSomenteVisual(tile, x, y);
			if (tile.isParedeTile()) {
				mainController.criarObjetoNoMapa(x, y, Math.max(1, tile.getHp()), tile.getName(), tile.getId());
			}
		} else {
			if ("floor".equals(tile.getId())) {
				estadoMapa.limparSobreposicoes(x, y);
			}
			aplicarTileSomenteVisual(tile, x, y);
			System.out.println("EDITOR LOCAL: (" + x + "," + y + ") -> " + tile.getName() + " [" + tile.getId() + "]");
		}
	}

    public void aplicarTileSomenteVisual(TileDefinition tile, int x, int y) {
        estadoMapa.aplicarTile(x,y,tile);
    }

	public void criarAreaDeFogo(int centroX, int centroY, int raio, int dano, Personagem criador) {
		System.out.println("MAPA: Criando área de fogo centrada em (" + centroX + "," + centroY + ")");

		for (int y = centroY - raio; y <= centroY + raio; y++) {
			for (int x = centroX - raio; x <= centroX + raio; x++) {
				if (dentroDoGrid(x, y)) {
					// Não põe fogo em parede
					if (paredesGrid[x][y])
						continue;

					// Cria o efeito de fogo
					EfeitoInstance fogo = new EfeitoInstance(TipoEfeitoSolo.FOGO, 300, // Duração (300 TU)
							dano, criador);

					// Se for lava ou carvão, vira permanente
					if (gridTerreno[x][y] == TipoTerreno.LAVA || gridTerreno[x][y] == TipoTerreno.CARVAO) {
						fogo.setPermanente(true);
					}

					aplicarEfeitoNoSolo(x, y, fogo);
				}
			}
		}
	}

	/**
	 * Converte o círculo 3x3 de uma explosão ambiental em carvão queimando.
	 * O formato usa a mesma geometria circular (Manhattan) das habilidades de
	 * área: centro e seus quatro vizinhos ortogonais.
	 */
	public void criarExplosaoDimensionRift(int centroX, int centroY) {
		TileDefinition carvao = TileRegistry.getInstance().getById("coal");
		if (carvao == null) {
			System.err.println("MAPA: Tile 'coal' não encontrado para a explosão Dimension Rift.");
			return;
		}

		for (int y = centroY - 1; y <= centroY + 1; y++) {
			for (int x = centroX - 1; x <= centroX + 1; x++) {
				if (Math.abs(x - centroX) + Math.abs(y - centroY) > 1
						|| !dentroDoGrid(x, y) || paredesGrid[x][y]) {
					continue;
				}
				aplicarTileSomenteVisual(carvao, x, y);
				aplicarEfeitoNoSolo(x, y,
						new EfeitoInstance(TipoEfeitoSolo.FOGO, 0, 0, null));
			}
		}
	}

	/**
	 * Retorna todas as coordenadas válidas dentro de uma área circular (Manhattan) de diâmetro {@code tamanhoArea}.
	 */
	public List<CoordenadaMapa> obterCelulasAreaCircular(int centroX, int centroY, int tamanhoArea) {
		int raio = Math.max(0, tamanhoArea / 2);
		List<CoordenadaMapa> celulas = new ArrayList<>();
		for (int y = centroY - raio; y <= centroY + raio; y++) {
			for (int x = centroX - raio; x <= centroX + raio; x++) {
				if (dentroDoGrid(x, y) && Math.abs(x - centroX) + Math.abs(y - centroY) <= raio) {
					celulas.add(new CoordenadaMapa(x, y));
				}
			}
		}
		return celulas;
	}

	/**
	 * Converte todas as tiles transitáveis de uma área circular em carvão queimado ativo
	 * ({@link TipoTerreno#CARVAO} + {@link TipoEfeitoSolo#FOGO} permanente) no 2D e no 3D.
	 */
	public void converterAreaCircularEmCarvaoQueimado(int centroX, int centroY, int tamanhoArea,
			int danoFogo, Personagem criador) {
		converterCelulasEmCarvaoQueimado(obterCelulasAreaCircular(centroX, centroY, tamanhoArea), danoFogo, criador);
	}

	/**
	 * Converte a coleção de células transitáveis em carvão queimado ativo
	 * ({@link TipoTerreno#CARVAO} + {@link TipoEfeitoSolo#FOGO} permanente) no 2D e no 3D.
	 */
	public void converterCelulasEmCarvaoQueimado(Collection<CoordenadaMapa> celulas,
			int danoFogo, Personagem criador) {
		if (celulas == null || celulas.isEmpty()) {
			return;
		}
		TileDefinition carvao = TileRegistry.getInstance().getById("coal");
		if (carvao == null) {
			System.err.println("MAPA: Tile 'coal' não encontrado para conversão em carvão queimado.");
			return;
		}

		List<CoordenadaMapa> validas = new ArrayList<>();
		for (CoordenadaMapa coord : celulas) {
			if (coord == null || !dentroDoGrid(coord.x(), coord.y())) {
				continue;
			}
			if (paredesGrid != null && paredesGrid[coord.x()][coord.y()]) {
				continue;
			}
			aplicarTileSomenteVisual(carvao, coord.x(), coord.y());
			validas.add(coord);
		}

		int dano = Math.max(0, danoFogo);
		for (CoordenadaMapa coord : validas) {
			EfeitoInstance fogo = new EfeitoInstance(TipoEfeitoSolo.FOGO, 0, dano, criador);
			fogo.setPermanente(true);
			aplicarEfeitoNoSolo(coord.x(), coord.y(), fogo);
		}
	}

	/**
	 * Verifica se o footprint completo do personagem pode ocupar {@code (destinoX, destinoY)}
	 * sem colidir com limites do grid, paredes ou outros ocupantes ativos.
	 */
	public boolean podeTeleportarPersonagemPara(Personagem personagem, int destinoX, int destinoY) {
		return podeTeleportarPersonagemPara(personagem, destinoX, destinoY, Set.of());
	}

	/**
	 * Verifica se o footprint completo do personagem pode ocupar {@code (destinoX, destinoY)},
	 * ignorando ocupantes que estejam sendo realocados simultaneamente em lote.
	 */
	public boolean podeTeleportarPersonagemPara(Personagem personagem, int destinoX, int destinoY,
			Collection<Personagem> ignorarOcupantes) {
		if (personagem == null || !dentroDoGrid(destinoX, destinoY)) {
			return false;
		}
		int tx = Math.max(1, personagem.getTamanhoX());
		int ty = Math.max(1, personagem.getTamanhoY());
		for (int x = destinoX; x < destinoX + tx; x++) {
			for (int y = destinoY; y < destinoY + ty; y++) {
				if (!dentroDoGrid(x, y) || (paredesGrid != null && paredesGrid[x][y])) {
					return false;
				}
				Personagem ocupante = getPersonagemNaCelula(x, y);
				if (ocupante != null && ocupante != personagem
						&& !(ocupante instanceof br.com.dantesrpg.model.elementos.BarreiraDominio)
						&& (ignorarOcupantes == null || !ignorarOcupantes.contains(ocupante))) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * Teletransporta um personagem para {@code (destinoX, destinoY)} respeitando limites, paredes e ocupação,
	 * disparando hooks de saída de domínio/terreno e redesenhando os peões no 2D e no 3D.
	 */
	public boolean teleportarPersonagemPara(Personagem personagem, int destinoX, int destinoY) {
		if (!podeTeleportarPersonagemPara(personagem, destinoX, destinoY)) {
			return false;
		}

		int origemX = personagem.getPosX();
		int origemY = personagem.getPosY();
		if (origemX != destinoX || origemY != destinoY) {
			personagem.setPosX(destinoX);
			personagem.setPosY(destinoY);
			notificarMovimentoConcluidoNoMapa(personagem, origemX, origemY, destinoX, destinoY);
			if (mainController != null) {
				mainController.verificarInteracaoTerreno(personagem);
			}
		}
		desenharPeoes(getCombatentes());
		return true;
	}

	/**
	 * Aplica um conjunto de teleportes simultâneos de forma atômica, validando ausência de sobreposição
	 * entre os destinos e disparando hooks de domínio/terreno após mover todo o grupo.
	 */
	public boolean aplicarTeleportesEmLote(Map<Personagem, CoordenadaMapa> destinos) {
		if (destinos == null || destinos.isEmpty()) {
			return false;
		}
		Set<String> celulasReservadas = new HashSet<>();
		Set<Personagem> movendo = destinos.keySet();
		for (Map.Entry<Personagem, CoordenadaMapa> entry : destinos.entrySet()) {
			Personagem p = entry.getKey();
			CoordenadaMapa dest = entry.getValue();
			if (p == null || dest == null || !podeTeleportarPersonagemPara(p, dest.x(), dest.y(), movendo)) {
				return false;
			}
			int tx = Math.max(1, p.getTamanhoX());
			int ty = Math.max(1, p.getTamanhoY());
			for (int x = dest.x(); x < dest.x() + tx; x++) {
				for (int y = dest.y(); y < dest.y() + ty; y++) {
					if (!celulasReservadas.add(x + "," + y)) {
						return false;
					}
				}
			}
		}

		record MudancaPosicao(Personagem p, int origX, int origY, int destX, int destY) {
		}
		List<MudancaPosicao> mudancas = new ArrayList<>();
		for (Map.Entry<Personagem, CoordenadaMapa> entry : destinos.entrySet()) {
			Personagem p = entry.getKey();
			CoordenadaMapa dest = entry.getValue();
			int origX = p.getPosX();
			int origY = p.getPosY();
			if (origX != dest.x() || origY != dest.y()) {
				mudancas.add(new MudancaPosicao(p, origX, origY, dest.x(), dest.y()));
				p.setPosX(dest.x());
				p.setPosY(dest.y());
			}
		}
		for (MudancaPosicao m : mudancas) {
			notificarMovimentoConcluidoNoMapa(m.p(), m.origX(), m.origY(), m.destX(), m.destY());
			if (mainController != null) {
				mainController.verificarInteracaoTerreno(m.p());
			}
		}
		desenharPeoes(getCombatentes());
		return true;
	}

	public void criarAreaDeFogoAmaldicoado(int centroX, int centroY, int raio, int duracaoTU, Personagem criador) {
		System.out.println("MAPA: Criando fogo amaldiçoado centrado em (" + centroX + "," + centroY + ")");
		for (int y = centroY - raio; y <= centroY + raio; y++) {
			for (int x = centroX - raio; x <= centroX + raio; x++) {
				if (dentroDoGrid(x, y) && !paredesGrid[x][y]) {
					aplicarEfeitoNoSolo(x, y,
							new EfeitoInstance(TipoEfeitoSolo.FOGO_AMALDICOADO, duracaoTU, 0, criador));
				}
			}
		}
	}

	public void avancarTempoTerreno(int tempoDecorrido) {
		for (int x = 0; x < gridLargura; x++) {
			for (int y = 0; y < gridAltura; y++) {
				if (estadoMapa.avancarTempoSobreposicoes(x, y, tempoDecorrido)) {
					System.out.println("MAPA: Sobreposição em (" + x + "," + y + ") expirou.");
				}
			}
		}
	}

	public void aplicarEfeitoNoSolo(int x, int y, EfeitoInstance novoEfeito) {
		if (!dentroDoGrid(x, y) || novoEfeito == null)
			return;

		TipoTerreno terrenoAtual = gridTerreno[x][y];

		// Regra 1: Paredes e Saídas ignoram efeitos de chão
		if (estadoMapa.isParede(x, y) || terrenoAtual == TipoTerreno.SAIDA)
			return;

		// --- LÓGICA DO FOGO ---
		if (novoEfeito.getTipo() == TipoEfeitoSolo.FOGO && terrenoAtual == TipoTerreno.CARVAO) {
			if (estadoMapa.isCarvaoAceso(x, y)) {
				return;
			}
			novoEfeito.setPermanente(true);
			estadoMapa.adicionarSobreposicao(x, y, novoEfeito);
			System.out.println("TERRENO: Carvão aceso em (" + x + "," + y + ")!");
			espalharFogoRecursivo(x, y, novoEfeito);
			return;
		}

		// Demais sobreposições empilham sobre o chão comum ou especial
		estadoMapa.adicionarSobreposicao(x, y, novoEfeito);
	}

	/**
	 * Espalha o fogo para vizinhos que sejam CARVÃO.
	 */
	private void espalharFogoRecursivo(int x, int y, EfeitoInstance efeitoOriginal) {
		int[] dx = { 0, 0, 1, -1 };
		int[] dy = { 1, -1, 0, 0 };

		for (int i = 0; i < 4; i++) {
			int nx = x + dx[i];
			int ny = y + dy[i];

			if (dentroDoGrid(nx, ny)) {
				if (gridTerreno[nx][ny] == TipoTerreno.CARVAO && !estadoMapa.isCarvaoAceso(nx, ny)) {
					aplicarEfeitoNoSolo(nx, ny, efeitoOriginal.copiar());
				}
			}
		}
	}

	private String calcularAssinaturaEfeitosCelula(int x, int y) {
		if (!dentroDoGrid(x, y)) return "";
		StringBuilder sb = new StringBuilder();
		sb.append(estadoMapa.isCarvaoAceso(x, y) ? "CARVAO_ACESO|" : "");
		for (EfeitoInstance e : estadoMapa.getEfeitosBase(x, y)) {
			if (e != null) sb.append("B:").append(e.getTipo().name()).append(',');
		}
		for (EfeitoInstance e : estadoMapa.getSobreposicoes(x, y)) {
			if (e != null) sb.append("S:").append(e.getTipo().name()).append(',');
		}
		return sb.toString();
	}

	private void atualizarVisualTerreno(int x, int y) {
		if (!dentroDoGrid(x, y))
			return;

		Pane cell = obterCelula(x, y);
		if (cell == null) return;
		CoordenadaMapa coord = new CoordenadaMapa(x, y);
		TipoTerreno terreno = gridTerreno[x][y];

		// Limpa camada anterior de sobreposições e chamas animadas desta célula
		cell.getChildren().removeIf(node -> node.getId() != null && node.getId().equals("terreno-fx-layer"));
		nosChamaAnimada2D.remove(coord);
		cell.getStyleClass().removeAll("map-coal-burning", "effect-fire", "effect-portal", "effect-veneno", "effect-neve");

		List<Node> chamasDaCelula = new ArrayList<>();
		boolean temCarvaoAceso = estadoMapa.isCarvaoAceso(x, y)
				|| (terreno == TipoTerreno.CARVAO && estadoMapa.getEfeitosBase(x, y).stream()
						.anyMatch(e -> e != null && e.getTipo() == TipoEfeitoSolo.FOGO && e.isPermanente()));

		if (temCarvaoAceso) {
			adicionarCamadaEfeito2D(cell, "/effects/fire_column.png", 0.95, true, chamasDaCelula);
			if (!cell.getStyleClass().contains("map-coal-burning")) {
				cell.getStyleClass().add("map-coal-burning");
			}
		}

		// Empilha visualmente todas as sobreposições na ordem em que foram aplicadas
		List<EfeitoInstance> sobreposicoes = estadoMapa.getSobreposicoes(x, y);
		for (EfeitoInstance efeito : sobreposicoes) {
			if (efeito == null) continue;
			switch (efeito.getTipo()) {
			case FOGO -> {
				adicionarCamadaEfeito2D(cell, "/effects/fire_ground_overlay.png", 0.72, true, chamasDaCelula);
				if (!cell.getStyleClass().contains("effect-fire")) {
					cell.getStyleClass().add("effect-fire");
				}
			}
			case FOGO_AMALDICOADO -> adicionarCamadaEfeito2D(cell, "/effects/cusedFireOverlay.png", 0.78, true, chamasDaCelula);
			case ACIDO -> adicionarCamadaEfeito2D(cell, "/effects/acid_pool.png", 0.65, false, chamasDaCelula);
			case GAS -> adicionarCamadaEfeito2D(cell, "/effects/gas_cloud.png", 0.65, false, chamasDaCelula);
			case VENENO -> {
				adicionarCamadaEfeito2D(cell, "/effects/veneno.png", 0.65, false, chamasDaCelula);
				if (!cell.getStyleClass().contains("effect-veneno")) {
					cell.getStyleClass().add("effect-veneno");
				}
			}
			case NEVE -> {
				adicionarCamadaEfeito2D(cell, "/effects/neve_overlay.png", 0.72, false, chamasDaCelula);
				if (!cell.getStyleClass().contains("effect-neve")) {
					cell.getStyleClass().add("effect-neve");
				}
			}
			case ELETRICIDADE -> adicionarCamadaEfeito2D(cell, "/effects/choque.png", 0.65, false, chamasDaCelula);
			case SANGUE -> adicionarCamadaEfeito2D(cell, "/effects/sangue_negro.png", 0.58, false, chamasDaCelula);
			case PORTAL -> {
				adicionarCamadaEfeito2D(cell, "/effects/portal_vergil.png", 0.80, false, chamasDaCelula);
				if (!cell.getStyleClass().contains("effect-portal")) {
					cell.getStyleClass().add("effect-portal");
				}
			}
			default -> {
			}
			}
		}

		if (!chamasDaCelula.isEmpty()) {
			nosChamaAnimada2D.put(coord, chamasDaCelula);
			timerAnimacaoChamas2D.start();
		} else if (nosChamaAnimada2D.isEmpty()) {
			timerAnimacaoChamas2D.stop();
		}
		reordenarCamadasCelula2D(cell, CELL_SIZE);
	}

	private void adicionarCamadaEfeito2D(Pane cell, String caminhoImagem, double opacidade,
			boolean animarChama, List<Node> chamasDaCelula) {
		try {
			Image img = ImageCache.get(caminhoImagem, CELL_SIZE, CELL_SIZE);
			if (img != null && !img.isError()) {
				ImageView fxView = new ImageView(img);
				fxView.setSmooth(false);
				fxView.setFitWidth(CELL_SIZE);
				fxView.setFitHeight(CELL_SIZE);
				fxView.setPreserveRatio(true);
				fxView.setMouseTransparent(true);
				fxView.setId("terreno-fx-layer");
				fxView.setOpacity(opacidade);
				cell.getChildren().add(fxView);
				if (animarChama) {
					chamasDaCelula.add(fxView);
					// Segunda língua de chama levemente deslocada para efeito animado vivo
					Image flameImg = ImageCache.get("/effects/fire_column.png", CELL_SIZE, CELL_SIZE);
					if (flameImg != null && !flameImg.isError() && !"/effects/fire_column.png".equals(caminhoImagem)) {
						ImageView lingua = new ImageView(flameImg);
						lingua.setSmooth(false);
						lingua.setFitWidth(CELL_SIZE * 0.82);
						lingua.setFitHeight(CELL_SIZE * 0.82);
						lingua.setLayoutX(CELL_SIZE * 0.09);
						lingua.setLayoutY(CELL_SIZE * 0.04);
						lingua.setPreserveRatio(true);
						lingua.setMouseTransparent(true);
						lingua.setId("terreno-fx-layer");
						lingua.setOpacity(0.85);
						cell.getChildren().add(lingua);
						chamasDaCelula.add(lingua);
					}
				}
			}
		} catch (Exception ignored) {
		}
	}

    private void preencherComChaoPadrao() {
        carregarMapaProcedural(new TileDefinition[Math.max(1,gridLargura)][Math.max(1,gridAltura)]);
    }

    public void desenharPeoes(List<Personagem> combatentes) {
        List<Personagem> lista=filtrarCombatentesParaVisaoAtual(combatentes);
        if(tokenRenderer!=null && visualizacao3D)tokenRenderer.atualizarAuras(lista);
        if(renderizador2D!=null)renderizador2D.atualizarCombatentes(lista);
        if(renderizador3D!=null)renderizador3D.atualizarCombatentes(lista);
        atualizarVisualDominiosGrau1();
    }

	public void notificarMovimentoConcluidoNoMapa(Personagem p, int origemX, int origemY, int destinoX, int destinoY) {
		if (p != null && mainController != null && mainController.getCombatManager() != null) {
			mainController.getCombatManager().getDomainManager()
					.aoSairDeDominio(p, origemX, origemY, destinoX, destinoY);
			mainController.getCombatManager().atualizarAuras(mainController.getEstadoCombate());
		}
		if (emSalas()) partidaSalas.entrar(p);
	}

	public Personagem getPersonagemNaCelula(int x, int y) {
		if (mainController == null)
			return null;
		for (Personagem p : filtrarCombatentesParaVisaoAtual(mainController.getCombatentes())) {
			if (p.isAtivoNoCombate()) {
				if (p.ocupa(x, y))
					return p;
			}
			if (p instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel) {
				if (((br.com.dantesrpg.model.elementos.ObjetoDestrutivel) p).isIntacto()) {
					if (p.ocupa(x, y))
						return p;
				}
			}
		}
		return null;
	}

	/** Retorna o alvo atacável na célula (incluindo barreiras externas de domínios Grau 1 quando atacadas de fora). */
	public Personagem getAlvoDeAtaqueNaCelula(int x, int y, Personagem ator) {
		if (ator != null && !dominiosAtivos.isEmpty()) {
			for (Dominio dom : dominiosAtivos.values()) {
				if (dom != null && dom.isGrau1() && dom.possuiBarreiraAtiva() && dom.contemCoordenada(x, y)) {
					br.com.dantesrpg.model.elementos.BarreiraDominio barreira = dom.getBarreiraAlvo();
					if (barreira != null && br.com.dantesrpg.model.combat.DomainManager.podemInteragir(
							ator, barreira, dominiosAtivos.values())) {
						return barreira;
					}
				}
			}
		}
		return getPersonagemNaCelula(x, y);
	}

	private boolean alvoNoAlcanceDoAtaque(Personagem alvo, int x, int y, boolean celularDiretamenteNoAlcance) {
		if (celularDiretamenteNoAlcance) {
			return true;
		}
		if (alvo == null) {
			return false;
		}
		if (alvo instanceof br.com.dantesrpg.model.elementos.BarreiraDominio barreira && barreira.getDominio() != null) {
			for (long key : barreira.getDominio().getCoordenadas()) {
				int cx = (int) (key >> 32);
				int cy = (int) key;
				if (celulasAlcanceMovimento.contains(new CoordenadaMapa(cx, cy))) {
					return true;
				}
			}
			return false;
		}
		for (int alvoX = alvo.getPosX(); alvoX < alvo.getPosX() + alvo.getTamanhoX(); alvoX++) {
			for (int alvoY = alvo.getPosY(); alvoY < alvo.getPosY() + alvo.getTamanhoY(); alvoY++) {
				if (dentroDoGrid(alvoX, alvoY)
						&& celulasAlcanceMovimento.contains(new CoordenadaMapa(alvoX, alvoY))) {
					return true;
				}
			}
		}
		return false;
	}

	private void destacarPeoesAlvo(List<Personagem> alvos) {
		Set<String> novasBarreiras = new HashSet<>();
		if (alvos != null) {
			for (Personagem alvo : alvos) {
				if (alvo instanceof br.com.dantesrpg.model.elementos.BarreiraDominio barreira
						&& barreira.getDominio() != null) {
					novasBarreiras.add(barreira.getDominio().getId());
				}
			}
		}
		if (!novasBarreiras.equals(barreirasDestacadas)) {
			barreirasDestacadas.clear();
			barreirasDestacadas.addAll(novasBarreiras);
			atualizarOverlayDominios2D(getDominiosGrau1Ativos(), getDominiosIrrestritosAtivos(),
					getDominioGrau1PerspectivaAtual());
		}
		if(renderizador2D!=null)renderizador2D.destacar(alvos);
        if(renderizador3D!=null)renderizador3D.destacar(alvos);
	}

	public void limparDestaquesPeoes() {
		destacarPeoesAlvo(List.of());
	}

	private Node getPeaoNode(Personagem p) {
		return tokenRenderer != null ? tokenRenderer.getPeaoNode(p) : null;
	}

	// ========== EMPUXO (KNOCKBACK) — API pública ==========

	/** Retorna true se o tile (x,y) é uma parede (bloqueante). */
	public boolean isParedeem(int x, int y) {
		if (paredesGrid == null || x < 0 || y < 0
				|| x >= gridLargura || y >= gridAltura)
			return true;
		return paredesGrid[x][y];
	}

	/** Intercepta a travessia de uma borda de domínio e aplica sua penalidade. */
	public boolean tentarCruzarBordaDominio(Personagem personagem, int origemX, int origemY, int destinoX, int destinoY) {
		if (personagem == null) return false;
		for (Dominio dominio : dominiosAtivos.values()) {
			if (!dominio.bloqueiaMovimento(origemX, origemY, destinoX, destinoY)) continue;
			if (dominio.exigeTesteDestrezaParaSair()) {
				if (resolverTesteDestrezaParaSair(personagem, dominio)) {
					return false;
				}
				aplicarDanoFalhaSaida(personagem, dominio);
				return true;
			}

			if (dominio.getDanoAoCruzarBorda() > 0.0 && mainController != null
					&& mainController.getCombatManager() != null) {
				mainController.getCombatManager().getDamageApplicator().aplicarDanoAoAlvo(
						null, personagem, dominio.getDanoAoCruzarBorda(), false,
						br.com.dantesrpg.model.enums.TipoAcao.AMBIENTE, mainController.getEstadoCombate());
			}
			if (dominio.getChoqueAoCruzarBordaTU() > 0 && mainController != null
					&& mainController.getCombatManager() != null) {
				br.com.dantesrpg.model.Efeito choque = br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito(
						"Choque", 1, dominio.getChoqueAoCruzarBordaTU());
				mainController.getCombatManager().getEffectProcessor().aplicarEfeito(personagem, choque);
			}
			System.out.println(">>> " + personagem.getNome() + " atingiu a borda de " + dominio.getNomeEfeito() + ".");
			return true;
		}
		return false;
	}

	private boolean resolverTesteDestrezaParaSair(Personagem personagem, Dominio dominio) {
		Personagem dono = dominio.getDono();
		if (dono == null) return false;

		int dadoPersonagem = br.com.dantesrpg.model.util.DiceRoller.getTipoDado(
				personagem.getAtributosFinais().getOrDefault(br.com.dantesrpg.model.enums.Atributo.DESTREZA, 1));
		int dadoDono = br.com.dantesrpg.model.util.DiceRoller.getTipoDado(
				dono.getAtributosFinais().getOrDefault(br.com.dantesrpg.model.enums.Atributo.DESTREZA, 1));

		javafx.scene.control.TextInputDialog testePersonagem = new javafx.scene.control.TextInputDialog();
		testePersonagem.setTitle("Cerca Elétrica");
		testePersonagem.setHeaderText(personagem.getNome() + " tenta atravessar a cerca.");
		testePersonagem.setContentText("Teste de Destreza de " + personagem.getNome() + " (d" + dadoPersonagem + "): ");
		java.util.Optional<String> resultadoPersonagem = testePersonagem.showAndWait();
		if (resultadoPersonagem.isEmpty()) return false;

		javafx.scene.control.TextInputDialog testeDono = new javafx.scene.control.TextInputDialog();
		testeDono.setTitle("Cerca Elétrica");
		testeDono.setHeaderText(dono.getNome() + " sustenta a contenção.");
		testeDono.setContentText("Teste de Destreza de " + dono.getNome() + " (d" + dadoDono + "): ");
		java.util.Optional<String> resultadoDono = testeDono.showAndWait();
		if (resultadoDono.isEmpty()) return false;

		try {
			int rolagemPersonagem = Integer.parseInt(resultadoPersonagem.get().trim());
			int rolagemDono = Integer.parseInt(resultadoDono.get().trim());
			boolean sucesso = rolagemPersonagem > rolagemDono;
			System.out.println(">>> Cerca Elétrica: " + personagem.getNome() + " rolou " + rolagemPersonagem
					+ " vs " + dono.getNome() + " " + rolagemDono + ". "
					+ (sucesso ? "A saída foi bem-sucedida." : "A contenção resistiu."));
			return sucesso;
		} catch (NumberFormatException e) {
			System.out.println(">>> Cerca Elétrica: resultado de Destreza inválido; a saída falhou.");
			return false;
		}
	}

	private void aplicarDanoFalhaSaida(Personagem personagem, Dominio dominio) {
		if (dominio.getDanoAoFalharSaida() > 0.0 && mainController != null
				&& mainController.getCombatManager() != null) {
			mainController.getCombatManager().getDamageApplicator().aplicarDanoAoAlvo(
					dominio.getDono(), personagem, dominio.getDanoAoFalharSaida(), false,
					br.com.dantesrpg.model.enums.TipoAcao.AMBIENTE, mainController.getEstadoCombate());
		}
		System.out.println(">>> " + personagem.getNome() + " falhou ao sair de " + dominio.getNomeEfeito() + ".");
	}

	/** Cria uma zona de escombros persistente que bloqueia movimento e linha de visão. */
	public void criarEscombros(int centroX, int centroY, int tamanho) {
		int raio = (Math.max(1, tamanho) - 1) / 2;
		for (int y = centroY - raio; y <= centroY + raio; y++) {
			for (int x = centroX - raio; x <= centroX + raio; x++) {
				if (!dentroDoGrid(x, y) || paredesGrid[x][y]) continue;
				Pane celula = obterCelula(x,y);
				if (celula == null) continue;
				estadoMapa.definirBloqueio(x,y,true);
				if (!celula.getStyleClass().contains("map-escombros")) {
					celula.getStyleClass().add("map-escombros");
				}
			}
		}
	}

	/** Largura do grid em tiles. */
	public int getGridLargura() {
		return gridLargura;
	}

	/** Altura do grid em tiles. */
	public int getGridAltura() {
		return gridAltura;
	}

	/**
	 * Desenha no {@code aoeCanvas} um preview da trajetória de empuxo.
	 *
	 * <p>
	 * Tiles de passagem são exibidos em laranja translúcido.
	 * O tile de destino final é marcado com uma borda mais intensa.
	 * Se {@code colidiu} for true, o destino é marcado em vermelho.
	 * </p>
	 *
	 * @param trajetoria Lista de coordenadas {x,y} do caminho (gerada por
	 *                   KnockbackProcessor).
	 * @param colidiu    true se o empuxo termina em colisão (parede/borda).
	 */
	public void desenharPreviewEmpuxo(java.util.List<int[]> trajetoria, boolean colidiu) {
        if(renderizador3D!=null && trajetoria!=null)renderizador3D.apresentarPreview(
                trajetoria.stream().map(p -> new CoordenadaMapa(p[0],p[1])).toList(), colidiu?"colisao":"empuxo",List.of());
		if (aoeCanvas == null || trajetoria == null || trajetoria.isEmpty())
			return;

		GraphicsContext gc = aoeCanvas.getGraphicsContext2D();

		javafx.scene.paint.Color corPassagem = javafx.scene.paint.Color.rgb(255, 165, 0, 0.35); // laranja
		javafx.scene.paint.Color corBordaPassagem = javafx.scene.paint.Color.rgb(255, 140, 0, 0.85);
		javafx.scene.paint.Color corDestino = colidiu
				? javafx.scene.paint.Color.rgb(220, 50, 50, 0.55) // vermelho = colisão
				: javafx.scene.paint.Color.rgb(255, 200, 0, 0.55); // amarelo-ouro = parada livre
		javafx.scene.paint.Color corBordaDestino = colidiu
				? javafx.scene.paint.Color.rgb(180, 20, 20, 0.95)
				: javafx.scene.paint.Color.rgb(220, 160, 0, 0.95);

		gc.setLineWidth(2.0);

		for (int i = 0; i < trajetoria.size(); i++) {
			int[] coord = trajetoria.get(i);
			double px = coord[0] * CELL_SIZE;
			double py = coord[1] * CELL_SIZE;
			boolean isDestino = (i == trajetoria.size() - 1);

			gc.setFill(isDestino ? corDestino : corPassagem);
			gc.fillRect(px + 1, py + 1, CELL_SIZE - 2, CELL_SIZE - 2);

			gc.setStroke(isDestino ? corBordaDestino : corBordaPassagem);
			gc.strokeRect(px + 1, py + 1, CELL_SIZE - 2, CELL_SIZE - 2);
		}
	}

	/**
	 * Remove o preview de empuxo do canvas (limpa sem apagar outros desenhos AoE).
	 */
	public void limparPreviewEmpuxo() {
		limparCanvas();
	}

	public boolean isModoEditor() {
		return this.modoEditor;
	}

	public void toggleModoEditor() {
		setModoEditor(!this.modoEditor);
	}

	public void setModoEditor(boolean ativo) {
		if (this.modoEditor == ativo)
			return;
		this.modoEditor = ativo;

		if (btnEditorMapa != null)
			btnEditorMapa.setSelected(ativo);

		if (this.modoEditor) {
			if (btnMovimentoLivre != null)
				btnMovimentoLivre.setSelected(false);
			this.modoMovimentoLivre = false;
			this.modoSpawnInimigo = false;
			this.modoSelecaoAlvo = false;
			sairModoSelecao();

			System.out.println("MAPA: Modo EDITOR ativado.");
			mapGrid.getScene().setCursor(javafx.scene.Cursor.OPEN_HAND);

			// Apenas o PrimaryMap gerencia a janela do catálogo para não abrir duplicada
			if (mainController == null || mainController.getPrimaryMap() == this) {
				abrirJanelaEditor();
			}
		} else {
			System.out.println("MAPA: Modo EDITOR desativado.");
			mapGrid.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
			fecharJanelaEditor();
		}
	}

	public void setEditorTile(TileDefinition tile) {
		this.editorTile = tile;
		if (tile != null) {
			System.out.println("EDITOR: Tile selecionado -> " + tile.getName() + " [" + tile.getId() + "]");
		}
	}

	public TileDefinition getEditorTile() {
		return this.editorTile;
	}

	private void abrirJanelaEditor() {
		if (editorWindowStage != null && editorWindowStage.isShowing()) {
			editorWindowStage.toFront();
			return;
		}

		try {
			javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(
					getClass().getResource("/br/com/dantesrpg/view/EditorWindow.fxml"));
			javafx.scene.Parent root = loader.load();

			EditorWindowController editorController = loader.getController();
			editorController.setMapController(this);

			editorWindowStage = new javafx.stage.Stage();
			editorWindowStage.setTitle("Editor de Mapa - Catalogo de Tiles");
			editorWindowStage.setScene(new javafx.scene.Scene(root));
			editorWindowStage.setAlwaysOnTop(true);
			editorWindowStage.setResizable(true);
			editorWindowStage.setWidth(340);
			editorWindowStage.setHeight(550);

			editorWindowStage.setOnCloseRequest(e -> {
				if (mainController != null) {
					mainController.forEachMap(m -> m.setModoEditor(false));
				} else {
					setModoEditor(false);
				}
				this.editorTile = null;
				System.out.println("MAPA: Janela do editor fechada. Modo EDITOR desativado.");
			});

			editorWindowStage.show();
			System.out.println("MAPA: Janela do editor aberta.");

		} catch (Exception e) {
			System.err.println("ERRO ao abrir janela do editor de mapa:");
			e.printStackTrace();
		}
	}

	private void fecharJanelaEditor() {
		if (editorWindowStage != null && editorWindowStage.isShowing()) {
			editorWindowStage.close();
		}
		editorWindowStage = null;
		editorTile = null;
	}

    public void romperPorDano(int x, int y) {
        if (emSalas() && estadoMapa.contem(x,y) && estadoMapa.isParede(x,y)) partidaSalas.romper(x,y);
        atualizarCelulaParaChao(x,y);
    }

    public void atualizarCelulaParaChao(int x, int y) {
        if (mainController != null) {
            mainController.removerObjetoNoMapa(x, y);
        }
        estadoMapa.aplicarTile(x,y,TileRegistry.getInstance().getById("floor"));
    }

	public void gerarMapaPngVazio(String nomeArquivo, int largura, int altura) {
		System.out.println("GERADOR: Gerando PNG de mapa vazio: " + nomeArquivo + " (" + largura + "x" + altura + ")");
		WritableImage wImage = new WritableImage(largura, altura);
		// Preenche com a cor padrão do chão (ex: preto)
		for (int y = 0; y < altura; y++) {
			for (int x = 0; x < largura; x++) {
				wImage.getPixelWriter().setColor(x, y, Color.BLACK); // Cor de chão padrão
			}
		}

		File outputFile = new File("src/main/resources/" + nomeArquivo + ".png"); // Salva na pasta resources
		try {
			ImageIO.write(SwingFXUtils.fromFXImage(wImage, null), "png", outputFile);
			System.out.println("GERADOR: Mapa salvo em: " + outputFile.getAbsolutePath());
		} catch (Exception e) {
			System.err.println("GERADOR: Erro ao salvar o PNG do mapa: " + e.getMessage());
		}
	}

	public void entrarModoSelecao(Habilidade habilidade, Personagem ator) {
		// reseta o modo
		this.modoSelecaoAlvo = true;
		this.habilidadeAtual = habilidade;
		this.atorAtual = ator;
		this.modoSelecaoMultipla = false;
		this.modoSelecaoMultiAoE = false;
		this.maxAlvosMultipla = 0;
		this.alvosRestantes = 0;
		this.areasRestantes = 0;
		this.alvosSelecionadosMulti.clear();
		this.areasSelecionadasMultiAoE.clear();
		removerLabelContador();

		System.out.println("MAPA: " + ator.getNome() + " entrando em modo de seleção...");

		if (habilidade != null && habilidade.getTipoAlvo() == TipoAlvo.MULTI_AOE) {
			this.modoSelecaoMultiAoE = true;
			this.areasRestantes = habilidade.getNumeroDeAreas();
			if (areasRestantes <= 0) {
				throw new IllegalStateException(
						"Habilidade MULTI_AOE sem áreas selecionáveis: " + habilidade.getNome());
			}
			habilidade.getTipoAlvoEfetivo();
			setMoverMode(false);
			criarLabelContador();
			calcularEExibirAtaqueRange(ator, habilidade);
			System.out.println("MAPA: Modo MULTI-AOE ativado. Áreas restantes: " + areasRestantes);
		} else if (habilidade != null && (habilidade.getTipoAlvo() == TipoAlvo.AREA_QUADRADA
				|| habilidade.getTipoAlvo() == TipoAlvo.AREA_CIRCULAR || habilidade.getTipoAlvo() == TipoAlvo.AREA
				|| habilidade.getTipoAlvo() == TipoAlvo.LINHA || habilidade.getTipoAlvo() == TipoAlvo.CONE)) {
			setMoverMode(false);
			System.out.println("MAPA: Modo Mirar Área (AoE) ativado.");
			calcularEExibirAtaqueRange(ator, habilidade);
		} else if (habilidade != null && habilidade.getTipoAlvo() == TipoAlvo.MULTIPLOS) {
			this.modoSelecaoMultipla = true;
			this.maxAlvosMultipla = Math.max(1, habilidade.getNumeroDeAlvos());
			this.alvosRestantes = this.maxAlvosMultipla;

			setMoverMode(false);
			criarLabelContador();
			calcularEExibirAtaqueRange(ator, habilidade);
			System.out.println("MAPA: Modo Seleção Múltipla ativado. Alvos restantes: " + alvosRestantes);

		} else {
			setMoverMode(true);
			calcularEExibirMovimento(ator);
		}

		atualizarBotaoConfirmarAlvosMulti();

		if (floatingToggleBox != null) {
			floatingToggleBox.setVisible(true);
			floatingToggleBox.setManaged(true);
		}

		mapGrid.getScene().setCursor(javafx.scene.Cursor.CROSSHAIR);
		limparCanvas();
		exibirAreaAoRedorDoAtor();
		limparDestaquesPeoes();
	}

	private void limparDestaquesGridAtaque() {
		for (CoordenadaMapa c : celulasAlcanceMovimento) {
			Pane cell = obterCelula(c.x(),c.y());
			if (cell == null) continue;
			cell.getStyleClass().remove(CSS_ALCANCE_ATAQUE_MELEE);
			cell.getStyleClass().remove(CSS_ALCANCE_ATAQUE_RANGED);
			cell.getStyleClass().remove(CSS_ALCANCE_ATAQUE_AOE);
		}
	}

	private void criarLabelContador() {
		if (labelContadorAlvos == null) {
			labelContadorAlvos = new Label();
			labelContadorAlvos.getStyleClass().add("mapa3d-mensagem");
			labelContadorAlvos.setMouseTransparent(true);
		}
		atualizarTextoContadorSelecao();

		// Adiciona na barra superior se não estiver lá (ignora em modo embedded sem
		// toolbar)
		if (topToolbar != null && !topToolbar.getItems().contains(labelContadorAlvos)) {
			topToolbar.getItems().add(labelContadorAlvos);
        } else if(topToolbar==null && !mapViewport.getChildren().contains(labelContadorAlvos)) {
            mapViewport.getChildren().add(labelContadorAlvos);
            StackPane.setAlignment(labelContadorAlvos,javafx.geometry.Pos.TOP_CENTER);
            StackPane.setMargin(labelContadorAlvos,new javafx.geometry.Insets(52, 0, 0, 0));
        }
	}

	@FXML
	private void onConfirmarAlvosMultiClick() {
		confirmarSelecaoMultipla();
		publicarInteracao();
	}

	private void confirmarSelecaoMultipla() {
		if (!modoSelecaoMultipla || alvosSelecionadosMulti.isEmpty() || mainController == null) {
			return;
		}
		List<Personagem> selecionados = new ArrayList<>(alvosSelecionadosMulti);
		mainController.adicionarAlvosSelecionados(selecionados);
		sairModoSelecao();
	}

	private void atualizarBotaoConfirmarAlvosMulti() {
		if (btnConfirmarAlvosMulti == null) {
			return;
		}
		boolean mostrar = modoSelecaoAlvo && modoSelecaoMultipla;
		btnConfirmarAlvosMulti.setVisible(mostrar);
		btnConfirmarAlvosMulti.setManaged(mostrar);
		if (mostrar) {
			int max = Math.max(1, maxAlvosMultipla);
			btnConfirmarAlvosMulti.setText("Confirmar (" + alvosSelecionadosMulti.size() + "/" + max + ")");
			btnConfirmarAlvosMulti.setDisable(alvosSelecionadosMulti.isEmpty());
		}
	}

	private void atualizarPreviewSelecaoMultipla(Personagem hoverTarget) {
		List<Personagem> preview = new ArrayList<>(alvosSelecionadosMulti);
		if (hoverTarget != null) {
			boolean permiteRepetir = habilidadeAtual == null || habilidadeAtual.permiteRepetirAlvo();
			if (permiteRepetir || !preview.contains(hoverTarget)) {
				preview.add(hoverTarget);
			}
		}
		if (preview.isEmpty()) {
			limparDestaquesPeoes();
		} else {
			destacarPeoesAlvo(new ArrayList<>(new LinkedHashSet<>(preview)));
		}
	}

	/** Aplica uma parede ou chão neste mapa; o chamador sincroniza mapas abertos. */
	public void aplicarParedeDaArteDoCaos(int x, int y, boolean criar) {
		if (!dentroDoGrid(x, y)) return;
		if (obterCelula(x,y) == null) return;
		if (mainController != null) {
			mainController.removerObjetoNoMapa(x, y);
		}
		Pane cell = obterCelula(x,y);
		cell.getStyleClass().removeAll(TileRegistry.getInstance().getAllCssClasses());
		TileDefinition tile = TileRegistry.getInstance().getById(criar ? "wall" : "floor");
		if (tile == null) tile = TileRegistry.getInstance().getDefault();
		aplicarTileNaCelula(cell, tile, x, y);
		if (!cell.getStyleClass().contains("map-cell")) {
			cell.getStyleClass().add("map-cell");
		}
		estadoMapa.definirEfeito(x,y,null);
		if (criar && mainController != null && tile != null) {
			mainController.criarObjetoNoMapa(x, y, Math.max(1, tile.getHp()), tile.getName(), tile.getId());
		}
	}

	private void atualizarTextoContadorSelecao() {
		if (labelContadorAlvos == null) {
			return;
		}
		if (modoSelecaoMultiAoE) {
			labelContadorAlvos.setText("Áreas restantes: " + areasRestantes);
		} else {
			int max = Math.max(1, maxAlvosMultipla);
			labelContadorAlvos.setText("Alvos: " + alvosSelecionadosMulti.size() + "/" + max
					+ " (restam " + alvosRestantes + ")");
		}
	}

	private void removerLabelContador() {
		if (labelContadorAlvos != null && topToolbar != null) {
			topToolbar.getItems().remove(labelContadorAlvos);
		}
        if(labelContadorAlvos!=null)mapViewport.getChildren().remove(labelContadorAlvos);
	}

	public void limparDestaquesAlcance() {
		for (CoordenadaMapa c : celulasAlcanceMovimento) {
			Pane cell = obterCelula(c.x(),c.y());
			if (cell == null) continue;
			cell.getStyleClass().remove(CSS_ALCANCE_MOVIMENTO);
			cell.getStyleClass().remove(CSS_ALCANCE_ATAQUE_MELEE);
			cell.getStyleClass().remove(CSS_ALCANCE_ATAQUE_RANGED);
			cell.getStyleClass().remove(CSS_ALCANCE_ATAQUE_AOE);
		}
		celulasAlcanceMovimento.clear();
	}

	private void selecionarAreaComEpicentro(int epicentroX, int epicentroY) {
		limparCanvas();

		if (habilidadeAtual != null && habilidadeAtual.getTipoAlvo() != TipoAlvo.AREA) {
			Pane celulaClicada = obterCelula(epicentroX,epicentroY);
			if (!celulasAlcanceMovimento.contains(new CoordenadaMapa(epicentroX, epicentroY))) {
				System.out.println(">>> ALVO FORA DO ALCANÇE de conjuração!");
				return;
			}
		}

		System.out.println("MAPA: Célula de centro AoE selecionada: (" + epicentroX + "," + epicentroY + ")");

		if (!habilidadeAtual.getAreasAtaque().isEmpty()) {
			Map<Personagem, Double> impactos = aoeCalc.multiplicadoresNaForma(
					epicentroX, epicentroY, habilidadeAtual, atorAtual, dominiosAtivos);
			mainController.adicionarAlvosArea(new ArrayList<>(impactos.keySet()), epicentroX, epicentroY, impactos);
			sairModoSelecao();
			return;
		}

		// Encontra os alvos (usando o novo método genérico)
		List<Personagem> alvosNaArea = encontrarAlvosNaForma(epicentroX, epicentroY, habilidadeAtual, atorAtual);

		if (modoSelecaoMultiAoE) {
			AcaoMestreInput.AreaSelecionada area = new AcaoMestreInput.AreaSelecionada(
					new CoordenadaMapa(epicentroX, epicentroY), alvosNaArea);
			areasSelecionadasMultiAoE.add(area);
			atualizarPreview3D();
			areasRestantes--;
			atualizarTextoContadorSelecao();
			atualizarPreviewMultiAoE(List.of());

			if (areasRestantes > 0) {
				System.out.println("MAPA: Área MULTI-AOE registrada. Restam " + areasRestantes + ".");
				return;
			}

			mainController.adicionarAlvosMultiArea(List.copyOf(areasSelecionadasMultiAoE));
			sairModoSelecao();
			return;
		}

		// Envia os alvos E o epicentro (x,y) para a HUD
		mainController.adicionarAlvosArea(alvosNaArea, epicentroX, epicentroY);
		sairModoSelecao();
	}

	public void calcularEExibirMovimento(Personagem ator) {
		limparDestaquesAlcance();
		if (ator == null)
			return;
		if (ator.getRaca() != null && !ator.getRaca().podeSeMover(ator)) {
			System.out.println("DEBUG: Movimento bloqueado por postura de " + ator.getNome() + ".");
			return;
		}
		int startX = ator.getPosX();
		int startY = ator.getPosY();
		int maxDist = ator.getMovimentoRestanteTurno();
		System.out.println("DEBUG: Calculando alcance de MOVIMENTO (BFS) de " + maxDist);

		calcularAlcanceBFS(startX, startY, maxDist, CSS_ALCANCE_MOVIMENTO);
	}

	public void calcularEExibirAtaqueRange(Personagem ator, Habilidade habilidade) {
		limparDestaquesAlcance();
		if (habilidade != null && habilidade.getTipoAlvo() == TipoAlvo.SI_MESMO)
			return;
		int maxDist = obterAlcanceEfetivo(ator, habilidade);

		System.out.println("DEBUG: Alcance Efetivo Calculado: " + maxDist);

		String cssClass = (maxDist > 1) ? CSS_ALCANCE_ATAQUE_RANGED : CSS_ALCANCE_ATAQUE_MELEE;
		calcularAlcanceBFS(ator.getPosX(), ator.getPosY(), maxDist, cssClass);
	}

	private void desenharPreviewCone(int cursorX, int cursorY) {
		// Reutiliza a matemática já existente em encontrarAlvosNaForma
		List<Personagem> alvos = encontrarAlvosNaForma(cursorX, cursorY, habilidadeAtual, atorAtual);

		// Apenas destaca os personagens (borda vermelha) e avisa o controle
		atualizarPreviewMultiAoE(alvos);
	}

	private void desenharPreviewQuadrado(int x, int y) {
		List<Personagem> alvos = encontrarAlvosNaForma(x, y, habilidadeAtual, atorAtual);
		atualizarPreviewMultiAoE(alvos);
	}

	private void desenharPreviewCircular(int x, int y) {
		// A lógica Manhattan está dentro de encontrarAlvosNaForma!
		List<Personagem> alvos = encontrarAlvosNaForma(x, y, habilidadeAtual, atorAtual);
		atualizarPreviewMultiAoE(alvos);
	}

	private void desenharPreviewLinha(int cursorX, int cursorY) {
		List<Personagem> alvos = encontrarAlvosNaForma(cursorX, cursorY, habilidadeAtual, atorAtual);
		atualizarPreviewMultiAoE(alvos);
	}

	private void atualizarPreviewMultiAoE(List<Personagem> alvosDaAreaAtual) {
		if (!modoSelecaoMultiAoE) {
			destacarPeoesAlvo(alvosDaAreaAtual);
			mainController.alvosIdentificadosNoMapa(alvosDaAreaAtual);
			return;
		}

		List<Personagem> impactos = new ArrayList<>();
		for (AcaoMestreInput.AreaSelecionada area : areasSelecionadasMultiAoE) {
			impactos.addAll(area.alvos());
		}
		if (alvosDaAreaAtual != null) {
			impactos.addAll(alvosDaAreaAtual);
		}

		destacarPeoesAlvo(new ArrayList<>(new LinkedHashSet<>(impactos)));
		mainController.alvosIdentificadosNoMapa(impactos);
	}

	public int calcularDistancia(int startX, int startY, int endX, int endY) {
		return aoeCalc != null ? aoeCalc.calcularDistancia(startX, startY, endX, endY) : -1;
	}

	public List<Personagem> encontrarAlvosNaForma(int centroX, int centroY, Habilidade habilidade, Personagem ator) {
		if (aoeCalc == null)
			return new ArrayList<>();
		return aoeCalc.encontrarAlvosNaForma(centroX, centroY, habilidade, ator, dominiosAtivos);
	}

	public void sairModoSelecao() {
		limparCanvas();
		limparDestaquesGridAtaque();
		limparDestaquesPeoes();
		this.modoSelecaoAlvo = false;
		this.habilidadeAtual = null;
		this.atorAtual = null;
		this.modoSelecaoMultipla = false;
		this.modoSelecaoMultiAoE = false;
		this.maxAlvosMultipla = 0;
		this.alvosRestantes = 0;
		this.areasRestantes = 0;
		this.alvosSelecionadosMulti.clear();
		this.areasSelecionadasMultiAoE.clear();
        limparCanvas();
		System.out.println("MAPA: Saindo do modo de seleção.");

		removerLabelContador(); // Apenas remove o texto

		limparDestaquesAlcance();

		if (floatingToggleBox != null) {
			floatingToggleBox.setVisible(false);
			floatingToggleBox.setManaged(false);
		}
		atualizarBotaoConfirmarAlvosMulti();

		if (mapGrid.getScene() != null) {
			mapGrid.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
		}

		atualizarBotaoPularSquad();
	}

	public boolean isModoMovimentoLivre() {
		return this.modoMovimentoLivre;
	}

	public void toggleModoMovimentoLivre() {
		toggleModoMovimentoLivre(!this.modoMovimentoLivre);
	}

	public void toggleModoMovimentoLivre(boolean estado) {
		if (this.modoMovimentoLivre == estado)
			return;
		this.modoMovimentoLivre = estado;

		if (btnMovimentoLivre != null)
			btnMovimentoLivre.setSelected(estado);

		if (this.modoMovimentoLivre) {
			if (btnEditorMapa != null)
				btnEditorMapa.setSelected(false);
			if (this.modoEditor) {
				this.modoEditor = false;
				fecharJanelaEditor();
			}

			System.out.println("MAPA: Modo Movimento Livre ATIVADO.");
			mapGrid.getScene().setCursor(javafx.scene.Cursor.OPEN_HAND);

			// Cancela qualquer seleção de combate pendente
			sairModoSelecao();

		} else {
			System.out.println("MAPA: Modo Movimento Livre DESATIVADO.");
			// Volta o cursor ao normal
			mapGrid.getScene().setCursor(javafx.scene.Cursor.DEFAULT);

			// "Solta" qualquer peão que estava sendo movido
			this.peaoSelecionadoParaMover = null;
		}
	}

	// === SISTEMA GENÉRICO DE DOMÍNIOS ===

	/**
	 * Registra e desenha um domínio no mapa. Se já existir um domínio com o mesmo
	 * ID, ele é removido antes.
	 */
	public void registrarDominio(Dominio dominio) {
		if (dominio == null) {
			return;
		}
		removerDominio(dominio.getId()); // Limpa qualquer domínio antigo com mesmo ID
		if (dominio.isGrau1() && dominio.getBarreiraHpMaximo() <= 0.0) {
			dominio.inicializarBarreira(
					br.com.dantesrpg.model.combat.DomainManager.calcularHpBarreiraDominio(dominio.getDono()));
		}

		dominiosAtivos.put(dominio.getId(), dominio);
		if (dominio.isHougou() == isVisualizandoHougou()) {
			aplicarVisualDominioNoGrid(dominio);
		}
		atualizarVisualDominiosGrau1();
	}

	private void reaplicarVisuaisDominiosNoGrid() {
		boolean visaoHougou = isVisualizandoHougou();
		for (Dominio dom : new ArrayList<>(dominiosAtivos.values())) {
			if (dom != null && dom.isHougou() == visaoHougou) {
				aplicarVisualDominioNoGrid(dom);
			}
		}
	}

	private void aplicarVisualDominioNoGrid(Dominio dominio) {
		List<Pane> celulasVisuais = new ArrayList<>();

		String donoNome = (dominio.getDono() != null) ? dominio.getDono().getNome() : "Fusão";
		System.out.println("MAPA: Desenhando domínio [" + dominio.getId() + "] ("
				+ dominio.getCoordenadas().size() + " tiles) — " + donoNome);

		// Carrega sprite overlay se o domínio tiver texturePath
		Image spriteOverlay = null;
		if (dominio.getTexturePath() != null) {
			try {
				spriteOverlay = ImageCache.get(dominio.getTexturePath(), CELL_SIZE, CELL_SIZE);
				if (spriteOverlay != null && spriteOverlay.isError())
					spriteOverlay = null;
			} catch (Exception e) {
				System.err.println("MAPA: Sprite de domínio não encontrado: " + dominio.getTexturePath());
			}
		}

		String fxId = "dominio-fx-" + dominio.getId();
		boolean fimbulIrrestrito = isFimbulwinterIrrestrito(dominio);

		// Itera pelas coordenadas reais do domínio (suporta formas irregulares/fusões)
		for (long coordKey : dominio.getCoordenadas()) {
			int x = (int) (coordKey >> 32);
			int y = (int) coordKey;
			if (x >= 0 && x < gridLargura && y >= 0 && y < gridAltura) {
				Pane celulaDoGrid = obterCelula(x,y);
				if (celulaDoGrid != null) {
					if(!celulaDoGrid.getStyleClass().contains(dominio.getCssClass()))
                        celulaDoGrid.getStyleClass().add(dominio.getCssClass());
					celulasVisuais.add(celulaDoGrid);

					if (fimbulIrrestrito) {
						aplicarEstiloCelulaFimbulwinterIrrestrito(celulaDoGrid, dominio, x, y, fxId);
					}

					// Adiciona sprite overlay (ImageView) se disponível
					if (spriteOverlay != null) {
						ImageView fxView = new ImageView(spriteOverlay);
						fxView.setSmooth(false);
						fxView.setFitWidth(CELL_SIZE);
						fxView.setFitHeight(CELL_SIZE);
						fxView.setPreserveRatio(false);
						fxView.setMouseTransparent(true);
						fxView.setOpacity(dominio.getOverlayOpacity());
						fxView.setId(fxId);
						celulaDoGrid.getChildren().add(fxView);
					}
					reordenarCamadasCelula2D(celulaDoGrid, CELL_SIZE);
				}
			}
		}
		celulasVisuaisDominios.put(dominio.getId(), celulasVisuais);
	}

	/** Remove um domínio pelo ID, limpando visuais e dados lógicos. */
    public void removerDominio(String dominioId) {
        Dominio removido=dominiosAtivos.remove(dominioId);
        celulasVisuaisDominios.remove(dominioId);
        if(removido==null)return;
        boolean visaoHougou = isVisualizandoHougou();
        boolean fimbulIrrestrito = isFimbulwinterIrrestrito(removido);
        if (removido.isHougou() == visaoHougou) {
            String fxId="dominio-fx-"+dominioId;
            for(long chave:removido.getCoordenadas()) {
                int x=(int)(chave>>32),y=(int)chave;
                if(!dentroDoGrid(x,y))continue;
                Pane cell=obterCelula(x,y);
                if(cell==null)continue;
                boolean outraFonte=dominiosAtivos.values().stream().anyMatch(d ->
                        d.isHougou() == visaoHougou
                        && java.util.Objects.equals(d.getCssClass(),removido.getCssClass()) && d.contemCoordenada(x,y));
                if(!outraFonte)cell.getStyleClass().removeIf(c -> java.util.Objects.equals(c,removido.getCssClass()));
                if (fimbulIrrestrito) {
                    boolean outraFonteFimbul = dominiosAtivos.values().stream().anyMatch(d ->
                            d.isHougou() == visaoHougou && isFimbulwinterIrrestrito(d) && d.contemCoordenada(x, y));
                    if (!outraFonteFimbul) {
                        cell.getStyleClass().removeAll(
                                CSS_FIMBULWINTER_NEVE_CHAO,
                                CSS_FIMBULWINTER_PAREDE_GELO,
                                CSS_FIMBULWINTER_BORDA_GELEIRA);
                    }
                }
                cell.getChildren().removeIf(n -> fxId.equals(n.getId()) || (fxId + "-gelo").equals(n.getId()));
            }
        } else if (!removido.isHougou()) {
            String css = removido.getCssClass();
            if (css != null) {
                for (long chave : removido.getCoordenadas()) {
                    int x = (int) (chave >> 32), y = (int) chave;
                    if (!estadoMapaPrincipal.contem(x, y)) continue;
                    boolean outraFonte = dominiosAtivos.values().stream().anyMatch(d ->
                            !d.isHougou() && java.util.Objects.equals(css, d.getCssClass()) && d.contemCoordenada(x, y));
                    if (!outraFonte || fimbulIrrestrito) {
                        List<String> marcas = new ArrayList<>(estadoMapaPrincipal.getMarcas(x, y));
                        boolean mudou = !outraFonte && marcas.remove(css);
                        if (fimbulIrrestrito) {
                            boolean outraFonteFimbul = dominiosAtivos.values().stream().anyMatch(d ->
                                    !d.isHougou() && isFimbulwinterIrrestrito(d) && d.contemCoordenada(x, y));
                            if (!outraFonteFimbul) {
                                mudou |= marcas.remove(CSS_FIMBULWINTER_NEVE_CHAO);
                                mudou |= marcas.remove(CSS_FIMBULWINTER_PAREDE_GELO);
                                mudou |= marcas.remove(CSS_FIMBULWINTER_BORDA_GELEIRA);
                            }
                        }
                        if (mudou) {
                            estadoMapaPrincipal.definirMarcas(x, y, marcas);
                        }
                    }
                }
            }
        }
        atualizarVisualDominiosGrau1();
    }

	/** Retorna o domínio Grau 1 no qual o ator do turno atual está inserido, ou null (visão externa). */
	public Dominio getDominioGrau1PerspectivaAtual() {
		if (isVisualizandoHougou()) {
			return null;
		}
		Personagem atorTurno = obterAtorTurnoAtual();
		if (atorTurno == null || !atorTurno.isAtivoNoCombate()) {
			return null;
		}
		for (Dominio dom : dominiosAtivos.values()) {
			if (dom != null && dom.isGrau1() && dom.contemPersonagem(atorTurno)) {
				return dom;
			}
		}
		return null;
	}

	/** Camada 2D das esferas e máscara de escuridão de domínios Grau 1. */
	public Pane getDominio2DOverlay() {
		return dominio2DOverlay;
	}

	private Personagem obterAtorTurnoAtual() {
		if (mainController != null && mainController.getEstadoCombate() != null) {
			if (!mainController.getEstadoCombate().isCombateAtivo()) {
				return null;
			}
			return mainController.getEstadoCombate().getAtorAtual();
		}
		return atorTurnoAtual;
	}

	private List<Dominio> getDominiosGrau1Ativos() {
		if (isVisualizandoHougou() || dominiosAtivos.isEmpty()) {
			return List.of();
		}
		List<Dominio> lista = new ArrayList<>();
		for (Dominio dom : dominiosAtivos.values()) {
			if (dom != null && dom.isGrau1()) {
				lista.add(dom);
			}
		}
		return lista;
	}

	private List<Dominio> getDominiosIrrestritosAtivos() {
		if (isVisualizandoHougou() || dominiosAtivos.isEmpty()) {
			return List.of();
		}
		List<Dominio> lista = new ArrayList<>();
		for (Dominio dom : dominiosAtivos.values()) {
			if (dom != null && dom.isIrrestrito()) {
				lista.add(dom);
			}
		}
		return lista;
	}

	private List<Dominio> getDominiosAtivosParaVisao3D() {
		if (isVisualizandoHougou() || dominiosAtivos.isEmpty()) {
			return List.of();
		}
		List<Dominio> lista = new ArrayList<>();
		for (Dominio dom : dominiosAtivos.values()) {
			if (dom != null && !dom.isHougou()) {
				lista.add(dom);
			}
		}
		return lista;
	}

	private void restaurarParedesOriginaisSuspensasPorDominio() {
		if (paredesGrid != null && !paredesOriginaisSuspensasPorDominio.isEmpty()) {
			for (Map.Entry<CoordenadaMapa, Boolean> entry : paredesOriginaisSuspensasPorDominio.entrySet()) {
				CoordenadaMapa c = entry.getKey();
				if (c.x() >= 0 && c.x() < paredesGrid.length && c.y() >= 0 && c.y() < paredesGrid[c.x()].length) {
					paredesGrid[c.x()][c.y()] = Boolean.TRUE.equals(entry.getValue());
				}
			}
		}
		paredesOriginaisSuspensasPorDominio.clear();
	}

	private static final String CSS_FIMBULWINTER_NEVE_CHAO = "fimbulwinter-neve-chao";
	private static final String CSS_FIMBULWINTER_PAREDE_GELO = "fimbulwinter-parede-gelo";
	private static final String CSS_FIMBULWINTER_BORDA_GELEIRA = "fimbulwinter-borda-geleira";
	private static WritableImage imagemParedeGelo2D;

	private boolean isFimbulwinterIrrestrito(Dominio dom) {
		return dom != null && dom.isIrrestrito()
				&& br.com.dantesrpg.controller.map.render3d.dominios.RegistroCenariosDominio3D.isFimbulwinter(dom);
	}

	private boolean dominioSuprimeParedesOriginais(Dominio dom) {
		return dom != null && !isFimbulwinterIrrestrito(dom);
	}

	private void aplicarEstiloCelulaFimbulwinterIrrestrito(Pane cell, Dominio dominio, int x, int y, String fxId) {
		if (cell == null || dominio == null) {
			return;
		}
		boolean parede = estadoMapa != null && estadoMapa.contem(x, y)
				&& estadoMapa.isParede(x, y) && estadoMapa.getTerreno(x, y) != TipoTerreno.OBJETO;
		String idGelo = fxId + "-gelo";
		cell.getChildren().removeIf(n -> idGelo.equals(n.getId()));
		if (parede) {
			cell.getStyleClass().remove(CSS_FIMBULWINTER_NEVE_CHAO);
			if (!cell.getStyleClass().contains(CSS_FIMBULWINTER_PAREDE_GELO)) {
				cell.getStyleClass().add(CSS_FIMBULWINTER_PAREDE_GELO);
			}
			ImageView blocoGelo = new ImageView(obterImagemParedeGelo2D());
			blocoGelo.setId(idGelo);
			blocoGelo.setFitWidth(CELL_SIZE);
			blocoGelo.setFitHeight(CELL_SIZE);
			blocoGelo.setPreserveRatio(false);
			blocoGelo.setMouseTransparent(true);
			int variante = br.com.dantesrpg.controller.map.render3d.dominios.CenarioFimbulwinter3D
					.varianteRotacaoPorCoordenada(x, y);
			blocoGelo.setRotate(variante * 90.0);
			cell.getChildren().add(blocoGelo);
		} else {
			cell.getStyleClass().remove(CSS_FIMBULWINTER_PAREDE_GELO);
			if (!cell.getStyleClass().contains(CSS_FIMBULWINTER_NEVE_CHAO)) {
				cell.getStyleClass().add(CSS_FIMBULWINTER_NEVE_CHAO);
			}
		}
		if (dominio.isCelulaPerimetroInterno(x, y)) {
			if (!cell.getStyleClass().contains(CSS_FIMBULWINTER_BORDA_GELEIRA)) {
				cell.getStyleClass().add(CSS_FIMBULWINTER_BORDA_GELEIRA);
			}
		} else {
			cell.getStyleClass().remove(CSS_FIMBULWINTER_BORDA_GELEIRA);
		}
	}

	private void sincronizarVisualFimbulwinterCelula2D(Pane cell, int x, int y) {
		if (cell == null || dominiosAtivos.isEmpty()) {
			return;
		}
		boolean visaoHougou = isVisualizandoHougou();
		for (Dominio dom : dominiosAtivos.values()) {
			if (dom != null && dom.isHougou() == visaoHougou
					&& isFimbulwinterIrrestrito(dom) && dom.contemCoordenada(x, y)) {
				aplicarEstiloCelulaFimbulwinterIrrestrito(cell, dom, x, y, "dominio-fx-" + dom.getId());
				break;
			}
		}
	}

	private static Image obterImagemParedeGelo2D() {
		if (imagemParedeGelo2D != null) {
			return imagemParedeGelo2D;
		}
		imagemParedeGelo2D = br.com.dantesrpg.controller.map.render3d.dominios.DominioVisualUtil.criarTexturaProcedural(
				48, 48, (px, py, w, h) -> {
					double u = (px / (double) w) - 0.5;
					double v = (py / (double) h) - 0.5;
					// Ponta principal inclinada para o topo (-V) e deslocada levemente para evidenciar 4 rotações
					double distCentro = Math.hypot(u * 1.15, (v + 0.08) * 0.95);
					double distSecundaria = Math.hypot((u - 0.22) * 1.65, (v - 0.14) * 1.45);
					boolean dentroPonta = Math.abs(u) * 1.55 + Math.max(0.0, v + 0.38) * 0.85 < 0.58;
					if (!dentroPonta && distCentro > 0.42 && distSecundaria > 0.28) {
						return Color.TRANSPARENT;
					}
					double faceta = u < 0.02 ? 0.92 : 0.62;
					if (distSecundaria < 0.24 && distCentro > 0.22) {
						faceta = 0.78;
					}
					double crista = Math.abs(u + (v + 0.30) * 0.18) < 0.055 ? 0.20 : 0.0;
					double r = br.com.dantesrpg.controller.map.render3d.dominios.DominioVisualUtil.clamp(
							0.32 + faceta * 0.50 + crista, 0.22, 0.98);
					double g = br.com.dantesrpg.controller.map.render3d.dominios.DominioVisualUtil.clamp(
							0.64 + faceta * 0.30 + crista, 0.48, 0.99);
					double b = br.com.dantesrpg.controller.map.render3d.dominios.DominioVisualUtil.clamp(
							0.86 + faceta * 0.12 + crista, 0.74, 1.0);
					return Color.color(r, g, b, 0.94);
				});
		return imagemParedeGelo2D;
	}

	private boolean dominioGeraPilaresGrade5(Dominio dom) {
		if (dom == null) {
			return false;
		}
		String id = dom.getId() == null ? "" : dom.getId().trim().toLowerCase(java.util.Locale.ROOT);
		if (id.endsWith("_qa")) {
			return false;
		}
		if (br.com.dantesrpg.controller.map.render3d.dominios.RegistroCenariosDominio3D.ID_FALSA_JUSTICA.equals(id)) {
			return true;
		}
		String css = dom.getCssClass() == null ? "" : dom.getCssClass().trim().toLowerCase(java.util.Locale.ROOT);
		return br.com.dantesrpg.controller.map.render3d.dominios.RegistroCenariosDominio3D.CSS_FALSA_JUSTICA.equals(css);
	}

	/**
	 * Suspende paredes originais do mapa dentro de todos os domínios ativos e aplica apenas as paredes/pilares
	 * criados pelo próprio domínio (ex.: pilares a cada 5 tiles de {@code And Justice.. FOR MY SELF!}).
	 * Restaura integralmente {@code paredesGrid} quando os domínios encerram.
	 */
	private void sincronizarParedesDominiosAtivos() {
		if (paredesGrid == null || gridLargura <= 0 || gridAltura <= 0) {
			return;
		}
		if (isVisualizandoHougou()) {
			return;
		}
		List<Dominio> ativos = getDominiosAtivosParaVisao3D();
		if (ativos.isEmpty()) {
			restaurarParedesOriginaisSuspensasPorDominio();
			return;
		}

		Set<CoordenadaMapa> cobertas = new HashSet<>();
		Set<CoordenadaMapa> pilaresProprios = new HashSet<>();
		for (Dominio dom : ativos) {
			if (!dominioSuprimeParedesOriginais(dom)) {
				continue;
			}
			for (long key : dom.getCoordenadas()) {
				int x = (int) (key >> 32);
				int y = (int) key;
				if (dentroDoGrid(x, y)) {
					cobertas.add(new CoordenadaMapa(x, y));
				}
			}
			if (dominioGeraPilaresGrade5(dom)) {
				pilaresProprios.addAll(
						br.com.dantesrpg.controller.map.render3d.dominios.ContextoDominio3D.calcularPilaresGrade5(dom, estadoMapa));
			}
		}

		// Restaura células que deixaram de estar cobertas por qualquer domínio ativo
		for (CoordenadaMapa antiga : new ArrayList<>(paredesOriginaisSuspensasPorDominio.keySet())) {
			if (!cobertas.contains(antiga)) {
				Boolean original = paredesOriginaisSuspensasPorDominio.remove(antiga);
				if (dentroDoGrid(antiga.x(), antiga.y())) {
					paredesGrid[antiga.x()][antiga.y()] = Boolean.TRUE.equals(original);
				}
			}
		}

		// Aplica supressão de paredes do mapa original + pilares próprios do domínio nas células cobertas
		for (CoordenadaMapa coord : cobertas) {
			if (emSalas() && estadoMapa.foraDasSalas(coord.x(),coord.y())) continue;
			paredesOriginaisSuspensasPorDominio.putIfAbsent(coord, paredesGrid[coord.x()][coord.y()]);
			paredesGrid[coord.x()][coord.y()] = pilaresProprios.contains(coord);
		}
	}

	/** Sincroniza as esferas pretas, cenários 3D customizados e a perspectiva interior/exterior dos domínios em 2D e 3D. */
	public void atualizarVisualDominiosGrau1() {
		sincronizarParedesDominiosAtivos();
		List<Dominio> todosDominios = getDominiosAtivosParaVisao3D();
		List<Dominio> dominiosGrau1 = getDominiosGrau1Ativos();
		List<Dominio> dominiosIrrestritos = todosDominios.stream()
				.filter(d -> d != null && d.isIrrestrito())
				.toList();
		Dominio focoInterior = getDominioGrau1PerspectivaAtual();
		atualizarOverlayDominios2D(dominiosGrau1, dominiosIrrestritos, focoInterior);
		if (tokenRenderer != null) {
			tokenRenderer.atualizarVisibilidadeDominios(todosDominios, dominiosGrau1, focoInterior, atorTurnoVisual);
		}
		if (renderizador3D != null) {
			renderizador3D.atualizarDominios(todosDominios, focoInterior);
		}
	}

	private void atualizarOverlayDominios2D(List<Dominio> dominiosGrau1, List<Dominio> dominiosIrrestritos,
			Dominio focoInterior) {
		StringBuilder sb = new StringBuilder();
		sb.append(gridLargura).append('x').append(gridAltura).append('|')
				.append(focoInterior != null ? focoInterior.getId() : "EXT").append('#');
		for (Dominio dom : dominiosGrau1) {
			sb.append(dom.getId()).append(':').append(dom.getCentroX()).append(',')
					.append(dom.getCentroY()).append(',').append(dom.getArea()).append(',')
					.append(dom.getEstadoRachaduraBarreira()).append(',')
					.append(barreirasDestacadas.contains(dom.getId())).append(';');
		}
		for (Dominio dom : dominiosIrrestritos) {
			sb.append("G2:").append(dom.getId()).append(':').append(dom.getCentroX()).append(',')
					.append(dom.getCentroY()).append(',').append(dom.getArea()).append(',')
					.append(dom.getCssClass()).append(';');
		}
		String novaAssinatura = sb.toString();
		if (novaAssinatura.equals(assinaturaDominios2D)) {
			return;
		}
		assinaturaDominios2D = novaAssinatura;
		dominio2DOverlay.getChildren().clear();

		if (gridLargura <= 0 || gridAltura <= 0 || (dominiosGrau1.isEmpty() && dominiosIrrestritos.isEmpty())) {
			return;
		}

		if (focoInterior != null) {
			br.com.dantesrpg.controller.map.render3d.EsferaDominio3D.Esfera esfera =
					br.com.dantesrpg.controller.map.render3d.EsferaDominio3D.calcularEnvolvente(focoInterior);
			double cx = esfera.centroX() * CELL_SIZE;
			double cy = esfera.centroZ() * CELL_SIZE;
			double raioPx = esfera.raio() * CELL_SIZE;
			double larguraPx = gridLargura * CELL_SIZE;
			double alturaPx = gridAltura * CELL_SIZE;

			javafx.scene.shape.Shape mascaraEscura = javafx.scene.shape.Shape.subtract(
					new javafx.scene.shape.Rectangle(-64, -64, larguraPx + 128, alturaPx + 128),
					new javafx.scene.shape.Circle(cx, cy, raioPx));
			mascaraEscura.setFill(Color.rgb(0, 0, 0, 0.90));
			mascaraEscura.setEffect(new javafx.scene.effect.GaussianBlur(16.0));
			mascaraEscura.setMouseTransparent(true);
			mascaraEscura.getStyleClass().add("dominio-grau1-2d-exterior-escuro");

			javafx.scene.shape.Shape haloBlur = javafx.scene.shape.Shape.subtract(
					new javafx.scene.shape.Rectangle(-64, -64, larguraPx + 128, alturaPx + 128),
					new javafx.scene.shape.Circle(cx, cy, Math.max(4.0, raioPx + 2.0)));
			haloBlur.setFill(Color.rgb(0, 0, 0, 0.35));
			haloBlur.setEffect(new javafx.scene.effect.GaussianBlur(28.0));
			haloBlur.setMouseTransparent(true);
			haloBlur.getStyleClass().add("dominio-grau1-2d-exterior-blur");

			javafx.scene.shape.Circle borda = new javafx.scene.shape.Circle(cx, cy, raioPx);
			borda.setFill(Color.TRANSPARENT);
			borda.setStroke(Color.rgb(20, 20, 28, 0.88));
			borda.setStrokeWidth(2.2);
			borda.setMouseTransparent(true);
			borda.getStyleClass().add("dominio-grau1-2d-borda");

			dominio2DOverlay.getChildren().addAll(mascaraEscura, haloBlur, borda);
		} else {
			for (Dominio dom : dominiosGrau1) {
				br.com.dantesrpg.controller.map.render3d.EsferaDominio3D.Esfera esfera =
						br.com.dantesrpg.controller.map.render3d.EsferaDominio3D.calcular(dom);
				double cx = esfera.centroX() * CELL_SIZE;
				double cy = esfera.centroZ() * CELL_SIZE;
				double raioPx = esfera.raio() * CELL_SIZE;

				boolean destacada = barreirasDestacadas.contains(dom.getId());
				javafx.scene.shape.Circle esferaPreta = new javafx.scene.shape.Circle(cx, cy, raioPx);
				esferaPreta.setFill(new javafx.scene.paint.RadialGradient(
						0, 0, 0.36, 0.34, 0.72, true, javafx.scene.paint.CycleMethod.NO_CYCLE,
						new javafx.scene.paint.Stop(0.0, destacada ? Color.rgb(46, 16, 24, 1.0) : Color.rgb(22, 22, 30, 1.0)),
						new javafx.scene.paint.Stop(0.45, destacada ? Color.rgb(22, 8, 12, 1.0) : Color.rgb(6, 6, 10, 1.0)),
						new javafx.scene.paint.Stop(1.0, Color.rgb(0, 0, 0, 1.0))));
				esferaPreta.setStroke(destacada ? Color.rgb(255, 88, 88, 0.98) : Color.rgb(42, 42, 56, 0.92));
				esferaPreta.setStrokeWidth(destacada ? 4.0 : 2.5);
				esferaPreta.setEffect(new javafx.scene.effect.DropShadow(
						javafx.scene.effect.BlurType.GAUSSIAN,
						destacada ? Color.rgb(255, 65, 65, 0.75) : Color.rgb(0, 0, 0, 0.92), 18.0, 0.45, 0, 0));
				esferaPreta.setMouseTransparent(true);
				esferaPreta.getStyleClass().add("dominio-grau1-2d-esfera-opaca");
				esferaPreta.setUserData(dom);

				dominio2DOverlay.getChildren().add(esferaPreta);

				Dominio.EstadoRachaduraBarreira estadoRachadura = dom.getEstadoRachaduraBarreira();
				if (estadoRachadura == Dominio.EstadoRachaduraBarreira.RACHADA
						|| estadoRachadura == Dominio.EstadoRachaduraBarreira.CRITICA) {
					javafx.scene.Group grupoRachaduras = construirRachaduras2D(cx, cy, raioPx, estadoRachadura);
					dominio2DOverlay.getChildren().add(grupoRachaduras);
				}
			}
			for (Dominio dom : dominiosIrrestritos) {
				if (isFimbulwinterIrrestrito(dom)) {
					desenharBordasGeleiras2D(dom);
				}
			}
		}
	}

	private void desenharBordasGeleiras2D(Dominio dominio) {
		List<CoordenadaMapa> celulas = new ArrayList<>();
		Set<Long> chaves = new HashSet<>();
		for (long key : dominio.getCoordenadas()) {
			int x = (int) (key >> 32);
			int y = (int) key;
			if (dentroDoGrid(x, y)) {
				celulas.add(new CoordenadaMapa(x, y));
				chaves.add(key);
			}
		}
		if (celulas.isEmpty()) {
			return;
		}

		List<br.com.dantesrpg.controller.map.render3d.dominios.ContextoDominio3D.SegmentoBorda> segmentos =
				br.com.dantesrpg.controller.map.render3d.dominios.DominioVisualUtil.mesclarSegmentosBorda(
						br.com.dantesrpg.controller.map.render3d.dominios.DominioVisualUtil.calcularSegmentosBorda(celulas, chaves));

		javafx.scene.Group grupoGeleira = new javafx.scene.Group();
		grupoGeleira.setMouseTransparent(true);
		grupoGeleira.getStyleClass().add("fimbulwinter-2d-borda-geleira");
		grupoGeleira.setEffect(new javafx.scene.effect.DropShadow(
				javafx.scene.effect.BlurType.GAUSSIAN, Color.rgb(64, 208, 255, 0.72), 10.0, 0.35, 0, 0));

		for (var seg : segmentos) {
			double x1 = seg.x1() * CELL_SIZE;
			double y1 = seg.z1() * CELL_SIZE;
			double x2 = seg.x2() * CELL_SIZE;
			double y2 = seg.z2() * CELL_SIZE;
			double nx = seg.normalX();
			double ny = seg.normalZ();

			javafx.scene.shape.Line linhaExterna = new javafx.scene.shape.Line(
					x1 + nx * 1.5, y1 + ny * 1.5, x2 + nx * 1.5, y2 + ny * 1.5);
			linhaExterna.setStroke(Color.rgb(218, 248, 255, 0.96));
			linhaExterna.setStrokeWidth(3.2);
			linhaExterna.setMouseTransparent(true);

			javafx.scene.shape.Line linhaInterna = new javafx.scene.shape.Line(
					x1 - nx * 1.5, y1 - ny * 1.5, x2 - nx * 1.5, y2 - ny * 1.5);
			linhaInterna.setStroke(Color.rgb(58, 178, 232, 0.88));
			linhaInterna.setStrokeWidth(1.8);
			linhaInterna.setMouseTransparent(true);

			grupoGeleira.getChildren().addAll(linhaExterna, linhaInterna);

			double comp = seg.comprimento();
			int picos = Math.max(1, (int) Math.round(comp));
			double dx = (x2 - x1) / picos;
			double dy = (y2 - y1) / picos;
			for (int i = 0; i < picos; i++) {
				double mx = x1 + dx * (i + 0.5);
				double my = y1 + dy * (i + 0.5);
				double baseMeio = Math.max(3.5, CELL_SIZE * 0.22);
				double tx = (dx / Math.max(1.0, Math.hypot(dx, dy))) * baseMeio;
				double ty = (dy / Math.max(1.0, Math.hypot(dx, dy))) * baseMeio;
				double alt = 4.5 + ((i & 1) == 0 ? 3.5 : 1.5);

				javafx.scene.shape.Polygon cristal = new javafx.scene.shape.Polygon(
						mx - tx, my - ty,
						mx + tx, my + ty,
						mx + nx * alt, my + ny * alt);
				cristal.setFill((i & 1) == 0 ? Color.rgb(190, 240, 255, 0.92) : Color.rgb(104, 202, 245, 0.90));
				cristal.setStroke(Color.rgb(240, 252, 255, 0.95));
				cristal.setStrokeWidth(0.9);
				cristal.setMouseTransparent(true);
				grupoGeleira.getChildren().add(cristal);
			}
		}

		dominio2DOverlay.getChildren().add(grupoGeleira);
	}

	/** Dispara animação visual de quebra da barreira (como vidro) na vista ativa (3D e/ou 2D). */
	public void animarQuebraBarreira(Dominio dom) {
		if (dom == null) {
			return;
		}
		if (renderizador3D != null && visualizacao3D) {
			renderizador3D.animarQuebraBarreira(dom);
		}
		if (!visualizacao3D && gridLargura > 0 && gridAltura > 0) {
			animarQuebraBarreira2D(dom);
		}
	}

	private javafx.scene.Group construirRachaduras2D(double cx, double cy, double raioPx,
			Dominio.EstadoRachaduraBarreira estado) {
		javafx.scene.Group grupo = new javafx.scene.Group();
		grupo.setMouseTransparent(true);
		grupo.setClip(new javafx.scene.shape.Circle(cx, cy, raioPx));

		java.util.Random rng = new java.util.Random(0x5A17E4B1L);
		int finas = (estado == Dominio.EstadoRachaduraBarreira.CRITICA) ? 14 : 7;
		for (int i = 0; i < finas; i++) {
			double ang = (Math.PI * 2.0 * i) / finas + (rng.nextDouble() - 0.5) * 0.4;
			double distIni = raioPx * (0.12 + rng.nextDouble() * 0.45);
			double comp = raioPx * (0.35 + rng.nextDouble() * 0.45);
			javafx.scene.shape.Path path = criarCaminhoRachadura2D(
					cx + Math.cos(ang) * distIni, cy + Math.sin(ang) * distIni, ang, comp, rng, true);
			path.setStroke(Color.rgb(205, 232, 255, 0.85));
			path.setStrokeWidth(1.4);
			path.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
			path.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
			path.setFill(Color.TRANSPARENT);
			grupo.getChildren().add(path);
		}

		if (estado == Dominio.EstadoRachaduraBarreira.CRITICA) {
			for (int i = 0; i < 6; i++) {
				double ang = (Math.PI * 2.0 * i) / 6.0 + rng.nextDouble() * 0.35;
				double distIni = raioPx * (0.04 + rng.nextDouble() * 0.18);
				double comp = raioPx * (0.72 + rng.nextDouble() * 0.30);
				javafx.scene.shape.Path grossa = criarCaminhoRachadura2D(
						cx + Math.cos(ang) * distIni, cy + Math.sin(ang) * distIni, ang, comp, rng, true);
				grossa.setStroke(Color.rgb(238, 248, 255, 0.96));
				grossa.setStrokeWidth(3.6);
				grossa.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
				grossa.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
				grossa.setFill(Color.TRANSPARENT);
				grossa.setEffect(new javafx.scene.effect.DropShadow(
						javafx.scene.effect.BlurType.GAUSSIAN, Color.rgb(120, 195, 255, 0.85), 6.0, 0.4, 0, 0));
				grupo.getChildren().add(grossa);
			}
		}
		return grupo;
	}

	private javafx.scene.shape.Path criarCaminhoRachadura2D(double x0, double y0, double anguloInicial,
			double comprimento, java.util.Random rng, boolean ramificar) {
		javafx.scene.shape.Path path = new javafx.scene.shape.Path();
		path.getElements().add(new javafx.scene.shape.MoveTo(x0, y0));
		double x = x0;
		double y = y0;
		double ang = anguloInicial;
		int segs = 6;
		double passo = comprimento / segs;
		for (int s = 0; s < segs; s++) {
			ang += (rng.nextDouble() - 0.5) * 0.95;
			x += Math.cos(ang) * passo;
			y += Math.sin(ang) * passo;
			path.getElements().add(new javafx.scene.shape.LineTo(x, y));
			if (ramificar && rng.nextDouble() < 0.45) {
				double rAng = ang + (rng.nextBoolean() ? 1 : -1) * (0.5 + rng.nextDouble() * 0.6);
				double rx = x + Math.cos(rAng) * (passo * 1.4);
				double ry = y + Math.sin(rAng) * (passo * 1.4);
				path.getElements().add(new javafx.scene.shape.LineTo(rx, ry));
				path.getElements().add(new javafx.scene.shape.MoveTo(x, y));
			}
		}
		return path;
	}

	private void animarQuebraBarreira2D(Dominio dom) {
		br.com.dantesrpg.controller.map.render3d.EsferaDominio3D.Esfera esfera =
				br.com.dantesrpg.controller.map.render3d.EsferaDominio3D.calcular(dom);
		double cx = esfera.centroX() * CELL_SIZE;
		double cy = esfera.centroZ() * CELL_SIZE;
		double raioPx = esfera.raio() * CELL_SIZE;

		javafx.scene.Group grupo = new javafx.scene.Group();
		grupo.setMouseTransparent(true);

		javafx.scene.shape.Circle onda = new javafx.scene.shape.Circle(cx, cy, raioPx);
		onda.setFill(Color.TRANSPARENT);
		onda.setStroke(Color.rgb(215, 240, 255, 0.95));
		onda.setStrokeWidth(4.0);
		grupo.getChildren().add(onda);

		java.util.Random rng = new java.util.Random(System.nanoTime());
		javafx.animation.ParallelTransition paralelo = new javafx.animation.ParallelTransition();

		javafx.animation.ScaleTransition scaleOnda = new javafx.animation.ScaleTransition(
				javafx.util.Duration.millis(260), onda);
		scaleOnda.setToX(1.38);
		scaleOnda.setToY(1.38);
		javafx.animation.FadeTransition fadeOnda = new javafx.animation.FadeTransition(
				javafx.util.Duration.millis(260), onda);
		fadeOnda.setToValue(0.0);
		paralelo.getChildren().addAll(scaleOnda, fadeOnda);

		int total = 32;
		for (int i = 0; i < total; i++) {
			double ang = (Math.PI * 2.0 * i) / total + (rng.nextDouble() - 0.5) * 0.18;
			double rOrigem = raioPx * (0.25 + rng.nextDouble() * 0.72);
			double sx = cx + Math.cos(ang) * rOrigem;
			double sy = cy + Math.sin(ang) * rOrigem;
			double tam = Math.max(8.0, raioPx * (0.12 + rng.nextDouble() * 0.14));

			javafx.scene.shape.Polygon estilhaco = new javafx.scene.shape.Polygon(
					0.0, -tam * 0.65,
					-tam * 0.55, tam * 0.45,
					tam * 0.50, tam * 0.30
			);
			estilhaco.setLayoutX(sx);
			estilhaco.setLayoutY(sy);
			estilhaco.setRotate(rng.nextDouble() * 360.0);
			estilhaco.setFill((i % 3 == 0) ? Color.rgb(34, 44, 62, 0.92) : Color.rgb(10, 12, 18, 0.95));
			estilhaco.setStroke(Color.rgb(210, 238, 255, 0.90));
			estilhaco.setStrokeWidth(1.2);
			grupo.getChildren().add(estilhaco);

			double desloc = raioPx * (0.65 + rng.nextDouble() * 0.85);
			javafx.animation.TranslateTransition trans = new javafx.animation.TranslateTransition(
					javafx.util.Duration.millis(750), estilhaco);
			trans.setByX(Math.cos(ang) * desloc);
			trans.setByY(Math.sin(ang) * desloc);
			javafx.animation.RotateTransition rot = new javafx.animation.RotateTransition(
					javafx.util.Duration.millis(750), estilhaco);
			rot.setByAngle((rng.nextBoolean() ? 1 : -1) * (120.0 + rng.nextDouble() * 240.0));
			javafx.animation.FadeTransition fade = new javafx.animation.FadeTransition(
					javafx.util.Duration.millis(750), estilhaco);
			fade.setFromValue(1.0);
			fade.setToValue(0.0);
			javafx.animation.ScaleTransition scale = new javafx.animation.ScaleTransition(
					javafx.util.Duration.millis(750), estilhaco);
			scale.setToX(0.15);
			scale.setToY(0.15);
			paralelo.getChildren().addAll(trans, rot, fade, scale);
		}

		efeitosQuebra2DOverlay.getChildren().add(grupo);
		paralelo.setOnFinished(e -> efeitosQuebra2DOverlay.getChildren().remove(grupo));
		paralelo.play();
	}

	/** Remove todos os domínios ativos do mapa. */
	public void limparTodosDominios() {
		for (String id : new ArrayList<>(dominiosAtivos.keySet())) {
			removerDominio(id);
		}
	}

	/** Retorna o domínio ativo pelo ID, ou null. */
	public Dominio getDominio(String dominioId) {
		return dominiosAtivos.get(dominioId);
	}

	/** Retorna todos os domínios ativos. */
	public Map<String, Dominio> getDominiosAtivos() {
		return dominiosAtivos;
	}

	/**
	 * Verifica se um personagem está dentro de um domínio específico.
	 * Também checa domínios fundidos — se o personagem está dentro de uma fusão
	 * que contém o domínio original, retorna true.
	 */
	public boolean isPersonagemNoDominio(Personagem p, String dominioId) {
		// Checagem direta
		Dominio dom = dominiosAtivos.get(dominioId);
		if (dom != null && dom.contemPersonagem(p))
			return true;

		// Checagem em fusões — se algum domínio fundido contém o original
		for (Dominio ativo : dominiosAtivos.values()) {
			if (ativo.isFusao() && ativo.contemPersonagem(p)) {
				for (Dominio original : ativo.getDominiosOriginais()) {
					if (original.getId().equals(dominioId))
						return true;
				}
			}
		}
		return false;
	}

	// === MÉTODOS RETROCOMPATÍVEIS (delegam ao sistema genérico) ===

	public void desenharRingueAlexei(Personagem centro, int tamanho) {
		Dominio ringue = new Dominio("ringue_alexei", "Ringue da Vontade", centro, centro.getPosX(), centro.getPosY(),
				tamanho, "zona-dominio-alexei");
		ringue.setTipo(br.com.dantesrpg.model.enums.TipoDominio.DOMINIO);
		ringue.setCustoTUAtivacao(40);
		registrarDominio(ringue);
	}

	public void limparRingueAlexei() {
		removerDominio("ringue_alexei");
	}

	public void desenharDominioLyria(Personagem centro, int tamanho) {
		Dominio dominio = new Dominio("dominio_lyria", "Domínio: Idle Death Gamble", centro, centro.getPosX(),
				centro.getPosY(), tamanho, "zona-dominio-lyria");
		dominio.setTipo(br.com.dantesrpg.model.enums.TipoDominio.DOMINIO);
		dominio.setCustoTUAtivacao(50);
		registrarDominio(dominio);
	}

	public void limparDominioLyria() {
		removerDominio("dominio_lyria");
	}

	public void desenharAuraDarrell(Personagem centro) {
		if (tokenRenderer != null)
			tokenRenderer.desenharAuraDarrell(centro);
	}

	// --- AURA PRESENÇA DO ZERO (Zeraphon) ---
	public void desenharAuraZero(Personagem centro) {
		if (tokenRenderer != null)
			tokenRenderer.desenharAuraZero(centro);
	}

	// --- AURA DE SANGUE (Lillith — Mergulho) ---
	public void desenharAuraSangue(Personagem centro) {
		if (tokenRenderer != null)
			tokenRenderer.desenharAuraSangue(centro);
	}

	// --- AURA BAD OMEN (Vampiro V2) ---
	public void desenharAuraBadOmen(Personagem centro) {
		if (tokenRenderer != null)
			tokenRenderer.desenharAuraBadOmen(centro);
	}

	private int obterAlcanceEfetivo(Personagem ator, Habilidade habilidade) {
		if (habilidade != null && !habilidade.getAreasAtaque().isEmpty()) return habilidade.getAlcanceEfetivo(ator);
		Arma arma = ator != null ? ator.getArmaEquipada() : null;
		if (arma instanceof br.com.dantesrpg.model.armas.unicas.MachadoJotunbani machado && ator != null) {
			machado.vincularPortador(ator);
		}
		int alcanceArma = (arma != null) ? arma.getAlcance() : 1;
		int alcanceFinal = alcanceArma;
		if (habilidade != null) {
			int alcanceHab = habilidade.getAlcanceMaximo();
			if (alcanceHab != -1) {
				// Regra: Max(Arma, Habilidade)
				alcanceFinal = Math.max(alcanceHab, alcanceArma);
			}
		}
		if (habilidade == null) return alcanceFinal + ator.getBonusAlcanceAtaques();
		return alcanceFinal + habilidade.getBonusAlcance(ator);
	}

	public void entrarModoSpawn(String idMonstro, int quantidade) {
		this.modoSpawnInimigo = true;
		this.idMonstroEmSpawn = idMonstro;
		this.cargasSpawnRestantes = quantidade;

		sairModoSelecao();
		mapGrid.getScene().setCursor(javafx.scene.Cursor.CLOSED_HAND);
		System.out.println("MAPA: Modo Spawn Ativo (" + quantidade + " cargas) para: " + idMonstro);
	}

	/** Ativa a seleção, no mapa, de um epicentro para uma explosão ambiental. */
	public void entrarModoSelecaoExplosaoAmbiental(Consumer<PontoMapa> aoSelecionar, Runnable aoCancelar) {
		sairModoSelecao();
		this.modoSelecaoExplosaoAmbiental = true;
		this.aoSelecionarExplosaoAmbiental = aoSelecionar;
		this.aoCancelarSelecaoExplosaoAmbiental = aoCancelar;
		setMoverMode(false);
		if (mapGrid != null && mapGrid.getScene() != null) {
			mapGrid.getScene().setCursor(javafx.scene.Cursor.CROSSHAIR);
		}
	}

	public void cancelarModoSelecaoExplosaoAmbiental() {
		boolean estavaSelecionando = modoSelecaoExplosaoAmbiental;
		Runnable aoCancelar = aoCancelarSelecaoExplosaoAmbiental;
		modoSelecaoExplosaoAmbiental = false;
		aoSelecionarExplosaoAmbiental = null;
		aoCancelarSelecaoExplosaoAmbiental = null;
		limparCanvas();
		if (mapGrid != null && mapGrid.getScene() != null) {
			mapGrid.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
		}
		if (estavaSelecionando && aoCancelar != null) {
			aoCancelar.run();
		}
	}

	/**
	 * Cancela o modo spawn local deste MapController. Chamado pelo CombatController
	 * quando as cargas se esgotam em qualquer instância, para manter embedded e
	 * externo sincronizados.
	 */
	public void cancelarModoSpawn() {
		this.modoSpawnInimigo = false;
		this.idMonstroEmSpawn = null;
		this.cargasSpawnRestantes = 0;
		if (mapGrid != null && mapGrid.getScene() != null) {
			mapGrid.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
		}
	}

	public br.com.dantesrpg.model.map.persistence.MapMetadata extrairMetadados() {
		processarRupturas();
		MapMetadata meta = new MapMetadata();
		if (emSalas()) partidaSalas.salvar(meta);

		// Escaneia o Grid (Paredes, Saídas, Objetos)
		for (int x = 0; x < gridLargura; x++) {
			for (int y = 0; y < gridAltura; y++) {
				if (emSalas() && estadoMapa.foraDasSalas(x,y)) continue;
				meta.adicionarTile(x,y,estadoMapa.getTile(x,y).getId());
				if (estadoMapa.getTerreno(x,y)==TipoTerreno.PAREDE) {
					int hpParede = getPersonagemNaCelula(x,y) instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel obj
							? (int) Math.ceil(obj.getVidaAtual())
							: Math.max(1, estadoMapa.getParedeHp(x, y));
					meta.getParedes().add(new br.com.dantesrpg.model.map.persistence.MapMetadata.Ponto(x, y, hpParede));
				} else if (estadoMapa.getTerreno(x,y)==TipoTerreno.SAIDA) {
					meta.getSaidas().add(new br.com.dantesrpg.model.map.persistence.MapMetadata.Ponto(x, y));
				} else if (estadoMapa.getTerreno(x,y)==TipoTerreno.OBJETO) {
					meta.getObjetos().add(new br.com.dantesrpg.model.map.persistence.MapMetadata.ObjetoData(x, y,
                            getPersonagemNaCelula(x,y) instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel objeto ? (int)Math.ceil(objeto.getVidaAtual()) : Math.max(1, estadoMapa.getParedeHp(x, y))));
				}
			}
		}

		for (Personagem p : getCombatentes()) {
			if (mainController.isPlayer(p) || p instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel
					|| !p.isAtivoNoCombate()) continue;
			String id = p.getBestiarioId();
			if (id == null || id.isBlank()) {
				id = p.getNome().replaceAll("\\s\\d+$", "");
				if (emSalas() && !mainController.getBestiarioDatabase().containsKey(id)) continue;
			}
			var registro = new MapMetadata.InimigoSpawn(p.getPosX(), p.getPosY(), id);
			if (emSalas()) partidaSalas.registrar(registro, p);
			meta.getInimigos().add(registro);
		}

		return meta;
	}

	public void iniciarSelecaoSquad(List<Personagem> clones, Habilidade habilidade, int rolagem) {
		squadHandler.iniciarSelecaoSquad(clones, habilidade, rolagem);
	}

	private void tratarCliqueSquad(Pane cell, int x, int y) {
		squadHandler.tratarCliqueSquad(x, y);
	}

	@FXML
	private void onPularSquadClick() {
		squadHandler.pularSquad();
	}

	public javafx.util.Pair<Integer, Integer> encontrarCelulaLivreMaisProxima(int centroX, int centroY) {
		int raioMaximo = 3;

		for (int r = 1; r <= raioMaximo; r++) {
			// Itera no quadrado ao redor do centro com raio 'r'
			for (int x = centroX - r; x <= centroX + r; x++) {
				for (int y = centroY - r; y <= centroY + r; y++) {

					// Verifica limites do grid
					if (!dentroDoGrid(x, y))
						continue;

					// Ignora o próprio centro (onde está o invocador)
					if (x == centroX && y == centroY)
						continue;

					// Verifica Parede
					if (paredesGrid[x][y])
						continue;

					// Verifica Personagem/Objeto existente
					if (getPersonagemNaCelula(x, y) != null)
						continue;

					// Se passou por tudo, está livre! Retorna imediatamente a primeira que achar.
					return new javafx.util.Pair<>(x, y);
				}
			}
		}

		System.err.println("MAPA: Não foi possível encontrar célula livre próxima a (" + centroX + "," + centroY + ")");
		return null;
	}

	@FXML
	private void onSalvarMapaClick() {
		if (mainController != null) {
			// Chama o método de salvamento que já existe no MainController
			mainController.onSalvarMapaJsonClick();
		}
	}

    private void restaurarSalas(MapMetadata meta) {
        var partida = new SalasCombateService(this, mainController, meta.salas, meta.encontros);
        for (var i : meta.getInimigos()) {
            if (meta.salas.salaEm(i.x,i.y) == null || !mainController.getBestiarioDatabase().containsKey(i.idMonstro))
                throw new IllegalArgumentException("Inimigo inválido na partida: " + i.idMonstro + " em " + i.x + "," + i.y);
        }
        var matriz = PaletaBioma.matriz(meta.salas);
        var registro = TileRegistry.getInstance();
        for (var t : meta.getTiles()) {
            var tile = registro.getById(t.id());
            if (tile == null) throw new IllegalArgumentException("Tile desconhecido no mapa: " + t.id());
            matriz[t.x()][t.y()] = tile;
        }
        mainController.getCombatentes().removeIf(p -> p instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel
                || (!mainController.isPlayer(p) && p.getBestiarioId() != null));
        mainController.getEstadoCombate().resetarIniciativa();
        iniciarGrade(matriz, partida);
        for (var parede : meta.getParedes()) if (parede.hp != null) restaurarHp(parede.x, parede.y, parede.hp);
        for (var objeto : meta.getObjetos()) restaurarHp(objeto.x, objeto.y, objeto.hp);
        for (var inimigo : meta.getInimigos()) partida.restaurar(inimigo);
        partida.posicionarEquipe(meta.equipe);
        getCombatentes().stream().filter(Personagem::isAtivoNoCombate)
                .min(java.util.Comparator.comparingInt(Personagem::getContadorTU))
                .ifPresent(mainController.getEstadoCombate()::setAtorAtual);
        sincronizarParedesDestrutiveis();
        desenharPeoes(getCombatentes());
    }

    private void restaurarHp(int x, int y, int hp) {
        if (hp <= 0) return;
        estadoMapa.definirParedeHp(x,y,hp);
        if (getPersonagemNaCelula(x,y) instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel obj)
            obj.setVidaAtual(hp);
    }

    public void aplicarMetadados(br.com.dantesrpg.model.map.persistence.MapMetadata meta) {
        if(meta==null)return;
        if (meta.salas != null) { restaurarSalas(meta); return; }
        TileRegistry registro=TileRegistry.getInstance();
        for(int x=0;x<gridLargura;x++)for(int y=0;y<gridAltura;y++) {
            TipoTerreno tipo=estadoMapa.getTerreno(x,y);
            if(tipo==TipoTerreno.PAREDE || tipo==TipoTerreno.SAIDA || tipo==TipoTerreno.OBJETO)
                estadoMapa.aplicarTile(x,y,registro.getById("floor"));
        }
        if(mainController!=null)mainController.getCombatentes().removeIf(p -> p instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel);
        for(var p:meta.getTiles()) {
            TileDefinition tile=registro.getById(p.id());
            if(tile==null)throw new IllegalArgumentException("Tile desconhecido nos metadados: "+p.id());
            estadoMapa.aplicarTile(p.x(),p.y(),tile);
        }
        for(var p:meta.getParedes()) {
            if (!estadoMapa.isParede(p.x, p.y)) {
                estadoMapa.aplicarTile(p.x,p.y,registro.getById("wall"));
            }
            if (p.hp != null && p.hp > 0) {
                estadoMapa.definirParedeHp(p.x, p.y, p.hp);
            }
        }
        for(var p:meta.getSaidas()) estadoMapa.aplicarTile(p.x,p.y,tileDoTipo(TipoTerreno.SAIDA));
        for(var p:meta.getObjetos()) if(dentroDoGrid(p.x,p.y)) {
            estadoMapa.aplicarTile(p.x,p.y,tileDoTipo(TipoTerreno.OBJETO));
            if (p.hp > 0) {
                estadoMapa.definirParedeHp(p.x, p.y, p.hp);
            }
            if(mainController!=null) {
                TileDefinition tileObj = estadoMapa.getTile(p.x, p.y);
                mainController.criarObjetoNoMapa(p.x, p.y, Math.max(1, p.hp),
                        tileObj != null ? tileObj.getName() : "Barricada / Parede Frágil",
                        tileObj != null ? tileObj.getId() : "object");
            }
        }
        sincronizarParedesDestrutiveis();
        if(mainController!=null)for(var p:meta.getInimigos())if(dentroDoGrid(p.x,p.y))mainController.spawnarMonstro(p.idMonstro,p.x,p.y);
        desenharPeoes(getCombatentes());
    }

    private TileDefinition tileDoTipo(TipoTerreno tipo) {
        return TileRegistry.getInstance().getAllTiles().stream()
                .filter(t -> tipo.name().equals(t.getTerrainType())).findFirst().orElse(TileRegistry.getInstance().getDefault());
    }

	private boolean dentroDoGrid(int x, int y) {
		if (gridLargura > 0 && gridAltura > 0) {
			return x >= 0 && x < gridLargura && y >= 0 && y < gridAltura;
		}
		return estadoMapa != null && estadoMapa.contem(x, y);
	}

	public br.com.dantesrpg.model.map.TerrainData.EfeitoInstance getEfeitoNoSolo(int x, int y) {
		if (gridEfeitos == null || !dentroDoGrid(x, y)
				|| x >= gridEfeitos.length || y >= gridEfeitos[x].length) {
			return null;
		}
		return gridEfeitos[x][y];
	}

	public List<EfeitoInstance> getTodosEfeitosNoSolo(int x, int y) {
		if (!dentroDoGrid(x, y)) {
			return List.of();
		}
		return estadoMapa.getTodosEfeitos(x, y);
	}

	public boolean estaEmAguaProfunda(Personagem personagem) {
		if (personagem == null) {
			return false;
		}
		return getTodosEfeitosNoSolo(personagem.getPosX(), personagem.getPosY()).stream()
				.anyMatch(e -> e != null && e.getTipo() == TipoEfeitoSolo.AGUA_PROFUNDA);
	}

	/** Garante que toda parede no EstadoMapa possua um ObjetoDestrutivel correspondente com o HP do JSON. */
	public void sincronizarParedesDestrutiveis() {
		if (mainController == null || mainController.getEstadoCombate() == null
				|| mainController.getCombatentes() == null) {
			return;
		}
		for (int x = 0; x < gridLargura; x++) {
			for (int y = 0; y < gridAltura; y++) {
				if (!estadoMapa.isParede(x, y) || (emSalas() && estadoMapa.foraDasSalas(x,y))) {
					continue;
				}
				Personagem existente = getPersonagemNaCelula(x, y);
				if (existente instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel obj && obj.isIntacto()) {
					obj.setParedeDeMapa(true);
					if (obj.getTileId() == null && estadoMapa.getTile(x, y) != null) {
						obj.setTileId(estadoMapa.getTile(x, y).getId());
					}
					obj.setBlocoDeGelo("bloco_gelo".equalsIgnoreCase(obj.getTileId())
							|| isCelulaEmFimbulwinterIrrestrito(x, y));
					continue;
				}
				TileDefinition tile = estadoMapa.getTile(x, y);
				int hp = estadoMapa.getParedeHp(x, y) > 0
						? estadoMapa.getParedeHp(x, y)
						: (tile != null ? Math.max(1, tile.getHp()) : 50);
				String nome = tile != null ? tile.getName() : "Parede";
				String tileId = tile != null ? tile.getId() : "wall";
				br.com.dantesrpg.model.elementos.ObjetoDestrutivel criado = mainController.criarObjetoNoMapa(x, y, hp, nome, tileId);
				if (criado != null) {
					criado.setBlocoDeGelo("bloco_gelo".equalsIgnoreCase(tileId)
							|| isCelulaEmFimbulwinterIrrestrito(x, y));
				}
			}
		}
	}

	// ========== ARREMESSO DE PAREDES E INIMIGOS ==========

	public boolean isModoArremesso() {
		return modoArremesso;
	}

	public boolean temAlvoAdjacenteParaArremesso(Personagem ator) {
		if (ator == null) return false;
		int minX = ator.getPosX() - 1;
		int minY = ator.getPosY() - 1;
		int maxX = ator.getPosX() + Math.max(1, ator.getTamanhoX());
		int maxY = ator.getPosY() + Math.max(1, ator.getTamanhoY());
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				if (!dentroDoGrid(x, y) || ator.ocupa(x, y)) continue;
				if (estadoMapa.isParede(x, y)) return true;
				Personagem p = getPersonagemNaCelula(x, y);
				if (p != null && p != ator && !(p instanceof br.com.dantesrpg.model.elementos.BarreiraDominio)
						&& p.getPesoEntidade() != br.com.dantesrpg.model.enums.PesoEntidade.IMOVEL) {
					return true;
				}
			}
		}
		return false;
	}

	public void entrarModoArremesso(Personagem ator) {
		if (ator == null) return;
		sairModoSelecao();
		cancelarModoArremesso();
		this.modoArremesso = true;
		this.atorArremesso = ator;
		this.selecionadoParaArremesso = null;
		this.arrastandoArremesso2D = false;

		marcarCelulasAdjacentesArremesso(ator);
		mostrarBannerArremesso("ARREMESSO: Alt + Botão Direito em parede ou inimigo adjacente para selecionar (Botão Direito s/ Alt ou ESC cancela)");
		if (mapViewport != null) {
			mapViewport.requestFocus();
		}
		if (mapGrid != null && mapGrid.getScene() != null) {
			mapGrid.getScene().setCursor(javafx.scene.Cursor.CROSSHAIR);
		}
	}

	public void cancelarModoArremesso() {
		this.modoArremesso = false;
		this.atorArremesso = null;
		this.selecionadoParaArremesso = null;
		this.arrastandoArremesso2D = false;
		limparMarcasArremesso();
		limparCanvas();
		ocultarBannerArremesso();
		if (mapGrid != null && mapGrid.getScene() != null) {
			mapGrid.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
		}
	}

	public void cancelarModoArremessoEReabrirHud() {
		Personagem ator = this.atorArremesso;
		cancelarModoArremesso();
		if (mainController != null && ator != null) {
			mainController.reabrirHudParaAtorPublico(ator);
		}
	}

	private void marcarCelulasAdjacentesArremesso(Personagem ator) {
		limparMarcasArremesso();
		if (ator == null) return;
		int minX = ator.getPosX() - 1;
		int minY = ator.getPosY() - 1;
		int maxX = ator.getPosX() + Math.max(1, ator.getTamanhoX());
		int maxY = ator.getPosY() + Math.max(1, ator.getTamanhoY());
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				if (!dentroDoGrid(x, y) || ator.ocupa(x, y)) continue;
				boolean temAlvo = estadoMapa.isParede(x, y);
				if (!temAlvo) {
					Personagem p = getPersonagemNaCelula(x, y);
					temAlvo = p != null && p != ator && !(p instanceof br.com.dantesrpg.model.elementos.BarreiraDominio)
							&& p.getPesoEntidade() != br.com.dantesrpg.model.enums.PesoEntidade.IMOVEL;
				}
				if (temAlvo) {
					adicionarMarcaCelula(x, y, "arremesso-adjacente");
				}
			}
		}
	}

	private void adicionarMarcaCelula(int x, int y, String marca) {
		if (!dentroDoGrid(x, y)) return;
		List<String> marcas = new ArrayList<>(estadoMapa.getMarcas(x, y));
		if (!marcas.contains(marca)) {
			marcas.add(marca);
			estadoMapa.definirMarcas(x, y, marcas);
		}
		marcasArremessoAtivas.add(new CoordenadaMapa(x, y));
	}

	private void limparMarcasArremesso() {
		for (CoordenadaMapa c : new ArrayList<>(marcasArremessoAtivas)) {
			if (!dentroDoGrid(c.x(), c.y())) continue;
			List<String> marcas = new ArrayList<>(estadoMapa.getMarcas(c.x(), c.y()));
			marcas.remove("arremesso-adjacente");
			marcas.remove("arremesso-selecionado");
			estadoMapa.definirMarcas(c.x(), c.y(), marcas);
		}
		marcasArremessoAtivas.clear();
	}

	private void mostrarBannerArremesso(String texto) {
		if (mapViewport == null) return;
		if (bannerArremesso == null) {
			bannerArremesso = new Label();
			bannerArremesso.getStyleClass().add("hud-arremesso-banner");
			bannerArremesso.setMouseTransparent(true);
			bannerArremesso.setWrapText(true);
		}
		bannerArremesso.setText(texto);
		if (!mapViewport.getChildren().contains(bannerArremesso)) {
			mapViewport.getChildren().add(bannerArremesso);
			StackPane.setAlignment(bannerArremesso, javafx.geometry.Pos.TOP_CENTER);
			StackPane.setMargin(bannerArremesso, new javafx.geometry.Insets(10, 16, 0, 16));
		}
		bannerArremesso.toFront();
		bannerArremesso.setVisible(true);
	}

	private void ocultarBannerArremesso() {
		if (bannerArremesso != null && mapViewport != null) {
			mapViewport.getChildren().remove(bannerArremesso);
		}
	}

	public boolean isAdjacenteParaArremesso(Personagem ator, int x, int y) {
		if (ator == null || !dentroDoGrid(x, y) || ator.ocupa(x, y)) return false;
		int dx = Math.max(0, Math.max(ator.getPosX() - x, x - (ator.getPosX() + Math.max(1, ator.getTamanhoX()) - 1)));
		int dy = Math.max(0, Math.max(ator.getPosY() - y, y - (ator.getPosY() + Math.max(1, ator.getTamanhoY()) - 1)));
		return Math.max(dx, dy) == 1;
	}

	public boolean isAdjacenteParaArremesso(Personagem ator, Personagem alvo) {
		if (ator == null || alvo == null || ator == alvo) return false;
		int tx = Math.max(1, alvo.getTamanhoX());
		int ty = Math.max(1, alvo.getTamanhoY());
		for (int x = alvo.getPosX(); x < alvo.getPosX() + tx; x++) {
			for (int y = alvo.getPosY(); y < alvo.getPosY() + ty; y++) {
				if (isAdjacenteParaArremesso(ator, x, y)) {
					return true;
				}
			}
		}
		return false;
	}

	public void selecionarAlvoParaArremesso(int x, int y) {
		if (!modoArremesso || atorArremesso == null || !dentroDoGrid(x, y)) return;

		Personagem candidato = getPersonagemNaCelula(x, y);
		if (candidato == null && estadoMapa.isParede(x, y)) {
			sincronizarParedesDestrutiveis();
			candidato = getPersonagemNaCelula(x, y);
		}

		if (candidato == null || candidato == atorArremesso
				|| candidato instanceof br.com.dantesrpg.model.elementos.BarreiraDominio) {
			mostrarBannerArremesso("Nenhuma parede ou inimigo arremessável em (" + x + "," + y + ").");
			return;
		}
		if (!isAdjacenteParaArremesso(atorArremesso, candidato)) {
			mostrarBannerArremesso("ARREMESSO: " + candidato.getNome() + " não está adjacente (8 quadrados ao redor).");
			return;
		}
		if (!(candidato instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel)
				&& candidato.getPesoEntidade() == br.com.dantesrpg.model.enums.PesoEntidade.IMOVEL) {
			mostrarBannerArremesso(candidato.getNome() + " é IMÓVEL e não pode ser arremessado.");
			return;
		}

		this.selecionadoParaArremesso = candidato;
		marcarCelulasAdjacentesArremesso(atorArremesso);
		int cw = Math.max(1, candidato.getTamanhoX());
		int ch = Math.max(1, candidato.getTamanhoY());
		for (int cx = candidato.getPosX(); cx < candidato.getPosX() + cw; cx++) {
			for (int cy = candidato.getPosY(); cy < candidato.getPosY() + ch; cy++) {
				adicionarMarcaCelula(cx, cy, "arremesso-selecionado");
			}
		}

		String tipoDesc;
		if (candidato instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel) {
			boolean ehBlocoGelo = isObjetoBlocoDeGelo(candidato, candidato.getPosX(), candidato.getPosY());
			tipoDesc = (ehBlocoGelo ? "Bloco de Gelo" : "Parede")
					+ " (Dano base: " + (int) Math.ceil(candidato.getVidaAtual())
					+ (ehBlocoGelo ? " + Congelamento" : "") + ")";
		} else {
			tipoDesc = "Ser Vivo (Dano base: " + String.format("%.1f", candidato.getVidaAtual() / 25.0) + ")";
		}
		mostrarBannerArremesso("SELECIONADO: " + candidato.getNome() + " [" + tipoDesc + "] — Alt + Arrastar (8 direções) ou Alt + Clique no alvo");
	}

	private int[] quantizarDirecao8(double dx, double dy) {
		if (Math.abs(dx) < 1e-6 && Math.abs(dy) < 1e-6) return new int[] { 0, 0 };
		double angulo = Math.atan2(dy, dx);
		int setor = (int) Math.round(angulo / (Math.PI / 4.0));
		int dirX = (int) Math.round(Math.cos(setor * Math.PI / 4.0));
		int dirY = (int) Math.round(Math.sin(setor * Math.PI / 4.0));
		return new int[] { dirX, dirY };
	}

	private int calcularDistanciaMaximaArremesso(Personagem ator, Personagem objeto) {
		if (ator == null || objeto == null) return 0;
		int forca = ator.getAtributosFinais().getOrDefault(br.com.dantesrpg.model.enums.Atributo.FORCA, 1);
		if (objeto instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel) {
			return Math.max(4, 3 + (forca / 2));
		}
		if (objeto.getPesoEntidade() == br.com.dantesrpg.model.enums.PesoEntidade.IMOVEL) {
			return 0;
		}
		return Math.max(1, (int) Math.round(Math.max(6, forca + 6) / objeto.getPesoEntidade().getFatorResistencia()));
	}

	public record TrajetoriaArremesso(
			List<CoordenadaMapa> caminhoLivre,
			int destinoX,
			int destinoY,
			boolean colidiu,
			CoordenadaMapa celulaColisao,
			Personagem alvoImpactado
	) {}

	public TrajetoriaArremesso calcularTrajetoriaArremessoPorDirecao(Personagem objeto, int dirX, int dirY, int distanciaMax) {
		List<CoordenadaMapa> passos = new ArrayList<>();
		if (objeto == null || (dirX == 0 && dirY == 0) || distanciaMax <= 0) {
			return new TrajetoriaArremesso(passos, objeto != null ? objeto.getPosX() : 0, objeto != null ? objeto.getPosY() : 0, false, null, null);
		}
		for (int i = 1; i <= distanciaMax; i++) {
			passos.add(new CoordenadaMapa(objeto.getPosX() + dirX * i, objeto.getPosY() + dirY * i));
		}
		return rastrearTrajetoriaArremesso(objeto, passos);
	}

	public TrajetoriaArremesso calcularTrajetoriaArremessoParaAlvo(Personagem objeto, int alvoX, int alvoY, int distanciaMax) {
		if (objeto == null || distanciaMax <= 0) {
			return new TrajetoriaArremesso(List.of(), objeto != null ? objeto.getPosX() : 0, objeto != null ? objeto.getPosY() : 0, false, null, null);
		}
		int ox = objeto.getPosX();
		int oy = objeto.getPosY();
		int dx = alvoX - ox;
		int dy = alvoY - oy;
		if (dx == 0 && dy == 0) {
			return new TrajetoriaArremesso(List.of(), ox, oy, false, null, null);
		}
		// Se alinhado em uma das 8 direções cardinais/diagonais, usa o raio exato de 8 direções
		if (dx == 0 || dy == 0 || Math.abs(dx) == Math.abs(dy)) {
			return calcularTrajetoriaArremessoPorDirecao(objeto, Integer.signum(dx), Integer.signum(dy), distanciaMax);
		}
		// Caso contrário, projeta linha de Bresenham passando por (alvoX, alvoY) até distanciaMax passos
		List<CoordenadaMapa> passos = new ArrayList<>();
		int stepDx = Math.abs(dx);
		int stepDy = -Math.abs(dy);
		int sx = ox < alvoX ? 1 : -1;
		int sy = oy < alvoY ? 1 : -1;
		int err = stepDx + stepDy;
		int cx = ox;
		int cy = oy;
		while (passos.size() < distanciaMax) {
			int e2 = 2 * err;
			if (e2 >= stepDy) {
				err += stepDy;
				cx += sx;
			}
			if (e2 <= stepDx) {
				err += stepDx;
				cy += sy;
			}
			passos.add(new CoordenadaMapa(cx, cy));
		}
		return rastrearTrajetoriaArremesso(objeto, passos);
	}

	private TrajetoriaArremesso rastrearTrajetoriaArremesso(Personagem objeto, List<CoordenadaMapa> passos) {
		List<CoordenadaMapa> caminhoLivre = new ArrayList<>();
		int curX = objeto.getPosX();
		int curY = objeto.getPosY();
		boolean colidiu = false;
		CoordenadaMapa celulaColisao = null;
		Personagem alvoImpactado = null;

		for (CoordenadaMapa passo : passos) {
			int nx = passo.x();
			int ny = passo.y();

			if (!dentroDoGrid(nx, ny)) {
				colidiu = true;
				break;
			}

			if (br.com.dantesrpg.model.combat.DomainManager.bloqueiaInteracaoEntreCoordenadas(
					curX, curY, nx, ny, dominiosAtivos.values())) {
				colidiu = true;
				celulaColisao = new CoordenadaMapa(nx, ny);
				alvoImpactado = getAlvoDeAtaqueNaCelula(nx, ny, atorArremesso != null ? atorArremesso : objeto);
				break;
			}

			if (estadoMapa.isParede(nx, ny)) {
				colidiu = true;
				celulaColisao = new CoordenadaMapa(nx, ny);
				alvoImpactado = getPersonagemNaCelula(nx, ny);
				break;
			}

			Personagem ocupante = getPersonagemNaCelula(nx, ny);
			if (ocupante != null && ocupante != objeto
					&& !(ocupante instanceof br.com.dantesrpg.model.elementos.BarreiraDominio)) {
				colidiu = true;
				celulaColisao = new CoordenadaMapa(nx, ny);
				alvoImpactado = ocupante;
				break;
			}

			curX = nx;
			curY = ny;
			caminhoLivre.add(new CoordenadaMapa(curX, curY));
		}

		return new TrajetoriaArremesso(caminhoLivre, curX, curY, colidiu, celulaColisao, alvoImpactado);
	}

	private void atualizarPreviewArremessoDirecao(int dirX, int dirY) {
		if (!modoArremesso || selecionadoParaArremesso == null || atorArremesso == null) return;
		int dist = calcularDistanciaMaximaArremesso(atorArremesso, selecionadoParaArremesso);
		TrajetoriaArremesso traj = calcularTrajetoriaArremessoPorDirecao(selecionadoParaArremesso, dirX, dirY, dist);
		desenharPreviewTrajetoriaArremesso(traj);
	}

	private void desenharPreviewTrajetoriaArremesso(TrajetoriaArremesso traj) {
		List<int[]> coords = new ArrayList<>();
		for (CoordenadaMapa c : traj.caminhoLivre()) {
			coords.add(new int[] { c.x(), c.y() });
		}
		if (traj.celulaColisao() != null) {
			coords.add(new int[] { traj.celulaColisao().x(), traj.celulaColisao().y() });
		}
		if (!coords.isEmpty()) {
			desenharPreviewEmpuxo(coords, traj.colidiu());
		} else {
			limparCanvas();
		}
	}

	private void executarArremessoPorDirecao(int dirX, int dirY) {
		if (!modoArremesso || atorArremesso == null) return;
		if (selecionadoParaArremesso == null) {
			mostrarBannerArremesso("Selecione primeiro o que arremessar com Alt + Botão Direito em um quadrado adjacente!");
			return;
		}
		int dist = calcularDistanciaMaximaArremesso(atorArremesso, selecionadoParaArremesso);
		TrajetoriaArremesso traj = calcularTrajetoriaArremessoPorDirecao(selecionadoParaArremesso, dirX, dirY, dist);
		confirmarEExecutarArremesso(traj);
	}

	private void executarArremessoPorAlvo(int alvoX, int alvoY) {
		if (!modoArremesso || atorArremesso == null) return;
		if (selecionadoParaArremesso == null) {
			mostrarBannerArremesso("Selecione primeiro o que arremessar com Alt + Botão Direito em um quadrado adjacente!");
			return;
		}
		if (alvoX == selecionadoParaArremesso.getPosX() && alvoY == selecionadoParaArremesso.getPosY()) {
			return;
		}
		int dist = calcularDistanciaMaximaArremesso(atorArremesso, selecionadoParaArremesso);
		TrajetoriaArremesso traj = calcularTrajetoriaArremessoParaAlvo(selecionadoParaArremesso, alvoX, alvoY, dist);
		confirmarEExecutarArremesso(traj);
	}

	private void confirmarEExecutarArremesso(TrajetoriaArremesso traj) {
		if (traj == null || atorArremesso == null || selecionadoParaArremesso == null) return;
		if (traj.caminhoLivre().isEmpty() && !traj.colidiu()) {
			mostrarBannerArremesso("Sem caminho livre nessa direção!");
			return;
		}

		Personagem ator = this.atorArremesso;
		Personagem objeto = this.selecionadoParaArremesso;

		int forca = ator.getAtributosFinais().getOrDefault(br.com.dantesrpg.model.enums.Atributo.FORCA, 1);
		int tipoDado = br.com.dantesrpg.model.util.DiceRoller.getTipoDado(forca);
		int rolagemBruta = tipoDado;
		if (mainController != null) {
			Integer rolagemPrompt = mainController.solicitarRolagemForcaArremesso(ator, objeto, tipoDado);
			if (rolagemPrompt == null) {
				return; // usuário cancelou rolagem, mantém modo arremesso ativo
			}
			rolagemBruta = rolagemPrompt;
		}

		executarArremesso(ator, objeto, traj, rolagemBruta, true);
		cancelarModoArremesso();
		if (mainController != null) {
			mainController.concluirArremessoNoTurno(ator);
		}
	}

	/**
	 * Executa fisicamente o arremesso de uma parede ou ser vivo, reposicionando-o e aplicando a fórmula de dano
	 * (HP da parede como dano da arma; reduzido em 25x para seres vivos).
	 */
	public Map<Personagem, List<br.com.dantesrpg.model.combat.damage.DamageEvent>> executarArremesso(
			Personagem ator, Personagem objeto, TrajetoriaArremesso traj,
			int rolagemForcaBruta, boolean abrirJanelaUi) {
		Map<Personagem, List<br.com.dantesrpg.model.combat.damage.DamageEvent>> matrizDanos = new java.util.LinkedHashMap<>();
		if (ator == null || objeto == null || traj == null) {
			return matrizDanos;
		}

		int forca = ator.getAtributosFinais().getOrDefault(br.com.dantesrpg.model.enums.Atributo.FORCA, 1);
		int sorte = ator.getAtributosFinais().getOrDefault(br.com.dantesrpg.model.enums.Atributo.SORTE, 1);
		int tipoDado = br.com.dantesrpg.model.util.DiceRoller.getTipoDado(forca);
		int rolagemFinal = br.com.dantesrpg.model.util.DiceRoller.aplicarBonusRankESorte(
				Math.max(0, rolagemForcaBruta), forca, sorte);

		br.com.dantesrpg.model.CombatManager cm = mainController != null ? mainController.getCombatManager() : null;
		br.com.dantesrpg.model.EstadoCombate estado = mainController != null ? mainController.getEstadoCombate() : null;

		int origX = objeto.getPosX();
		int origY = objeto.getPosY();
		boolean ehParedeOuObjeto = objeto instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
		boolean ehBlocoDeGelo = ehParedeOuObjeto && isObjetoBlocoDeGelo(objeto, origX, origY);

		if (ehParedeOuObjeto) {
			br.com.dantesrpg.model.elementos.ObjetoDestrutivel paredeObj =
					(br.com.dantesrpg.model.elementos.ObjetoDestrutivel) objeto;
			paredeObj.setBlocoDeGelo(ehBlocoDeGelo);
			TileDefinition tileOriginal = dentroDoGrid(origX, origY) ? estadoMapa.getTile(origX, origY) : null;
			if ((tileOriginal == null || !tileOriginal.isParedeTile()) && paredeObj.getTileId() != null) {
				tileOriginal = TileRegistry.getInstance().getById(paredeObj.getTileId());
			}
			if (tileOriginal == null || !tileOriginal.isParedeTile()) {
				tileOriginal = TileRegistry.getInstance().getById(ehBlocoDeGelo ? "bloco_gelo" : "wall");
			}
			if (tileOriginal == null || !tileOriginal.isParedeTile()) {
				tileOriginal = TileRegistry.getInstance().getById("wall");
			}

			// Libera o tile original (mantendo a instância paredeObj viva para o cálculo de dano)
			if (dentroDoGrid(origX, origY) && estadoMapa.isParede(origX, origY)) {
				TileDefinition floor = TileRegistry.getInstance().getById("floor");
				if (emSalas() && (traj.colidiu() || traj.destinoX() != origX || traj.destinoY() != origY))
					partidaSalas.romper(origX, origY);
				if (floor != null) estadoMapa.aplicarTile(origX, origY, floor);
				sincronizarNeveECelulaFimbulwinterAposArremesso(origX, origY);
			}

			if (traj.colidiu() && traj.alvoImpactado() != null) {
				Personagem vitima = traj.alvoImpactado();
				double dano = calcularDanoArremessoCompat(cm, ator, paredeObj, rolagemFinal, rolagemForcaBruta, tipoDado, vitima, estado);
				java.util.function.Consumer<Double> onHit = null;
				if (ehBlocoDeGelo) {
					onHit = danoAplicado -> {
						if (vitima.isVivo() && !(vitima instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel)) {
							br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.aplicarCongelamento(vitima, cm, 1);
						}
					};
				}
				matrizDanos.put(vitima, new ArrayList<>(List.of(
						new br.com.dantesrpg.model.combat.damage.DamageEvent(
								dano,
								ehBlocoDeGelo ? "Impacto de Bloco de Gelo" : "Impacto de Parede",
								false,
								onHit))));

				// A parede arremessada estilhaça no impacto sólido
				paredeObj.setVidaAtual(0);
				if (estado != null && estado.getCombatentes() != null) {
					estado.getCombatentes().remove(paredeObj);
				}
				System.out.printf(">>> ARREMESSO: %s arremessou %s contra %s (Dano %.1f)%s!%n",
						ator.getNome(), ehBlocoDeGelo ? "Bloco de Gelo" : paredeObj.getNome(), vitima.getNome(),
						dano, ehBlocoDeGelo ? " + Congelamento" : "");
			} else {
				// Aterrissa intacta na célula final (seja em espaço livre ou antes da borda)
				int destX = traj.destinoX();
				int destY = traj.destinoY();
				paredeObj.setPosX(destX);
				paredeObj.setPosY(destY);
				if (dentroDoGrid(destX, destY) && tileOriginal != null && paredeObj.isParedeDeMapa()) {
					TileDefinition tileDestino = tileOriginal;
					if (ehBlocoDeGelo && !isCelulaEmFimbulwinterIrrestrito(destX, destY)) {
						TileDefinition geloTile = TileRegistry.getInstance().getById("bloco_gelo");
						if (geloTile != null) {
							tileDestino = geloTile;
							paredeObj.setTileId("bloco_gelo");
						}
					}
					estadoMapa.aplicarTile(destX, destY, tileDestino);
					estadoMapa.definirParedeHp(destX, destY, (int) Math.ceil(paredeObj.getVidaAtual()));
					sincronizarVisualFimbulwinterCelula2D(obterCelula(destX, destY), destX, destY);
				}
				System.out.printf(">>> ARREMESSO: %s arremessou %s de (%d,%d) para (%d,%d).%n",
						ator.getNome(), ehBlocoDeGelo ? "Bloco de Gelo" : paredeObj.getNome(), origX, origY, destX, destY);
			}
		} else {
			// Arremessando um ser vivo (inimigo/entidade)
			int destX = traj.destinoX();
			int destY = traj.destinoY();
			if (destX != origX || destY != origY) {
				objeto.setPosX(destX);
				objeto.setPosY(destY);
				notificarMovimentoConcluidoNoMapa(objeto, origX, origY, destX, destY);
				if (mainController != null) {
					mainController.verificarInteracaoTerreno(objeto);
				}
			}

			if (traj.colidiu()) {
				double danoNoArremessado = calcularDanoArremessoCompat(cm, ator, objeto, rolagemFinal, rolagemForcaBruta, tipoDado, objeto, estado);
				matrizDanos.put(objeto, new ArrayList<>(List.of(
						new br.com.dantesrpg.model.combat.damage.DamageEvent(danoNoArremessado, "Colisão (Arremesso)", false, null))));

				Personagem vitima = traj.alvoImpactado();
				if (vitima != null && vitima != objeto) {
					double danoNaVitima = calcularDanoArremessoCompat(cm, ator, objeto, rolagemFinal, rolagemForcaBruta, tipoDado, vitima, estado);
					matrizDanos.put(vitima, new ArrayList<>(List.of(
							new br.com.dantesrpg.model.combat.damage.DamageEvent(danoNaVitima, "Impacto de Corpo", false, null))));
				}
				System.out.printf(">>> ARREMESSO: %s arremessou %s para (%d,%d) com colisão!%n",
						ator.getNome(), objeto.getNome(), destX, destY);
			} else {
				System.out.printf(">>> ARREMESSO: %s arremessou %s para (%d,%d).%n",
						ator.getNome(), objeto.getNome(), destX, destY);
			}
		}

		if (abrirJanelaUi && mainController != null) {
			mainController.forEachMap(m -> m.desenharPeoes(mainController.getCombatentes()));
			if (!matrizDanos.isEmpty()) {
				mainController.abrirJanelaResolucao(ator, new ArrayList<>(matrizDanos.keySet()), null, matrizDanos);
			}
		} else {
			if (mainController != null) {
				mainController.forEachMap(m -> m.desenharPeoes(mainController.getCombatentes()));
			}
			for (Map.Entry<Personagem, List<br.com.dantesrpg.model.combat.damage.DamageEvent>> entry : matrizDanos.entrySet()) {
				for (br.com.dantesrpg.model.combat.damage.DamageEvent ev : entry.getValue()) {
					if (cm != null && estado != null) {
						cm.aplicarDanoAoAlvoResolvido(ator, entry.getKey(), ev.getValorDano(), false,
								br.com.dantesrpg.model.enums.TipoAcao.OUTRO, estado, 0);
					}
					ev.aplicarEfeitos(ev.getValorDano());
				}
			}
		}
		return matrizDanos;
	}

	private boolean isCelulaEmFimbulwinterIrrestrito(int x, int y) {
		for (Dominio dom : dominiosAtivos.values()) {
			if (isFimbulwinterIrrestrito(dom) && dom.contemCoordenada(x, y)) {
				return true;
			}
		}
		if (mainController != null) {
			for (Dominio dom : mainController.getDominiosAtivos().values()) {
				if (isFimbulwinterIrrestrito(dom) && dom.contemCoordenada(x, y)) {
					return true;
				}
			}
		}
		return false;
	}

	private Dominio encontrarFimbulwinterIrrestritoNaCelula(int x, int y) {
		for (Dominio dom : dominiosAtivos.values()) {
			if (isFimbulwinterIrrestrito(dom) && dom.contemCoordenada(x, y)) {
				return dom;
			}
		}
		if (mainController != null) {
			for (Dominio dom : mainController.getDominiosAtivos().values()) {
				if (isFimbulwinterIrrestrito(dom) && dom.contemCoordenada(x, y)) {
					return dom;
				}
			}
		}
		return null;
	}

	private boolean isObjetoBlocoDeGelo(Personagem objeto, int origX, int origY) {
		if (!(objeto instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel obj)) {
			return false;
		}
		if (obj.isBlocoDeGelo() || "bloco_gelo".equalsIgnoreCase(obj.getTileId())) {
			return true;
		}
		String nome = obj.getNome() != null ? obj.getNome().toLowerCase() : "";
		if (nome.contains("bloco de gelo")) {
			return true;
		}
		return isCelulaEmFimbulwinterIrrestrito(origX, origY);
	}

	private void sincronizarNeveECelulaFimbulwinterAposArremesso(int x, int y) {
		if (mainController != null && mainController.getCombatManager() != null) {
			mainController.getCombatManager().getDomainManager().sincronizarNeveFimbulwinterNoMapa();
		} else {
			Dominio dom = encontrarFimbulwinterIrrestritoNaCelula(x, y);
			if (dom != null && estadoMapa != null && estadoMapa.contem(x, y) && !estadoMapa.isParede(x, y)) {
				boolean jaTemNeve = estadoMapa.getSobreposicoes(x, y).stream()
						.anyMatch(e -> e != null && e.getTipo() == TipoEfeitoSolo.NEVE);
				if (!jaTemNeve) {
					EfeitoInstance neve = new EfeitoInstance(TipoEfeitoSolo.NEVE, 0, 0, dom.getDono());
					neve.setPermanente(true);
					estadoMapa.adicionarSobreposicao(x, y, neve);
				}
			}
		}
		sincronizarVisualFimbulwinterCelula2D(obterCelula(x, y), x, y);
	}

	private double calcularDanoArremessoCompat(br.com.dantesrpg.model.CombatManager cm, Personagem ator,
			Personagem objetoArremessado, int rolagemFinal, int rolagemBruta, int tipoDado,
			Personagem alvoImpacto, br.com.dantesrpg.model.EstadoCombate estado) {
		if (cm != null) {
			return cm.getDamageCalculator().calcularDanoArremessoLiquido(
					ator, objetoArremessado, rolagemFinal, rolagemBruta, tipoDado, alvoImpacto, estado);
		}
		boolean ehObj = objetoArremessado instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
		double base = ehObj ? objetoArremessado.getVidaAtual() : (objetoArremessado.getVidaAtual() / 25.0);
		double dano = base * (1.0 + 0.075 * Math.max(0, rolagemFinal)) * (1.0 + ator.getSortePercentual())
				* Math.max(0.0, 1.0 + ator.getBonusDanoPercentual());
		if (tipoDado > 0 && rolagemBruta >= tipoDado) dano *= 1.25;
		return Math.max(0.0, dano);
	}

	public TipoTerreno getTerreno(int x, int y) {
		if (!dentroDoGrid(x, y) || gridTerreno == null)
			return TipoTerreno.PADRAO;
		return gridTerreno[x][y];
	}

	public boolean isCelulaDisponivelParaSpawn(int x, int y) {
		return dentroDoGrid(x, y) && !paredesGrid[x][y] && getPersonagemNaCelula(x, y) == null;
	}

	public record PontoMapa(int x, int y) {
	}

	private void limparHitboxesExtras() {
		if (tokenRenderer != null)
			tokenRenderer.limparHitboxesExtras();
	}

}
