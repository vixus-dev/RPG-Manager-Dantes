package br.com.dantesrpg.controller;

import br.com.dantesrpg.model.Personagem;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Polygon;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.util.ContratoDeVida;
import br.com.dantesrpg.model.util.ContratoDeVidaUtils;
import br.com.dantesrpg.model.util.EffectTooltipBuilder;
import br.com.dantesrpg.model.resources.images.CharacterImageResolver;
import br.com.dantesrpg.model.resources.images.ImageCache;
import br.com.dantesrpg.model.resources.images.EffectIconResolver;
import br.com.dantesrpg.model.util.IdoloUtils;
import br.com.dantesrpg.model.util.CorrupcaoUtils;
import br.com.dantesrpg.controller.hud.CorrupcaoBarRenderer;
import br.com.dantesrpg.controller.hud.AlterCardRenderer;
import br.com.dantesrpg.controller.hud.AscensaoCardRenderer;
import br.com.dantesrpg.controller.hud.BehemothCardRenderer;
import br.com.dantesrpg.model.fantasmasnobres.ProfetaDeBehemoth;
import br.com.dantesrpg.model.racas.Lobisomem;
import br.com.dantesrpg.model.racas.HalfAngel;
import javafx.scene.image.Image;
import javafx.scene.layout.VBox;
import javafx.scene.layout.StackPane;
import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.util.Duration;

public class PlayerCardController {

	@FXML
	private Polygon diamondShape;
	@FXML
	private ImageView imgPersonagem;
	@FXML
	private Rectangle filtroRadianteRetrato;
	@FXML
	private Label labelNome;
	@FXML
	private Polygon hpTrack;
	@FXML
	private Polygon hpBarPolygon;
	@FXML
	private Polygon mpTrack;
	@FXML
	private Polygon mpBarPolygon;
	@FXML
	private Label labelMPText;
	@FXML
	private Polygon passiveTrack;
	@FXML
	private Polygon passiveBarPolygon;
	@FXML
	private HBox cardEffectsContainer;
	@FXML
	private VBox expandedEffectsContainer;

	@FXML
	private Label labelHPShieldText;
	@FXML
	private Polygon shieldTrack;
	@FXML
	private Polygon shieldBarPolygon;
	@FXML
	private Polygon bloodShieldBarPolygon;
	@FXML
	private Polygon divineShieldBarPolygon;
	private Polygon infernalShieldBarPolygon;
	@FXML
	private Polygon contractBarPolygon;
	@FXML
	private Polygon curseBarPolygon;
	@FXML private Polygon corruptionManaPolygon;
	private CorrupcaoBarRenderer corrupcaoRenderer;
	private final Tooltip tooltipManaCorrupcao = new Tooltip();
	@FXML
	private Label labelContractCount;
	@FXML
	private Pane hpBarContainer;
	@FXML private Group hpParticles;
	@FXML private Group mpParticles;
	@FXML private Pane resourceBars;
	@FXML private SVGPath resourceClip;
	@FXML private Group standardResourceFrame;
	@FXML private Group courtResourceFrame;
	@FXML private Group standardPortraitFrame;
	@FXML private Group courtPortraitBackdrop;
	@FXML private Group courtPortraitFrame;
	@FXML private Group alterAura;
	@FXML private Group alterResourceFrame;
	@FXML private Group alterPortraitFrame;
	private AlterCardRenderer alterRenderer;
	@FXML private Group ascensaoResourceFrame;
	@FXML private Group ascensaoPortraitFrame;
	@FXML private Group ascensaoWings;
	private AscensaoCardRenderer ascensaoRenderer;
	@FXML private Group behemothResourceFrame;
	@FXML private Group behemothPortraitFrame;
	@FXML private Group behemothFragments;
	private BehemothCardRenderer behemothRenderer;
	private boolean behemoth;
	private boolean ascendido;
	private boolean alter;
	private boolean corteInfernal;
	private String tipoMolduraAtual;
	private final Polygon hpParticleClip = new Polygon();
	private final Polygon mpParticleClip = new Polygon();
	private final DoubleProperty particlePhase = new SimpleDoubleProperty();
	private Timeline resourceAnimation;
	private boolean animacaoRecursosAtiva;

	private Personagem personagem;
	private String assinaturaEfeitosExibidos;

	/**
	 * Libera recursos visuais que continuam registrados no motor de animação do JavaFX.
	 * Deve ser chamado antes de o card ser removido da cena.
	 */
	public void descartar() {
		animacaoRecursosAtiva = false;
		atualizarAnimacaoRecursos();
	}

	@FXML
	private void initialize() {
		corrupcaoRenderer = new CorrupcaoBarRenderer(particlePhase);
		resourceBars.getChildren().add(resourceBars.getChildren().indexOf(hpParticles) + 1, corrupcaoRenderer);
		Tooltip.install(corruptionManaPolygon, tooltipManaCorrupcao);
		hpParticles.setClip(hpParticleClip);
		mpParticles.setClip(mpParticleClip);
		Rectangle brilhoMana = new Rectangle(95, 47, 171, 18);
		brilhoMana.setFill(Color.web("#bdeaff"));
		brilhoMana.opacityProperty().bind(Bindings.createDoubleBinding(
				() -> 0.07 + 0.08 * (1 + Math.sin(particlePhase.get() * Math.PI * 2)) / 2,
				particlePhase));
		mpParticles.getChildren().add(brilhoMana);
		criarParticulas(hpParticles, 25, Color.web("#d4ffb8"));
		criarParticulas(mpParticles, 47, Color.web("#d8f4ff"));
		resourceAnimation = new Timeline(
				new KeyFrame(Duration.ZERO, new KeyValue(particlePhase, 0)),
				new KeyFrame(Duration.seconds(4), new KeyValue(particlePhase, 1, Interpolator.LINEAR)));
		resourceAnimation.setCycleCount(Animation.INDEFINITE);
		resourceBars.sceneProperty().addListener((obs, anterior, atual) -> atualizarAnimacaoRecursos());
		atualizarAnimacaoRecursos();
	}

	private void criarParticulas(Group grupo, double topo, Color cor) {
		for (int i = 0; i < 9; i++) {
			final double fase = i * 0.173;
			Circle particula = new Circle(103 + i * 19, topo + 9, i % 3 == 0 ? 1.3 : 0.8, cor);
			particula.setOpacity(i % 2 == 0 ? 0.55 : 0.35);
			particula.centerYProperty().bind(Bindings.createDoubleBinding(
					() -> topo + 18 - ((particlePhase.get() + fase) % 1) * 18, particlePhase));
			grupo.getChildren().add(particula);
		}
	}

	public void setAnimacaoRecursosAtiva(boolean ativa) {
		animacaoRecursosAtiva = ativa;
		atualizarAnimacaoRecursos();
	}

	private void atualizarAnimacaoRecursos() {
		if (resourceAnimation == null) return;
		boolean exibir = animacaoRecursosAtiva && resourceBars.getScene() != null;
		hpParticles.setVisible(exibir);
		mpParticles.setVisible(exibir);
		if (exibir) {
			if (resourceAnimation.getStatus() != Animation.Status.RUNNING) resourceAnimation.play();
		} else {
			resourceAnimation.stop();
		}
	}

	public void setPersonagem(Personagem personagem, String cardType) {
		this.personagem = personagem;
		if (personagem == null) {
			return;
		}

		labelNome.setText(personagem.getNome());
		configurarMoldura(cardType);
		configurarImagem(personagem, cardType);

		if (personagem.isProtagonista()) {
			labelHPShieldText.setText("? / ?");
			labelMPText.setText("? / ?");
		} else if (personagem.isPoderoso()) {
			labelHPShieldText.setText("? / ?");
			labelMPText.setText(formatarNumero(personagem.getManaAtual()) + "/" + formatarNumero(personagem.getManaMaxima()));
		} else {
			String hpAtualTexto = formatarNumero(personagem.getVidaAtual());
			String hpMaxTexto = formatarNumero(personagem.getVidaMaxima());

			double dividaContrato = ContratoDeVidaUtils.getReducaoHpMaximoTotal(personagem);
			double pctMaldicao = br.com.dantesrpg.model.util.MaldicaoUtils.getReducaoPercentualTotal(personagem);

			if (dividaContrato > 0 || pctMaldicao > 0) {
				StringBuilder text = new StringBuilder();
				if (personagem.getEscudoAtual() > 0) {
					text.append(formatarNumero(personagem.getEscudoAtual())).append(" / ");
				}
				text.append(hpAtualTexto).append("/").append(hpMaxTexto).append(" (");
				if (dividaContrato > 0) {
					text.append("-").append((int) dividaContrato);
				}
				if (pctMaldicao > 0) {
					if (dividaContrato > 0) {
						text.append(" ");
					}
					text.append("-").append((int) Math.round(pctMaldicao * 100)).append("%");
				}
				text.append(")");
				labelHPShieldText.setText(text.toString());
				labelHPShieldText.setStyle("-fx-text-fill: #ffaaaa; -fx-font-size: 10px; -fx-font-weight: bold;");
			} else if (personagem.getEscudoAtual() > 0) {
				String escudoTexto = formatarNumero(personagem.getEscudoAtual());
				labelHPShieldText.setText(escudoTexto + " / " + hpAtualTexto);
				labelHPShieldText.setStyle(""); // Reset estilo
			} else {
				labelHPShieldText.setText(hpAtualTexto + "/" + hpMaxTexto);
				labelHPShieldText.setStyle("");
			}

			labelMPText.setText(formatarNumero(personagem.getManaAtual()) + "/" + formatarNumero(personagem.getManaMaxima()));
		}

		updateHpBarShape(); // Lógica principal do Contrato está aqui dentro
		updateMpBarShape();
		int corrupcao = CorrupcaoUtils.getAcumulos(personagem);
		corrupcaoRenderer.atualizar(corrupcao, inicioBarra(), fimBarraVida() - inicioBarra(), hpBarPolygon);
		if (!personagem.isProtagonista() && CorrupcaoUtils.getReducaoMana(personagem) > 0) {
			labelMPText.setText(formatarNumero(personagem.getManaAtual()) + "/"
					+ formatarNumero(personagem.getManaMaxima()) + " (-" + CorrupcaoUtils.getReducaoMana(personagem) + ")");
		}
		if (personagem.getVidaAtual() > 0) hpParticleClip.getPoints().setAll(hpBarPolygon.getPoints());
		else hpParticleClip.getPoints().clear();
		mpParticleClip.getPoints().setAll(mpBarPolygon.getPoints());
		updatePassiveBarShape();
		updateShieldBarShape();
		updateEffects();

		// Estilo do Diamante
		if (diamondShape != null) {
			diamondShape.getStyleClass().removeAll("diamond-shape-player", "diamond-shape-enemy");
			if ("player".equals(cardType))
				diamondShape.getStyleClass().add("diamond-shape-player");
			else
				diamondShape.getStyleClass().add("diamond-shape-enemy");
		}

		// Garante que o retrato, a moldura e os labels fiquem sempre no topo do Z-index (à frente de quaisquer barras de status/escudos)
		if (diamondShape != null) {
			diamondShape.toFront();
		}
		if (imgPersonagem != null && imgPersonagem.getParent() != null) {
			imgPersonagem.getParent().toFront();
		}
		if (labelNome != null) {
			labelNome.toFront();
		}
		if (labelHPShieldText != null) {
			labelHPShieldText.toFront();
		}
		if (labelMPText != null) {
			labelMPText.toFront();
		}
		if (cardEffectsContainer != null) {
			cardEffectsContainer.toFront();
		}

		javafx.application.Platform.runLater(() -> {
			desenharSegmentosVida(personagem.getSegmentosVida());
		});
	}

	private void configurarMoldura(String cardType) {
		ascendido = personagem.getRaca() instanceof HalfAngel anjo && anjo.isTransformed();
		behemoth = personagem.getRaca() instanceof Lobisomem lobo && lobo.isV2()
				&& lobo.isTransformed() && personagem.getFantasmaNobre() instanceof ProfetaDeBehemoth;
		corteInfernal = "enemy".equals(cardType) && personagem.getRaca() != null
				&& "Corte Infernal".equals(personagem.getRaca().getNome());
		alter = "enemy".equals(cardType) && personagem.getRaca() != null
				&& "ALTER".equals(personagem.getRaca().getNome());
		String tipo = behemoth ? "behemoth" : ascendido ? "ascensao" : alter ? "alter" : corteInfernal ? "corte-infernal" : "padrao";
		if (tipo.equals(tipoMolduraAtual)) return;
		tipoMolduraAtual = tipo;
		boolean angular = corteInfernal || alter;
		standardPortraitFrame.setVisible(!angular && !ascendido && !behemoth);
		standardResourceFrame.setVisible(!angular && !ascendido && !behemoth);
		courtPortraitBackdrop.setVisible(corteInfernal);
		courtPortraitFrame.setVisible(corteInfernal);
		courtResourceFrame.setVisible(corteInfernal);
		Pane card = (Pane) resourceBars.getParent();
		card.getStyleClass().removeAll("infernal-court-card", "alter-card", "half-angel-ascended-card", "behemoth-card");
		if (behemoth) {
			card.getStyleClass().add("behemoth-card");
			if (behemothRenderer == null) behemothRenderer = new BehemothCardRenderer(
					behemothResourceFrame, behemothPortraitFrame, behemothFragments, particlePhase);
		}
		if (behemothRenderer != null) behemothRenderer.setAtivo(behemoth);
		if (ascendido) {
			card.getStyleClass().add("half-angel-ascended-card");
			if (ascensaoRenderer == null) ascensaoRenderer = new AscensaoCardRenderer(
					ascensaoResourceFrame, ascensaoPortraitFrame, ascensaoWings);
		}
		if (ascensaoRenderer != null) ascensaoRenderer.setAtivo(ascendido);
		if (corteInfernal) card.getStyleClass().add("infernal-court-card");
		if (alter) {
			card.getStyleClass().add("alter-card");
			if (alterRenderer == null) alterRenderer = new AlterCardRenderer(
					alterAura, alterResourceFrame, alterPortraitFrame, particlePhase);
		}
		if (alterRenderer != null) alterRenderer.setAtivo(alter);
		resourceBars.setTranslateY(angular ? 8 : 0);
		labelNome.setTranslateY(alter ? 2 : corteInfernal ? 8 : 0);
		labelNome.setPrefWidth(angular ? 152 : javafx.scene.layout.Region.USE_COMPUTED_SIZE);
		labelNome.setAlignment(angular ? javafx.geometry.Pos.CENTER : javafx.geometry.Pos.CENTER_LEFT);
		labelHPShieldText.setTranslateY(angular ? 8 : 0);
		labelMPText.setTranslateY(angular ? 3 : 0);
		resourceClip.setContent(angular
				? "M 75 25 H 270 L 256 43 H 75 Z M 75 47 H 254 L 246 59 H 75 Z M 95 69 H 250 L 240 80 H 95 Z"
				: behemoth ? "M 95 25 H 257 L 266 27 L 263 39 L 257 43 H 95 Z M 95 47 H 257 L 266 49 L 263 61 L 257 65 H 95 Z M 95 69 H 250 L 240 80 H 95 Z"
				: "M 95 25 H 257 A 9 9 0 0 1 257 43 H 95 Z M 95 47 H 257 A 9 9 0 0 1 257 65 H 95 Z M 95 69 H 250 L 240 80 H 95 Z");
		hpTrack.getPoints().setAll(inicioBarra(), 25.0, fimBarraVida(), 25.0,
				fimBarraVida(), 43.0, inicioBarra(), 43.0);
		shieldTrack.getPoints().setAll(hpTrack.getPoints());
		mpTrack.getPoints().setAll(inicioBarra(), 47.0, fimBarraMana(), 47.0,
				fimBarraMana(), 65.0, inicioBarra(), 65.0);
		hpBarContainer.setLayoutX(inicioBarra());
		hpBarContainer.setPrefWidth(fimBarraVida() - inicioBarra());
		imgPersonagem.setClip(criarRecorteRetrato());
		filtroRadianteRetrato.setClip(criarRecorteRetrato());
		diamondShape.getPoints().setAll(angular || ascendido || behemoth
				? new Double[]{45.0, 9.0, 81.0, 45.0, 45.0, 81.0, 9.0, 45.0}
				: new Double[]{45.0, 3.0, 87.0, 45.0, 45.0, 87.0, 3.0, 45.0});
	}

	private javafx.scene.shape.Shape criarRecorteRetrato() {
		return corteInfernal || alter || ascendido || behemoth ? new Polygon(34, 0, 68, 34, 34, 68, 0, 34) : new Circle(34, 34, 32);
	}

	private double inicioBarra() { return corteInfernal || alter ? 75.0 : 95.0; }
	private double fimBarraVida() { return corteInfernal || alter ? 270.0 : 266.0; }
	private double fimBarraMana() { return corteInfernal || alter ? 254.0 : 266.0; }

	private void desenharSegmentosVida(int qtdSegmentos) {

		if (personagem != null && personagem.getNome().equals("Swordsmachine")) {
			System.out.println("DEBUG UI: Swordsmachine tem " + qtdSegmentos + " segmentos de vida. Largura Container: "
					+ hpBarContainer.getPrefWidth());
		}

		// Limpa linhas anteriores
		hpBarContainer.getChildren().clear();

		if (qtdSegmentos <= 1)
			return;

		double larguraTotal = hpBarContainer.getPrefWidth();
		double altura = hpBarContainer.getPrefHeight(); // Deve ser 18.0 conforme o FXML

		double tamanhoSegmento = larguraTotal / (double) qtdSegmentos;

		for (int i = 1; i < qtdSegmentos; i++) {
			double xTopo = tamanhoSegmento * i;
			javafx.scene.shape.Line linha = new javafx.scene.shape.Line(xTopo, 0, xTopo, altura);

			linha.setStroke(javafx.scene.paint.Color.BLACK);
			linha.setStrokeWidth(2.0);
			linha.setOpacity(0.8);

			hpBarContainer.getChildren().add(linha);
		}
	}

	private void updateHpBarShape() {
		if (personagem == null || hpBarPolygon == null)
			return;

		double vida = personagem.getVidaAtual();
		double vidaMaxBase = personagem.getVidaMaxima();

		double startX = inicioBarra();
		double topY = 25.0;
		double bottomY = 43.0;
		double fullWidthRect = fimBarraVida() - startX;
		double fullWidthAngled = fullWidthRect;

		if (curseBarPolygon != null) {
			curseBarPolygon.setVisible(false);
		}
		if (contractBarPolygon != null) {
			contractBarPolygon.setVisible(false);
			if (labelContractCount != null)
				labelContractCount.setVisible(false); // Reset
		}

		double vidaBase = personagem.getVidaMaximaBase();
		if (vidaBase > 0) {
			double pctMaldicao = Math.min(1.0, br.com.dantesrpg.model.util.MaldicaoUtils.getReducaoPercentualTotal(personagem));
			double dividaContrato = ContratoDeVidaUtils.getReducaoHpMaximoTotal(personagem);
			double pctContrato = Math.min(1.0 - pctMaldicao, dividaContrato / vidaBase);

			// 1) Desenha Maldição na extrema direita (de 1.0 - pctMaldicao até 1.0)
			if (pctMaldicao > 0 && curseBarPolygon != null) {
				curseBarPolygon.setVisible(true);
				double pctStart = 1.0 - pctMaldicao;
				double x1 = startX + (fullWidthRect * pctStart);
				double x2 = startX + (fullWidthAngled * pctStart);
				double xEndRect = startX + fullWidthRect;
				double xEndAngled = startX + fullWidthAngled;
				curseBarPolygon.getPoints().setAll(x1, topY, xEndRect, topY, xEndAngled, bottomY, x2, bottomY);

				// Tooltip da Maldição
				StringBuilder info = new StringBuilder();
				info.append("Maldição (Reduz HP Máx): ").append((int) Math.round(pctMaldicao * 100)).append("%\n");
				info.append("Fontes:\n");
				for (br.com.dantesrpg.model.util.Maldicao m : personagem.getMaldicoes()) {
					info.append("  • ").append(m.getFonte()).append(": ").append((int) Math.round(m.getPercentual() * 100))
							.append("% (").append(m.getDuracaoTURestante()).append(" TU)\n");
				}
				Tooltip.install(curseBarPolygon, new Tooltip(info.toString().trim()));

			} else {
				if (curseBarPolygon != null) {
					curseBarPolygon.setOpacity(1.0);
				}
			}

			// 2) Desenha Contrato de Vida à esquerda da Maldição (de 1.0 - pctMaldicao - pctContrato até 1.0 - pctMaldicao)
			if (pctContrato > 0 && contractBarPolygon != null) {
				contractBarPolygon.setVisible(true);
				double pctStart = 1.0 - pctMaldicao - pctContrato;
				double pctEnd = 1.0 - pctMaldicao;
				double x1 = startX + (fullWidthRect * pctStart);
				double x2 = startX + (fullWidthAngled * pctStart);
				double xEndRect = startX + (fullWidthRect * pctEnd);
				double xEndAngled = startX + (fullWidthAngled * pctEnd);
				contractBarPolygon.getPoints().setAll(x1, topY, xEndRect, topY, xEndAngled, bottomY, x2, bottomY);

				// Tooltip do Contrato de Vida
				StringBuilder info = new StringBuilder();
				info.append("HP Máximo Reduzido: -").append((int) dividaContrato).append(" HP Máx\n");
				info.append("Fontes:\n");
				boolean humanoAtivoVisto = false;
				int humanosNaFila = 0;
				for (ContratoDeVida c : personagem.getContratosDeVida()) {
					if (c.isHumano()) {
						if (!humanoAtivoVisto) {
							info.append("  • ").append(c.getFonte()).append(": -").append((int) c.getDividaRestante()).append("\n");
							humanoAtivoVisto = true;
						} else {
							humanosNaFila++;
						}
					} else {
						info.append("  • ").append(c.getFonte()).append(": -").append((int) c.getDividaRestante()).append("\n");
					}
				}
				if (humanosNaFila > 0) {
					info.append("Contratos Humanos na Fila: ").append(humanosNaFila).append("\n");
				}
				if (ContratoDeVidaUtils.estaSobrecarregado(personagem)) {
					info.append("⚠ SOBRECARGA: qualquer dano é letal!\n");
				}
				Tooltip.install(contractBarPolygon, new Tooltip(info.toString().trim()));

				if (labelContractCount != null) {
					if (humanosNaFila > 0) {
						labelContractCount.setText("+" + humanosNaFila);
						labelContractCount.setVisible(true);
					}
				}
			}
		}

		// BARRA DE VIDA ---

		if (vida < 0) {
			// Empréstimo (Dívida de Vida)
			double dividaPercent = Math.min(1.0, Math.abs(vida) / vidaMaxBase);
			double currentEndXRect = Math.max(startX, startX + fullWidthRect * dividaPercent);
			double currentEndXAngled = Math.max(startX, startX + fullWidthAngled * dividaPercent);

			hpBarPolygon.getPoints().setAll(startX, topY, currentEndXRect, topY, currentEndXAngled, bottomY, startX,
					bottomY);
			hpBarPolygon.getStyleClass().clear();
			hpBarPolygon.getStyleClass().add("debt-bar-fill");

		} else {
			// Vida Normal
			double progress = (vidaMaxBase <= 0) ? 0 : Math.max(0, Math.min(1, vida / vidaMaxBase));

			// Se houver contrato, o progress nunca vai chegar a 1.0, vai parar antes do
			// vermelho
			double currentEndXRect = Math.max(startX, startX + fullWidthRect * progress);
			double currentEndXAngled = Math.max(startX, startX + fullWidthAngled * progress);

			if (progress <= 1e-6) {
				hpBarPolygon.getPoints().clear();
			} else {
				hpBarPolygon.getPoints().setAll(startX, topY, currentEndXRect, topY, currentEndXAngled, bottomY, startX,
						bottomY);
			}

			hpBarPolygon.getStyleClass().clear();
			hpBarPolygon.getStyleClass().add(IdoloUtils.temBencao(personagem)
					? "hp-bar-fill-idolo"
					: personagem.isRadiante()
							? "hp-bar-fill-radiante"
							: personagem.getValorPropriedade("MALDITO") > 0 ? "hp-bar-fill-cursed" : "hp-bar-fill");
		}
	}

	private void updateShieldBarShape() {
		if (personagem == null || shieldBarPolygon == null || shieldTrack == null)
			return;

		double sangueAtual = personagem.getEscudoSangueAtual();
		double sangueMax = personagem.getEscudoSangueMaximo();
		double normalAtual = personagem.getEscudoNormalAtual();
		double normalMax = personagem.getEscudoNormalMaximo();
		double divineAtual = personagem.getEscudoDivinoAtual();
		double divineMax = personagem.getEscudoDivinoMaximo();

		double infernalAtual = personagem.getEscudoInfernalAtual();
		double capTotal = divineMax + sangueMax + normalMax + infernalAtual; // "Limite flexível" combinado

		if (capTotal <= 0) {
			shieldTrack.setVisible(false);
			shieldBarPolygon.setVisible(false);
			shieldBarPolygon.getPoints().clear();
			if (bloodShieldBarPolygon != null) {
				bloodShieldBarPolygon.setVisible(false);
				bloodShieldBarPolygon.getPoints().clear();
			}
			if (divineShieldBarPolygon != null) {
				divineShieldBarPolygon.setVisible(false);
				divineShieldBarPolygon.getPoints().clear();
			}
			if (infernalShieldBarPolygon != null) {
				infernalShieldBarPolygon.setVisible(false);
				infernalShieldBarPolygon.getPoints().clear();
			}
			return;
		}

		shieldTrack.setVisible(true);

		// O preenchimento é recortado pelo mesmo contorno arredondado do HP.
		double startX = inicioBarra();
		double topY = 25.0;
		double bottomY = 43.0;
		double endXRectBase = fimBarraVida();
		double endXAngledBase = endXRectBase;
		double maxWidthRect = endXRectBase - startX;
		double maxWidthAngled = endXAngledBase - startX;

		// 0. INFERNAL (Laranja/Fogo)
		if (infernalShieldBarPolygon == null && shieldBarPolygon != null && shieldBarPolygon.getParent() instanceof javafx.scene.layout.Pane) {
			infernalShieldBarPolygon = new Polygon();
			infernalShieldBarPolygon.getStyleClass().add("infernal-shield-bar-fill");
			((javafx.scene.layout.Pane) shieldBarPolygon.getParent()).getChildren().add(infernalShieldBarPolygon);
			infernalShieldBarPolygon.toFront();
		}
		
		if (infernalShieldBarPolygon != null) {
			if (infernalAtual > 0) {
				double progress = infernalAtual / capTotal;
				double endRect = startX + maxWidthRect * progress;
				double endAngled = startX + maxWidthAngled * progress;
				infernalShieldBarPolygon.getPoints().setAll(startX, topY, endRect, topY, endAngled, bottomY, startX, bottomY);
				infernalShieldBarPolygon.setVisible(true);
			} else {
				infernalShieldBarPolygon.setVisible(false);
				infernalShieldBarPolygon.getPoints().clear();
			}
		}

		// 1. DIVINO (cor #cdf8fa) — posicionado após o espaço do infernal
		if (divineShieldBarPolygon != null) {
			if (divineAtual > 0) {
				double offsetPct = (capTotal > 0) ? (infernalAtual / capTotal) : 0.0;
				double widthPct = divineAtual / capTotal;
				double startPct = offsetPct;
				double endPct = offsetPct + widthPct;
				double segStartRect = startX + maxWidthRect * startPct;
				double segStartAngled = startX + maxWidthAngled * startPct;
				double segEndRect = startX + maxWidthRect * endPct;
				double segEndAngled = startX + maxWidthAngled * endPct;
				divineShieldBarPolygon.getPoints().setAll(segStartRect, topY, segEndRect, topY, segEndAngled, bottomY, segStartAngled, bottomY);
				divineShieldBarPolygon.setVisible(true);
			} else {
				divineShieldBarPolygon.setVisible(false);
				divineShieldBarPolygon.getPoints().clear();
			}
		}

		// 2. SANGUE (vermelho) — posicionado após o espaço reservado do infernal + divino
		if (bloodShieldBarPolygon != null) {
			if (sangueAtual > 0) {
				double offsetPct = (capTotal > 0) ? ((infernalAtual + divineMax) / capTotal) : 0.0;
				double widthPct = sangueAtual / capTotal;
				double startPct = offsetPct;
				double endPct = offsetPct + widthPct;
				double segStartRect = startX + maxWidthRect * startPct;
				double segStartAngled = startX + maxWidthAngled * startPct;
				double segEndRect = startX + maxWidthRect * endPct;
				double segEndAngled = startX + maxWidthAngled * endPct;
				bloodShieldBarPolygon.getPoints().setAll(segStartRect, topY, segEndRect, topY, segEndAngled, bottomY, segStartAngled, bottomY);
				bloodShieldBarPolygon.setVisible(true);
			} else {
				bloodShieldBarPolygon.setVisible(false);
				bloodShieldBarPolygon.getPoints().clear();
			}
		}

		// 3. NORMAL (azul) — posicionado após o espaço reservado
		if (normalAtual > 0) {
			double offsetPct = (capTotal > 0) ? ((infernalAtual + divineMax + sangueMax) / capTotal) : 0.0;
			double widthPct = normalAtual / capTotal;
			double startPct = offsetPct;
			double endPct = offsetPct + widthPct;
			double segStartRect = startX + maxWidthRect * startPct;
			double segStartAngled = startX + maxWidthAngled * startPct;
			double segEndRect = startX + maxWidthRect * endPct;
			double segEndAngled = startX + maxWidthAngled * endPct;
			shieldBarPolygon.getPoints().setAll(segStartRect, topY, segEndRect, topY, segEndAngled, bottomY, segStartAngled, bottomY);
			shieldBarPolygon.setVisible(true);
		} else {
			shieldBarPolygon.setVisible(false);
			shieldBarPolygon.getPoints().clear();
		}
	}

	private void updateMpBarShape() {
		if (personagem == null || mpBarPolygon == null)
			return;
		double reducao = CorrupcaoUtils.getReducaoMana(personagem);
		double total = personagem.getManaMaxima() + reducao;
		double progress = total <= 0 ? 0 : Math.max(0, Math.min(1, personagem.getManaAtual() / total));
		double startX = inicioBarra();
		double topY = 47.0;
		double bottomY = 65.0;
		double endXRectBase = fimBarraMana();
		double endXAngledBase = endXRectBase;
		double maxWidthRect = endXRectBase - startX;
		double maxWidthAngled = endXAngledBase - startX;
		corruptionManaPolygon.setVisible(reducao > 0);
		if (reducao > 0) {
			double inicioBloqueio = startX + maxWidthRect * (personagem.getManaMaxima() / total);
			corruptionManaPolygon.getPoints().setAll(inicioBloqueio, topY, endXRectBase, topY,
					endXRectBase, bottomY, inicioBloqueio, bottomY);
			tooltipManaCorrupcao.setText("Corrupção: -" + formatarNumero(reducao)
					+ " MP máximo. Bloqueio permanece até o mestre reduzir/remover os acúmulos.");
		} else corruptionManaPolygon.getPoints().clear();
		double currentEndXRect = Math.max(startX, startX + maxWidthRect * progress);
		double currentEndXAngled = Math.max(startX, startX + maxWidthAngled * progress);
		if (progress <= 0) {
			mpBarPolygon.getPoints().clear();
		} else {
			mpBarPolygon.getPoints().setAll(startX, topY, currentEndXAngled, topY, currentEndXRect, bottomY, startX,
					bottomY);
		}
	}

	private void updatePassiveBarShape() {
		if (personagem == null || passiveBarPolygon == null || personagem.getRaca() == null) {
			if (passiveTrack != null)
				passiveTrack.setVisible(false);
			if (passiveBarPolygon != null)
				passiveBarPolygon.setVisible(false);
			return;
		}
		int max = personagem.getRaca().getMaxStacks();
		boolean usarBarra = max > 0;
		if (passiveTrack != null)
			passiveTrack.setVisible(usarBarra);
		if (passiveBarPolygon != null)
			passiveBarPolygon.setVisible(usarBarra);

		if (usarBarra) {
			aplicarEstiloBarraRacial();
			int current = personagem.getRaca().getCurrentStacks();
			double progress = (max <= 0) ? 0 : Math.max(0, Math.min(1, (double) current / max));
			double startX = 95.0;
			double topY = 69.0;
			double bottomY = 80.0;
			double endXRectBase = 250.0;
			double endXAngledBase = 240.0;
			double maxWidthRect = endXRectBase - startX;
			double maxWidthAngled = endXAngledBase - startX;
			double currentEndXRect = Math.max(startX, startX + maxWidthRect * progress);
			double currentEndXAngled = Math.max(startX, startX + maxWidthAngled * progress);
			if (progress <= 0) {
				passiveBarPolygon.getPoints().clear();
			} else {
				passiveBarPolygon.getPoints().setAll(startX, topY, currentEndXRect, topY, currentEndXAngled, bottomY,
						startX, bottomY);
			}
		} else {
			if (passiveBarPolygon != null)
				passiveBarPolygon.getPoints().clear();
		}
	}

	private void aplicarEstiloBarraRacial() {
		passiveBarPolygon.getStyleClass().removeAll(
				"race-elf", "race-half-angel", "race-fallen-angel", "race-half-demon", "race-werewolf");

		String nomeDaRaca = personagem.getRaca().getClass().getSimpleName();
		String classeRacial = switch (nomeDaRaca) {
		case "Elfo" -> "race-elf";
		case "HalfAngel" -> "race-half-angel";
		case "AnjoCaido" -> "race-fallen-angel";
		case "HalfDemon" -> "race-half-demon";
		case "Lobisomem" -> "race-werewolf";
		default -> null;
		};

		if (classeRacial != null) {
			passiveBarPolygon.getStyleClass().add(classeRacial);
		}
	}

	public void setHighlight(boolean highlighted) {
		if (diamondShape == null)
			return;
		String highlightClass = "diamond-shape-highlighted";
		diamondShape.getStyleClass().remove(highlightClass); // Remove primeiro
		if (highlighted) {
			diamondShape.getStyleClass().add(highlightClass);
		}
	}

	private void updateEffects() {
		if (cardEffectsContainer == null)
			return;
		String novaAssinatura = criarAssinaturaEfeitos();
		if (novaAssinatura.equals(assinaturaEfeitosExibidos)) {
			return;
		}
		assinaturaEfeitosExibidos = novaAssinatura;

		cardEffectsContainer.getChildren().clear();
		if (expandedEffectsContainer != null) {
			expandedEffectsContainer.getChildren().clear();
			expandedEffectsContainer.setVisible(false);
			expandedEffectsContainer.setManaged(false);
			expandedEffectsContainer.setOnMouseExited(e -> expandedEffectsContainer.setVisible(false));
		}

		if (personagem.getEfeitosAtivos() == null || personagem.getEfeitosAtivos().isEmpty()) {
			return;
		}

		// Cria uma lista temporária para evitar modificação concorrente se houver
		java.util.List<Efeito> efeitosParaMostrar = new java.util.ArrayList<>(
				personagem.getEfeitosAtivos().values());

		int totalEfeitos = efeitosParaMostrar.size();

		if (totalEfeitos >= 4) {
			// Mostra os 3 primeiros efeitos como ícones
			for (int i = 0; i < 3; i++) {
				Efeito efeito = efeitosParaMostrar.get(i);
				if (efeito != null) {
					cardEffectsContainer.getChildren().add(criarIconeEfeitoComStacks(efeito, 18.0));
				}
			}

			// Cria o quadradinho cinza "..."
			Label moreLabel = new Label("...");
			moreLabel.getStyleClass().clear();
			moreLabel.getStyleClass().add("effect-icon-more");
			Tooltip tipMore = new Tooltip("Clique para ver todos os efeitos ativos");
			tipMore.setStyle("-fx-font-size: 11px; -fx-font-family: 'Consolas'; -fx-background-color: #1a1a2e; -fx-text-fill: #e0e0e0; -fx-border-color: #444; -fx-border-width: 1; -fx-padding: 6;");
			tipMore.setShowDelay(javafx.util.Duration.millis(200));
			Tooltip.install(moreLabel, tipMore);

			moreLabel.setOnMouseClicked(event -> {
				if (expandedEffectsContainer != null) {
					expandedEffectsContainer.setVisible(!expandedEffectsContainer.isVisible());
					if (expandedEffectsContainer.isVisible()) {
						expandedEffectsContainer.toFront();
					}
				}
			});

			cardEffectsContainer.getChildren().add(moreLabel);

			// Popula o container expandido com TODOS os efeitos
			if (expandedEffectsContainer != null) {
				for (Efeito efeito : efeitosParaMostrar) {
					if (efeito != null) {
						expandedEffectsContainer.getChildren().add(criarIconeEfeitoComStacks(efeito, 18.0));
					}
				}
			}

		} else {
			// Mostra todos os efeitos (máximo de 3)
			for (Efeito efeito : efeitosParaMostrar) {
				if (efeito != null) {
					cardEffectsContainer.getChildren().add(criarIconeEfeitoComStacks(efeito, 18.0));
				}
			}
		}

		cardEffectsContainer.toFront();
		if (expandedEffectsContainer != null) {
			expandedEffectsContainer.toFront();
		}
	}

	private String criarAssinaturaEfeitos() {
		if (personagem == null || personagem.getEfeitosAtivos() == null
				|| personagem.getEfeitosAtivos().isEmpty()) {
			return "";
		}

		StringBuilder assinatura = new StringBuilder();
		for (Efeito efeito : personagem.getEfeitosAtivos().values()) {
			if (efeito != null) {
				assinatura.append(EffectTooltipBuilder.buildTooltip(efeito)).append('\u0000');
			}
		}
		return assinatura.toString();
	}

	private Node criarIconeEfeitoComStacks(Efeito efeito, double size) {
		ImageView view = criarIconeEfeito(efeito, size);

		if (efeito.getStacks() > 0) {
			Label stackLabel = new Label(String.valueOf(efeito.getStacks()));
			stackLabel.setStyle("-fx-font-family: 'Oxanium'; -fx-font-size: 8px; -fx-font-weight: bold; "
					+ "-fx-text-fill: white; -fx-background-color: rgba(0,0,0,0.6); -fx-padding: 0 2; "
					+ "-fx-background-radius: 2;");
			StackPane stack = new StackPane(view, stackLabel);
			StackPane.setAlignment(stackLabel, javafx.geometry.Pos.BOTTOM_RIGHT);
			return stack;
		}

		return view;
	}

	private ImageView criarIconeEfeito(Efeito efeito, double size) {
		String imagePath = EffectIconResolver.getIconPath(efeito.getNome(), efeito.getTipo());
		Image img = ImageCache.get(imagePath, size, size);

		ImageView view = new ImageView();
		view.setFitWidth(size);
		view.setFitHeight(size);
		view.setPreserveRatio(true);

		if (img != null && !img.isError()) {
			view.setImage(img);
		}

		// Tooltip
		Tooltip tip = new Tooltip(EffectTooltipBuilder.buildTooltip(efeito));
		tip.setStyle("-fx-font-size: 11px; -fx-font-family: 'Consolas'; -fx-background-color: #1a1a2e; "
				+ "-fx-text-fill: #e0e0e0; -fx-border-color: #444; -fx-border-width: 1; -fx-padding: 6;");
		tip.setShowDelay(javafx.util.Duration.millis(200));
		tip.setMaxWidth(320);
		tip.setWrapText(true);
		Tooltip.install(view, tip);

		return view;
	}

	private void configurarImagem(Personagem personagem, String cardType) {
		if (imgPersonagem == null)
			return;
		try {
			Image portraitImage = CharacterImageResolver.getPortrait(personagem, 120, 120);
			if (portraitImage == null || portraitImage.isError())
				throw new Exception();
			imgPersonagem.setImage(portraitImage);
			atualizarFiltroRadianteRetrato(personagem.isRadiante());
		} catch (Exception e) {
			imgPersonagem.setImage(null);
			atualizarFiltroRadianteRetrato(false);
		}
	}

	private void atualizarFiltroRadianteRetrato(boolean exibir) {
		if (filtroRadianteRetrato != null) {
			filtroRadianteRetrato.setVisible(exibir);
		}
	}

	private String formatarNumero(double valor) {
		// Arredonda para 1 casa decimal (Ex: 10.01 -> 10.0, 10.19 -> 10.2)
		double valorArredondado = Math.round(valor * 10.0) / 10.0;

		// Verifica se é inteiro (Ex: 10.0 == 10)
		if (valorArredondado == (long) valorArredondado) {
			return String.format("%d", (long) valorArredondado); // Retorna "10"
		} else {
			return String.format("%s", valorArredondado); // Retorna "10.1" ou "10.2"
		}
	}

	public Personagem getPersonagem() {
		return this.personagem;
	}
}
