package br.com.dantesrpg.controller.hud;

import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.FantasmaNobre;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.habilidades.boss.GravityPunch;
import br.com.dantesrpg.model.habilidades.classe.AngryAgain;
import br.com.dantesrpg.model.habilidades.classe.JusticaDourada;
import br.com.dantesrpg.model.habilidades.classe.KickTheChair;
import br.com.dantesrpg.model.habilidades.classe.PoisonWasTheCure;
import br.com.dantesrpg.model.habilidades.classe.SeekAndDestroy;
import br.com.dantesrpg.model.habilidades.fantasmasnobres.DancaMetamoru;
import br.com.dantesrpg.model.racas.HalfAngel;
import br.com.dantesrpg.model.util.DiceRoller;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * Constrói os módulos dinâmicos de rolagem de atributo, dados exclusivos de habilidade/domínio/arma
 * e opções configuráveis dentro do Inspetor da Ação (sem estilos inline hardcoded).
 */
public class DiceInputsBuilder {

	public static class DiceInputsResult {
		public final TextField inputDadoAtributo;
		public final Map<String, TextField> inputsExtras;
		public final int tipoDado;
		public final ToggleGroup toggleGroupOpcoes;

		public DiceInputsResult(TextField inputDadoAtributo, Map<String, TextField> inputsExtras,
				int tipoDado, ToggleGroup toggleGroupOpcoes) {
			this.inputDadoAtributo = inputDadoAtributo;
			this.inputsExtras = inputsExtras;
			this.tipoDado = tipoDado;
			this.toggleGroupOpcoes = toggleGroupOpcoes;
		}
	}

	private final VBox diceInputsBox;
	private final HBox diceRollRow;
	private final VBox mainRollInputSlot;
	private final Label lblDiceType;
	private final Label lblCritRate;
	private final Label lblCritResult;

	public DiceInputsBuilder(VBox diceInputsBox, HBox diceRollRow, VBox mainRollInputSlot,
			Label lblDiceType, Label lblCritRate, Label lblCritResult) {
		this.diceInputsBox = diceInputsBox;
		this.diceRollRow = diceRollRow;
		this.mainRollInputSlot = mainRollInputSlot;
		this.lblDiceType = lblDiceType;
		this.lblCritRate = lblCritRate;
		this.lblCritResult = lblCritResult;
	}

	public DiceInputsResult build(Personagem ator, Habilidade hab, FantasmaNobre fn,
			boolean isBasicAttack, Runnable onEstimateChange, Consumer<String> onOpcaoChanged) {

		diceInputsBox.getChildren().clear();
		mainRollInputSlot.getChildren().clear();
		diceRollRow.setVisible(false);
		diceRollRow.setManaged(false);

		Map<String, TextField> inputsExtras = new HashMap<>();
		TextField inputDadoAtributo = null;
		int tipoDado = 20;
		ToggleGroup toggleGroupOpcoes = null;

		// --- 1. Rolagem principal (Ascensão 3 dados OU dado único de atributo) ---
		if (isBasicAttack && HalfAngel.usaDadosAscensao(ator)) {
			adicionarDadosAscensao(ator, inputsExtras, onEstimateChange);
			ativarLinhaRolagemPrincipal(ator, "Ascensão (FOR + INS + SAG)");
		} else if (precisaDadoAtributo(isBasicAttack, hab)) {
			Atributo atr = resolverAtributo(ator, hab);
			int valorAtr = ator.getAtributosFinais().getOrDefault(atr, 1);
			tipoDado = DiceRoller.getTipoDado(valorAtr);
			inputDadoAtributo = construirModuloDadoPrincipal(ator, atr, valorAtr, tipoDado, onEstimateChange);
			ativarLinhaRolagemPrincipal(ator, "Rolagem " + atr.name() + " (d" + tipoDado + ")");
		}

		// --- 2. Painel especial: Domínio Idle Death Gamble (3d3 horizontal + banner) ---
		if (ator.getEfeitosAtivos().containsKey("Domínio: Idle Death Gamble")) {
			adicionarPainelIdleDeathGamble(ator, inputsExtras, onEstimateChange);
		}

		// --- 3. Dados exclusivos por habilidade ---
		if (hab != null) {
			adicionarInputsEspecificosHabilidade(hab.getNome(), ator, inputsExtras, onEstimateChange);
			if ("Justiça Dourada".equals(hab.getNome())) {
				adicionarPainelJusticaDourada(ator, inputsExtras, onEstimateChange);
			}
		}

		// --- 4. Input especial: arma Terrore ---
		if (ator.getArmaEquipada() != null && "Terrore".equals(ator.getArmaEquipada().getNome())) {
			adicionarModuloDadoExtra("DADO_MEDO_D7", "Arma Terrore — Dado do Medo (1d7)", 7,
					inputsExtras, onEstimateChange,
					val -> "Medo: [" + val + "] (Crítico se igual ao ID do alvo)");
		}

		// --- 5. Opções configuráveis (habilidade OU fantasma nobre) ---
		List<String> listaOpcoes = null;
		if (hab != null) listaOpcoes = hab.getOpcoesSelection();
		else if (fn != null) listaOpcoes = fn.getOpcoesSelection();

		if (listaOpcoes != null && !listaOpcoes.isEmpty()) {
			ToggleGroup group = new ToggleGroup();
			toggleGroupOpcoes = group;
			Node seletor;
			if (hab instanceof GravityPunch) {
				seletor = criarRosaDosVentos(group, listaOpcoes);
			} else {
				FlowPane flow = new FlowPane(6, 6);
				flow.setPrefWrapLength(360);
				for (String opt : listaOpcoes) {
					ToggleButton tb = new ToggleButton(formatarNomeOpcao(opt));
					tb.setToggleGroup(group);
					tb.setUserData(opt);
					tb.getStyleClass().add("hud-option-chip");
					flow.getChildren().add(tb);
				}
				seletor = flow;
			}

			if (onOpcaoChanged != null) {
				group.selectedToggleProperty().addListener((obs, oldT, newT) -> {
					if (newT != null) onOpcaoChanged.accept((String) newT.getUserData());
				});
			}
			group.getToggles().get(0).setSelected(true);

			Label lblHeader = new Label("Configurar Ação");
			lblHeader.getStyleClass().add("hud-module-title");
			VBox cardOpcoes = new VBox(8, lblHeader, seletor);
			cardOpcoes.getStyleClass().add("hud-module-card");
			diceInputsBox.getChildren().add(cardOpcoes);
		}

		return new DiceInputsResult(inputDadoAtributo, inputsExtras, tipoDado, toggleGroupOpcoes);
	}

	// ========== PRIVADOS ==========

	private void ativarLinhaRolagemPrincipal(Personagem ator, String tituloRolagem) {
		diceRollRow.setVisible(true);
		diceRollRow.setManaged(true);
		lblDiceType.setText(tituloRolagem);
		lblCritRate.setText(String.format("Taxa Crítica: %.1f%%", ator.getTaxaCritica() * 100));
		lblCritResult.setText("—");
		lblCritResult.getStyleClass().removeAll("hud-result-banner-gold", "hud-result-banner-danger");
	}

	private TextField construirModuloDadoPrincipal(Personagem ator, Atributo atr, int valorAtr, int tipoDado,
			Runnable onEstimateChange) {
		TextField input = new TextField();
		input.setPromptText("1 a " + tipoDado);
		input.getStyleClass().add("hud-input-field");
		input.setPrefWidth(72);

		Button btnRodar = new Button("Rodar");
		btnRodar.getStyleClass().addAll("hud-tactical-button", "hud-tactical-primary");

		Label lblResultado = new Label("—");
		lblResultado.getStyleClass().add("hud-dice-final-pill");
		lblResultado.setMinWidth(76);
		lblResultado.setAlignment(Pos.CENTER);

		input.textProperty().addListener((o, ov, nv) -> {
			if (nv == null || nv.isBlank()) {
				lblResultado.setText("—");
			} else {
				try {
					int bruta = Integer.parseInt(nv.trim());
					int valorSorte = ator.getAtributosFinais().getOrDefault(Atributo.SORTE, 1);
					int finalCalc = DiceRoller.aplicarBonusRankESorte(bruta, valorAtr, valorSorte);
					lblResultado.setText(bruta + " ➔ " + finalCalc);
				} catch (NumberFormatException e) {
					lblResultado.setText("—");
				}
			}
			onEstimateChange.run();
		});

		btnRodar.setOnAction(e -> input.setText(String.valueOf(DiceRoller.rolarDado(tipoDado))));

		HBox linha = new HBox(8, input, btnRodar, lblResultado);
		linha.setAlignment(Pos.CENTER_LEFT);
		HBox.setHgrow(input, Priority.ALWAYS);

		Label dica = new Label("Atributo " + valorAtr + " + Sorte (" + ator.getAtributosFinais().getOrDefault(Atributo.SORTE, 1) + ")");
		dica.getStyleClass().addAll("hud-text-muted", "hud-small-label");

		mainRollInputSlot.getChildren().addAll(linha, dica);
		return input;
	}

	private void adicionarDadosAscensao(Personagem ator, Map<String, TextField> inputs, Runnable onChange) {
		Label resumo = new Label("Informe ou role os três dados da Ascensão.");
		resumo.setWrapText(true);
		resumo.getStyleClass().add("hud-result-banner");
		resumo.setMaxWidth(Double.MAX_VALUE);

		Runnable atualizar = () -> {
			AcaoMestreInput previa = new AcaoMestreInput(ator, List.of(), (Habilidade) null);
			try {
				for (Atributo atributo : HalfAngel.ATRIBUTOS_ASCENSAO) {
					String chave = HalfAngel.chaveDadoAscensao(atributo);
					previa.adicionarResultadoDado(chave, Integer.parseInt(inputs.get(chave).getText().trim()));
				}
				int soma = HalfAngel.somarDadosAscensao(previa);
				resumo.setText(String.format("Soma: %d • +%.1f%% de dano", soma, soma * 7.5));
			} catch (NumberFormatException erro) {
				resumo.setText("Informe ou role os três dados da Ascensão.");
			} catch (IllegalArgumentException erro) {
				resumo.setText(erro.getMessage());
			}
			onChange.run();
		};

		GridPane grid = new GridPane();
		grid.setHgap(6);
		grid.setVgap(4);
		for (int i = 0; i < 3; i++) {
			ColumnConstraints cc = new ColumnConstraints();
			cc.setPercentWidth(33.33);
			grid.getColumnConstraints().add(cc);
		}

		int col = 0;
		for (Atributo atributo : HalfAngel.ATRIBUTOS_ASCENSAO) {
			int faces = DiceRoller.getTipoDado(ator.getAtributosFinais().getOrDefault(atributo, 1));
			String sigla = atributo.name().substring(0, 3);
			Label rotulo = new Label(sigla + " (d" + faces + ")");
			rotulo.getStyleClass().addAll("hud-text-muted", "hud-small-label");

			TextField campo = new TextField();
			campo.setPromptText("1-" + faces);
			campo.getStyleClass().add("hud-input-field");
			inputs.put(HalfAngel.chaveDadoAscensao(atributo), campo);

			Button rolar = new Button("d" + faces);
			rolar.getStyleClass().addAll("hud-tactical-button", "hud-tactical-primary", "hud-mini-roll-btn");
			rolar.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
			rolar.setAccessibleText("Rolar dado de " + HalfAngel.nomeAtributoAscensao(atributo));
			rolar.setOnAction(ev -> campo.setText(String.valueOf(DiceRoller.rolarDado(faces))));

			HBox linhaChip = new HBox(4, campo, rolar);
			HBox.setHgrow(campo, Priority.ALWAYS);
			campo.textProperty().addListener((obs, a, n) -> atualizar.run());

			VBox chip = new VBox(3, rotulo, linhaChip);
			grid.add(chip, col++, 0);
		}

		Button btnRolarTodos = new Button("Rodar 3 Dados");
		btnRolarTodos.setMaxWidth(Double.MAX_VALUE);
		btnRolarTodos.getStyleClass().addAll("hud-tactical-button", "hud-tactical-primary");
		btnRolarTodos.setOnAction(ev -> {
			for (Atributo atributo : HalfAngel.ATRIBUTOS_ASCENSAO) {
				int faces = DiceRoller.getTipoDado(ator.getAtributosFinais().getOrDefault(atributo, 1));
				TextField campo = inputs.get(HalfAngel.chaveDadoAscensao(atributo));
				if (campo != null) {
					campo.setText(String.valueOf(DiceRoller.rolarDado(faces)));
				}
			}
		});

		mainRollInputSlot.getChildren().addAll(grid, btnRolarTodos, resumo);
	}

	private void adicionarPainelIdleDeathGamble(Personagem ator, Map<String, TextField> inputsExtras,
			Runnable onEstimateChange) {
		Efeito estrelas = ator.getEfeitosAtivos().get("Estrelas da Sorte");
		int numEstrelas = (estrelas != null) ? estrelas.getStacks() : 0;

		Label titulo = new Label("Idle Death Gamble • Estrelas da Sorte: " + numEstrelas + "/6"
				+ (numEstrelas >= 6 ? " (JACKPOT GARANTIDO!)" : ""));
		titulo.getStyleClass().add("hud-module-title");
		titulo.setWrapText(true);

		GridPane grid = new GridPane();
		grid.setHgap(8);
		for (int i = 0; i < 3; i++) {
			ColumnConstraints cc = new ColumnConstraints();
			cc.setPercentWidth(33.33);
			grid.getColumnConstraints().add(cc);
		}

		TextField tf1 = criarInputCompacto("D1 (d3)", "1-3");
		TextField tf2 = criarInputCompacto("D2 (d3)", "1-3");
		TextField tf3 = criarInputCompacto("D3 (d3)", "1-3");
		inputsExtras.put("DADO_LYRIA_1", tf1);
		inputsExtras.put("DADO_LYRIA_2", tf2);
		inputsExtras.put("DADO_LYRIA_3", tf3);

		grid.add(wrapDiceCell("D1 (d3)", tf1), 0, 0);
		grid.add(wrapDiceCell("D2 (d3)", tf2), 1, 0);
		grid.add(wrapDiceCell("D3 (d3)", tf3), 2, 0);

		Label lblResultado = new Label("Role 3d3 ou informe os valores.");
		lblResultado.setId("lblResultadoAposta");
		lblResultado.getStyleClass().add("hud-result-banner");
		lblResultado.setMaxWidth(Double.MAX_VALUE);
		lblResultado.setAlignment(Pos.CENTER);

		Runnable atualizarBanner = () -> {
			atualizarBannerAposta(tf1, tf2, tf3, numEstrelas, lblResultado);
			onEstimateChange.run();
		};
		tf1.textProperty().addListener((o, ov, nv) -> atualizarBanner.run());
		tf2.textProperty().addListener((o, ov, nv) -> atualizarBanner.run());
		tf3.textProperty().addListener((o, ov, nv) -> atualizarBanner.run());

		Button btnRolar = new Button("Rolar Aposta (3d3)");
		btnRolar.setMaxWidth(Double.MAX_VALUE);
		btnRolar.getStyleClass().addAll("hud-tactical-button", "hud-tactical-primary");
		btnRolar.setOnAction(e -> {
			tf1.setText(String.valueOf(DiceRoller.rolarDado(3)));
			tf2.setText(String.valueOf(DiceRoller.rolarDado(3)));
			tf3.setText(String.valueOf(DiceRoller.rolarDado(3)));
		});

		VBox card = new VBox(8, titulo, grid, btnRolar, lblResultado);
		card.getStyleClass().add("hud-module-card");
		diceInputsBox.getChildren().add(card);
	}

	private void atualizarBannerAposta(TextField tf1, TextField tf2, TextField tf3, int numEstrelas, Label lblResultado) {
		lblResultado.getStyleClass().removeAll("hud-result-banner-gold", "hud-result-banner-danger");
		try {
			int d1 = Integer.parseInt(tf1.getText().trim());
			int d2 = Integer.parseInt(tf2.getText().trim());
			int d3 = Integer.parseInt(tf3.getText().trim());
			boolean jackpot = (d1 == d2 && d2 == d3) || numEstrelas >= 6;
			if (jackpot) {
				lblResultado.setText("[" + d1 + "] [" + d2 + "] [" + d3 + "]  JACKPOT!");
				lblResultado.getStyleClass().add("hud-result-banner-gold");
			} else {
				int soma = d1 + d2 + d3;
				lblResultado.setText("[" + d1 + "] [" + d2 + "] [" + d3 + "]  +" + soma + " TU recuperado");
				lblResultado.getStyleClass().add("hud-result-banner-danger");
			}
		} catch (NumberFormatException ignored) {
			lblResultado.setText("Role 3d3 ou informe os valores.");
		}
	}

	private VBox wrapDiceCell(String titulo, TextField field) {
		Label lbl = new Label(titulo);
		lbl.getStyleClass().addAll("hud-text-muted", "hud-small-label");
		lbl.setMaxWidth(Double.MAX_VALUE);
		lbl.setAlignment(Pos.CENTER);
		return new VBox(3, lbl, field);
	}

	private TextField criarInputCompacto(String accessible, String prompt) {
		TextField tf = new TextField();
		tf.setPromptText(prompt);
		tf.setAccessibleText(accessible);
		tf.getStyleClass().add("hud-input-field");
		return tf;
	}

	private void adicionarInputsEspecificosHabilidade(String nome, Personagem ator,
			Map<String, TextField> inputsExtras, Runnable onEstimateChange) {
		if ("Dissident Aggressor".equals(nome)) {
			int faces = DiceRoller.getTipoDado(ator.getAtributosFinais().getOrDefault(Atributo.INSPIRACAO, 1));
			adicionarModuloDadoExtra(AngryAgain.INPUT_DADO_INSPIRACAO,
					"Dado de Inspiração (d" + faces + ")", faces, inputsExtras, onEstimateChange,
					v -> "Inspiração rolada: [" + v + "]");
			return;
		}
		if ("Black Magic".equals(nome)) {
			adicionarModuloDadoExtra(PoisonWasTheCure.INPUT_DADO_CURA,
					"Dado de Cura", 0, inputsExtras, onEstimateChange,
					v -> "Valor do dado de cura: [" + v + "]");
			return;
		}
		if ("Fight Till Death".equals(nome)) {
			adicionarModuloDadoExtra(SeekAndDestroy.INPUT_TESTE_BUFF,
					"Teste de Buff dos Aliados", 0, inputsExtras, onEstimateChange,
					v -> "Teste de buff: [" + v + "]");
			return;
		}
		if ("Hell Awaits".equals(nome)) {
			adicionarModuloDadoExtra(KickTheChair.INPUT_TESTE_EXPLOSAO,
					"Teste de Dano da Explosão", 0, inputsExtras, onEstimateChange,
					v -> "Teste da explosão: [" + v + "]");
			return;
		}
		if ("Fulgor Negro".equals(nome) && !ator.getEfeitosAtivos().containsKey("Restrição Celestial")) {
			adicionarModuloDadoExtra("DADO_CHANCE_FULGOR",
					"Fulgor Negro — Chance de Acerto (1d4)", 4, inputsExtras, onEstimateChange,
					v -> v >= 3 ? "Resultado: [" + v + "] ➔ FULGOR NEGRO!" : "Resultado: [" + v + "] ➔ Acerto comum (precisa 3-4)");
		} else if ("Fulgor Negro".equals(nome) && ator.getEfeitosAtivos().containsKey("Restrição Celestial")) {
			adicionarModuloDadoExtra("DADO_CHANCE_RESTRICAO",
					"Restrição Celestial (1 = Sucesso)", 0, inputsExtras, onEstimateChange,
					v -> v == 1 ? "Resultado: [1] ➔ Restrição Bem-Sucedida!" : "Resultado: [" + v + "] ➔ Sem efeito extra");
		} else if ("Trocado".equals(nome)) {
			int desFaces = DiceRoller.getTipoDado(ator.getAtributosFinais().getOrDefault(Atributo.DESTREZA, 1));
			adicionarModuloDadoExtra("DADO_ATRIBUTO",
					"Trocado — Rolagem DES/FOR (d" + desFaces + ")", desFaces, inputsExtras, onEstimateChange,
					v -> "Rolagem de acerto: [" + v + "]");
			adicionarModuloDadoExtra("DADO_CHANCE_TROCADO",
					"Trocado — Qtd. Moedas (1d4)", 4, inputsExtras, onEstimateChange,
					v -> "Resultado: [" + v + "] ➔ " + v + " Moeda(s) arremessada(s)");
		} else if ("Caçada".equals(nome)) {
			int desFaces = DiceRoller.getTipoDado(ator.getAtributosFinais().getOrDefault(Atributo.DESTREZA, 1));
			adicionarModuloDadoExtra("DADO_ATRIBUTO",
					"Caçada — Rolagem DES/SAG (d" + desFaces + ")", desFaces, inputsExtras, onEstimateChange,
					v -> "Rolagem de acerto: [" + v + "]");
			adicionarModuloDadoExtra("DADO_CHANCE_CACADA_1D6",
					"Caçada — Qtd. Tiros (1d6)", 6, inputsExtras, onEstimateChange,
					v -> "Resultado: [" + v + "] ➔ " + v + " Tiro(s) disparado(s)!");
		} else if ("Dança Metamoru".equals(nome)) {
			int desFaces = DiceRoller.getTipoDado(ator.getAtributosFinais().getOrDefault(Atributo.DESTREZA, 1));
			adicionarModuloDadoExtra(DancaMetamoru.DADO_DESTREZA_USUARIO,
					"Teste de Destreza do Usuário (d" + desFaces + ")", desFaces, inputsExtras, onEstimateChange,
					v -> "Destreza Usuário: [" + v + "]");
			adicionarModuloDadoExtra(DancaMetamoru.DADO_DESTREZA_ALIADO,
					"Teste de Destreza do Aliado", 20, inputsExtras, onEstimateChange,
					v -> "Destreza Aliado: [" + v + "]");
		}
	}

	private void adicionarModuloDadoExtra(String key, String tituloTexto, int facesDado,
			Map<String, TextField> inputsExtras, Runnable onEstimateChange, IntFunction<String> formatadorResultado) {
		Label titulo = new Label(tituloTexto);
		titulo.getStyleClass().add("hud-module-title");
		titulo.setWrapText(true);

		TextField tf = new TextField();
		tf.setPromptText(facesDado > 0 ? "1 a " + facesDado : "Valor...");
		tf.getStyleClass().add("hud-input-field");
		inputsExtras.put(key, tf);

		Label lblResultado = new Label("Aguardando valor...");
		lblResultado.getStyleClass().add("hud-result-banner");
		lblResultado.setMaxWidth(Double.MAX_VALUE);
		lblResultado.setWrapText(true);

		tf.textProperty().addListener((o, ov, nv) -> {
			if (nv == null || nv.isBlank()) {
				lblResultado.setText("Aguardando valor...");
			} else {
				try {
					int val = Integer.parseInt(nv.trim());
					lblResultado.setText(formatadorResultado.apply(val));
				} catch (NumberFormatException e) {
					lblResultado.setText("Valor inválido");
				}
			}
			onEstimateChange.run();
		});

		HBox linha = new HBox(8, tf);
		HBox.setHgrow(tf, Priority.ALWAYS);
		if (facesDado > 0) {
			Button btnRodar = new Button("Rodar 1d" + facesDado);
			btnRodar.getStyleClass().addAll("hud-tactical-button", "hud-tactical-primary");
			btnRodar.setOnAction(e -> tf.setText(String.valueOf(DiceRoller.rolarDado(facesDado))));
			linha.getChildren().add(btnRodar);
		}

		VBox card = new VBox(6, titulo, linha, lblResultado);
		card.getStyleClass().add("hud-module-card");
		diceInputsBox.getChildren().add(card);
	}

	private GridPane criarRosaDosVentos(ToggleGroup grupo, List<String> direcoes) {
		GridPane rosa = new GridPane();
		rosa.setAlignment(Pos.CENTER);
		rosa.setHgap(5);
		rosa.setVgap(5);
		Map<String, int[]> posicoes = Map.of(
				"NO", new int[] { 0, 0 }, "N", new int[] { 1, 0 }, "NE", new int[] { 2, 0 },
				"O", new int[] { 0, 1 }, "L", new int[] { 2, 1 },
				"SO", new int[] { 0, 2 }, "S", new int[] { 1, 2 }, "SE", new int[] { 2, 2 });
		for (String direcao : direcoes) {
			int[] posicao = posicoes.get(direcao);
			if (posicao == null) continue;
			ToggleButton botao = new ToggleButton(direcao);
			botao.setToggleGroup(grupo);
			botao.setUserData(direcao);
			botao.getStyleClass().add("hud-wind-rose-button");
			rosa.add(botao, posicao[0], posicao[1]);
		}
		Label centro = new Label("GRAV.");
		centro.getStyleClass().add("hud-wind-rose-center");
		rosa.add(centro, 1, 1);
		return rosa;
	}

	private void adicionarPainelJusticaDourada(Personagem ator, Map<String, TextField> inputsExtras,
			Runnable onEstimateChange) {
		int maxInvestimento = ator.getInventario() != null ? ator.getInventario().getPesoTotalMoedas() : 0;

		Label titulo = new Label("JUSTIÇA DOURADA");
		titulo.getStyleClass().add("hud-module-title");

		Label resumo = new Label("Investimento disponível: " + maxInvestimento + " pts (Bronze=1, Prata=2, Ouro=5)");
		resumo.getStyleClass().addAll("hud-text-muted", "hud-small-label");
		resumo.setWrapText(true);

		Slider slider = new Slider(0, Math.max(0, maxInvestimento), 0);
		slider.setMajorTickUnit(Math.max(1, maxInvestimento / 4));
		slider.setMinorTickCount(0);
		slider.setSnapToTicks(true);
		slider.setShowTickMarks(true);
		slider.setShowTickLabels(true);

		TextField input = new TextField("0");
		input.setPromptText("Moedas");
		input.getStyleClass().add("hud-input-field");
		input.setMaxWidth(78);

		Button btnMenos = new Button("-");
		btnMenos.setMinWidth(28);
		btnMenos.setOnAction(e -> slider.setValue(Math.max(0, slider.getValue() - 1)));

		Button btnMais = new Button("+");
		btnMais.setMinWidth(28);
		btnMais.setOnAction(e -> slider.setValue(Math.min(maxInvestimento, slider.getValue() + 1)));

		Label lblResultado = new Label("Investimento selecionado: 0 pts");
		lblResultado.getStyleClass().add("hud-result-banner");
		lblResultado.setMaxWidth(Double.MAX_VALUE);

		slider.valueProperty().addListener((obs, oldValue, newValue) -> {
			int v = newValue.intValue();
			input.setText(String.valueOf(v));
			lblResultado.setText("Investimento selecionado: " + v + " pts");
			onEstimateChange.run();
		});
		input.textProperty().addListener((obs, oldValue, newValue) -> {
			if (newValue == null || newValue.isBlank()) {
				slider.setValue(0);
				return;
			}
			try {
				int valor = Math.max(0, Math.min(maxInvestimento, Integer.parseInt(newValue.trim())));
				if (valor != (int) slider.getValue()) {
					slider.setValue(valor);
				}
				lblResultado.setText("Investimento selecionado: " + valor + " pts");
				onEstimateChange.run();
			} catch (NumberFormatException e) {
				input.setText(oldValue);
			}
		});

		HBox linha = new HBox(6, btnMenos, slider, btnMais, input);
		HBox.setHgrow(slider, Priority.ALWAYS);
		linha.setAlignment(Pos.CENTER_LEFT);

		VBox painel = new VBox(6, titulo, resumo, linha, lblResultado);
		painel.setId("painelJusticaDourada");
		painel.getStyleClass().add("hud-module-card");

		inputsExtras.put(JusticaDourada.INPUT_MOEDAS, input);
		diceInputsBox.getChildren().add(painel);
	}

	private boolean precisaDadoAtributo(boolean isBasicAttack, Habilidade hab) {
		if (isBasicAttack) return true;
		if (hab == null) return false;

		boolean precisa = hab.getMultiplicadorDeDano() > 0;
		String nome = hab.getNome();
		if ("Paleta de Cores".equals(nome)) precisa = true;
		if (hab instanceof br.com.dantesrpg.model.habilidades.classe.DistortedSolo
				|| hab instanceof br.com.dantesrpg.model.habilidades.classe.WhaWhaSolo
				|| hab instanceof br.com.dantesrpg.model.habilidades.classe.PlainSolo) {
			precisa = true;
		}
		if ("Aprimorar Poção".equals(nome) || "Mestre Filosofal".equals(nome)) precisa = true;
		if ("Benção Divina".equals(nome) || "Visão Divina".equals(nome)) precisa = true;
		if ("Caçada".equals(nome) || "Trocado".equals(nome)) precisa = false;
		return precisa;
	}

	public static Atributo resolverAtributo(Personagem ator, Habilidade hab) {
		if (hab instanceof br.com.dantesrpg.model.habilidades.classe.AprimorarPocao
				|| hab instanceof br.com.dantesrpg.model.habilidades.classe.MestreFilosofal) {
			return Atributo.SORTE;
		}
		if (hab instanceof br.com.dantesrpg.model.habilidades.VisaoDivina) {
			return Atributo.PERCEPCAO;
		}
		Atributo atr = Atributo.FORCA;
		var arma = ator.armaParaHabilidade(hab);
		if (arma != null) {
			atr = arma.getAtributoMultiplicador();
		}
		if (hab instanceof br.com.dantesrpg.model.habilidades.classe.WhaWhaSolo
				|| hab instanceof br.com.dantesrpg.model.habilidades.classe.DistortedSolo
				|| hab instanceof br.com.dantesrpg.model.habilidades.classe.PlainSolo
				|| hab instanceof br.com.dantesrpg.model.habilidades.BencaoDivina
				|| hab instanceof br.com.dantesrpg.model.habilidades.ProtecaoDosCeus
				|| hab instanceof br.com.dantesrpg.model.habilidades.HolySpirit
				|| hab instanceof br.com.dantesrpg.model.habilidades.PaletaDeCores
				|| hab instanceof br.com.dantesrpg.model.habilidades.fantasmasnobres.Kamehameha) {
			atr = Atributo.INSPIRACAO;
		}
		return atr;
	}

	private static String formatarNomeOpcao(String opt) {
		if (opt != null && opt.startsWith("PocaoAlquimica_")) {
			String[] parts = opt.split("_");
			if (parts.length >= 3) {
				return parts[1] + " (IS: " + parts[2] + ")";
			}
		}
		return opt;
	}
}
