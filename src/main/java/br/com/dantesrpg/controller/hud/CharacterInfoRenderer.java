package br.com.dantesrpg.controller.hud;

import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.resources.images.CharacterImageResolver;
import br.com.dantesrpg.model.util.ContratoDeVidaUtils;
import br.com.dantesrpg.model.util.CorrupcaoUtils;
import br.com.dantesrpg.model.util.DiceRoller;
import br.com.dantesrpg.model.resources.images.EffectIconResolver;
import br.com.dantesrpg.model.util.EffectTooltipBuilder;
import br.com.dantesrpg.model.resources.images.ImageCache;
import br.com.dantesrpg.model.util.MaldicaoUtils;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renderiza o cabeçalho, vitais (HP/Escudos/MP), efeitos ativos com duração sob o ícone,
 * KPI de DoT estimado e atributos detalhados na HUD de turno.
 */
public class CharacterInfoRenderer {

	private final ImageView imgPortrait;
	private final Label lblPortraitInitials;
	private final Label labelNome;
	private final Label labelClasseRaca;
	private final Label labelHP;
	private final ProgressBar hpProgressBar;
	private final FlowPane shieldsBox;
	private final Label labelMP;
	private final ProgressBar mpProgressBar;
	private final VBox effectsContainer;
	private final HBox dotEstimateBox;
	private final SVGPath dotWarningTriangle;
	private final Label lblDotEstimateTitle;
	private final Label lblDotEstimateDetail;
	private final ScrollPane detailedScrollPane;
	private final VBox detailedPane;
	private GridPane attributesGrid;
	private final Map<String, BadgeEfeito> badgesPorEfeito = new HashMap<>();

	private static final class BadgeEfeito {
		private final HBox row;
		private final ImageView iconView;
		private final Label durationLabel;
		private final Label nameLabel;
		private final Tooltip tooltip;

		private BadgeEfeito(HBox row, ImageView iconView, Label durationLabel, Label nameLabel, Tooltip tooltip) {
			this.row = row;
			this.iconView = iconView;
			this.durationLabel = durationLabel;
			this.nameLabel = nameLabel;
			this.tooltip = tooltip;
		}
	}

	public CharacterInfoRenderer(ImageView imgPortrait, Label lblPortraitInitials,
			Label labelNome, Label labelClasseRaca,
			Label labelHP, ProgressBar hpProgressBar, FlowPane shieldsBox,
			Label labelMP, ProgressBar mpProgressBar,
			VBox effectsContainer,
			HBox dotEstimateBox, SVGPath dotWarningTriangle,
			Label lblDotEstimateTitle, Label lblDotEstimateDetail,
			ScrollPane detailedScrollPane, VBox detailedPane, GridPane attributesGrid) {
		this.imgPortrait = imgPortrait;
		this.lblPortraitInitials = lblPortraitInitials;
		this.labelNome = labelNome;
		this.labelClasseRaca = labelClasseRaca;
		this.labelHP = labelHP;
		this.hpProgressBar = hpProgressBar;
		this.shieldsBox = shieldsBox;
		this.labelMP = labelMP;
		this.mpProgressBar = mpProgressBar;
		this.effectsContainer = effectsContainer;
		this.dotEstimateBox = dotEstimateBox;
		this.dotWarningTriangle = dotWarningTriangle;
		this.lblDotEstimateTitle = lblDotEstimateTitle;
		this.lblDotEstimateDetail = lblDotEstimateDetail;
		this.detailedScrollPane = detailedScrollPane;
		this.detailedPane = detailedPane;
		this.attributesGrid = attributesGrid;
	}

	public void renderInfo(Personagem ator, EstadoCombate estado) {
		if (ator == null) {
			return;
		}
		renderPortrait(ator);

		labelNome.setText(ator.getNome());
		String raca = "N/A";
		boolean racaV2 = false;
		if (ator.getRaca() != null) {
			racaV2 = ator.getRaca().isV2();
			raca = (racaV2 && ator.getRaca().getNomeV2() != null)
					? ator.getRaca().getNomeV2() : ator.getRaca().getNome();
		}
		boolean classeV2 = ator.getClasse() != null && ator.getClasse().isV2Desbloqueada(ator);
		String classe = (ator.getClasse() != null) ? ator.getClasse().getNomeExibicao(ator) : "N/A";
		labelClasseRaca.setText(raca + " / " + classe);
		labelClasseRaca.getStyleClass().removeAll("hud-value-tu");
		if (racaV2 || classeV2) {
			labelClasseRaca.getStyleClass().add("hud-value-tu");
		}

		renderHpAndShields(ator);
		renderMp(ator);
		renderEffects(ator, estado);
	}

	public void renderEffects(Personagem ator, EstadoCombate estado) {
		if (effectsContainer == null || ator == null) {
			return;
		}
		List<BadgeEfeito> ordenados = new ArrayList<>();
		Set<String> nomesAtuais = new HashSet<>();

		if (ator.getEfeitosAtivos() != null) {
			for (Efeito efeito : ator.getEfeitosAtivos().values()) {
				if (efeito == null) continue;
				nomesAtuais.add(efeito.getNome());
				BadgeEfeito badge = badgesPorEfeito.computeIfAbsent(efeito.getNome(), chave -> criarBadgeEfeito());
				atualizarBadgeEfeito(badge, efeito);
				ordenados.add(badge);
			}
		}

		badgesPorEfeito.entrySet().removeIf(entry -> {
			if (nomesAtuais.contains(entry.getKey())) return false;
			Tooltip.uninstall(entry.getValue().row, entry.getValue().tooltip);
			effectsContainer.getChildren().remove(entry.getValue().row);
			return true;
		});
		sincronizarOrdemDosBadges(ordenados);
		renderDotEstimate(ator, estado);
	}

	public void renderDetailedAttributes(Personagem ator) {
		if (detailedPane == null || ator == null) {
			return;
		}
		garantirAttributesGrid();

		attributesGrid.getChildren().clear();
		attributesGrid.getRowConstraints().clear();

		detailedPane.getChildren().removeIf(node ->
				node != attributesGrid
				&& !(node instanceof Label && ((Label) node).getText().startsWith("Atributos")));

		Atributo[] ordem = {
			Atributo.FORCA, Atributo.PERCEPCAO, Atributo.ENDURANCE, Atributo.CARISMA,
			Atributo.INTELIGENCIA, Atributo.DESTREZA, Atributo.SORTE, Atributo.INSPIRACAO,
			Atributo.SAGACIDADE, Atributo.TOPOR
		};

		int row = 0;
		for (Atributo atr : ordem) {
			RowConstraints rc = new RowConstraints();
			rc.setMinHeight(24);
			rc.setPrefHeight(24);
			attributesGrid.getRowConstraints().add(rc);

			int valor = ator.getAtributosFinais().getOrDefault(atr, 1);
			int dado = DiceRoller.getTipoDado(valor);

			Label lblNome = new Label(atr.name().substring(0, 3));
			lblNome.getStyleClass().add("hud-text-muted");
			lblNome.setStyle("-fx-font-weight: bold;");

			Label lblValor = new Label(valor + " (d" + dado + ")");
			lblValor.getStyleClass().add("hud-section-label");

			attributesGrid.add(lblNome, 0, row);
			attributesGrid.add(lblValor, 1, row);
			row++;
		}

		detailedPane.getChildren().add(new Separator());
		renderArmasEquipadas(ator);
		renderChancesDot(ator);
		detailedPane.getChildren().add(new Separator());

		Label lblEstatisticas = new Label("Estatísticas:");
		lblEstatisticas.getStyleClass().add("hud-section-label");
		detailedPane.getChildren().add(lblEstatisticas);

		addStatLabel("Movimento:",    ator.getMovimento() + " células");
		addStatLabel("Armadura:",     String.valueOf(ator.getArmaduraTotal()));
		addStatLabel("Red. Dano:",    String.format("%.1f%%", ator.getReducaoDanoArmadura() * 100));
		addStatLabel("Taxa Crítica:", String.format("%.1f%%", ator.getTaxaCritica() * 100));
		addStatLabel("Dano Crítico:", String.format("+%.1f%%", ator.getDanoCritico() * 100));
		addStatLabel("Bônus Dano:",   String.format("+%.1f%%", ator.getBonusDanoPercentual() * 100));
		adicionarPecado(ator.getPecado());
		detailedPane.getChildren().add(VidasPortraitRenderer.criar(ator.getVidas()));
		detailedPane.requestLayout();
	}

	// ========== PRIVADOS ==========

	private void renderPortrait(Personagem ator) {
		if (imgPortrait == null || lblPortraitInitials == null) {
			return;
		}
		Image portrait = CharacterImageResolver.getPortrait(ator, 48, 48);
		if (portrait != null && !portrait.isError()) {
			imgPortrait.setImage(portrait);
			imgPortrait.setVisible(true);
			lblPortraitInitials.setVisible(false);
		} else {
			imgPortrait.setImage(null);
			imgPortrait.setVisible(false);
			lblPortraitInitials.setText(extrairIniciais(ator.getNome()));
			lblPortraitInitials.setVisible(true);
		}
	}

	private void renderHpAndShields(Personagem ator) {
		hpProgressBar.getStyleClass().removeAll("hud-hp-bar-low", "hud-bar-masked");

		if (ator.isProtagonista() || ator.isPoderoso()) {
			labelHP.setText("HP: ?/?");
			hpProgressBar.setProgress(1.0);
			hpProgressBar.getStyleClass().add("hud-bar-masked");
		} else {
			double dividaContrato = ContratoDeVidaUtils.getReducaoHpMaximoTotal(ator);
			double pctMaldicao = MaldicaoUtils.getReducaoPercentualTotal(ator);
			StringBuilder texto = new StringBuilder("HP: ")
					.append(formatarNumero(ator.getVidaAtual()))
					.append("/")
					.append(formatarNumero(ator.getVidaMaxima()));
			if (dividaContrato > 0 || pctMaldicao > 0) {
				texto.append(" (");
				if (dividaContrato > 0) texto.append("-").append((int) dividaContrato);
				if (pctMaldicao > 0) {
					if (dividaContrato > 0) texto.append(" ");
					texto.append("-").append((int) Math.round(pctMaldicao * 100)).append("%");
				}
				texto.append(")");
			}
			labelHP.setText(texto.toString());

			double ratio = ator.getVidaMaxima() > 0
					? Math.max(0.0, Math.min(1.0, ator.getVidaAtual() / ator.getVidaMaxima()))
					: 0.0;
			hpProgressBar.setProgress(ratio);
			if (ratio <= 0.30) {
				hpProgressBar.getStyleClass().add("hud-hp-bar-low");
			}
		}

		renderShields(ator);
	}

	private void renderShields(Personagem ator) {
		if (shieldsBox == null) return;
		shieldsBox.getChildren().clear();

		adicionarShieldPill("Normal", ator.getEscudoNormalAtual(), "hud-shield-normal");
		adicionarShieldPill("Sangue", ator.getEscudoSangueAtual(), "hud-shield-sangue");
		adicionarShieldPill("Divino", ator.getEscudoDivinoAtual(), "hud-shield-divino");
		adicionarShieldPill("Infernal", ator.getEscudoInfernalAtual(), "hud-shield-infernal");

		boolean temEscudo = !shieldsBox.getChildren().isEmpty();
		shieldsBox.setVisible(temEscudo);
		shieldsBox.setManaged(temEscudo);
	}

	private void adicionarShieldPill(String nome, double valor, String classeTipo) {
		if (valor <= 0.5) return;
		Label pill = new Label(nome + ": +" + formatarNumero(valor));
		pill.getStyleClass().addAll("hud-shield-pill", classeTipo);
		shieldsBox.getChildren().add(pill);
	}

	private void renderMp(Personagem ator) {
		mpProgressBar.getStyleClass().removeAll("hud-bar-masked");

		if (ator.isProtagonista()) {
			labelMP.setText("MP: ?/?");
			mpProgressBar.setProgress(1.0);
			mpProgressBar.getStyleClass().add("hud-bar-masked");
			return;
		}

		StringBuilder texto = new StringBuilder("MP: ")
				.append(formatarNumero(ator.getManaAtual()))
				.append("/")
				.append(formatarNumero(ator.getManaMaxima()));
		int manaBloqueada = CorrupcaoUtils.getReducaoMana(ator);
		if (manaBloqueada > 0) {
			texto.append(" (-").append(manaBloqueada).append(" Corrupção)");
		}
		labelMP.setText(texto.toString());

		double ratio = ator.getManaMaxima() > 0
				? Math.max(0.0, Math.min(1.0, ator.getManaAtual() / ator.getManaMaxima()))
				: 0.0;
		mpProgressBar.setProgress(ratio);
	}

	private BadgeEfeito criarBadgeEfeito() {
		ImageView iconView = new ImageView();
		iconView.setFitWidth(20);
		iconView.setFitHeight(20);
		iconView.setPreserveRatio(true);

		Label durationLabel = new Label();
		durationLabel.getStyleClass().add("hud-effect-duration");

		VBox iconBox = new VBox(2, iconView, durationLabel);
		iconBox.getStyleClass().add("hud-effect-icon-box");

		Label nameLabel = new Label();
		nameLabel.getStyleClass().add("hud-effect-name");
		nameLabel.setWrapText(true);
		nameLabel.setMaxWidth(Double.MAX_VALUE);
		HBox.setHgrow(nameLabel, Priority.ALWAYS);

		HBox row = new HBox(8, iconBox, nameLabel);
		row.setAlignment(Pos.CENTER_LEFT);
		row.setMaxWidth(Double.MAX_VALUE);

		Tooltip tooltip = new Tooltip();
		tooltip.setShowDelay(javafx.util.Duration.millis(180));
		tooltip.setMaxWidth(350);
		tooltip.setWrapText(true);
		Tooltip.install(row, tooltip);

		return new BadgeEfeito(row, iconView, durationLabel, nameLabel, tooltip);
	}

	private void atualizarBadgeEfeito(BadgeEfeito badge, Efeito efeito) {
		String nomeLimpo = efeito.getNome();
		if (efeito.getStacks() > 0) {
			nomeLimpo += " (" + efeito.getStacks() + ")";
		}
		badge.nameLabel.setText(nomeLimpo);

		boolean indefinido = CorrupcaoUtils.NOME.equals(efeito.getNome()) || efeito.getDuracaoTURestante() < 0;
		badge.durationLabel.setText(indefinido ? "∞" : String.valueOf(efeito.getDuracaoTURestante()));

		badge.row.getStyleClass().removeAll("hud-effect-row", "hud-effect-buff", "hud-effect-debuff", "hud-effect-dot");
		badge.row.getStyleClass().addAll("hud-effect-row", resolverClasseEfeito(efeito.getTipo()));
		badge.tooltip.setText(EffectTooltipBuilder.buildTooltip(efeito));

		String path = EffectIconResolver.getIconPath(efeito.getNome(), efeito.getTipo());
		Image image = ImageCache.get(path, 20, 20);
		badge.iconView.setImage((image != null && !image.isError()) ? image : null);
	}

	private String resolverClasseEfeito(TipoEfeito tipo) {
		if (tipo == null) return "hud-effect-buff";
		return switch (tipo) {
			case BUFF -> "hud-effect-buff";
			case DEBUFF -> "hud-effect-debuff";
			case DOT -> "hud-effect-dot";
		};
	}

	private void renderDotEstimate(Personagem ator, EstadoCombate estado) {
		if (dotEstimateBox == null) return;

		boolean possuiDots = ator.getEfeitosAtivos() != null && ator.getEfeitosAtivos().values().stream()
				.anyMatch(e -> e != null && (e.getTipo() == TipoEfeito.DOT || "Maldição do Gekkyūden".equals(e.getNome())));
		TurnHudPreviewCalculator.DotPreview preview = TurnHudPreviewCalculator.calcularPreviaDoT(ator, estado);

		boolean exibir = possuiDots || preview.danoTotal() > 0;
		dotEstimateBox.setVisible(exibir);
		dotEstimateBox.setManaged(exibir);
		if (!exibir) {
			return;
		}

		dotEstimateBox.getStyleClass().remove("hud-dot-estimate-lethal");
		boolean letal = preview.letal();
		if (dotWarningTriangle != null) {
			dotWarningTriangle.setVisible(letal);
			dotWarningTriangle.setManaged(letal);
		}
		if (letal) {
			dotEstimateBox.getStyleClass().add("hud-dot-estimate-lethal");
			lblDotEstimateTitle.setText("DoT estimado • LETAL");
		} else {
			lblDotEstimateTitle.setText("DoT estimado");
		}

		if (!preview.possuiOutroCombatente()) {
			lblDotEstimateDetail.setText("Sem outro combatente ativo para calcular o intervalo.");
		} else if (preview.danoTotal() <= 0) {
			lblDotEstimateDetail.setText("Próx. turno (" + preview.nomeProximoAtor() + " • "
					+ preview.deltaTU() + " TU): 0 HP");
		} else {
			lblDotEstimateDetail.setText("Próx. turno (" + preview.nomeProximoAtor() + " • "
					+ preview.deltaTU() + " TU): -" + formatarNumero(preview.danoTotal()) + " HP");
		}
	}

	private void sincronizarOrdemDosBadges(List<BadgeEfeito> ordenados) {
		for (int indice = 0; indice < ordenados.size(); indice++) {
			HBox row = ordenados.get(indice).row;
			int indiceAtual = effectsContainer.getChildren().indexOf(row);
			if (indiceAtual == indice) continue;
			if (indiceAtual >= 0) effectsContainer.getChildren().remove(indiceAtual);
			effectsContainer.getChildren().add(indice, row);
		}
	}

	private void renderArmasEquipadas(Personagem ator) {
		List<TurnHudPreviewCalculator.EquippedWeaponInfo> armas = TurnHudPreviewCalculator.listarArmasEquipadas(ator);
		Label titulo = new Label(armas.size() > 1 ? "Armas Equipadas:" : "Arma Equipada:");
		titulo.getStyleClass().add("hud-section-label");
		detailedPane.getChildren().add(titulo);

		if (armas.isEmpty()) {
			Label vazio = new Label("Nenhuma (Desarmado)");
			vazio.getStyleClass().addAll("hud-text-muted", "hud-small-label");
			detailedPane.getChildren().add(vazio);
			return;
		}

		for (TurnHudPreviewCalculator.EquippedWeaponInfo arma : armas) {
			Label lblNome = new Label(arma.nome());
			lblNome.getStyleClass().add("hud-module-title");
			lblNome.setWrapText(true);

			String textoDano = arma.ticksDeDano() > 1
					? arma.danoBase() + " (x" + arma.ticksDeDano() + ")"
					: String.valueOf(arma.danoBase());
			Label lblDano = new Label("Dano: " + textoDano);
			lblDano.getStyleClass().addAll("hud-value-positive", "hud-small-label");

			Label lblTU = new Label("TU: " + arma.custoTU());
			lblTU.getStyleClass().addAll("hud-value-tu", "hud-small-label");

			HBox metrics = new HBox(12, lblDano, lblTU);
			metrics.setAlignment(Pos.CENTER_LEFT);

			VBox card = new VBox(3, lblNome, metrics);
			card.getStyleClass().add("hud-weapon-summary-box");
			detailedPane.getChildren().add(card);
		}
	}

	private void renderChancesDot(Personagem ator) {
		Label titulo = new Label("Chances de DoT:");
		titulo.getStyleClass().add("hud-section-label");
		detailedPane.getChildren().add(titulo);

		List<TurnHudPreviewCalculator.DotChanceInfo> chances = TurnHudPreviewCalculator.calcularChancesDoT(ator);
		if (chances.isEmpty()) {
			Label vazio = new Label("Nenhuma chance de DoT ativa");
			vazio.getStyleClass().addAll("hud-text-muted", "hud-small-label");
			detailedPane.getChildren().add(vazio);
			return;
		}

		for (TurnHudPreviewCalculator.DotChanceInfo info : chances) {
			Label lblDot = new Label(info.nomeDot());
			lblDot.getStyleClass().addAll("hud-section-label", "hud-small-label");
			lblDot.setWrapText(true);

			Region spacer = new Region();
			HBox.setHgrow(spacer, Priority.ALWAYS);

			String pctTexto = formatarPercentualChance(info.chance());
			Label lblPct = new Label(pctTexto);
			lblPct.getStyleClass().addAll("hud-dot-chance-pct", "hud-small-label");

			HBox linhaTopo = new HBox(6, lblDot, spacer, lblPct);
			linhaTopo.setAlignment(Pos.CENTER_LEFT);

			Label lblFonte = new Label(info.fonte());
			lblFonte.getStyleClass().addAll("hud-text-muted", "hud-small-label");
			lblFonte.setWrapText(true);

			VBox row = new VBox(2, linhaTopo, lblFonte);
			row.getStyleClass().add("hud-dot-chance-row");

			Tooltip tooltip = new Tooltip(info.nomeDot() + " (" + pctTexto + ")\n"
					+ info.fonte() + "\n" + info.detalhe());
			tooltip.setShowDelay(javafx.util.Duration.millis(180));
			tooltip.setWrapText(true);
			tooltip.setMaxWidth(320);
			Tooltip.install(row, tooltip);

			detailedPane.getChildren().add(row);
		}
	}

	private String formatarPercentualChance(double chance) {
		double pct = Math.max(0.0, Math.min(100.0, chance * 100.0));
		if (Math.abs(pct - Math.round(pct)) < 0.05) {
			return Math.round(pct) + "%";
		}
		return String.format("%.1f%%", pct).replace(",", ".");
	}

	private void garantirAttributesGrid() {
		if (attributesGrid == null) {
			attributesGrid = new GridPane();
			attributesGrid.setHgap(10);
			attributesGrid.setVgap(5);
			ColumnConstraints c1 = new ColumnConstraints();
			c1.setPercentWidth(40);
			ColumnConstraints c2 = new ColumnConstraints();
			c2.setPercentWidth(60);
			attributesGrid.getColumnConstraints().addAll(c1, c2);
			detailedPane.getChildren().add(1, attributesGrid);
		}
	}

	private void addStatLabel(String titulo, String valor) {
		HBox row = new HBox(10);
		Label t = new Label(titulo);
		t.getStyleClass().add("hud-module-title");
		Label v = new Label(valor);
		v.getStyleClass().add("hud-section-label");
		row.getChildren().addAll(t, v);
		detailedPane.getChildren().add(row);
	}

	private void adicionarPecado(int pecado) {
		HBox row = new HBox(10);
		Label titulo = new Label("Pecado:");
		titulo.getStyleClass().add("hud-module-title");
		Label valor = new Label(String.valueOf(pecado));
		valor.getStyleClass().add("hud-value-mana");
		row.getChildren().addAll(titulo, valor);
		detailedPane.getChildren().add(row);
	}

	private String extrairIniciais(String nome) {
		if (nome == null || nome.isBlank()) return "?";
		String[] partes = nome.trim().split("\\s+");
		if (partes.length == 1) return partes[0].substring(0, 1).toUpperCase();
		return (partes[0].substring(0, 1) + partes[partes.length - 1].substring(0, 1)).toUpperCase();
	}

	private String formatarNumero(double valor) {
		if (valor >= 1000) return String.format("%.1fk", valor / 1000.0).replace(",", ".");
		return String.format("%.0f", valor);
	}
}
