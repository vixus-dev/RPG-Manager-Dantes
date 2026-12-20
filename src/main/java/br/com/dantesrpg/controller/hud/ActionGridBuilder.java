package br.com.dantesrpg.controller.hud;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.FantasmaNobre;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Constrói o grid de botões de ação das abas de Combate e Itens.
 * Mantém apenas ações reais (sem placeholders vazios), exibe custos TU/MP
 * e marca recargas com listrado diagonal vermelho para impedir spam.
 */
public class ActionGridBuilder {

	@FunctionalInterface
	public interface ActionSelectionCallback {
		void onSelected(String titulo, Habilidade hab, Item item, FantasmaNobre fn, boolean isBasicAttack);
	}

	private final GridPane actionsGrid;
	private final CombatController mainController;
	private Button botaoSelecionado;

	public ActionGridBuilder(GridPane actionsGrid, CombatController mainController) {
		this.actionsGrid = actionsGrid;
		this.mainController = mainController;
	}

	public void limparSelecao() {
		if (botaoSelecionado != null) {
			botaoSelecionado.getStyleClass().remove("hud-action-selected");
			botaoSelecionado = null;
		}
	}

	// ========== ABA COMBATE ==========

	public void popularAbaAtaques(Personagem ator, ActionSelectionCallback selectionCb,
			Consumer<FantasmaNobre> murasameCb) {
		actionsGrid.getChildren().clear();
		botaoSelecionado = null;
		if (ator == null) return;

		int row = 0, col = 0;

		// Ataque Básico
		col = adicionarBotaoAtaqueBasico(ator, selectionCb, col, row);
		if (col > 1) { col = 0; row++; }

		// Habilidades ativas
		for (Habilidade hab : resolverHabilidades(ator)) {
			if (hab.getTipo() == TipoHabilidade.ATIVA) {
				Button btn = criarBotaoHabilidade(hab, ator);
				btn.setOnAction(e -> {
					marcarSelecionado(btn);
					selectionCb.onSelected(hab.getNome(), hab, null, null, false);
				});
				adicionarAoGrid(btn, col++, row);
				if (col > 1) { col = 0; row++; }
			}
		}

		// Fantasma Nobre (apenas não-clones)
		if (!ator.isClone()) {
			FantasmaNobre fn = ator.getFantasmaNobre();
			if (fn != null && fn.possuiAcaoAtiva()) {
				Button btnFN = criarBotaoFantasmaNobre(fn, ator);
				btnFN.setOnAction(e -> {
					marcarSelecionado(btnFN);
					if (fn instanceof br.com.dantesrpg.model.fantasmasnobres.InvocacaoMurasame) {
						murasameCb.accept(fn);
					} else {
						selectionCb.onSelected(fn.getNome(), null, null, fn, false);
					}
				});
				adicionarAoGrid(btnFN, col, row);
			}
		}
	}

	// ========== ABA ITENS ==========

	public void popularAbaItens(Personagem ator, ActionSelectionCallback selectionCb) {
		actionsGrid.getChildren().clear();
		botaoSelecionado = null;
		if (ator == null || ator.getInventario() == null || mainController == null) return;

		int row = 0, col = 0;
		for (Map.Entry<String, Integer> entry : ator.getInventario().getItensAgrupados().entrySet()) {
			Item itemModelo = mainController.getItem(entry.getKey());
			if (itemModelo != null && itemModelo.isUsavelEmCombate()) {
				int qtd = entry.getValue();
				Button btn = criarBotaoAcao(itemModelo.getNome(), "x" + qtd + " • TU: " + itemModelo.getCustoTU(),
						"hud-action-item");
				btn.setOnAction(e -> {
					marcarSelecionado(btn);
					selectionCb.onSelected(itemModelo.getNome(), null, itemModelo, null, false);
				});
				adicionarAoGrid(btn, col++, row);
				if (col > 1) { col = 0; row++; }
			}
		}
	}

	// ========== PRIVADOS ==========

	private void marcarSelecionado(Button btn) {
		limparSelecao();
		botaoSelecionado = btn;
		if (btn != null && !btn.getStyleClass().contains("hud-action-selected")) {
			btn.getStyleClass().add("hud-action-selected");
		}
	}

	private int adicionarBotaoAtaqueBasico(Personagem ator, ActionSelectionCallback cb, int col, int row) {
		if (!ator.getEfeitosAtivos().containsKey("Modo Justiça")) {
			Arma arma = ator.getArmaEquipada();
			String titulo = "Ataque Básico";
			String estilo = "hud-action-basic";
			String subtexto = "TU: 100 | MP: 0";
			if (arma != null) {
				var principal = arma.getModoAtaque("principal");
				subtexto = "TU: " + principal.custoTU() + " | MP: " + principal.custoMana();
				if (arma.isOverclockado()) {
					titulo = arma.getNomeComOverclock();
					estilo = "hud-action-overclock";
				}
				if (arma.isRequerMunicao()) {
					subtexto = arma.getMunicaoAtual() + "/" + arma.getMunicaoMaxima() + " • TU: " + principal.custoTU();
				}
			}
			Button btn = criarBotaoAcao(titulo, subtexto, estilo);
			btn.setOnAction(e -> {
				marcarSelecionado(btn);
				cb.onSelected("Ataque Básico", null, null, null, true);
			});
			adicionarAoGrid(btn, col++, row);
		} else {
			Label lbl = new Label("Ataque Físico Bloqueado\n(Modo Justiça Ativo)");
			lbl.getStyleClass().addAll("hud-text-muted", "hud-small-label");
			lbl.setWrapText(true);
			adicionarAoGrid(lbl, col++, row);
		}
		return col;
	}

	private List<Habilidade> resolverHabilidades(Personagem ator) {
		List<Habilidade> lista = new ArrayList<>();
		if (ator.isClone() && ator.getCriador() != null) {
			Habilidade ultimaHab = ator.getCriador().getUltimaHabilidadeUsada();
			if (ultimaHab != null && mainController != null
					&& mainController.getCombatManager().habilidadePodeSerCopiadaPorClone(ultimaHab)) {
				lista.add(ultimaHab);
			}
		} else if (ator.getHabilidadesDeClasse() != null) {
			lista.addAll(ator.getHabilidadesDeClasse());
		}
		return lista;
	}

	private Button criarBotaoHabilidade(Habilidade hab, Personagem ator) {
		int tu = hab.getCustoTUModificado(ator);
		String custos = "TU: " + tu + " | MP: " + hab.getCustoMana();
		Efeito cooldown = buscarCooldown(ator, hab.getNome());

		if (ator.isHabilidadeBloqueadaPorCoral(hab.getNome())) {
			Button btn = criarBotaoAcao(hab.getNome(), "CORAL • Bloqueada", "hud-action-blocked");
			btn.setDisable(true);
			btn.setTooltip(new Tooltip("A Maldição de Coral bloqueou esta habilidade."));
			return btn;
		}
		if (cooldown != null) {
			Button btn = criarBotaoAcao(hab.getNome(), "Recarga • " + cooldown.getDuracaoTURestante() + " TU",
					"hud-action-cooldown");
			btn.setDisable(true);
			btn.setTooltip(new Tooltip("Em recarga (" + cooldown.getDuracaoTURestante() + " TU restantes)."));
			return btn;
		}
		if (ator.getManaAtual() < hab.getCustoMana()) {
			Button btn = criarBotaoAcao(hab.getNome(), "Sem Mana (" + hab.getCustoMana() + " MP)", "hud-action-item");
			btn.setDisable(true);
			btn.setTooltip(new Tooltip("Mana insuficiente para usar " + hab.getNome() + "."));
			return btn;
		}
		String motivoBloqueio = hab.getMotivoBloqueio(ator, List.of(),
				mainController != null ? mainController.getEstadoCombate() : null);
		if (motivoBloqueio != null) {
			Button btn = criarBotaoAcao(hab.getNome(), "Bloqueada", "hud-action-blocked");
			btn.setDisable(true);
			btn.setTooltip(new Tooltip(motivoBloqueio));
			return btn;
		}
		return criarBotaoAcao(hab.getNome(), custos, "hud-action-item");
	}

	private Button criarBotaoFantasmaNobre(FantasmaNobre fn, Personagem ator) {
		String titulo = "FN: " + fn.getNome();
		Efeito cooldown = buscarCooldown(ator, fn.getNome());

		if (cooldown != null) {
			Button btn = criarBotaoAcao(titulo, "Recarga • " + cooldown.getDuracaoTURestante() + " TU",
					"hud-action-cooldown");
			btn.setDisable(true);
			btn.setTooltip(new Tooltip("Fantasma Nobre em recarga (" + cooldown.getDuracaoTURestante() + " TU)."));
			return btn;
		}
		if (ator.getManaAtual() < fn.getCustoMana()) {
			Button btn = criarBotaoAcao(titulo, "Sem Mana (" + fn.getCustoMana() + " MP)", "hud-action-ultimate");
			btn.setDisable(true);
			btn.setTooltip(new Tooltip("Mana insuficiente."));
			return btn;
		}
		String motivoBloqueio = fn.getMotivoBloqueio(ator);
		if (motivoBloqueio != null) {
			Button btn = criarBotaoAcao(titulo, "Indisponível", "hud-action-ultimate");
			btn.setDisable(true);
			btn.setTooltip(new Tooltip(motivoBloqueio));
			return btn;
		}
		return criarBotaoAcao(titulo, "TU: " + fn.getCustoTU() + " | MP: " + fn.getCustoMana(), "hud-action-ultimate");
	}

	private Efeito buscarCooldown(Personagem ator, String nomeAcao) {
		if (ator == null || ator.getEfeitosAtivos() == null || nomeAcao == null) {
			return null;
		}
		Efeito direto = ator.getEfeitosAtivos().get("CD:" + nomeAcao);
		if (direto != null) return direto;
		return ator.getEfeitosAtivos().get("CD: " + nomeAcao);
	}

	private Button criarBotaoAcao(String titulo, String subtexto, String classeVisual) {
		Label lblTitulo = new Label(titulo);
		lblTitulo.getStyleClass().add("hud-section-label");
		lblTitulo.setWrapText(true);
		lblTitulo.setMaxWidth(Double.MAX_VALUE);
		lblTitulo.setAlignment(Pos.CENTER);

		Label lblSub = new Label(subtexto);
		lblSub.getStyleClass().addAll("hud-text-muted", "hud-small-label");
		lblSub.setWrapText(true);
		lblSub.setAlignment(Pos.CENTER);

		VBox conteudo = new VBox(2, lblTitulo, lblSub);
		conteudo.setAlignment(Pos.CENTER);

		Button btn = new Button();
		btn.setGraphic(conteudo);
		btn.setMaxWidth(Double.MAX_VALUE);
		btn.getStyleClass().addAll("hud-action-button", classeVisual);
		return btn;
	}

	private void adicionarAoGrid(Node node, int col, int row) {
		actionsGrid.add(node, col, row);
	}
}
