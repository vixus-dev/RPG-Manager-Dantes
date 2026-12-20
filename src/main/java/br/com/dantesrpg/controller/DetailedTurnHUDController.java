package br.com.dantesrpg.controller;

import br.com.dantesrpg.controller.hud.ActionGridBuilder;
import br.com.dantesrpg.controller.hud.CharacterInfoRenderer;
import br.com.dantesrpg.controller.hud.DiceInputsBuilder;
import br.com.dantesrpg.controller.hud.DiceInputsBuilder.DiceInputsResult;
import br.com.dantesrpg.controller.hud.TurnHudPreviewCalculator;
import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.combat.AreaAtaque;
import br.com.dantesrpg.model.combat.ModoAtaqueArma;
import br.com.dantesrpg.model.items.equipamentos.ArmaRanged;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.CombatManager.PacoteMunicao;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.FantasmaNobre;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.ModoAtaque;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.fantasmasnobres.GrandeRegente;
import br.com.dantesrpg.model.fantasmasnobres.InvocacaoMurasame;
import br.com.dantesrpg.model.fantasmasnobres.InvocacaoSangrenta;
import br.com.dantesrpg.model.habilidades.PaletaDeCores;
import br.com.dantesrpg.model.habilidades.classe.AprimorarPocao;
import br.com.dantesrpg.model.habilidades.classe.ArremessarPocao;
import br.com.dantesrpg.model.habilidades.classe.ManipulacaoElemental;
import br.com.dantesrpg.model.habilidades.classe.QuebraOssos;
import br.com.dantesrpg.model.habilidades.fantasmasnobres.Kamehameha;
import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.racas.HalfAngel;
import br.com.dantesrpg.model.resources.images.CharacterImageResolver;
import br.com.dantesrpg.model.util.DiceRoller;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class DetailedTurnHUDController {

	private enum ModoInspetor {
		VAZIO, ACAO, PASSAR_VEZ
	}

	// --- Header Superior ---
	@FXML private BorderPane detailedTurnHudRoot;
	@FXML private ImageView imgPortrait;
	@FXML private Label lblPortraitInitials;
	@FXML private Label labelNomeAtor, labelClasseRaca;
	@FXML private HBox municaoContainer;
	@FXML private Button btnRecarregar, btnDetalhes;

	// --- Coluna 1 (Vitais, Efeitos, DoT estimado, Atributos) ---
	@FXML private Label labelHP, labelMP;
	@FXML private ProgressBar hpProgressBar, mpProgressBar;
	@FXML private FlowPane shieldsBox;
	@FXML private VBox effectsSection, effectsContainer, detailedAttributesPane;
	@FXML private HBox dotEstimateBox;
	@FXML private SVGPath dotWarningTriangle;
	@FXML private Label lblDotEstimateTitle, lblDotEstimateDetail;
	@FXML private ScrollPane detailedAttributesScrollPane;
	@FXML private GridPane attributesGrid;

	// --- Coluna 2 (Painel de Comando) ---
	@FXML private Button btnAbaAtaques, btnAbaItens, btnPassarVez, btnArremesso, btnEncerrarDominio;
	@FXML private GridPane actionsGrid;

	// --- Coluna 3 (Inspetor & Passar a Vez) ---
	@FXML private VBox emptyInspectorPane;
	@FXML private BorderPane actionDetailsColumn, passarVezPreviewPane;
	@FXML private Label lblActionTitle, lblActionDesc, lblCustoTU, lblCustoMana;

	// Opções de Ataque
	@FXML private VBox attackOptionsBox, boxRajada, boxGrandeRegente;
	@FXML private HBox boxSelecaoArmas;
	@FXML private HBox boxModosAtaque, boxIntensidade;
	@FXML private ComboBox<ModoAtaqueArma> comboModosAtaque;
	@FXML private ComboBox<String> comboArmasAtaque;
	@FXML private ToggleGroup grupoModo;
	@FXML private ToggleButton toggleFraco, toggleNormal, toggleForte, btnCoronhada;
	@FXML private Label lblInfoModo, lblInfoRajada, lblInfoGrandeRegente;
	@FXML private Slider sliderRajada, sliderGrandeRegente;

	// Rolagem Principal, Crítico & Dados Modulares
	@FXML private HBox diceRollRow;
	@FXML private VBox mainRollInputSlot, diceInputsBox;
	@FXML private Label lblDiceType, lblCritRate, lblCritResult;

	// Rodapé de Prévia & Confirmação
	@FXML private HBox damagePreviewBox;
	@FXML private Label labelEstimativaDano, labelPreviewAlvo;
	@FXML private Button btnSelecionarAlvo, btnConfirmarAcao;

	// Prévia de Passar a Vez
	@FXML private ImageView imgPassarPortrait;
	@FXML private Label lblPassarInitials, lblPassarNome, lblPassarHpResumo, lblPassarHpGanho;
	@FXML private Label lblPassarMpResumo, lblPassarMpGanho, lblPassarResumoTemporal;
	@FXML private StackPane passarHpBarTrack, passarMpBarTrack;
	@FXML private Region passarHpFillActual, passarHpFillPulse, passarMpFillActual, passarMpFillPulse;

	// --- Estado Interno ---
	private Personagem atorAtual;
	private CombatController mainController;
	private EstadoCombate estadoFallback;
	private ToggleGroup toggleGroupOpcoes;

	private Habilidade habilidadeSelecionada;
	private Item itemSelecionado;
	private FantasmaNobre fantasmaNobreSelecionado;
	private boolean isAtaqueBasico = false;
	private Map<Personagem, Double> multiplicadoresPorAlvo = Map.of();
	private List<List<Arma>> opcoesArmasAtaque = new ArrayList<>();

	private record SelecaoRecarga(Arma arma, PacoteMunicao pacote) {
	}

	private TextField inputDadoAtributo;
	private Map<String, TextField> inputsExtras = new HashMap<>();

	private boolean criticoFoiRolado = false;
	private boolean criticoManualRolado = false;

	private List<Personagem> alvosNoMapa = new ArrayList<>();
	private List<AcaoMestreInput.AreaSelecionada> areasNoMapa = new ArrayList<>();
	private int epicentroX = -1, epicentroY = -1;

	private ActionGridBuilder actionGridBuilder;
	private DiceInputsBuilder diceInputsBuilder;
	private CharacterInfoRenderer characterInfoRenderer;
	private Tooltip tooltipAlvosMultiplos;
	private Timeline passarVezPulseTimeline;

	@FXML
	public void initialize() {
		sliderRajada.valueProperty().addListener((obs, oldVal, newVal) -> {
			int tiros = newVal.intValue();
			lblInfoRajada.setText("+" + tiros + " Tiros (+" + (tiros * 10) + "% TU)");
			atualizarEstimativaDano();
			atualizarCustosExibidos();
			enviarTUPreview();
		});
		sliderGrandeRegente.valueProperty().addListener((obs, oldVal, newVal) -> atualizarReservaGrandeRegente());

		grupoModo.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
			if (newVal == null) {
				toggleNormal.setSelected(true);
				return;
			}
			invalidarSelecaoAtaque();
			atualizarTextoModo();
			atualizarEstimativaDano();
		});

		comboModosAtaque.setConverter(new StringConverter<>() {
			@Override public String toString(ModoAtaqueArma modo) { return modo == null ? "" : modo.nome(); }
			@Override public ModoAtaqueArma fromString(String texto) { return comboModosAtaque.getValue(); }
		});
		comboModosAtaque.valueProperty().addListener((obs, anterior, modo) -> {
			if (modo == null) return;
			invalidarSelecaoAtaque();
			toggleNormal.setSelected(true);
			atualizarTextoModo();
			atualizarEstimativaDano();
		});

		comboArmasAtaque.valueProperty().addListener((obs, oldVal, newVal) -> {
			invalidarSelecaoAtaque();
			configurarOpcoesArma();
			atualizarCustosExibidos();
			atualizarEstimativaDano();
			enviarTUPreview();
		});

		actionGridBuilder = new ActionGridBuilder(actionsGrid, null);
		diceInputsBuilder = new DiceInputsBuilder(diceInputsBox, diceRollRow, mainRollInputSlot,
				lblDiceType, lblCritRate, lblCritResult);
		characterInfoRenderer = new CharacterInfoRenderer(
				imgPortrait, lblPortraitInitials,
				labelNomeAtor, labelClasseRaca,
				labelHP, hpProgressBar, shieldsBox,
				labelMP, mpProgressBar,
				effectsContainer,
				dotEstimateBox, dotWarningTriangle, lblDotEstimateTitle, lblDotEstimateDetail,
				detailedAttributesScrollPane, detailedAttributesPane, attributesGrid);

		detailedTurnHudRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
			if (newScene != null && newScene.getWindow() != null) {
				newScene.getWindow().setOnHidden(e -> pararAnimacaoPassarVez());
			}
		});
	}

	public void setAtor(Personagem ator, CombatController controller) {
		setAtor(ator, controller, controller != null ? controller.getEstadoCombate() : null);
	}

	/** Overload útil para testes/showcases que fornecem um EstadoCombate sem CombatController completo. */
	public void setAtor(Personagem ator, CombatController controller, EstadoCombate estadoCombate) {
		pararAnimacaoPassarVez();
		this.atorAtual = ator;
		this.mainController = controller;
		this.estadoFallback = estadoCombate;
		this.multiplicadoresPorAlvo = Map.of();
		this.alvosNoMapa.clear();
		this.areasNoMapa.clear();

		actionGridBuilder = new ActionGridBuilder(actionsGrid, mainController);
		resetarDrawerAtributos();
		atualizarInfoPersonagem();
		onAbaAtaquesClick();
		mostrarModoInspetor(ModoInspetor.VAZIO);

		if (mainController != null) mainController.limparTUPreview();

		boolean mostrarRecarregar = ator != null
				&& ator.getArmasEquipadas().stream().anyMatch(Arma::isRequerMunicao);
		btnRecarregar.setVisible(mostrarRecarregar);
		btnRecarregar.setManaged(mostrarRecarregar);
		atualizarBotaoEncerrarDominio();
		atualizarBotaoArremesso();
	}

	public void pararAnimacaoPassarVez() {
		if (passarVezPulseTimeline != null) {
			passarVezPulseTimeline.stop();
			passarVezPulseTimeline = null;
		}
	}

	// --- ABAS ---

	@FXML
	private void onAbaAtaquesClick() {
		estilizarBotaoAba(btnAbaAtaques, true);
		estilizarBotaoAba(btnAbaItens, false);
		actionGridBuilder.popularAbaAtaques(atorAtual,
				(titulo, hab, item, fn, isBasic) -> prepararAcao(titulo, hab, item, fn, isBasic),
				this::lidarComInvocacaoAyame);
	}

	@FXML
	private void onAbaItensClick() {
		estilizarBotaoAba(btnAbaAtaques, false);
		estilizarBotaoAba(btnAbaItens, true);
		actionGridBuilder.popularAbaItens(atorAtual,
				(titulo, hab, item, fn, isBasic) -> prepararAcao(titulo, hab, item, fn, isBasic));
	}

	private void lidarComInvocacaoAyame(FantasmaNobre fn) {
		if (mainController == null || atorAtual == null) return;
		List<br.com.dantesrpg.model.items.EssenciaInimigo> essencias = new ArrayList<>();
		if (atorAtual.getInventario() != null) {
			for (String key : atorAtual.getInventario().getItensAgrupados().keySet()) {
				Item item = mainController.getItem(key);
				if (item instanceof br.com.dantesrpg.model.items.EssenciaInimigo essencia) {
					essencias.add(essencia);
				}
			}
		}

		if (essencias.isEmpty()) {
			Alert alert = new Alert(Alert.AlertType.WARNING);
			alert.setTitle("Sem Essências");
			alert.setHeaderText("Você não possui almas capturadas.");
			alert.setContentText("Use a Murasame para matar inimigos.");
			alert.showAndWait();
			return;
		}

		ChoiceDialog<br.com.dantesrpg.model.items.EssenciaInimigo> dialog =
				new ChoiceDialog<>(essencias.get(0), essencias);
		dialog.setTitle("Invocação Profana");
		dialog.setHeaderText("Escolha a alma para invocar:");
		dialog.setContentText("Essência:");
		dialog.setResultConverter(bt -> bt == ButtonType.OK ? dialog.getSelectedItem() : null);

		Optional<br.com.dantesrpg.model.items.EssenciaInimigo> result = dialog.showAndWait();
		if (result.isPresent()) {
			br.com.dantesrpg.model.items.EssenciaInimigo essenciaEscolhida = result.get();
			prepararAcao(fn.getNome(), null, null, fn, false);
			this.itemSelecionado = essenciaEscolhida;
			lblActionDesc.setText("Invocando: " + essenciaEscolhida.getNome() + "\n" + fn.getDescricao());
			btnConfirmarAcao.setOnAction(ev -> {
				mainController.resolverAcaoInvocacao(atorAtual, fn, essenciaEscolhida);
				btnConfirmarAcao.setOnAction(ev2 -> onConfirmarAcaoClick());
			});
		}
	}

	// --- PASSAR A VEZ (COM PRÉVIA PULSANTE) ---

	@FXML
	private void onPassarVezClick() {
		if (atorAtual == null) return;
		actionGridBuilder.limparSelecao();
		configurarPreviewPassarVez();
		mostrarModoInspetor(ModoInspetor.PASSAR_VEZ);
	}

	@FXML
	private void onArremessoClick() {
		if (atorAtual == null || mainController == null) return;
		if (!mainController.isPlayer(atorAtual) || !mainController.temAlvoAdjacenteParaArremesso(atorAtual)) {
			atualizarBotaoArremesso();
			return;
		}
		mainController.iniciarModoArremesso(atorAtual);
	}

	private void atualizarBotaoArremesso() {
		if (btnArremesso == null) {
			return;
		}
		boolean ehJogador = atorAtual != null && mainController != null && mainController.isPlayer(atorAtual);
		btnArremesso.setVisible(ehJogador);
		btnArremesso.setManaged(ehJogador);
		if (!ehJogador) {
			btnArremesso.setDisable(true);
			btnArremesso.setTooltip(null);
			return;
		}
		boolean temAlvo = mainController.temAlvoAdjacenteParaArremesso(atorAtual);
		btnArremesso.setDisable(!temAlvo);
		btnArremesso.setTooltip(new Tooltip(temAlvo
				? "Arremessar parede ou inimigo adjacente (Alt + Botão Direito para selecionar; Alt + Arrastar ou Alt + Clique para arremessar)"
				: "Requer parede ou inimigo adjacente (nos 8 quadrados ao redor)."));
	}

	@FXML
	private void onEncerrarDominioClick() {
		if (atorAtual == null || mainController == null) {
			return;
		}
		br.com.dantesrpg.model.map.Dominio dominioAtivo = mainController.getDominioAtivoDoDono(atorAtual);
		if (dominioAtivo == null) {
			atualizarBotaoEncerrarDominio();
			return;
		}
		mainController.resolverAcaoEncerrarDominio(atorAtual);
	}

	private void atualizarBotaoEncerrarDominio() {
		if (btnEncerrarDominio == null) {
			return;
		}
		br.com.dantesrpg.model.map.Dominio dominioAtivo = (atorAtual != null && mainController != null)
				? mainController.getDominioAtivoDoDono(atorAtual)
				: null;
		boolean mostrar = (dominioAtivo != null);
		btnEncerrarDominio.setVisible(mostrar);
		btnEncerrarDominio.setManaged(mostrar);
		if (!mostrar) {
			btnEncerrarDominio.setTooltip(null);
			return;
		}
		int custoTU = Math.max(0, dominioAtivo.getCustoTUAtivacao());
		btnEncerrarDominio.setText("Encerrar Domínio (" + custoTU + " TU)");
		StringBuilder tip = new StringBuilder("Encerra ")
				.append(dominioAtivo.getNomeEfeito())
				.append(" prematuramente gastando ")
				.append(custoTU)
				.append(" TU.");
		if (dominioAtivo.isHougou()) {
			tip.append("\nDevolve todos ao tabuleiro principal e espelha posições.");
		}
		btnEncerrarDominio.setTooltip(new Tooltip(tip.toString()));
	}

	@FXML
	private void onCancelarPassarVezClick() {
		pararAnimacaoPassarVez();
		mostrarModoInspetor(ModoInspetor.VAZIO);
	}

	@FXML
	private void onConfirmarPassarVezClick() {
		pararAnimacaoPassarVez();
		if (mainController != null && atorAtual != null) {
			mainController.resolverAcaoPassarVez(new AcaoMestreInput(atorAtual, new ArrayList<>(), (Habilidade) null));
		}
	}

	private void configurarPreviewPassarVez() {
		pararAnimacaoPassarVez();
		TurnHudPreviewCalculator.PassarVezPreview prev =
				TurnHudPreviewCalculator.calcularPreviaPassarVez(atorAtual, obterEstadoCombateAtual());

		lblPassarNome.setText(atorAtual.getNome());
		Image portrait = CharacterImageResolver.getPortrait(atorAtual, 40, 40);
		if (portrait != null && !portrait.isError()) {
			imgPassarPortrait.setImage(portrait);
			imgPassarPortrait.setVisible(true);
			lblPassarInitials.setVisible(false);
		} else {
			imgPassarPortrait.setImage(null);
			imgPassarPortrait.setVisible(false);
			lblPassarInitials.setText(atorAtual.getNome().substring(0, 1).toUpperCase());
			lblPassarInitials.setVisible(true);
		}

		double hpAtual = Math.max(0, atorAtual.getVidaAtual());
		double hpMax = Math.max(1, atorAtual.getVidaMaxima());
		double mpAtual = Math.max(0, atorAtual.getManaAtual());
		double mpMax = Math.max(1, atorAtual.getManaMaxima());

		if (atorAtual.isProtagonista() || atorAtual.isPoderoso()) {
			lblPassarHpResumo.setText("HP: ?/?");
		} else {
			lblPassarHpResumo.setText(String.format("HP: %s → %s / %s",
					formatarNumero(hpAtual), formatarNumero(hpAtual + prev.curaLiquida()), formatarNumero(hpMax)));
		}
		lblPassarHpGanho.setText(prev.isMarionette()
				? "0 HP (Marionette)"
				: String.format("+%s HP (+5%%)", formatarNumero(prev.curaNominal())));

		if (atorAtual.isProtagonista()) {
			lblPassarMpResumo.setText("MP: ?/?");
		} else {
			lblPassarMpResumo.setText(String.format("MP: %s → %s / %s",
					formatarNumero(mpAtual), formatarNumero(mpAtual + prev.manaRecuperada()), formatarNumero(mpMax)));
		}
		lblPassarMpGanho.setText(String.format("+%s MP", formatarNumero(prev.manaRecuperada())));

		vincularSegmentosBarra(passarHpBarTrack, passarHpFillActual, passarHpFillPulse,
				hpAtual / hpMax, prev.curaLiquida() / hpMax);
		vincularSegmentosBarra(passarMpBarTrack, passarMpFillActual, passarMpFillPulse,
				mpAtual / mpMax, prev.manaRecuperada() / mpMax);

		StringBuilder resumoTempo = new StringBuilder();
		resumoTempo.append("Novo TU: ").append(prev.novoTU());
		resumoTempo.append(" • DoTs (+100 TU): ");
		if (prev.danoDotIntervalo() > 0) {
			resumoTempo.append("-").append(formatarNumero(prev.danoDotIntervalo())).append(" HP");
			if (prev.dotLetal()) resumoTempo.append(" (LETAL!)");
		} else {
			resumoTempo.append("0 HP");
		}
		if (!prev.observacaoRacial().isBlank()) {
			resumoTempo.append(" • ").append(prev.observacaoRacial());
		}
		lblPassarResumoTemporal.setText(resumoTempo.toString());
		lblPassarResumoTemporal.getStyleClass().removeAll("hud-result-banner-danger");
		if (prev.dotLetal()) {
			lblPassarResumoTemporal.getStyleClass().add("hud-result-banner-danger");
		}

		passarVezPulseTimeline = new Timeline(
				new KeyFrame(Duration.ZERO,
						new KeyValue(passarHpFillPulse.opacityProperty(), 1.0),
						new KeyValue(passarMpFillPulse.opacityProperty(), 1.0)),
				new KeyFrame(Duration.millis(650),
						new KeyValue(passarHpFillPulse.opacityProperty(), 0.30),
						new KeyValue(passarMpFillPulse.opacityProperty(), 0.30))
		);
		passarVezPulseTimeline.setAutoReverse(true);
		passarVezPulseTimeline.setCycleCount(Animation.INDEFINITE);
		passarVezPulseTimeline.play();
	}

	private void vincularSegmentosBarra(StackPane track, Region fillActual, Region fillPulse,
			double ratioAtual, double ratioGanho) {
		double atualClamped = Math.max(0.0, Math.min(1.0, ratioAtual));
		double ganhoClamped = Math.max(0.0, Math.min(1.0 - atualClamped, ratioGanho));

		fillActual.prefWidthProperty().unbind();
		fillPulse.prefWidthProperty().unbind();

		fillActual.prefWidthProperty().bind(Bindings.createDoubleBinding(
				() -> Math.max(0.0, (track.getWidth() - 6.0) * atualClamped),
				track.widthProperty()));
		fillPulse.prefWidthProperty().bind(Bindings.createDoubleBinding(
				() -> Math.max(0.0, (track.getWidth() - 6.0) * ganhoClamped),
				track.widthProperty()));

		fillPulse.setVisible(ganhoClamped > 0.001);
		fillPulse.setManaged(ganhoClamped > 0.001);
	}

	// --- RECARGA ---

	@FXML
	private void onRecarregarClick() {
		if (mainController == null || atorAtual == null) return;
		CombatManager manager = mainController.getCombatManager();
		List<Arma> armas = manager.getArmasDeFogoParaRecarregar(atorAtual);
		List<PacoteMunicao> pacotes = manager.getPacotesMunicaoDisponiveis(atorAtual);

		if (armas.isEmpty()) {
			mostrarAvisoRecarga("Nenhuma arma precisa de recarga.",
					"As armas de fogo equipadas já estão com munição cheia.");
			return;
		}
		if (pacotes.isEmpty()) {
			mostrarAvisoRecarga("Recarga bloqueada.",
					atorAtual.getNome() + " não possui Caixa de Munição ou Pacote de Munição no inventário.");
			return;
		}

		Optional<SelecaoRecarga> selecao = obterSelecaoRecarga(armas, pacotes);
		if (selecao.isEmpty()) return;

		boolean recarregou = manager.resolverAcaoRecarregar(atorAtual, selecao.get().arma(), selecao.get().pacote());
		if (!recarregou) {
			mostrarAvisoRecarga("Recarga não realizada.", "Verifique arma, munição disponível e inventário.");
			atualizarInfoPersonagem();
			return;
		}

		atualizarInfoPersonagem();
		onAbaAtaquesClick();
		mainController.avancarTurnoAposAcao();
	}

	private Optional<SelecaoRecarga> obterSelecaoRecarga(List<Arma> armas, List<PacoteMunicao> pacotes) {
		if (armas.size() == 1 && pacotes.size() == 1) {
			return Optional.of(new SelecaoRecarga(armas.get(0), pacotes.get(0)));
		}

		Dialog<SelecaoRecarga> dialog = new Dialog<>();
		dialog.setTitle("Recarregar");
		dialog.setHeaderText("Escolha a arma e o pacote de munição.");

		ButtonType btnConfirmar = new ButtonType("Recarregar", ButtonBar.ButtonData.OK_DONE);
		dialog.getDialogPane().getButtonTypes().addAll(btnConfirmar, ButtonType.CANCEL);

		ComboBox<Arma> comboArmas = new ComboBox<>();
		comboArmas.getItems().addAll(armas);
		comboArmas.setMaxWidth(Double.MAX_VALUE);
		comboArmas.setConverter(new StringConverter<>() {
			@Override
			public String toString(Arma arma) {
				return arma == null ? "" : arma.getNome() + " [" + arma.getMunicaoAtual() + "/"
						+ arma.getMunicaoMaxima() + "]";
			}

			@Override
			public Arma fromString(String string) {
				return null;
			}
		});
		comboArmas.getSelectionModel().selectFirst();

		ComboBox<PacoteMunicao> comboPacotes = new ComboBox<>();
		comboPacotes.getItems().addAll(pacotes);
		comboPacotes.setMaxWidth(Double.MAX_VALUE);
		comboPacotes.getSelectionModel().selectFirst();

		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(10);
		grid.add(new Label("Arma:"), 0, 0);
		grid.add(comboArmas, 1, 0);
		grid.add(new Label("Pacote:"), 0, 1);
		grid.add(comboPacotes, 1, 1);
		ColumnConstraints labelColumn = new ColumnConstraints();
		labelColumn.setMinWidth(70);
		ColumnConstraints inputColumn = new ColumnConstraints();
		inputColumn.setHgrow(Priority.ALWAYS);
		grid.getColumnConstraints().addAll(labelColumn, inputColumn);

		dialog.getDialogPane().setContent(grid);
		Node botaoConfirmar = dialog.getDialogPane().lookupButton(btnConfirmar);
		botaoConfirmar.disableProperty().bind(comboArmas.valueProperty().isNull()
				.or(comboPacotes.valueProperty().isNull()));
		dialog.setResultConverter(button -> button == btnConfirmar
				? new SelecaoRecarga(comboArmas.getValue(), comboPacotes.getValue())
				: null);

		return dialog.showAndWait();
	}

	private void mostrarAvisoRecarga(String titulo, String mensagem) {
		Alert alert = new Alert(Alert.AlertType.WARNING);
		alert.setTitle("Recarregar");
		alert.setHeaderText(titulo);
		alert.setContentText(mensagem);
		alert.showAndWait();
	}

	// --- SLIDERS (- / +) ---

	@FXML
	private void onRajadaMenosClick() {
		if (sliderRajada != null) sliderRajada.setValue(Math.max(sliderRajada.getMin(), sliderRajada.getValue() - 1));
	}

	@FXML
	private void onRajadaMaisClick() {
		if (sliderRajada != null) sliderRajada.setValue(Math.min(sliderRajada.getMax(), sliderRajada.getValue() + 1));
	}

	@FXML
	private void onGrandeRegenteMenosClick() {
		if (sliderGrandeRegente != null) {
			sliderGrandeRegente.setValue(Math.max(sliderGrandeRegente.getMin(), sliderGrandeRegente.getValue() - 1));
		}
	}

	@FXML
	private void onGrandeRegenteMaisClick() {
		if (sliderGrandeRegente != null) {
			sliderGrandeRegente.setValue(Math.min(sliderGrandeRegente.getMax(), sliderGrandeRegente.getValue() + 1));
		}
	}

	// --- PREPARAÇÃO DA AÇÃO (Coluna 3) ---

	private void prepararAcao(String titulo, Habilidade hab, Item item, FantasmaNobre fn, boolean isBasicAttack) {
		pararAnimacaoPassarVez();
		this.habilidadeSelecionada = hab;
		this.itemSelecionado = item;
		this.fantasmaNobreSelecionado = fn;
		this.isAtaqueBasico = isBasicAttack;
		this.multiplicadoresPorAlvo = Map.of();
		this.alvosNoMapa.clear();
		this.areasNoMapa.clear();
		this.epicentroX = -1;
		this.epicentroY = -1;

		mostrarModoInspetor(ModoInspetor.ACAO);
		lblActionTitle.setText(titulo);
		btnConfirmarAcao.setText("CONFIRMAR AÇÃO");
		btnConfirmarAcao.setOnAction(ev -> onConfirmarAcaoClick());

		if (isBasicAttack && atorAtual.getArmaEquipada() != null && atorAtual.getArmaEquipada().isOverclockado()) {
			Arma armaOC = atorAtual.getArmaEquipada();
			lblActionTitle.setText(armaOC.getNomeComOverclock());
		}

		if (hab != null) lblActionDesc.setText(hab.getDescricao());
		else if (item != null) lblActionDesc.setText(item.getDescricao());
		else if (fn != null) lblActionDesc.setText(fn.getDescricao());
		else if (isBasicAttack) lblActionDesc.setText("Ataque com a arma equipada.");

		if (isBasicAttack) {
			attackOptionsBox.setVisible(true);
			attackOptionsBox.setManaged(true);
			configurarSelecaoArmas();
			configurarOpcoesArma();
		} else {
			attackOptionsBox.setVisible(false);
			attackOptionsBox.setManaged(false);
			boxSelecaoArmas.setVisible(false);
			boxSelecaoArmas.setManaged(false);
			boxRajada.setVisible(false);
			boxRajada.setManaged(false);
		}
		atualizarCustosExibidos();
		configurarReservaGrandeRegente();
		gerarInputsDeDados();
		configurarBotaoAlvo();
		atualizarEstimativaDano();
		enviarTUPreview();
	}

	private void mostrarModoInspetor(ModoInspetor modo) {
		emptyInspectorPane.setVisible(modo == ModoInspetor.VAZIO);
		emptyInspectorPane.setManaged(modo == ModoInspetor.VAZIO);
		actionDetailsColumn.setVisible(modo == ModoInspetor.ACAO);
		actionDetailsColumn.setManaged(modo == ModoInspetor.ACAO);
		passarVezPreviewPane.setVisible(modo == ModoInspetor.PASSAR_VEZ);
		passarVezPreviewPane.setManaged(modo == ModoInspetor.PASSAR_VEZ);
	}

	private void invalidarSelecaoAtaque() {
		if (!isAtaqueBasico) return;
		areasNoMapa.clear();
		epicentroX = epicentroY = -1;
		alvosNoMapa.clear();
		multiplicadoresPorAlvo = Map.of();
		configurarBotaoAlvo();
	}

	private String idModoAtual() {
		if (boxModosAtaque.isVisible() && comboModosAtaque.getValue() != null)
			return comboModosAtaque.getValue().id();
		return btnCoronhada.isSelected() ? "alternativo" : "principal";
	}

	private ModoAtaqueArma modoConfigurado(Arma arma) {
		if (!isAtaqueBasico || arma == null || "alternativo".equals(idModoAtual())) return null;
		ModoAtaqueArma modo = boxModosAtaque.isVisible() ? comboModosAtaque.getValue() : arma.getModoAtaque("principal");
		return modo != null && !modo.legado() ? modo : null;
	}

	private int obterCustoTUAtual() {
		int base = 0;
		if (isAtaqueBasico) {
			List<Arma> armas = obterArmasSelecionadasAtaque();
			Arma principal = armas.isEmpty() ? null : armas.getFirst();
			ModoAtaqueArma modo = modoConfigurado(principal);
			base = armas.stream().mapToInt(Arma::getCustoTU).sum();
			if (modo != null) base += modo.custoTU() - principal.getCustoTU();
			if (armas.size() >= 2) base = (int) (base * 0.65);
			if ("alternativo".equals(idModoAtual())) {
				Arma armaPrincipal = armas.isEmpty() ? (atorAtual != null ? atorAtual.getArmaEquipada() : null) : armas.get(0);
				if (armaPrincipal != null) {
					base = (int) (base * armaPrincipal.getCustoTUMultiplierAtaqueAlternativo());
				}
			} else if (toggleFraco.isSelected()) base = (int) (base * 0.80);
			else if (toggleForte.isSelected()) base = (int) (base * 1.20);
			if (boxRajada.isVisible()) {
				int tirosExtras = (int) sliderRajada.getValue();
				base = (int) (base * (1.0 + tirosExtras * 0.10));
			}
		} else if (habilidadeSelecionada != null) {
			base = habilidadeSelecionada.getCustoTUModificado(atorAtual);
		} else if (fantasmaNobreSelecionado != null) {
			base = fantasmaNobreSelecionado.getCustoTU();
		} else if (itemSelecionado != null) {
			base = itemSelecionado.getCustoTU();
		}
		if (podeUsarReservaGrandeRegente()) {
			base = (int) Math.round(base * (1.0 + 0.05 * obterMovimentoReservadoGrandeRegente()));
		}
		return base;
	}

	private int obterCustoManaAtual() {
		if (isAtaqueBasico) {
			List<Arma> armas = obterArmasSelecionadasAtaque();
			ModoAtaqueArma modo = modoConfigurado(armas.isEmpty() ? null : armas.getFirst());
			int mana = modo == null ? 0 : modo.custoMana();
			return mana > 0 && atorAtual.getEfeitosAtivos().containsKey("Estado Dourado") ? Math.max(1, mana - 1) : mana;
		}
		if (habilidadeSelecionada != null) return habilidadeSelecionada.getCustoMana();
		if (fantasmaNobreSelecionado != null) return fantasmaNobreSelecionado.getCustoMana();
		return 0;
	}

	private void atualizarCustosExibidos() {
		int custoTU = obterCustoTUAtual();
		int custoMana = obterCustoManaAtual();

		lblCustoTU.setText(String.valueOf(custoTU));
		if (custoMana > 0) {
			lblCustoMana.setText("-" + custoMana);
		} else if (custoMana == 0 && isAtaqueBasico) {
			lblCustoMana.setText("+0");
		} else {
			lblCustoMana.setText("0");
		}
	}

	private void enviarTUPreview() {
		if (mainController == null || atorAtual == null) return;
		int tuPreview = atorAtual.getContadorTU() + obterCustoTUAtual();
		mainController.mostrarTUPreview(atorAtual, tuPreview);
	}

	private void configurarBotaoAlvo() {
		boolean precisaAlvo = verificaSePrecisaAlvo();
		btnSelecionarAlvo.getStyleClass().remove("hud-target-btn-ready");
		if (precisaAlvo) {
			btnSelecionarAlvo.setDisable(false);
			btnSelecionarAlvo.setText("Selecionar Alvo (Mapa)");
			btnConfirmarAcao.setDisable(true);
		} else {
			btnSelecionarAlvo.setDisable(true);
			btnSelecionarAlvo.setText("N/A (Auto/Self)");
			btnConfirmarAcao.setDisable(false);
		}
	}

	private boolean verificaSePrecisaAlvo() {
		if (isAtaqueBasico) return true;

		TipoAlvo tipo = TipoAlvo.INDIVIDUAL;
		if (habilidadeSelecionada != null) tipo = habilidadeSelecionada.getTipoAlvo();
		else if (fantasmaNobreSelecionado != null) tipo = fantasmaNobreSelecionado.getTipoAlvo();
		else if (itemSelecionado != null) return false;

		return (tipo == TipoAlvo.INDIVIDUAL || tipo == TipoAlvo.MULTIPLOS || tipo == TipoAlvo.MULTI_AOE
				|| tipo == TipoAlvo.AREA_QUADRADA || tipo == TipoAlvo.AREA_CIRCULAR
				|| tipo == TipoAlvo.AREA || tipo == TipoAlvo.LINHA || tipo == TipoAlvo.CONE);
	}

	private void configurarSelecaoArmas() {
		opcoesArmasAtaque.clear();
		comboArmasAtaque.getItems().clear();

		List<Arma> armas = atorAtual != null ? atorAtual.getArmasEquipadas() : new ArrayList<>();
		if (armas.size() < 2) {
			boxSelecaoArmas.setVisible(false);
			boxSelecaoArmas.setManaged(false);
			if (!armas.isEmpty()) opcoesArmasAtaque.add(new ArrayList<>(armas));
			return;
		}

		boxSelecaoArmas.setVisible(true);
		boxSelecaoArmas.setManaged(true);
		int totalCombinacoes = 1 << armas.size();
		for (int mascara = 1; mascara < totalCombinacoes; mascara++) {
			List<Arma> combinacao = new ArrayList<>();
			for (int i = 0; i < armas.size(); i++) {
				if ((mascara & (1 << i)) != 0) combinacao.add(armas.get(i));
			}
			opcoesArmasAtaque.add(combinacao);
			comboArmasAtaque.getItems().add(formatarOpcaoArmas(combinacao));
		}
		comboArmasAtaque.getSelectionModel().select(comboArmasAtaque.getItems().size() - 1);
	}

	private List<Arma> obterArmasSelecionadasAtaque() {
		if (!isAtaqueBasico || atorAtual == null) return new ArrayList<>();
		if (opcoesArmasAtaque.isEmpty()) return new ArrayList<>(atorAtual.getArmasEquipadas());
		int indice = comboArmasAtaque.getSelectionModel().getSelectedIndex();
		if (indice < 0 || indice >= opcoesArmasAtaque.size()) indice = opcoesArmasAtaque.size() - 1;
		return new ArrayList<>(opcoesArmasAtaque.get(indice));
	}

	private String formatarOpcaoArmas(List<Arma> armas) {
		return armas.stream().map(Arma::getNome).reduce((a, b) -> a + " + " + b).orElse("Desarmado");
	}

	private void configurarOpcoesArma() {
		List<Arma> armasSelecionadas = obterArmasSelecionadasAtaque();
		Arma arma = armasSelecionadas.isEmpty() ? atorAtual.getArmaEquipada() : armasSelecionadas.get(0);
		if (arma instanceof br.com.dantesrpg.model.armas.unicas.MachadoJotunbani machado && atorAtual != null) {
			machado.vincularPortador(atorAtual);
		}
		boolean temAtaqueAlternativo = arma != null && arma.hasAtaqueAlternativoBasico();
		boolean isRanged = armasSelecionadas.stream()
				.anyMatch(a -> a instanceof ArmaRanged || "Ranged".equalsIgnoreCase(a.getTipo()));

		boolean semMunicao = armasSelecionadas.stream().anyMatch(a -> a.isRequerMunicao() && a.getMunicaoAtual() <= 0);
		List<ModoAtaqueArma> modos = arma == null ? List.of() : arma.getModosAtaque();
		boolean escolherModo = !atorAtual.isClone() && !semMunicao && modos.stream()
				.anyMatch(m -> !m.legado() && !"principal".equals(m.id()));
		boxModosAtaque.setVisible(escolherModo);
		boxModosAtaque.setManaged(escolherModo);
		comboModosAtaque.getItems().setAll(escolherModo ? modos : List.of());
		if (escolherModo) comboModosAtaque.getSelectionModel().selectFirst();
		btnCoronhada.setText((arma != null) ? arma.getNomeAtaqueAlternativoBasico() : "Coronhada");
		btnCoronhada.setVisible(temAtaqueAlternativo && !escolherModo);
		btnCoronhada.setManaged(temAtaqueAlternativo && !escolherModo);

		if (isRanged) {
			toggleFraco.setVisible(false);
			toggleFraco.setManaged(false);
			toggleNormal.setVisible(true);
			toggleNormal.setManaged(true);
			toggleForte.setVisible(true);
			toggleForte.setManaged(true);

			StringBuilder desc = new StringBuilder();
			for (Arma a : armasSelecionadas) {
				if (desc.length() > 0) desc.append("\n");
				desc.append(a.getNome()).append(": ").append(a.getDescricao());
				if (a.isRequerMunicao()) {
					desc.append(" (Munição: ").append(a.getMunicaoAtual()).append("/").append(a.getMunicaoMaxima()).append(")");
				}
			}
			lblActionDesc.setText(desc.toString());

			int maxTirosExtras = 0;
			for (Arma a : armasSelecionadas) {
				if (a.isRequerMunicao() && (a instanceof ArmaRanged || "Ranged".equalsIgnoreCase(a.getTipo()))) {
					maxTirosExtras = Math.max(maxTirosExtras, a.getMunicaoAtual() - 1);
				}
			}

			if (maxTirosExtras > 0) {
				boxRajada.setVisible(true);
				boxRajada.setManaged(true);
				sliderRajada.setMax(maxTirosExtras);
				sliderRajada.setValue(0);
				lblInfoRajada.setText("+0 Tiros (+0% TU)");
			} else {
				boxRajada.setVisible(false);
				boxRajada.setManaged(false);
			}

			toggleNormal.setDisable(semMunicao);
			toggleForte.setDisable(semMunicao);
			if (semMunicao && temAtaqueAlternativo) {
				btnCoronhada.setSelected(true);
			} else {
				toggleNormal.setSelected(true);
			}
		} else {
			toggleFraco.setVisible(true);
			toggleFraco.setManaged(true);
			toggleNormal.setVisible(true);
			toggleNormal.setManaged(true);
			toggleForte.setVisible(true);
			toggleForte.setManaged(true);
			toggleFraco.setDisable(false);
			toggleNormal.setDisable(false);
			toggleForte.setDisable(false);
			boxRajada.setVisible(false);
			boxRajada.setManaged(false);

			StringBuilder desc = new StringBuilder();
			for (Arma a : armasSelecionadas) {
				if (desc.length() > 0) desc.append("\n");
				desc.append(a.getNome()).append(": ").append(a.getDescricao());
			}
			lblActionDesc.setText(desc.toString());
			toggleNormal.setSelected(true);
		}

		atualizarTextoModo();
	}

	private void gerarInputsDeDados() {
		this.criticoFoiRolado = false;
		this.criticoManualRolado = false;

		DiceInputsResult result = diceInputsBuilder.build(
				atorAtual,
				habilidadeSelecionada,
				fantasmaNobreSelecionado,
				isAtaqueBasico,
				this::atualizarEstimativaDano,
				val -> {
					if (habilidadeSelecionada instanceof QuebraOssos quebra) {
						boolean areaAntes = quebra.isArea();
						quebra.setOpcaoSelecionada(val);
						if (areaAntes != quebra.isArea()) {
							limparAlvosHover();
							areasNoMapa.clear();
							epicentroX = epicentroY = -1;
						}
						atualizarEstimativaDano();
						configurarBotaoAlvo();
					}
					if (habilidadeSelecionada instanceof PaletaDeCores paleta) paleta.setOpcaoSelecionada(val);
					if (habilidadeSelecionada instanceof ManipulacaoElemental manipulacao) manipulacao.setOpcaoSelecionada(val);
					if (habilidadeSelecionada instanceof Kamehameha kamehameha) {
						try {
							kamehameha.selecionarCarga(Integer.parseInt(val));
						} catch (NumberFormatException ignored) {
							kamehameha.selecionarCarga(0);
						}
						atualizarCustosExibidos();
						configurarBotaoAlvo();
						enviarTUPreview();
					}
					atualizarDescricaoPorOpcao(val);
					btnConfirmarAcao.setText(val.equalsIgnoreCase("Material") ? "ESCOLHER MATERIAL" : "CONFIRMAR AÇÃO");
				});

		this.inputDadoAtributo = result.inputDadoAtributo;
		this.inputsExtras = result.inputsExtras;
		this.toggleGroupOpcoes = result.toggleGroupOpcoes;
	}

	private void atualizarDescricaoPorOpcao(String escolha) {
		if (fantasmaNobreSelecionado instanceof InvocacaoSangrenta) {
			switch (escolha) {
				case "Golem" -> lblActionDesc.setText("Golem: Tanque robusto.\nVida: 1.25x | Dano: 0.5x\nCusto: 100TU / 2 Mana");
				case "Vigilante" -> lblActionDesc.setText("Vigilante: Entidade narrativa.\nSem combate direto.\nCusto: 500TU / 5 Mana");
				case "Ecos" -> lblActionDesc.setText("Ecos: Ataques rápidos com Sangramento (50%).\nVida: 0.75x | Dano: 0.75x\nCusto: 120TU / 2 Mana");
				case "Portador de Selo" -> lblActionDesc.setText("Portador: Concede +1 Mana por turno enquanto vivo.\nVida: 0.5x | Dano: 0.01x\nCusto: 80TU / 4 Mana");
				case "Tecelão" -> lblActionDesc.setText("Tecelão: Dano massivo a distância.\nVida: 0.5x | Dano: 1.5x\nCusto: 125TU / 3 Mana");
				case "Dominus Albus" -> lblActionDesc.setText("DOMINUS ALBUS: Entidade Suprema.\nBloqueia outras invocações.\nVida: 2.5x | Dano: 1.5x\nCusto: 50TU / 8 Mana");
				default -> {}
			}
		}
	}

	private int obterRolagemAtributoAtual() {
		if (inputDadoAtributo == null || inputDadoAtributo.getText().isEmpty()) return 0;
		try {
			return Integer.parseInt(inputDadoAtributo.getText().trim());
		} catch (Exception e) {
			return 0;
		}
	}

	private ModoAtaque obterModoAtaqueAtual() {
		if (!isAtaqueBasico) return ModoAtaque.NORMAL;
		if ("alternativo".equals(idModoAtual())) return ModoAtaque.CORONHADA;
		if (!"principal".equals(idModoAtual())) return ModoAtaque.NORMAL;
		if (toggleFraco.isSelected()) return ModoAtaque.FRACO;
		if (toggleForte.isSelected()) return ModoAtaque.FORTE;
		return ModoAtaque.NORMAL;
	}

	private int obterTirosExtrasAtuais() {
		if (!isAtaqueBasico || !boxRajada.isVisible()) return 0;
		return (int) sliderRajada.getValue();
	}

	private void configurarReservaGrandeRegente() {
		boolean ativo = podeUsarReservaGrandeRegente();
		boxGrandeRegente.setVisible(ativo);
		boxGrandeRegente.setManaged(ativo);
		if (!ativo) return;
		sliderGrandeRegente.setMin(0);
		sliderGrandeRegente.setMax(atorAtual == null ? 0 : atorAtual.getMovimentoRestanteTurno());
		sliderGrandeRegente.setValue(0);
		atualizarReservaGrandeRegente();
	}

	private int obterMovimentoReservadoGrandeRegente() {
		if (sliderGrandeRegente == null || !podeUsarReservaGrandeRegente()) return 0;
		return (int) Math.round(sliderGrandeRegente.getValue());
	}

	private boolean podeUsarReservaGrandeRegente() {
		if (atorAtual == null || !(atorAtual.getFantasmaNobre() instanceof GrandeRegente)) return false;
		return isAtaqueBasico || (habilidadeSelecionada != null && habilidadeSelecionada.getMultiplicadorDeDano() > 0);
	}

	public void atualizarReservaGrandeRegente() {
		if (sliderGrandeRegente == null || lblInfoGrandeRegente == null || !podeUsarReservaGrandeRegente()) return;
		int disponivel = atorAtual == null ? 0 : atorAtual.getMovimentoRestanteTurno();
		sliderGrandeRegente.setMax(disponivel);
		if (sliderGrandeRegente.getValue() > disponivel) sliderGrandeRegente.setValue(disponivel);
		int reservado = obterMovimentoReservadoGrandeRegente();
		int diametro = GrandeRegente.calcularDiametro(reservado);
		lblInfoGrandeRegente.setText(reservado + " quadrado(s): +" + (reservado * 10)
				+ "% dano, +" + (reservado * 5) + "% TU, Bola " + diametro + "x" + diametro + ".");
		atualizarEstimativaDano();
		atualizarCustosExibidos();
		enviarTUPreview();
	}

	@FXML
	private void onConfirmarAcaoClick() {
		if (atorAtual != null && atorAtual.isClone() && habilidadeSelecionada != null && !verificaSePrecisaAlvo()
				&& mainController != null) {
			mainController.executarAcaoClonesSemAlvo(habilidadeSelecionada, obterRolagemAtributoAtual());
			return;
		}

		AcaoMestreInput input;
		if (fantasmaNobreSelecionado != null) {
			input = new AcaoMestreInput(atorAtual, alvosNoMapa, fantasmaNobreSelecionado);
		} else {
			List<Personagem> alvosFinais = new ArrayList<>(alvosNoMapa);
			if (itemSelecionado != null && alvosFinais.isEmpty()) alvosFinais.add(atorAtual);
			input = new AcaoMestreInput(atorAtual, alvosFinais, habilidadeSelecionada);
			if (itemSelecionado != null) input.setItemSendoUsado(itemSelecionado);
		}
		if (podeUsarReservaGrandeRegente()) {
			input.setMovimentoReservado(obterMovimentoReservadoGrandeRegente());
		}

		if (toggleGroupOpcoes != null && toggleGroupOpcoes.getSelectedToggle() != null) {
			String opcao = (String) toggleGroupOpcoes.getSelectedToggle().getUserData();
			input.setOpcaoEscolhida(opcao);
			if (habilidadeSelecionada instanceof PaletaDeCores paleta) paleta.setOpcaoSelecionada(opcao);
			if (habilidadeSelecionada instanceof ManipulacaoElemental manipulacao) manipulacao.setOpcaoSelecionada(opcao);
		}

		if (habilidadeSelecionada instanceof AprimorarPocao && !resolverEscolhaAprimorarPocao(input)) return;
		if (habilidadeSelecionada instanceof ArremessarPocao && !resolverEscolhaArremessarPocao(input)) return;

		if (!areasNoMapa.isEmpty()) input.setAreasSelecionadas(areasNoMapa);
		else if (epicentroX != -1) input.setEpicentro(epicentroX, epicentroY);

		if (inputDadoAtributo != null && !inputDadoAtributo.getText().isEmpty()) {
			try {
				int rolagemBruta = Integer.parseInt(inputDadoAtributo.getText().trim());
				Atributo atr = DiceInputsBuilder.resolverAtributo(atorAtual, habilidadeSelecionada);
				int valorAtr = atorAtual.getAtributosFinais().getOrDefault(atr, 1);
				int valorSorte = atorAtual.getAtributosFinais().getOrDefault(Atributo.SORTE, 1);
				int rolagemFinal = DiceRoller.aplicarBonusRankESorte(rolagemBruta, valorAtr, valorSorte);
				input.adicionarResultadoDado("DADO_ATRIBUTO", rolagemFinal);
				input.adicionarResultadoDado("DADO_ATRIBUTO_NATURAL", rolagemBruta);
			} catch (Exception ignored) {}
		}

		for (Map.Entry<String, TextField> entry : inputsExtras.entrySet()) {
			if (!entry.getValue().getText().isEmpty()) {
				try {
					input.adicionarResultadoDado(entry.getKey(), Integer.parseInt(entry.getValue().getText().trim()));
				} catch (Exception ignored) {}
			}
		}

		if (isAtaqueBasico && HalfAngel.usaDadosAscensao(atorAtual)) {
			try {
				HalfAngel.prepararDadosAtaqueBasico(input);
			} catch (IllegalArgumentException erro) {
				labelPreviewAlvo.setVisible(true);
				labelPreviewAlvo.setManaged(true);
				labelPreviewAlvo.setText("Preencha os 3 dados da Ascensão.");
				return;
			}
		}

		if (criticoFoiRolado) input.setCriticoManual(criticoManualRolado);

		if (isAtaqueBasico) {
			input.setArmasSelecionadas(obterArmasSelecionadasAtaque());
			input.setModoAtaque(obterModoAtaqueAtual());
			input.setIdModoAtaque(idModoAtual());
			input.setMultiplicadoresPorAlvo(multiplicadoresPorAlvo);
			if (boxRajada.isVisible()) input.setTirosExtras((int) sliderRajada.getValue());
		}

		if (mainController == null) return;
		if (fantasmaNobreSelecionado != null) mainController.resolverAcaoFantasmaNobre(input);
		else if (itemSelecionado != null) mainController.resolverAcaoItem(input);
		else mainController.resolverAcaoDoMestre(input);
	}

	private boolean resolverEscolhaAprimorarPocao(AcaoMestreInput input) {
		List<String> opcoesPotions = new ArrayList<>();
		if (atorAtual.getInventario() != null) {
			for (String key : atorAtual.getInventario().getItensAgrupados().keySet()) {
				if (key.startsWith("PocaoAlquimica_") && !key.contains("_V2_")) opcoesPotions.add(key);
			}
		}
		if (opcoesPotions.isEmpty()) {
			Alert alert = new Alert(Alert.AlertType.WARNING);
			alert.setTitle("Aprimorar Poção");
			alert.setHeaderText("Nenhuma poção aprimorável.");
			alert.setContentText("Você não possui poções alquímicas básicas no inventário.");
			alert.showAndWait();
			return false;
		}
		Map<String, String> idToName = new HashMap<>();
		List<String> displayNames = new ArrayList<>();
		for (String id : opcoesPotions) {
			String displayName = formatarNomeOpcao(id);
			idToName.put(displayName, id);
			displayNames.add(displayName);
		}
		ChoiceDialog<String> choiceDialog = new ChoiceDialog<>(displayNames.get(0), displayNames);
		choiceDialog.setTitle("Aprimorar Poção");
		choiceDialog.setHeaderText("Selecione a poção do inventário para aprimorar:");
		choiceDialog.setContentText("Poção:");
		Optional<String> choiceResult = choiceDialog.showAndWait();
		if (choiceResult.isEmpty()) return false;
		input.setOpcaoEscolhida(idToName.get(choiceResult.get()));
		return true;
	}

	private boolean resolverEscolhaArremessarPocao(AcaoMestreInput input) {
		List<String> opcoesPotions = new ArrayList<>();
		if (atorAtual.getInventario() != null) {
			for (String key : atorAtual.getInventario().getItensAgrupados().keySet()) {
				Item item = mainController != null ? mainController.getItem(key) : null;
				if (isPocao(key, item)) opcoesPotions.add(key);
			}
		}
		if (opcoesPotions.isEmpty()) {
			Alert alert = new Alert(Alert.AlertType.WARNING);
			alert.setTitle("Arremessar Poção");
			alert.setHeaderText("Nenhuma poção disponível.");
			alert.setContentText("Você não possui poções no inventário para arremessar.");
			alert.showAndWait();
			return false;
		}
		Map<String, String> idToName = new HashMap<>();
		List<String> displayNames = new ArrayList<>();
		for (String id : opcoesPotions) {
			Item item = mainController != null ? mainController.getItem(id) : null;
			String displayName = item != null ? item.getNome() : formatarNomeOpcao(id);
			int count = atorAtual.getInventario().getItensAgrupados().getOrDefault(id, 1);
			String uniqueName = displayName + " (x" + count + ")";
			idToName.put(uniqueName, id);
			displayNames.add(uniqueName);
		}
		ChoiceDialog<String> choiceDialog = new ChoiceDialog<>(displayNames.get(0), displayNames);
		choiceDialog.setTitle("Arremessar Poção");
		choiceDialog.setHeaderText("Selecione a poção do inventário para arremessar:");
		choiceDialog.setContentText("Poção:");
		Optional<String> choiceResult = choiceDialog.showAndWait();
		if (choiceResult.isEmpty()) return false;
		input.setOpcaoEscolhida(idToName.get(choiceResult.get()));
		return true;
	}

	@FXML
	private void onRolarCriticoClick() {
		if (atorAtual == null) return;
		double rolagem = Math.random();
		boolean critico = rolagem < atorAtual.getTaxaCritica();

		this.criticoFoiRolado = true;
		this.criticoManualRolado = critico;

		lblCritResult.getStyleClass().removeAll("hud-result-banner-gold", "hud-result-banner-danger");
		if (critico) {
			lblCritResult.setText("CRÍTICO!");
			lblCritResult.getStyleClass().add("hud-result-banner-danger");
		} else {
			lblCritResult.setText("Normal");
		}
		atualizarEstimativaDano();
	}

	// --- ESTIMATIVA REALISTA DE DANO ---

	private void atualizarEstimativaDano() {
		if (atorAtual == null) return;

		int rolagem = 0;
		int rolagemBruta = 0;
		try {
			if (inputDadoAtributo != null && !inputDadoAtributo.getText().isEmpty()) {
				rolagemBruta = Integer.parseInt(inputDadoAtributo.getText().trim());
				Atributo atr = DiceInputsBuilder.resolverAtributo(atorAtual, habilidadeSelecionada);
				int valorAtr = atorAtual.getAtributosFinais().getOrDefault(atr, 1);
				int valorSorte = atorAtual.getAtributosFinais().getOrDefault(Atributo.SORTE, 1);
				rolagem = DiceRoller.aplicarBonusRankESorte(rolagemBruta, valorAtr, valorSorte);
			}
		} catch (Exception ignored) {}

		if (isAtaqueBasico && HalfAngel.usaDadosAscensao(atorAtual)) {
			AcaoMestreInput previa = new AcaoMestreInput(atorAtual, List.of(), (Habilidade) null);
			try {
				for (Atributo atributo : HalfAngel.ATRIBUTOS_ASCENSAO) {
					String chave = HalfAngel.chaveDadoAscensao(atributo);
					previa.adicionarResultadoDado(chave, Integer.parseInt(inputsExtras.get(chave).getText().trim()));
				}
				HalfAngel.prepararDadosAtaqueBasico(previa);
				rolagem = previa.getResultadoDado("DADO_ATRIBUTO");
				rolagemBruta = previa.getResultadoDado("DADO_ATRIBUTO_NATURAL");
			} catch (Exception erro) {
				labelEstimativaDano.setText("Informe os 3 dados");
				atualizarPreviewAlvos(0);
				return;
			}
		}

		CombatManager cm = mainController != null ? mainController.getCombatManager() : null;
		int dano = (cm != null)
				? cm.estimarDano(atorAtual, habilidadeSelecionada, null, rolagem, rolagemBruta, 0)
				: 0;

		double modVisual = 1.0;
		if (isAtaqueBasico) {
			List<Arma> armasSelecionadas = obterArmasSelecionadasAtaque();
			Arma arma = armasSelecionadas.isEmpty() ? atorAtual.getArmaEquipada() : armasSelecionadas.get(0);
			if ("alternativo".equals(idModoAtual()) && arma != null) modVisual = arma.getMultiplicadorAtaqueAlternativoBasico();
			else if (toggleFraco.isSelected()) modVisual = 0.75;
			else if (toggleForte.isSelected()) modVisual = 1.25;
			ModoAtaqueArma modo = modoConfigurado(arma);
			if (modo != null) {
				modVisual *= modo.multiplicador();
				if (modo.areas().size() == 1) modVisual *= modo.areas().getFirst().multiplicador();
			}
		}

		int danoFinal = (int) Math.round(dano * modVisual);
		if (podeUsarReservaGrandeRegente()) {
			danoFinal = (int) Math.round(danoFinal * (1.0 + 0.10 * obterMovimentoReservadoGrandeRegente()));
		}

		if (criticoFoiRolado && criticoManualRolado) {
			danoFinal = (int) Math.round(danoFinal * (1 + atorAtual.getDanoCritico()));
			labelEstimativaDano.setText("Dano Base (CRIT): " + danoFinal);
			labelEstimativaDano.getStyleClass().remove("hud-value-positive");
			labelEstimativaDano.getStyleClass().add("hud-value-tu");
		} else {
			labelEstimativaDano.setText("Dano Base: " + danoFinal);
			labelEstimativaDano.getStyleClass().remove("hud-value-tu");
			if (!labelEstimativaDano.getStyleClass().contains("hud-value-positive")) {
				labelEstimativaDano.getStyleClass().add("hud-value-positive");
			}
		}

		atualizarPreviewAlvos(danoFinal);
	}

	private void atualizarPreviewAlvos(int danoBase) {
		if (alvosNoMapa == null || alvosNoMapa.isEmpty()) {
			labelPreviewAlvo.setVisible(false);
			labelPreviewAlvo.setManaged(false);
			if (tooltipAlvosMultiplos != null) {
				Tooltip.uninstall(damagePreviewBox, tooltipAlvosMultiplos);
			}
			return;
		}

		List<Arma> armas = obterArmasSelecionadasAtaque();
		Arma armaPrincipal = armas.isEmpty() ? atorAtual.armaParaHabilidade(habilidadeSelecionada) : armas.get(0);
		ModoAtaqueArma modo = modoConfigurado(armaPrincipal);
		Map<Personagem, Double> porArea = modo != null && modo.areas().size() > 1 ? multiplicadoresPorAlvo : Map.of();
		CombatManager cm = mainController != null ? mainController.getCombatManager() : null;
		List<TurnHudPreviewCalculator.TargetDamagePreview> previews =
				TurnHudPreviewCalculator.calcularDanoRealistaAlvos(
						atorAtual, habilidadeSelecionada, armaPrincipal, danoBase,
						alvosNoMapa, obterEstadoCombateAtual(), cm, porArea);

		if (previews.isEmpty()) {
			labelPreviewAlvo.setVisible(false);
			labelPreviewAlvo.setManaged(false);
			return;
		}

		labelPreviewAlvo.setVisible(true);
		labelPreviewAlvo.setManaged(true);

		if (previews.size() == 1) {
			TurnHudPreviewCalculator.TargetDamagePreview p = previews.get(0);
			labelPreviewAlvo.setText("Alvo: " + p.alvo().getNome() + " → ~" + p.danoTotal() + " real (" + p.resumoMitigacao() + ")");
			instalarTooltipTabelaAlvos(danoBase, previews);
		} else {
			labelPreviewAlvo.setText(previews.size() + " alvos selecionados (passe o mouse)");
			instalarTooltipTabelaAlvos(danoBase, previews);
		}
	}

	private void instalarTooltipTabelaAlvos(int danoBase, List<TurnHudPreviewCalculator.TargetDamagePreview> previews) {
		StringBuilder sb = new StringBuilder();
		sb.append("Dano Base: ").append(danoBase).append("\n");
		for (TurnHudPreviewCalculator.TargetDamagePreview p : previews) {
			sb.append(p.alvo().getNome()).append(" → ~").append(p.danoTotal());
			if (p.impactos() > 1) sb.append(" (").append(p.impactos()).append("x)");
			if (p.danoEmEscudo() > 0 && p.danoEmHP() > 0) {
				sb.append(" [Escudo: ").append(p.danoEmEscudo()).append(" | HP: ").append(p.danoEmHP()).append("]");
			} else if (p.danoEmEscudo() > 0) {
				sb.append(" [absorvido por escudo]");
			}
			sb.append(" • ").append(p.resumoMitigacao()).append("\n");
		}
		if (tooltipAlvosMultiplos == null) {
			tooltipAlvosMultiplos = new Tooltip();
			tooltipAlvosMultiplos.setShowDelay(Duration.millis(120));
			Tooltip.install(damagePreviewBox, tooltipAlvosMultiplos);
		}
		tooltipAlvosMultiplos.setText(sb.toString().trim());
	}

	private void atualizarTextoModo() {
		List<Arma> armasSelecionadas = obterArmasSelecionadasAtaque();
		Arma arma = armasSelecionadas.isEmpty() ? (atorAtual != null ? atorAtual.getArmaEquipada() : null)
				: armasSelecionadas.get(0);
		if (arma instanceof br.com.dantesrpg.model.armas.unicas.MachadoJotunbani machado && atorAtual != null) {
			machado.vincularPortador(atorAtual);
		}
		boolean intensidade = !boxModosAtaque.isVisible() || "principal".equals(idModoAtual());
		boxIntensidade.setVisible(intensidade);
		boxIntensidade.setManaged(intensidade);
		ModoAtaqueArma modo = modoConfigurado(arma);
		if ("alternativo".equals(idModoAtual()) && arma != null) {
			lblInfoModo.setText(arma.getNomeAtaqueAlternativoBasico() + ": " + arma.getDescricaoAtaqueAlternativoBasico());
		} else if (modo != null && atorAtual.isClone()) {
			lblInfoModo.setText("Ataque coordenado • um alvo por clone");
		} else if (modo != null && !"principal".equals(modo.id())) {
			String resumo = modo.areas().stream().map(area -> area.tipoAlvo().name().toLowerCase(java.util.Locale.ROOT)
					.replace('_', ' ') + " (" + area.alcance() + ") ×" + area.multiplicador())
					.collect(java.util.stream.Collectors.joining(" + "));
			lblInfoModo.setText(modo.descricao().isBlank() ? resumo : modo.descricao());
		} else if (toggleFraco.isSelected()) lblInfoModo.setText("0.75x Dano, -20% TU");
		else if (toggleForte.isSelected()) lblInfoModo.setText("1.25x Dano, +20% TU, +1 Alcance");
		else lblInfoModo.setText("Dano Normal, TU Normal");
		if (modo != null && atorAtual.getManaAtual() < obterCustoManaAtual()) {
			lblInfoModo.setText("Mana insuficiente para " + modo.nome());
		}

		atualizarCustosExibidos();
		enviarTUPreview();
	}

	private void estilizarBotaoAba(Button btn, boolean ativo) {
		btn.getStyleClass().remove("hud-tab-active");
		if (ativo) btn.getStyleClass().add("hud-tab-active");
	}

	private Habilidade criarHabilidadeSelecaoAtaqueBasico() {
		List<Arma> armasSelecionadas = obterArmasSelecionadasAtaque();
		Arma arma = armasSelecionadas.isEmpty() ? atorAtual.getArmaEquipada() : armasSelecionadas.get(0);
		if (arma instanceof br.com.dantesrpg.model.armas.unicas.MachadoJotunbani machado && atorAtual != null) {
			machado.vincularPortador(atorAtual);
		}
		ModoAtaqueArma modo = arma == null ? null : arma.getModoAtaque(idModoAtual());
		List<AreaAtaque> originais = modo == null
				? List.of(new AreaAtaque(TipoAlvo.INDIVIDUAL, 0, 1, 0, List.of(0))) : modo.areas();
		int bonus = obterModoAtaqueAtual() == ModoAtaque.FORTE ? 1 : 0;
		int diametro = podeUsarReservaGrandeRegente()
				? GrandeRegente.calcularDiametro(obterMovimentoReservadoGrandeRegente()) : 0;
		List<AreaAtaque> areas = originais.stream().map(a -> new AreaAtaque(a.tipoAlvo(),
				diametro > 0 && a.tipoAlvo().isFormatoAreaComEpicentro() ? diametro : a.tamanhoArea(),
				a.alcance() + bonus, a.anguloGraus(), a.angulosDesvio(), a.multiplicador(), a.limiteAlvos())).toList();
		AreaAtaque primeira = areas.getFirst();
		int alcance = areas.stream().mapToInt(AreaAtaque::alcance).max().orElseThrow();
		boolean configurado = modo != null && !modo.legado();
		boolean coordenado = configurado && atorAtual.isClone();
		TipoAlvo tipo = coordenado ? TipoAlvo.INDIVIDUAL : primeira.tipoAlvo();
		return new Habilidade("Ataque Basico", "", TipoHabilidade.ATIVA, 0, 0, 0, tipo,
				primeira.tamanhoArea(), 0, 0, null) {
			@Override public int getAlcanceMaximo() { return alcance; }
			@Override public int getAnguloCone() { return primeira.anguloGraus(); }
			@Override public int getNumeroDeAlvos() { return modo == null ? 1 : Math.max(1, modo.numeroAlvos()); }
			@Override public boolean permiteRepetirAlvo() { return modo == null || modo.permiteRepetirAlvo(); }
			@Override public List<Integer> getAngulosDesvio() { return primeira.angulosDesvio(); }
			@Override public List<AreaAtaque> getAreasAtaque() {
				return configurado && !coordenado ? areas : List.of();
			}
			@Override public void executar(Personagem c, List<Personagem> a, EstadoCombate es, CombatManager m) {}
		};
	}

	private Habilidade criarHabilidadeSelecaoComGrandeRegente(Habilidade origem) {
		Habilidade origemSelecao = origem;
		if (origem instanceof PaletaDeCores paleta) {
			String opcao = paleta.getOpcaoSelecionada();
			if (toggleGroupOpcoes != null && toggleGroupOpcoes.getSelectedToggle() != null) {
				opcao = (String) toggleGroupOpcoes.getSelectedToggle().getUserData();
				paleta.setOpcaoSelecionada(opcao);
			}
			final String corSelecionada = opcao != null ? opcao : PaletaDeCores.VERMELHO;
			final TipoAlvo tipoCor = switch (corSelecionada) {
				case PaletaDeCores.AMARELO -> TipoAlvo.AREA_QUADRADA;
				case PaletaDeCores.PRETO -> TipoAlvo.LINHA;
				default -> TipoAlvo.INDIVIDUAL;
			};
			final int tamanhoCor = corSelecionada.equals(PaletaDeCores.AMARELO) ? 3 : 0;
			final int alcanceCor = corSelecionada.equals(PaletaDeCores.PRETO) ? 4 : 3;
			final double multiplicadorCor = corSelecionada.equals(PaletaDeCores.PRETO) ? 0.75 : 0.0;
			origemSelecao = new Habilidade(paleta.getNome(), paleta.getDescricao(), paleta.getTipo(),
					paleta.getCustoMana(), paleta.getCustoTU(), paleta.getNivelNecessario(), tipoCor,
					tamanhoCor, multiplicadorCor, paleta.getTicksDeDano(), paleta.getEfeitosAplicados()) {
				@Override public int getAlcanceMaximo() { return alcanceCor; }
				@Override public boolean afetaInimigos() { return paleta.afetaInimigos(); }
				@Override public boolean afetaAliados() { return paleta.afetaAliados(); }
				@Override public boolean afetaSiMesmo() { return paleta.afetaSiMesmo(); }
				@Override public boolean ignoraParedes() { return paleta.ignoraParedes(); }
				@Override public void executar(Personagem c, List<Personagem> a, EstadoCombate es, CombatManager m) {}
			};
		}
		if (origem instanceof ManipulacaoElemental manipulacao) {
			String opcao = manipulacao.getOpcaoSelecionada();
			if (toggleGroupOpcoes != null && toggleGroupOpcoes.getSelectedToggle() != null) {
				opcao = (String) toggleGroupOpcoes.getSelectedToggle().getUserData();
				manipulacao.setOpcaoSelecionada(opcao);
			}
			final TipoAlvo tipoManipulacao = manipulacao.getTipoAlvo();
			final int tamanhoManipulacao = manipulacao.getTamanhoArea();
			final int alcanceManipulacao = manipulacao.getAlcanceMaximo();
			final double multiplicadorManipulacao = manipulacao.getMultiplicadorDeDano();
			final int custoTUManipulacao = manipulacao.getCustoTUModificado(atorAtual);
			origemSelecao = new Habilidade(manipulacao.getNome(), manipulacao.getDescricao(), manipulacao.getTipo(),
					manipulacao.getCustoMana(), custoTUManipulacao, manipulacao.getNivelNecessario(), tipoManipulacao,
					tamanhoManipulacao, multiplicadorManipulacao, manipulacao.getTicksDeDano(),
					manipulacao.getEfeitosAplicados()) {
				@Override public int getAlcanceMaximo() { return alcanceManipulacao; }
				@Override public boolean afetaInimigos() { return manipulacao.afetaInimigos(); }
				@Override public boolean afetaAliados() { return manipulacao.afetaAliados(); }
				@Override public boolean afetaSiMesmo() { return manipulacao.afetaSiMesmo(); }
				@Override public boolean ignoraParedes() { return manipulacao.ignoraParedes(); }
				@Override public void executar(Personagem c, List<Personagem> a, EstadoCombate es, CombatManager m) {}
			};
		}

		if (!podeUsarReservaGrandeRegente() || !origemSelecao.getTipoAlvoEfetivo().isFormatoAreaComEpicentro()) {
			return origemSelecao;
		}
		int diametro = GrandeRegente.calcularDiametro(obterMovimentoReservadoGrandeRegente());
		final Habilidade origemFinal = origemSelecao;
		return new Habilidade(origemFinal.getNome(), origemFinal.getDescricao(), origemFinal.getTipo(),
				origemFinal.getCustoMana(), origemFinal.getCustoTUModificado(atorAtual), origemFinal.getNivelNecessario(),
				origemFinal.getTipoAlvo(), diametro, origemFinal.getMultiplicadorDeDano(),
				origemFinal.getTicksDeDano(), origemFinal.getEfeitosAplicados()) {
			@Override public int getAlcanceMaximo() { return origemFinal.getAlcanceMaximo(); }
			@Override public TipoAlvo getSubtipoArea() { return origemFinal.getSubtipoArea(); }
			@Override public int getNumeroDeAreas() { return origemFinal.getNumeroDeAreas(); }
			@Override public int getNumeroDeAlvos() { return origemFinal.getNumeroDeAlvos(); }
			@Override public int getForcaEmpuxo() { return origemFinal.getForcaEmpuxo(); }
			@Override public int getAnguloCone() { return origemFinal.getAnguloCone(); }
			@Override public boolean ignoraParedes() { return origemFinal.ignoraParedes(); }
			@Override public boolean afetaInimigos() { return origemFinal.afetaInimigos(); }
			@Override public boolean afetaAliados() { return origemFinal.afetaAliados(); }
			@Override public boolean afetaSiMesmo() { return origemFinal.afetaSiMesmo(); }
			@Override public void executar(Personagem c, List<Personagem> a, EstadoCombate es, CombatManager m) {}
		};
	}

	@FXML
	private void onSelecionarAlvoClick() {
		if (mainController == null) return;

		Habilidade habilidadeParaExecutar = habilidadeSelecionada;
		Habilidade habilidadeParaSelecionar = null;

		if (isAtaqueBasico) {
			habilidadeParaExecutar = null;
			habilidadeParaSelecionar = criarHabilidadeSelecaoAtaqueBasico();
		} else if (habilidadeSelecionada != null) {
			if (habilidadeSelecionada instanceof PaletaDeCores paleta
					&& toggleGroupOpcoes != null && toggleGroupOpcoes.getSelectedToggle() != null) {
				paleta.setOpcaoSelecionada((String) toggleGroupOpcoes.getSelectedToggle().getUserData());
			}
			if (habilidadeSelecionada instanceof ManipulacaoElemental manipulacao
					&& toggleGroupOpcoes != null && toggleGroupOpcoes.getSelectedToggle() != null) {
				manipulacao.setOpcaoSelecionada((String) toggleGroupOpcoes.getSelectedToggle().getUserData());
			}
			habilidadeParaSelecionar = criarHabilidadeSelecaoComGrandeRegente(habilidadeSelecionada);
		} else if (fantasmaNobreSelecionado != null) {
			FantasmaNobre fnRef = fantasmaNobreSelecionado;
			final int tamanhoArea = fnRef instanceof GrandeRegente
					? GrandeRegente.calcularDiametro(obterMovimentoReservadoGrandeRegente())
					: fnRef.getTamanhoArea();
			habilidadeParaSelecionar = new Habilidade(fnRef.getNome(), "", TipoHabilidade.ATIVA, 0, 0, 0,
					fnRef.getTipoAlvo(), tamanhoArea, 0, 0, null) {
				@Override public int getAlcanceMaximo() { return fnRef.getAlcanceMaximo(); }
				@Override public TipoAlvo getSubtipoArea() { return fnRef.getSubtipoArea(); }
				@Override public int getNumeroDeAreas() { return fnRef.getNumeroDeAreas(); }
				@Override public boolean ignoraParedes() {
					return fnRef instanceof br.com.dantesrpg.model.fantasmasnobres.AArteDoCaos ca
							&& ca.ignoraParedes();
				}
				@Override public void executar(Personagem c, List<Personagem> a, EstadoCombate es, CombatManager m) {}
			};
		}

		if (atorAtual != null && atorAtual.isClone() && habilidadeParaSelecionar != null) {
			mainController.iniciarAtaqueSquad(habilidadeParaExecutar, habilidadeParaSelecionar,
					obterRolagemAtributoAtual(), obterModoAtaqueAtual(), obterTirosExtrasAtuais());
		} else if (habilidadeParaSelecionar != null) {
			mainController.iniciarSelecaoDeAlvo(habilidadeParaSelecionar, atorAtual);
		}

		btnConfirmarAcao.getScene().getWindow().hide();
	}

	public void adicionarAlvos(List<Personagem> alvos) {
		atualizarAlvos(alvos, Map.of());
	}

	public void preverImpactosArma(Map<Personagem, Double> impactos) {
		atualizarAlvos(new ArrayList<>(impactos.keySet()), impactos);
		btnConfirmarAcao.setDisable(true);
	}

	private void atualizarAlvos(List<Personagem> alvos, Map<Personagem, Double> impactos) {
		multiplicadoresPorAlvo = Map.copyOf(impactos);
		this.alvosNoMapa = alvos == null ? new ArrayList<>() : new ArrayList<>(alvos);
		btnSelecionarAlvo.setText("Alvos: " + this.alvosNoMapa.size());
		if (!btnSelecionarAlvo.getStyleClass().contains("hud-target-btn-ready")) {
			btnSelecionarAlvo.getStyleClass().add("hud-target-btn-ready");
		}
		btnConfirmarAcao.setDisable(isAtaqueBasico && atorAtual.getManaAtual() < obterCustoManaAtual());
		atualizarEstimativaDano();
	}

	public void adicionarAlvosArea(List<Personagem> alvos, int x, int y) {
		adicionarAlvosArea(alvos, x, y, Map.of());
	}

	public void adicionarAlvosArea(List<Personagem> alvos, int x, int y, Map<Personagem, Double> impactos) {
		this.epicentroX = x;
		this.epicentroY = y;
		this.areasNoMapa = new ArrayList<>(List.of(new AcaoMestreInput.AreaSelecionada(
				new CoordenadaMapa(x, y), alvos)));
		atualizarAlvos(alvos, impactos);
	}

	public void adicionarAlvosMultiArea(List<AcaoMestreInput.AreaSelecionada> areas) {
		multiplicadoresPorAlvo = Map.of();
		this.areasNoMapa = areas == null ? new ArrayList<>() : new ArrayList<>(areas);
		this.alvosNoMapa = new ArrayList<>();
		for (AcaoMestreInput.AreaSelecionada area : this.areasNoMapa) {
			this.alvosNoMapa.addAll(area.alvos());
		}
		if (this.areasNoMapa.isEmpty()) {
			this.epicentroX = -1;
			this.epicentroY = -1;
		} else {
			this.epicentroX = this.areasNoMapa.get(0).epicentro().x();
			this.epicentroY = this.areasNoMapa.get(0).epicentro().y();
		}
		btnSelecionarAlvo.setText("Áreas: " + this.areasNoMapa.size() + " | impactos: " + this.alvosNoMapa.size());
		if (!btnSelecionarAlvo.getStyleClass().contains("hud-target-btn-ready")) {
			btnSelecionarAlvo.getStyleClass().add("hud-target-btn-ready");
		}
		btnConfirmarAcao.setDisable(false);
		atualizarEstimativaDano();
	}

	public void adicionarAlvo(Personagem alvo) {
		if (alvo == null) return;
		multiplicadoresPorAlvo = Map.of();
		this.alvosNoMapa.clear();
		this.areasNoMapa.clear();
		this.epicentroX = -1;
		this.epicentroY = -1;
		this.alvosNoMapa.add(alvo);
		btnSelecionarAlvo.setText("Alvo: " + alvo.getNome());
		if (!btnSelecionarAlvo.getStyleClass().contains("hud-target-btn-ready")) {
			btnSelecionarAlvo.getStyleClass().add("hud-target-btn-ready");
		}
		btnConfirmarAcao.setDisable(isAtaqueBasico && atorAtual.getManaAtual() < obterCustoManaAtual());
		atualizarEstimativaDano();
	}

	public void limparAlvosHover() {
		multiplicadoresPorAlvo = Map.of();
		this.alvosNoMapa.clear();
		btnSelecionarAlvo.setText("Selecionar Alvo (Mapa)");
		btnSelecionarAlvo.getStyleClass().remove("hud-target-btn-ready");
		if (verificaSePrecisaAlvo()) btnConfirmarAcao.setDisable(true);
		atualizarEstimativaDano();
	}

	public void configurarConfirmacaoSquad(int qtdAtaques) {
		mostrarModoInspetor(ModoInspetor.ACAO);
		lblActionTitle.setText("Ataque Coordenado");
		lblActionDesc.setText(qtdAtaques + " clones posicionados e mirando.");
		attackOptionsBox.setVisible(false);
		attackOptionsBox.setManaged(false);
		diceRollRow.setVisible(false);
		diceRollRow.setManaged(false);
		diceInputsBox.getChildren().clear();
		btnConfirmarAcao.setText("EXECUTAR SQUAD");
		btnConfirmarAcao.setDisable(false);
		btnConfirmarAcao.setOnAction(e -> {
			if (mainController != null) mainController.executarAtaqueSquadFinal();
			btnConfirmarAcao.setOnAction(ev -> onConfirmarAcaoClick());
		});
	}

	@FXML
	private void onDetalhesClick() {
		boolean abrirAtributos = !detailedAttributesScrollPane.isVisible();
		detailedAttributesScrollPane.setVisible(abrirAtributos);
		detailedAttributesScrollPane.setManaged(abrirAtributos);
		effectsSection.setVisible(!abrirAtributos);
		effectsSection.setManaged(!abrirAtributos);

		if (abrirAtributos) {
			btnDetalhes.setText("Ver Efeitos Ativos");
			preencherAtributosDetalhados();
		} else {
			btnDetalhes.setText("Atributos");
		}
	}

	private void resetarDrawerAtributos() {
		detailedAttributesScrollPane.setVisible(false);
		detailedAttributesScrollPane.setManaged(false);
		effectsSection.setVisible(true);
		effectsSection.setManaged(true);
		btnDetalhes.setText("Atributos");
	}

	// --- DELEGAÇÃO AO CharacterInfoRenderer ---

	private void preencherAtributosDetalhados() {
		characterInfoRenderer.renderDetailedAttributes(atorAtual);
	}

	private void atualizarInfoPersonagem() {
		characterInfoRenderer.renderInfo(atorAtual, obterEstadoCombateAtual());
		renderizarMunicaoEquipadas();
	}

	private EstadoCombate obterEstadoCombateAtual() {
		if (mainController != null && mainController.getEstadoCombate() != null) {
			return mainController.getEstadoCombate();
		}
		return estadoFallback;
	}

	private void renderizarMunicaoEquipadas() {
		municaoContainer.getChildren().clear();
		if (atorAtual == null) return;

		List<Arma> armasComMunicao = atorAtual.getArmasEquipadas().stream()
				.filter(Arma::isRequerMunicao)
				.toList();

		if (armasComMunicao.isEmpty()) {
			return;
		}

		for (Arma arma : armasComMunicao) {
			Label nomeArma = new Label(arma.getNome());
			nomeArma.getStyleClass().addAll("hud-section-label", "hud-small-label");

			ProgressBar barra = new ProgressBar(calcularProgressoMunicao(arma));
			barra.setPrefWidth(72);
			barra.getStyleClass().addAll("hud-vital-bar", "hud-mp-bar");

			Label contador = new Label(arma.getMunicaoAtual() + "/" + arma.getMunicaoMaxima());
			contador.getStyleClass().addAll("hud-value-mana", "hud-small-label");

			HBox linha = new HBox(6, barra, contador);
			linha.setAlignment(Pos.CENTER_LEFT);
			VBox pill = new VBox(2, nomeArma, linha);
			pill.getStyleClass().add("hud-ammo-pill");
			municaoContainer.getChildren().add(pill);
		}
	}

	private double calcularProgressoMunicao(Arma arma) {
		if (arma.getMunicaoMaxima() <= 0) return 0;
		return Math.max(0.0, Math.min(1.0, (double) arma.getMunicaoAtual() / arma.getMunicaoMaxima()));
	}

	private String formatarNumero(double valor) {
		if (valor >= 1000) return String.format("%.1fk", valor / 1000.0).replace(",", ".");
		return String.format("%.0f", valor);
	}

	private static String formatarNomeOpcao(String opt) {
		if (opt != null && opt.startsWith("PocaoAlquimica_")) {
			String[] parts = opt.split("_");
			if (parts.length >= 3) return parts[1] + " (IS: " + parts[2] + ")";
		}
		return opt;
	}

	private static boolean isPocao(String key, Item item) {
		if (key == null) return false;
		if (key.startsWith("PocaoAlquimica_")) return true;
		if (item == null) return false;
		String k = key.toLowerCase();
		String n = item.getNome().toLowerCase();
		return k.contains("pocao") || k.contains("poção")
				|| n.contains("pocao") || n.contains("poção")
				|| n.contains("seringa") || n.contains("antídoto") || n.contains("antidoto")
				|| n.contains("tônico") || n.contains("tonico")
				|| n.contains("bálsamo") || n.contains("balsamo")
				|| n.contains("soro") || n.contains("água benta") || n.contains("agua benta");
	}
}
