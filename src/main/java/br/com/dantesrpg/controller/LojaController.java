package br.com.dantesrpg.controller;

import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Inventario;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.Armadura;
import br.com.dantesrpg.model.items.equipamentos.Amuleto;
import br.com.dantesrpg.model.items.Consumivel;
import br.com.dantesrpg.model.resources.FileLoader;
import br.com.dantesrpg.controller.editor.ModelosEquipamento3D;
import br.com.dantesrpg.controller.editor.Visualizador3D;
import br.com.dantesrpg.controller.util.ItemVisualUtils;
import br.com.dantesrpg.controller.util.MolduraGotica;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.Raridade;
import javafx.scene.paint.Color;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.control.Alert;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.HBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.items.equipamentos.DistribuicaoEquipamentos.Canal;
import br.com.dantesrpg.model.items.equipamentos.HabilidadesEquipamento;
import java.util.HashSet;
import java.util.random.RandomGenerator;
import javafx.util.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class LojaController {
	@FXML private StackPane lojaThemeRoot;
	@FXML private ImageView lojaThemeBackground;

	@FXML private Label labelNomeLoja;
	@FXML private Label labelTipoLoja;
	@FXML private Label labelMoedasOuro;
	@FXML private Label labelMoedasPrata;
	@FXML private Label labelMoedasBronze;
	@FXML private VBox itensVendaContainer;
	@FXML private VBox inventarioJogadorContainer;
	@FXML private HBox compradoresContainer;
	@FXML private ComboBox<String> comboSelecaoLoja;
	@FXML private TextField txtBusca;
	@FXML private ComboBox<String> comboFiltroCategoria;
	@FXML private ComboBox<String> comboFiltroRaridade;
	@FXML private ComboBox<String> comboFiltroWielding;
	@FXML private ComboBox<String> comboFiltroTipoArma;

	@FXML private StackPane previewImageContainer;
	@FXML private ImageView previewImageView;

	@FXML private Label previewNome;
	@FXML private Label previewDescricao;
	@FXML private VBox previewStatsPane;

	private Personagem jogadorAtual;
	private CombatController mainController;
	private List<Oferta> ofertasAtuais = new ArrayList<>();
	private boolean modoOverclock = false;
	private boolean modoSangue = false;
	private javafx.scene.layout.Pane cardOfertaSelecionado;
	private Visualizador3D previewViewer3D;

	private enum TipoCustoOferta {
		MOEDAS,
		PECADOS,
		VIDA_MAXIMA_BASE
	}

	private class Oferta {
		Item item;
		double desconto;
		TipoCustoOferta tipoCusto;
		int preco;
		int estoque = Integer.MAX_VALUE;

		public Oferta(Item item, double desconto, TipoCustoOferta tipoCusto, int preco) {
			this.item = item;
			this.desconto = desconto;
			this.tipoCusto = tipoCusto;
			this.preco = preco;
		}

		public int getPrecoFinal() {
			if (tipoCusto != TipoCustoOferta.MOEDAS) {
				return preco;
			}
			return (int) (preco * (1.0 - desconto));
		}

		public String getDescricaoCusto() {
			return switch (tipoCusto) {
			case PECADOS -> "Pecados recebidos";
			case VIDA_MAXIMA_BASE -> "Vida máxima base";
			case MOEDAS -> traduzirMoeda(item.getTipoMoeda());
			};
		}
	}

	@FXML
	public void initialize() {
		MolduraGotica.aplicarEmDescendentes(lojaThemeRoot, "loja-section", "loja-preview-panel");
		lojaThemeBackground.fitWidthProperty().bind(lojaThemeRoot.widthProperty());
		lojaThemeBackground.fitHeightProperty().bind(lojaThemeRoot.heightProperty());
		configurarPreview3D();

		comboSelecaoLoja.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
			if (newVal != null) {
				carregarLoja(newVal);
				atualizarUI();
			}
		});

		// Configuração de Filtros e Busca
		comboFiltroCategoria.getItems().addAll("Todas", "Armas ⚔️", "Armaduras 🛡️", "Amuletos 💠", "Consumíveis 🧪", "Outros 📦");
		comboFiltroCategoria.setValue("Todas");
		comboFiltroCategoria.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> atualizarUI());

		comboFiltroRaridade.getItems().addAll("Todas", "Comum", "Incomum", "Raro", "Épico", "Lendário", "Único", "Mítico");
		comboFiltroRaridade.setValue("Todas");
		comboFiltroRaridade.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> atualizarUI());

		comboFiltroWielding.getItems().addAll("Qualquer", "1 Mão", "2 Mãos");
		comboFiltroWielding.setValue("Qualquer");
		comboFiltroWielding.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> atualizarUI());

		comboFiltroTipoArma.getItems().addAll("Ambos", "Melee", "Ranged");
		comboFiltroTipoArma.setValue("Ambos");
		comboFiltroTipoArma.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> atualizarUI());

		txtBusca.textProperty().addListener((obs, oldVal, newVal) -> atualizarUI());
	}

	public void setFundoTema(Image imagem) {
		lojaThemeBackground.setImage(imagem);
		lojaThemeBackground.setVisible(imagem != null);
	}

	public void inicializarLoja(CombatController controller, EstadoCombate estado, String idLojaInicial) {
		this.mainController = controller;

		List<Personagem> players = estado.getCombatentes().stream().filter(p -> p.getFaccao().equals("JOGADOR"))
				.collect(Collectors.toList());

		if (!players.isEmpty()) {
			this.jogadorAtual = players.get(0);
		}

		carregarListaDeArquivosDeLoja();

		reconstruirRetratosCompradores(players);
		popularPreview(null);

		if (idLojaInicial != null && comboSelecaoLoja.getItems().contains(idLojaInicial)) {
			comboSelecaoLoja.getSelectionModel().select(idLojaInicial);
		} else if (!comboSelecaoLoja.getItems().isEmpty()) {
			comboSelecaoLoja.getSelectionModel().select(0);
		}
	}

	private void carregarListaDeArquivosDeLoja() {
		comboSelecaoLoja.getItems().clear();
		try {
			List<String> arquivos = FileLoader.listarArquivosDeDiretorio("/data/Lojas/", ".json");
			if (arquivos.isEmpty()) {
				arquivos = FileLoader.listarArquivosDeDiretorio("/data/lojas/", ".json");
			}
			for (String nomeArquivo : arquivos) {
				comboSelecaoLoja.getItems().add(nomeArquivo.replace(".json", ""));
			}
		} catch (Exception e) {
			System.err.println("Erro ao listar arquivos de lojas:");
			e.printStackTrace();
		}
	}

	private void reconstruirRetratosCompradores(List<Personagem> players) {
		compradoresContainer.getChildren().clear();
		for (Personagem p : players) {
			VBox card = new VBox(2);
			card.setAlignment(Pos.CENTER);
			card.setPadding(new Insets(4));
			card.setCursor(javafx.scene.Cursor.HAND);
			
			String nomeBase = p.getNome().toLowerCase().replace(" ", "_");
			String imagePath = "/portraits/" + nomeBase + ".png";
			javafx.scene.image.ImageView imgView = new javafx.scene.image.ImageView();
			imgView.setFitWidth(36);
			imgView.setFitHeight(36);
			imgView.setPreserveRatio(true);
			
			try {
				javafx.scene.image.Image portrait = br.com.dantesrpg.model.resources.images.ImageCache.get(imagePath, 36, 36);
				if (portrait != null && !portrait.isError()) {
					imgView.setImage(portrait);
				}
			} catch (Exception e) {
				// Fallback
			}
			
			StackPane imgFrame = new StackPane(imgView);
			imgFrame.setPrefSize(40, 40);
			imgFrame.setMaxSize(40, 40);
			imgFrame.setStyle("-fx-border-width: 2; -fx-border-radius: 20; -fx-background-radius: 20; -fx-background-color: #0d0c15; -fx-border-color: #3a3a4a;");
			
			Circle clip = new Circle(18, 18, 18);
			imgView.setClip(clip);

			Label lblNome = new Label(p.getNome());
			lblNome.setStyle("-fx-text-fill: #808090; -fx-font-size: 10px; -fx-font-weight: bold;");

			card.getChildren().addAll(imgFrame, lblNome);

			String tooltipText = p.getNome() + (p.getClasse() != null ? " (" + p.getClasse().getNome() + ")" : "")
					+ "\n\u2B50 Ouro: " + p.getInventario().getMoedasOuro()
					+ "\n\u25C9 Prata: " + p.getInventario().getMoedasPrata()
					+ "\n\u25CF Bronze: " + p.getInventario().getMoedasBronze();
			Tooltip tip = new Tooltip(tooltipText);
			tip.setShowDelay(Duration.millis(150));
			Tooltip.install(card, tip);

			card.setOnMouseClicked(e -> {
				this.jogadorAtual = p;
				atualizarSelecaoRetratos();
				atualizarUI();
			});

			card.setUserData(p);
			compradoresContainer.getChildren().add(card);
		}
		atualizarSelecaoRetratos();
	}

	private void atualizarSelecaoRetratos() {
		for (javafx.scene.Node node : compradoresContainer.getChildren()) {
			if (node instanceof VBox) {
				VBox card = (VBox) node;
				Personagem p = (Personagem) card.getUserData();
				
				if (!card.getChildren().isEmpty() && card.getChildren().get(0) instanceof StackPane) {
					StackPane imgFrame = (StackPane) card.getChildren().get(0);
					Label lblNome = (Label) card.getChildren().get(1);
					
					if (p == jogadorAtual) {
						imgFrame.setStyle("-fx-border-width: 2; -fx-border-radius: 20; -fx-background-radius: 20; -fx-background-color: #0d0c15; -fx-border-color: cyan; -fx-effect: dropshadow(gaussian, cyan, 6, 0.4, 0, 0);");
						lblNome.setStyle("-fx-text-fill: cyan; -fx-font-size: 10px; -fx-font-weight: bold;");
					} else {
						imgFrame.setStyle("-fx-border-width: 2; -fx-border-radius: 20; -fx-background-radius: 20; -fx-background-color: #0d0c15; -fx-border-color: #3a3a4a;");
						lblNome.setStyle("-fx-text-fill: #808090; -fx-font-size: 10px; -fx-font-weight: bold;");
					}
				}
			}
		}
	}

	private void carregarLoja(String nomeArquivo) {
		this.modoOverclock = false;
		this.modoSangue = false;
		popularPreview(null);
		Gson gson = new Gson();

		// Tenta carregar primeiro com '/data/Lojas/' (capitalizado), depois com '/data/lojas/'
		InputStream is = null;
		try {
			is = FileLoader.carregarArquivo("/data/Lojas/" + nomeArquivo + ".json");
		} catch (Exception e) {
			// ignore
		}
		if (is == null) {
			try {
				is = FileLoader.carregarArquivo("/data/lojas/" + nomeArquivo + ".json");
			} catch (Exception e) {
				// ignore
			}
		}

		if (is == null) {
			ofertasAtuais.clear();
			System.err.println("Erro Crítico: Não foi possível carregar o arquivo da loja: " + nomeArquivo);
			return;
		}

		try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
			Type mapType = new TypeToken<Map<String, Object>>() {
			}.getType();
			Map<String, Object> data = gson.fromJson(reader, mapType);

			String tipoLoja = (String) data.getOrDefault("tipo", "normal");
			if ("overclock".equalsIgnoreCase(tipoLoja)) {
				this.modoOverclock = true;
			} else if ("sangue".equalsIgnoreCase(tipoLoja)) {
				this.modoSangue = true;
			}

			montarOfertas(data, RandomGenerator.getDefault());

		} catch (Exception e) {
			ofertasAtuais.clear();
			System.err.println("Erro ao carregar loja: " + nomeArquivo);
			e.printStackTrace();
		}
	}

	// Sorteia ao abrir a loja. Filtros e troca de comprador reutilizam as mesmas ofertas e estoque.
	private void montarOfertas(Map<String, Object> dados, RandomGenerator sorteio) {
		ofertasAtuais.clear();
		var usados = new HashSet<String>();
		for (var fixa : entradas(dados, "itensOfertados")) {
			String id = (String) fixa.get("id");
			usados.add(id);
			// Algumas lojas antigas têm ofertas explícitas repetidas, com condições próprias.
			adicionarOferta(id, fixa, false);
		}
		for (var regra : entradas(dados, "selecoesPorAndar")) {
			var ids = mainController.getDistribuicaoEquipamentos().selecionar(Canal.LOJA, regra, usados, sorteio);
			for (String id : ids) {
				if (usados.add(id)) adicionarOferta(id, regra, true);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> entradas(Map<String, Object> dados, String campo) {
		if (!dados.containsKey(campo)) return List.of();
		if (!(dados.get(campo) instanceof List<?> lista) || lista.stream().anyMatch(o -> !(o instanceof Map)))
			throw new IllegalArgumentException(campo + " deve ser uma lista de objetos");
		return (List<Map<String, Object>>) lista;
	}

	private void adicionarOferta(String id, Map<String, Object> dados, boolean sorteada) {
		Item modelo = mainController.getItem(id);
		if (modelo == null) return;
		Oferta oferta;
		if (modoSangue) {
			oferta = criarOfertaDeSangue(modelo, dados);
			if (oferta == null) return;
		} else {
			double desconto = ((Number) dados.getOrDefault("desconto", 0)).doubleValue();
			if (!Double.isFinite(desconto) || desconto > 1)
				throw new IllegalArgumentException("Desconto inválido para " + id);
			int preco = sorteada && dados.containsKey("preco")
					? inteiroNaoNegativo(dados.get("preco"), "preco", id) : modelo.getValorMoedas();
			oferta = new Oferta(modelo, desconto, TipoCustoOferta.MOEDAS, preco);
		}
		if (dados.containsKey("estoque")) {
			oferta.estoque = inteiroNaoNegativo(dados.get("estoque"), "estoque", id);
		}
		if (oferta.estoque > 0) ofertasAtuais.add(oferta);
	}

	private static int inteiroNaoNegativo(Object valor, String campo, String id) {
		if (valor instanceof Number n && n.intValue() >= 0 && n.doubleValue() == n.intValue()) return n.intValue();
		throw new IllegalArgumentException(campo + " inválido para " + id);
	}

	private Oferta criarOfertaDeSangue(Item item, Map<String, Object> entry) {
		TipoCustoOferta tipoCusto = determinarTipoCustoSangue(entry);
		Object precoJson = obterPrecoSangue(entry, tipoCusto);
		if (!(precoJson instanceof Number)) {
			System.err.println("Oferta de sangue ignorada: preço não informado para " + item.getNome());
			return null;
		}

		int preco = ((Number) precoJson).intValue();
		if (preco < 0) {
			System.err.println("Oferta de sangue ignorada: preço negativo para " + item.getNome());
			return null;
		}
		return new Oferta(item, 0.0, tipoCusto, preco);
	}

	private TipoCustoOferta determinarTipoCustoSangue(Map<String, Object> entry) {
		Object tipoCustoJson = entry.get("tipoCusto");
		if (tipoCustoJson instanceof String) {
			String tipoCusto = ((String) tipoCustoJson).toUpperCase(Locale.ROOT);
			if (tipoCusto.contains("VIDA")) {
				return TipoCustoOferta.VIDA_MAXIMA_BASE;
			}
			if (tipoCusto.contains("PECADO")) {
				return TipoCustoOferta.PECADOS;
			}
		}

		if (entry.containsKey("precoVidaMaximaBase") || entry.containsKey("custoVidaMaximaBase")) {
			return TipoCustoOferta.VIDA_MAXIMA_BASE;
		}
		return TipoCustoOferta.PECADOS;
	}

	private Object obterPrecoSangue(Map<String, Object> entry, TipoCustoOferta tipoCusto) {
		if (entry.containsKey("preco")) {
			return entry.get("preco");
		}
		if (tipoCusto == TipoCustoOferta.VIDA_MAXIMA_BASE) {
			if (entry.containsKey("precoVidaMaximaBase")) return entry.get("precoVidaMaximaBase");
			if (entry.containsKey("custoVidaMaximaBase")) return entry.get("custoVidaMaximaBase");
		}
		if (entry.containsKey("precoPecado")) return entry.get("precoPecado");
		if (entry.containsKey("precoPecados")) return entry.get("precoPecados");
		if (entry.containsKey("precoSangue")) return entry.get("precoSangue");
		if (entry.containsKey("custoPecado")) return entry.get("custoPecado");
		return entry.get("custoVidaMaximaBase");
	}

	// =============================================
	// === ATUALIZAÇÃO DA UI
	// =============================================

	private void atualizarUI() {
		itensVendaContainer.getChildren().clear();
		inventarioJogadorContainer.getChildren().clear();
		cardOfertaSelecionado = null;

		if (jogadorAtual == null) return;

		atualizarHeader();
		atualizarMoedas();
		atualizarTooltipsCompradores();
		atualizarCatalogo();
		atualizarInventarioJogador();
	}

	private void atualizarTooltipsCompradores() {
		for (javafx.scene.Node node : compradoresContainer.getChildren()) {
			if (!(node instanceof VBox)) continue;
			Personagem personagem = (Personagem) node.getUserData();
			if (personagem == null) continue;

			String tooltipText;
			if (modoSangue) {
				tooltipText = personagem.getNome()
						+ "\n Vida Base: " + formatarNumero(personagem.getVidaMaximaBase())
						+ "\n Pecado: " + personagem.getPecado();
			} else {
				tooltipText = personagem.getNome()
						+ "\n\u2B50 Ouro: " + personagem.getInventario().getMoedasOuro()
						+ "\n\u25C9 Prata: " + personagem.getInventario().getMoedasPrata()
						+ "\n\u25CF Bronze: " + personagem.getInventario().getMoedasBronze();
			}
			Tooltip.install(node, new Tooltip(tooltipText));
		}
	}

	private void atualizarHeader() {
		String nomeLoja = comboSelecaoLoja.getValue();
		if (nomeLoja != null) {
			labelNomeLoja.setText(nomeLoja.replace("_", " "));
		}

		// Badge de tipo
		if (modoSangue) {
			labelTipoLoja.setText("\uD83E\uDE78 LOJA DE SANGUE");
			labelTipoLoja.getStyleClass().removeAll("loja-badge-normal", "loja-badge-overclock", "loja-badge-sangue");
			labelTipoLoja.getStyleClass().add("loja-badge-sangue");
		} else if (modoOverclock) {
			labelTipoLoja.setText("\u26A1 OVERCLOCK");
			labelTipoLoja.getStyleClass().removeAll("loja-badge-normal", "loja-badge-overclock", "loja-badge-sangue");
			labelTipoLoja.getStyleClass().add("loja-badge-overclock");
		} else {
			labelTipoLoja.setText("COMPRA & VENDA");
			labelTipoLoja.getStyleClass().removeAll("loja-badge-normal", "loja-badge-overclock", "loja-badge-sangue");
			labelTipoLoja.getStyleClass().add("loja-badge-normal");
		}
	}

	private void atualizarMoedas() {
		Inventario inv = jogadorAtual.getInventario();
		if (modoSangue) {
			labelMoedasOuro.setText("\u2764 " + formatarNumero(jogadorAtual.getVidaMaximaBase()) + " Vida Base");
			labelMoedasPrata.setText("\u2620 " + jogadorAtual.getPecado() + " Pecados");
			labelMoedasOuro.getStyleClass().removeAll("moeda-ouro", "moeda-prata", "moeda-bronze", "loja-recurso-sangue");
			labelMoedasPrata.getStyleClass().removeAll("moeda-ouro", "moeda-prata", "moeda-bronze", "loja-recurso-sangue");
			labelMoedasOuro.getStyleClass().add("loja-recurso-sangue");
			labelMoedasPrata.getStyleClass().add("loja-recurso-sangue");
			labelMoedasBronze.setVisible(false);
			labelMoedasBronze.setManaged(false);
			return;
		}

		labelMoedasBronze.setVisible(true);
		labelMoedasBronze.setManaged(true);
		labelMoedasOuro.getStyleClass().removeAll("moeda-ouro", "moeda-prata", "moeda-bronze", "loja-recurso-sangue");
		labelMoedasPrata.getStyleClass().removeAll("moeda-ouro", "moeda-prata", "moeda-bronze", "loja-recurso-sangue");
		labelMoedasBronze.getStyleClass().removeAll("moeda-ouro", "moeda-prata", "moeda-bronze", "loja-recurso-sangue");
		labelMoedasOuro.getStyleClass().add("moeda-ouro");
		labelMoedasPrata.getStyleClass().add("moeda-prata");
		labelMoedasBronze.getStyleClass().add("moeda-bronze");
		labelMoedasOuro.setText("\u2B50 " + inv.getMoedasOuro() + " Ouro");
		labelMoedasPrata.setText("\u25C9 " + inv.getMoedasPrata() + " Prata");
		labelMoedasBronze.setText("\u25CF " + inv.getMoedasBronze() + " Bronze");
	}

	// =============================================
	// === CATÁLOGO DE ITENS À VENDA
	// =============================================

	private void atualizarCatalogo() {
		String busca = txtBusca.getText() != null ? txtBusca.getText().trim().toLowerCase() : "";
		String categoriaSelecionada = comboFiltroCategoria.getValue() != null ? comboFiltroCategoria.getValue() : "Todas";
		String raridadeSelecionada = comboFiltroRaridade.getValue() != null ? comboFiltroRaridade.getValue() : "Todas";
		String wieldingSelecionado = comboFiltroWielding.getValue() != null ? comboFiltroWielding.getValue() : "Qualquer";
		String tipoArmaSelecionado = comboFiltroTipoArma.getValue() != null ? comboFiltroTipoArma.getValue() : "Ambos";

		List<Oferta> ofertasFiltradas = ofertasAtuais.stream().filter(o -> {
			boolean matchesBusca = busca.isEmpty() 
				|| (o.item.getNome() != null && o.item.getNome().toLowerCase().contains(busca))
				|| (o.item.getDescricao() != null && o.item.getDescricao().toLowerCase().contains(busca));

			if (!matchesBusca) return false;

			if ("Armas ⚔️".equals(categoriaSelecionada)) {
				if (!(o.item instanceof Arma)) return false;
			} else if ("Armaduras 🛡️".equals(categoriaSelecionada)) {
				if (!(o.item instanceof Armadura)) return false;
			} else if ("Amuletos 💠".equals(categoriaSelecionada)) {
				if (!(o.item instanceof Amuleto)) return false;
			} else if ("Consumíveis 🧪".equals(categoriaSelecionada)) {
				if (!(o.item instanceof Consumivel)) return false;
			} else if ("Outros 📦".equals(categoriaSelecionada)) {
				if (o.item instanceof Arma || o.item instanceof Armadura || o.item instanceof Amuleto || o.item instanceof Consumivel) return false;
			}

			if (!"Todas".equals(raridadeSelecionada)) {
				if (o.item instanceof Arma) {
					Arma a = (Arma) o.item;
					if (a.getRaridade() == null || !a.getRaridade().name().equalsIgnoreCase(raridadeSelecionada)) return false;
				} else {
					return false;
				}
			}

			if (o.item instanceof Arma) {
				Arma a = (Arma) o.item;
				if (!"Qualquer".equals(wieldingSelecionado)) {
					if ("1 Mão".equals(wieldingSelecionado) && a.isDuasMaos()) return false;
					if ("2 Mãos".equals(wieldingSelecionado) && !a.isDuasMaos()) return false;
				}
				if (!"Ambos".equals(tipoArmaSelecionado)) {
					boolean isRanged = (a instanceof br.com.dantesrpg.model.items.equipamentos.ArmaRanged) || "Ranged".equalsIgnoreCase(a.getTipo());
					if ("Melee".equals(tipoArmaSelecionado) && isRanged) return false;
					if ("Ranged".equals(tipoArmaSelecionado) && !isRanged) return false;
				}
			} else {
				if (!"Qualquer".equals(wieldingSelecionado) || !"Ambos".equals(tipoArmaSelecionado)) return false;
			}
			return true;
		}).collect(Collectors.toList());

		if (ofertasFiltradas.isEmpty()) {
			Label lblVazio = new Label(ofertasAtuais.isEmpty() ? "Nenhum item disponível nesta loja." : "Nenhum item corresponde aos filtros.");
			lblVazio.getStyleClass().addAll("texto-secundario-tematico", "texto-italico");
			itensVendaContainer.getChildren().add(lblVazio);
			return;
		}

		// Categorizar itens
		List<Oferta> armas = new ArrayList<>();
		List<Oferta> armaduras = new ArrayList<>();
		List<Oferta> amuletos = new ArrayList<>();
		List<Oferta> consumiveis = new ArrayList<>();
		List<Oferta> outros = new ArrayList<>();

		for (Oferta o : ofertasFiltradas) {
			if (o.item instanceof Arma) armas.add(o);
			else if (o.item instanceof Armadura) armaduras.add(o);
			else if (o.item instanceof Amuleto) amuletos.add(o);
			else if (o.item instanceof Consumivel) consumiveis.add(o);
			else outros.add(o);
		}

		adicionarCategoria("\u2694 Armas", armas);
		adicionarCategoria("\uD83D\uDEE1 Armaduras", armaduras);
		adicionarCategoria("\uD83D\uDCAE Amuletos", amuletos);
		adicionarCategoria("\uD83E\uDDEA Consumíveis", consumiveis);
		adicionarCategoria("\uD83D\uDCE6 Outros", outros);
	}

	private void adicionarCategoria(String titulo, List<Oferta> ofertas) {
		if (ofertas.isEmpty()) return;

		Label lblCategoria = new Label(titulo);
		lblCategoria.getStyleClass().add("loja-categoria-header");
		lblCategoria.setMaxWidth(Double.MAX_VALUE);
		itensVendaContainer.getChildren().add(lblCategoria);

		for (Oferta oferta : ofertas) {
			itensVendaContainer.getChildren().add(criarCardOferta(oferta));
		}
	}

	private HBox criarCardOferta(Oferta oferta) {
		HBox card = new HBox(8);
		card.getStyleClass().add("loja-card-oferta");
		MolduraGotica.aplicar(card);
		card.setAlignment(Pos.CENTER_LEFT);

		card.setOnMouseClicked(e -> {
			popularPreview(oferta.item);
			selecionarCardOferta(card);
		});

		// Ícone de tipo
		Label lblIcone = new Label(getIconeTipo(oferta.item));
		lblIcone.getStyleClass().add("loja-tipo-icone");

		// Nome com cor de raridade
		Label lblNome = new Label(oferta.item.getNomeComOverclock());
		lblNome.setWrapText(true);
		lblNome.setMinWidth(0);
		lblNome.setMaxWidth(Double.MAX_VALUE);
		HBox.setHgrow(lblNome, Priority.ALWAYS);
		lblNome.getStyleClass().add("loja-item-nome");
		ItemVisualUtils.aplicarClasseRaridade(lblNome, oferta.item);
		if (oferta.item.isOverclockado() || oferta.item.getNome().contains("Overclock")) {
			lblNome.getStyleClass().add("loja-item-overclock-nome");
		}
		ItemVisualUtils.aplicarBrilhoNoInventario(lblNome, oferta.item);

		// Badge de desconto
		HBox nomeBox = new HBox(6);
		nomeBox.setMinWidth(0);
		nomeBox.setAlignment(Pos.CENTER_LEFT);
		nomeBox.getChildren().addAll(lblIcone, lblNome);
		if (oferta.estoque != Integer.MAX_VALUE) lblNome.setText(lblNome.getText() + " · Estoque " + oferta.estoque);

		if (oferta.desconto > 0) {
			Label lblDesconto = new Label("-" + (int) (oferta.desconto * 100) + "%");
			lblDesconto.getStyleClass().addAll("loja-badge-desconto", getBadgeDescontoClass(oferta.desconto));
			nomeBox.getChildren().add(lblDesconto);
		} else if (oferta.desconto < 0) {
			Label lblAcrescimo = new Label("+" + (int) (Math.abs(oferta.desconto) * 100) + "%");
			lblAcrescimo.getStyleClass().addAll("loja-badge-desconto", "loja-badge-desconto-aumento");
			nomeBox.getChildren().add(lblAcrescimo);
		}

		HBox.setHgrow(nomeBox, Priority.ALWAYS);

		// Preço
		int precoFinal = oferta.getPrecoFinal();
		Label lblPreco = criarLabelPreco(precoFinal, oferta);

		// Botão Comprar
		Button btnComprar = new Button("Comprar");
		btnComprar.getStyleClass().add("loja-btn-comprar");

		// Seletor de Quantidade
		int[] qtdHolder = { 1 };
		HBox seletorQtdBox = new HBox(4);
		seletorQtdBox.setAlignment(Pos.CENTER);
		
		Button btnMenos = new Button("-");
		btnMenos.getStyleClass().add("loja-btn-qtd");
		
		Label lblQtd = new Label("1");
		lblQtd.getStyleClass().add("loja-lbl-qtd");
		
		Button btnMais = new Button("+");
		btnMais.getStyleClass().add("loja-btn-qtd");
		
		seletorQtdBox.getChildren().addAll(btnMenos, lblQtd, btnMais);

		java.util.function.Consumer<Integer> atualizarQtd = (novaQtd) -> {
			int total = precoFinal * novaQtd;
			
			// Atualiza o display de moedas no card
			lblPreco.setText(formatarPreco(total, oferta));

			boolean ok = verificarPodeComprar(total, oferta);
			btnComprar.setDisable(!ok);
			if (!ok) {
				Tooltip tp = new Tooltip("Recurso insuficiente! Exige " + total + " " + oferta.getDescricaoCusto());
				tp.setShowDelay(Duration.millis(300));
				btnComprar.setTooltip(tp);
			} else {
				btnComprar.setTooltip(null);
			}
		};

		btnMenos.setOnAction(e -> {
			if (qtdHolder[0] > 1) {
				qtdHolder[0]--;
				lblQtd.setText(String.valueOf(qtdHolder[0]));
				atualizarQtd.accept(qtdHolder[0]);
			}
		});

		btnMais.setOnAction(e -> {
			if (qtdHolder[0] < Math.min(99, oferta.estoque)) {
				qtdHolder[0]++;
				lblQtd.setText(String.valueOf(qtdHolder[0]));
				atualizarQtd.accept(qtdHolder[0]);
			}
		});

		btnComprar.setOnAction(e -> comprarItem(oferta, qtdHolder[0]));

		boolean podeComprar = verificarPodeComprar(precoFinal, oferta);
		btnComprar.setDisable(!podeComprar);
		if (!podeComprar) {
			Tooltip tp = new Tooltip("Recurso insuficiente: " + oferta.getDescricaoCusto() + "!");
			tp.setShowDelay(Duration.millis(300));
			btnComprar.setTooltip(tp);
		}

		lblPreco.setMinWidth(Region.USE_PREF_SIZE);
		seletorQtdBox.setMinWidth(Region.USE_PREF_SIZE);
		btnComprar.setMinWidth(Region.USE_PREF_SIZE);
		FlowPane controles = new FlowPane(8, 6, lblPreco, seletorQtdBox);
		controles.setPrefWrapLength(280);
		if (!modoOverclock && !modoSangue) {
			Button btnBarganhar = new Button("Barganhar");
			btnBarganhar.setMinWidth(Region.USE_PREF_SIZE);
			btnBarganhar.getStyleClass().add("loja-btn-barganhar");
			btnBarganhar.setOnAction(e -> abrirModalBarganha(oferta, qtdHolder[0]));
			controles.getChildren().add(btnBarganhar);
		}
		controles.getChildren().add(btnComprar);
		VBox conteudo = new VBox(8, nomeBox, controles);
		conteudo.setMinWidth(0);
		HBox.setHgrow(conteudo, Priority.ALWAYS);
		card.getChildren().add(conteudo);

		// Borda com cor de desconto
		if (oferta.desconto > 0) {
			String corBorda = getCorDesconto(oferta.desconto);
			card.setStyle(card.getStyle() + "-rpg-gothic-metal: " + corBorda + ";");
		}

		return card;
	}

	private void selecionarCardOferta(HBox novoCard) {
		selecionarCardLoja(novoCard);
	}

	private void selecionarCardLoja(javafx.scene.layout.Pane novoCard) {
		if (cardOfertaSelecionado != null) {
			cardOfertaSelecionado.getStyleClass().remove("loja-card-oferta-selected");
		}
		novoCard.getStyleClass().add("loja-card-oferta-selected");
		cardOfertaSelecionado = novoCard;
	}

	// =============================================
	// === INVENTÁRIO DO JOGADOR
	// =============================================

	private void atualizarInventarioJogador() {
		Inventario inv = jogadorAtual.getInventario();

		if (modoOverclock) {
			// Token count
			int tokensDisponiveis = contarTokensOverclock();
			Label lblTokens = new Label("\u26A1 Tokens de Overclock: " + tokensDisponiveis);
			lblTokens.getStyleClass().add("loja-token-count");
			lblTokens.setMaxWidth(Double.MAX_VALUE);
			inventarioJogadorContainer.getChildren().add(lblTokens);

			// Equipamento atual
			adicionarSeparadorCategoria("Equipado");

			if (jogadorAtual.getArmaEquipada() != null) {
				inventarioJogadorContainer.getChildren().add(
						criarCardOverclock(jogadorAtual.getArmaEquipada(), "Arma"));
			}
			if (jogadorAtual.getArmaduraEquipada() != null) {
				inventarioJogadorContainer.getChildren().add(
						criarCardOverclock(jogadorAtual.getArmaduraEquipada(), "Armadura"));
			}
			if (jogadorAtual.getAmuleto1() != null) {
				inventarioJogadorContainer.getChildren().add(
						criarCardOverclock(jogadorAtual.getAmuleto1(), "Amuleto 1"));
			}
			if (jogadorAtual.getAmuleto2() != null) {
				inventarioJogadorContainer.getChildren().add(
						criarCardOverclock(jogadorAtual.getAmuleto2(), "Amuleto 2"));
			}

			// Itens do inventário
			Map<String, Integer> inventarioAgrupado = inv.getItensAgrupados();
			boolean temEquipamentoNoInv = false;
			for (Map.Entry<String, Integer> entry : inventarioAgrupado.entrySet()) {
				Item itemModelo = mainController.getItem(entry.getKey());
				if (itemModelo != null) {
					int ocGrau = inv.getOverclockDoItem(entry.getKey());
					if (ocGrau > 0) itemModelo.setGrauOverclock(ocGrau);
				}
				if (itemModelo != null && (itemModelo instanceof Arma || itemModelo instanceof Armadura || itemModelo instanceof Amuleto)) {
					if (!temEquipamentoNoInv) {
						adicionarSeparadorCategoria("Inventário");
						temEquipamentoNoInv = true;
					}
					String slotLabel = "Inv";
					if (itemModelo instanceof Arma) slotLabel = "Arma (Inv)";
					else if (itemModelo instanceof Armadura) slotLabel = "Armad. (Inv)";
					else if (itemModelo instanceof Amuleto) slotLabel = "Amul. (Inv)";
					inventarioJogadorContainer.getChildren().add(
							criarCardOverclock(itemModelo, slotLabel));
				}
			}
		} else if (modoSangue) {
			adicionarSeparadorCategoria("Itens do jogador");
			Map<String, Integer> inventarioAgrupado = inv.getItensAgrupados();
			if (inventarioAgrupado.isEmpty()) {
				Label lblVazio = new Label("Inventário vazio.");
				lblVazio.getStyleClass().addAll("texto-secundario-tematico", "texto-italico");
				inventarioJogadorContainer.getChildren().add(lblVazio);
			} else {
				for (Map.Entry<String, Integer> entry : inventarioAgrupado.entrySet()) {
					Item itemModelo = mainController.getItem(entry.getKey());
					if (itemModelo != null) {
						int ocGrau = inv.getOverclockDoItem(entry.getKey());
						if (ocGrau > 0) itemModelo.setGrauOverclock(ocGrau);
						inventarioJogadorContainer.getChildren().add(criarCardVendaJogador(itemModelo, entry.getValue()));
					}
				}
			}
		} else {
			// Modo loja normal
			Map<String, Integer> inventarioAgrupado = inv.getItensAgrupados();
			if (inventarioAgrupado.isEmpty()) {
				Label lblVazio = new Label("Inventário vazio.");
				lblVazio.getStyleClass().addAll("texto-secundario-tematico", "texto-italico");
				inventarioJogadorContainer.getChildren().add(lblVazio);
			} else {
				for (Map.Entry<String, Integer> entry : inventarioAgrupado.entrySet()) {
					Item itemModelo = mainController.getItem(entry.getKey());
					if (itemModelo != null) {
						int ocGrau = inv.getOverclockDoItem(entry.getKey());
						if (ocGrau > 0) itemModelo.setGrauOverclock(ocGrau);
						inventarioJogadorContainer.getChildren().add(criarCardVendaJogador(itemModelo, entry.getValue()));
					}
				}
			}
		}
	}

	private void adicionarSeparadorCategoria(String titulo) {
		Label lbl = new Label(titulo);
		lbl.getStyleClass().add("loja-categoria-header");
		lbl.setMaxWidth(Double.MAX_VALUE);
		inventarioJogadorContainer.getChildren().add(lbl);
	}

	private HBox criarCardVendaJogador(Item item, int quantidade) {
		HBox card = new HBox(8);
		card.getStyleClass().add("loja-card-inventario");
		MolduraGotica.aplicar(card);
		card.setAlignment(Pos.CENTER_LEFT);
		card.setOnMouseClicked(e -> { popularPreview(item); selecionarCardOferta(card); });

		// Ícone
		Label lblIcone = new Label(getIconeTipo(item));
		lblIcone.getStyleClass().add("loja-tipo-icone");

		// Nome
		String nomeExibicao = item.isOverclockado() ? item.getNomeComOverclock() : item.getNome();
		Label lblNome = new Label(nomeExibicao);
		lblNome.getStyleClass().add("loja-item-nome");
		ItemVisualUtils.aplicarClasseRaridade(lblNome, item);
		if (item.isOverclockado()) {
			lblNome.getStyleClass().add("loja-item-overclock-nome");
		}
		ItemVisualUtils.aplicarBrilhoNoInventario(lblNome, item);

		// Quantidade
		Label lblQtd = new Label("x" + quantidade);
		lblQtd.getStyleClass().add("texto-secundario-tematico");

		HBox nomeBox = new HBox(6);
		nomeBox.setAlignment(Pos.CENTER_LEFT);
		nomeBox.getChildren().addAll(lblNome, lblQtd);
		HBox.setHgrow(nomeBox, Priority.ALWAYS);

		// Botão Vender
		card.getChildren().addAll(lblIcone, nomeBox);
		if (!modoSangue) {
			Button btnVender = new Button("Vender");
			btnVender.getStyleClass().add("loja-btn-vender");
			btnVender.setOnAction(e -> venderItemManual(item));
			card.getChildren().add(btnVender);
		}
		return card;
	}

	// =============================================
	// === OVERCLOCK
	// =============================================

	private int contarTokensOverclock() {
		Map<String, Integer> itens = jogadorAtual.getInventario().getItensAgrupados();
		return itens.getOrDefault("TokenDeOverclock", 0);
	}

	private void consumirTokenOverclock() {
		Item tokenModelo = mainController.getItem("TokenDeOverclock");
		if (tokenModelo != null) {
			jogadorAtual.getInventario().removerItem(tokenModelo);
		}
	}

	private VBox criarCardOverclock(Item equipamento, String slotNome) {
		VBox card = new VBox(4);
		card.getStyleClass().add("loja-card-overclock");
		MolduraGotica.aplicar(card);
		card.setOnMouseClicked(e -> { popularPreview(equipamento); selecionarCardLoja(card); });

		int grauAtual = equipamento.getGrauOverclock();
		boolean isMax = grauAtual >= Item.OVERCLOCK_MAXIMO;

		// Header: slot + nome
		HBox headerRow = new HBox(8);
		headerRow.setAlignment(Pos.CENTER_LEFT);

		Label lblSlot = new Label("[" + slotNome + "]");
		lblSlot.getStyleClass().addAll("loja-item-slot", "texto-secundario-tematico");

		String nomeExibicao = equipamento.isOverclockado() ? equipamento.getNomeComOverclock() : equipamento.getNome();
		Label lblNome = new Label(nomeExibicao);
		lblNome.getStyleClass().add("loja-item-nome");
		ItemVisualUtils.aplicarClasseRaridade(lblNome, equipamento);
		if (equipamento.isOverclockado()) {
			lblNome.getStyleClass().add("loja-item-overclock-nome");
		}
		if (slotNome.contains("Inv")) {
			ItemVisualUtils.aplicarBrilhoNoInventario(lblNome, equipamento);
		} else {
			ItemVisualUtils.aplicarPulsacaoEquipado(lblNome, equipamento);
		}
		HBox.setHgrow(lblNome, Priority.ALWAYS);

		headerRow.getChildren().addAll(lblSlot, lblNome);

		// Barra de progresso do overclock
		StackPane barraOC = criarBarraOverclock(grauAtual);

		// Info row: preview + botão
		HBox infoRow = new HBox(8);
		infoRow.setAlignment(Pos.CENTER_LEFT);

		String previewStats = gerarPreviewOverclock(equipamento);
		Label lblPreview = new Label(previewStats);
		lblPreview.setStyle("-fx-text-fill: #2ecc71; -fx-font-size: 11px;");
		HBox.setHgrow(lblPreview, Priority.ALWAYS);

		Button btnOverclock;
		if (isMax) {
			btnOverclock = new Button("MAX");
			btnOverclock.getStyleClass().add("loja-btn-overclock-max");
			btnOverclock.setDisable(true);
		} else {
			btnOverclock = new Button("\u26A1 Overclockar");
			btnOverclock.getStyleClass().add("loja-btn-overclock");
			boolean temToken = contarTokensOverclock() > 0;
			btnOverclock.setDisable(!temToken);
			if (!temToken) {
				Tooltip tp = new Tooltip("Sem Tokens de Overclock!");
				tp.setShowDelay(Duration.millis(300));
				btnOverclock.setTooltip(tp);
			}
			btnOverclock.setOnAction(e -> executarOverclock(equipamento, slotNome));
		}

		infoRow.getChildren().addAll(lblPreview, btnOverclock);

		card.getChildren().addAll(headerRow, barraOC, infoRow);
		return card;
	}

	private StackPane criarBarraOverclock(int grauAtual) {
		StackPane container = new StackPane();
		container.setPrefHeight(12);
		container.setMaxWidth(Double.MAX_VALUE);

		Region track = new Region();
		track.getStyleClass().add("overclock-bar-track");
		track.setMaxWidth(Double.MAX_VALUE);
		track.setPrefHeight(12);

		double percentual = grauAtual / (double) Item.OVERCLOCK_MAXIMO;
		boolean isMax = grauAtual >= Item.OVERCLOCK_MAXIMO;

		Region fill = new Region();
		fill.getStyleClass().add(isMax ? "overclock-bar-fill-max" : "overclock-bar-fill");
		fill.setPrefHeight(8);
		fill.setMaxHeight(8);
		fill.maxWidthProperty().bind(container.widthProperty().multiply(percentual).subtract(4));
		fill.setMinWidth(0);
		StackPane.setAlignment(fill, Pos.CENTER_LEFT);
		StackPane.setMargin(fill, new Insets(2));

		Label texto = new Label(grauAtual + "/" + Item.OVERCLOCK_MAXIMO);
		texto.setStyle("-fx-text-fill: white; -fx-font-size: 9px; -fx-font-weight: bold; "
				+ "-fx-effect: dropshadow(gaussian, black, 2, 0.8, 0, 0);");

		container.getChildren().addAll(track, fill, texto);
		return container;
	}

	private String gerarPreviewOverclock(Item equipamento) {
		int grauAtual = equipamento.getGrauOverclock();
		if (grauAtual >= Item.OVERCLOCK_MAXIMO) return "Overclock MAXIMO!";

		double multProximo = 1.0 + Item.OVERCLOCK_BONUS_POR_GRAU * (grauAtual + 1);

		if (equipamento instanceof Arma) {
			Arma arma = (Arma) equipamento;
			int danoAtual = arma.getDanoBase();
			int danoProximo = (int) Math.round(arma.getDanoBaseOriginal() * multProximo);
			return "Dano: " + danoAtual + " \u2192 " + danoProximo;
		} else if (equipamento instanceof Armadura) {
			Armadura arm = (Armadura) equipamento;
			int defAtual = arm.getArmaduraBase();
			int defProximo = (int) Math.round(arm.getArmaduraBaseOriginal() * multProximo);
			return "Defesa: " + defAtual + " \u2192 " + defProximo;
		} else if (equipamento instanceof Amuleto) {
			Amuleto amu = (Amuleto) equipamento;
			int defAtual = amu.getArmaduraBonus();
			int defProximo = (int) Math.round(amu.getArmaduraBonusOriginal() * multProximo);
			if (amu.getArmaduraBonusOriginal() > 0) {
				return "Defesa: " + defAtual + " \u2192 " + defProximo;
			}
			return "+" + (int) (multProximo * 100) + "% nos modificadores";
		}
		return "";
	}

	private void executarOverclock(Item equipamento, String slotNome) {
		if (equipamento.getGrauOverclock() >= Item.OVERCLOCK_MAXIMO) {
			Alert alert = new Alert(Alert.AlertType.WARNING, "Este equipamento já está no grau máximo de Overclock!");
			alert.show();
			return;
		}

		if (contarTokensOverclock() <= 0) {
			Alert alert = new Alert(Alert.AlertType.WARNING, "Você não possui Tokens de Overclock!");
			alert.show();
			return;
		}

		boolean veioDoInventario = slotNome.contains("Inv");
		if (veioDoInventario) {
			equiparItemDoInventario(equipamento);
		}

		int grauAnterior = equipamento.getGrauOverclock();
		int novoGrau = grauAnterior + 1;

		consumirTokenOverclock();
		equipamento.setGrauOverclock(novoGrau);

		mainController.salvarEstadoJogadores();
		atualizarUI();

		Alert info = new Alert(Alert.AlertType.INFORMATION);
		info.setTitle("Overclock Realizado!");
		info.setHeaderText("\u26A1 " + equipamento.getNomeComOverclock());
		String msgExtra = veioDoInventario ? "\nItem foi equipado automaticamente." : "";
		info.setContentText("Grau " + grauAnterior + " \u2192 " + novoGrau
				+ "\nBônus total: +" + (int) (novoGrau * Item.OVERCLOCK_BONUS_POR_GRAU * 100) + "% nos atributos base"
				+ msgExtra);
		info.show();
	}

	private void equiparItemDoInventario(Item equipamento) {
		Inventario inv = jogadorAtual.getInventario();

		if (equipamento instanceof Arma) {
			inv.removerItem(equipamento);
			Arma arma = (Arma) equipamento;
			if (!jogadorAtual.equiparArma(arma)) {
				inv.adicionarItem(equipamento);
				Alert alert = new Alert(Alert.AlertType.WARNING);
				alert.setTitle("Wielding insuficiente");
				alert.setHeaderText("Nao foi possivel equipar " + arma.getNome());
				alert.setContentText("Wielding livre: " + jogadorAtual.getWieldingDisponivel()
						+ " | arma exige: " + arma.getWielding());
				alert.showAndWait();
				return;
			}
		} else if (equipamento instanceof Armadura) {
			Armadura armaduraAtual = jogadorAtual.getArmaduraEquipada();
			inv.removerItem(equipamento);
			if (armaduraAtual != null) inv.adicionarItem(armaduraAtual);
			jogadorAtual.setArmaduraEquipada((Armadura) equipamento);
		} else if (equipamento instanceof Amuleto) {
			Amuleto amuletoAtual = jogadorAtual.getAmuleto1();
			inv.removerItem(equipamento);
			if (amuletoAtual != null) inv.adicionarItem(amuletoAtual);
			jogadorAtual.setAmuleto1((Amuleto) equipamento);
		}
	}

	// =============================================
	// === COMPRA E VENDA
	// =============================================

	private void comprarItem(Oferta oferta, int quantidade) {
		comprarItem(oferta, quantidade, oferta.getPrecoFinal());
	}

	private void comprarItem(Oferta oferta, int quantidade, int precoUnitario) {
		if (!ofertasAtuais.contains(oferta) || quantidade <= 0 || quantidade > oferta.estoque) return;
		if (precoUnitario < 0 || (long) precoUnitario * quantidade > Integer.MAX_VALUE) {
			mostrarAlertaErro("Preço inválido", "Revise o preço ou a quantidade da compra.");
			return;
		}
		Inventario inv = jogadorAtual.getInventario();
		int precoTotal = precoUnitario * quantidade;

		boolean sucesso = false;

		if (modoSangue) {
			sucesso = aplicarCustoSangue(oferta, precoTotal);
		} else {
			String moedaTipo = oferta.item.getTipoMoeda();
			if ("OURO".equalsIgnoreCase(moedaTipo)) {
				if (inv.gastarOuro(precoTotal)) sucesso = true;
			} else if ("PRATA".equalsIgnoreCase(moedaTipo)) {
				if (inv.gastarPrata(precoTotal)) sucesso = true;
			} else {
				if (inv.gastarBronze(precoTotal)) sucesso = true;
			}
		}

		if (sucesso) {
			if (oferta.estoque != Integer.MAX_VALUE) {
				oferta.estoque -= quantidade;
				if (oferta.estoque == 0) ofertasAtuais.remove(oferta);
			}
			for (int i = 0; i < quantidade; i++) {
				if (oferta.item instanceof Consumivel) {
					Map<String, Double> efeitos = ((Consumivel) oferta.item).getEfeitos();
					if (efeitos != null && efeitos.containsKey("RECEBE_PRATA")) {
						inv.receberPrata(efeitos.get("RECEBE_PRATA").intValue());
					} else if (efeitos != null && efeitos.containsKey("RECEBE_OURO")) {
						inv.receberOuro(efeitos.get("RECEBE_OURO").intValue());
					} else {
						inv.adicionarItem(oferta.item);
					}
				} else {
					inv.adicionarItem(oferta.item);
				}
			}

			// Enviar log de transação normal
			String descricaoCusto = modoSangue ? oferta.getDescricaoCusto() : traduzirMoeda(oferta.item.getTipoMoeda());
			String logMsg = String.format("[LOJA] %s comprou %dx %s por %d %s",
					jogadorAtual.getNome(), quantidade, oferta.item.getNome(), precoTotal, descricaoCusto);
			System.out.println(logMsg);

			mainController.salvarEstadoJogadores();
			atualizarUI();
		} else {
			Alert alert = new Alert(Alert.AlertType.WARNING,
					modoSangue ? "Recurso insuficiente para realizar esta compra!" : "Moeda incorreta ou insuficiente!");
			alert.show();
		}
	}

	private boolean aplicarCustoSangue(Oferta oferta, int precoTotal) {
		if (!verificarPodeComprar(precoTotal, oferta)) {
			return false;
		}

		if (oferta.tipoCusto == TipoCustoOferta.PECADOS) {
			jogadorAtual.setPecado(jogadorAtual.getPecado() + precoTotal);
			return true;
		}

		double vidaBaseNova = jogadorAtual.getVidaMaximaBase() - precoTotal;
		if (vidaBaseNova < 1.0) {
			return false;
		}
		jogadorAtual.setVidaMaximaBase(vidaBaseNova);
		jogadorAtual.recalcularAtributosEstatisticas();
		return true;
	}

	private void abrirModalBarganha(Oferta oferta, int quantidade) {
		if (oferta == null || jogadorAtual == null) return;

		Item item = oferta.item;
		int precoOriginalUnitario = oferta.getPrecoFinal();
		int precoOriginalTotal = precoOriginalUnitario * quantidade;
		String moedaTipo = item.getTipoMoeda();

		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Barganhar - " + item.getNome());
		dialog.setHeaderText("Negociando preço para " + jogadorAtual.getNome());

		DialogPane dialogPane = dialog.getDialogPane();
		dialogPane.setStyle("-fx-background-color: #16161e; -fx-border-color: #e94560; -fx-border-width: 1.5; -fx-border-radius: 8; -fx-background-radius: 8;");
		
		try {
			String cssPath = getClass().getResource("/br/com/dantesrpg/view/style.css").toExternalForm();
			dialogPane.getScene().getStylesheets().add(cssPath);
		} catch (Exception e) {
			// Fallback silencioso
		}

		javafx.scene.Node headerPanel = dialogPane.lookup(".header-panel");
		if (headerPanel != null) {
			headerPanel.setStyle("-fx-background-color: #0b0914;");
		}

		VBox content = new VBox(12);
		content.setPadding(new Insets(15));
		content.setAlignment(Pos.CENTER);
		content.setStyle("-fx-background-color: #16161e;");

		Label lblItemNome = new Label(item.getNome() + (quantidade > 1 ? " (x" + quantidade + ")" : ""));
		lblItemNome.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + getCorRaridadeItem(item) + ";");
		
		Label lblPrecoOriginal = new Label(String.format("Preço da Loja: %d %s (Qtd: %d)", precoOriginalTotal, traduzirMoeda(moedaTipo), quantidade));
		lblPrecoOriginal.setStyle("-fx-text-fill: #808090; -fx-font-size: 13px;");

		Slider slider = new Slider(-100, 100, 0);
		slider.setShowTickLabels(true);
		slider.setShowTickMarks(true);
		slider.setMajorTickUnit(50);
		slider.setMinorTickCount(4);
		slider.setBlockIncrement(10);
		slider.setStyle("-fx-text-fill: white;");

		TextField txtPorcentagem = new TextField("0");
		txtPorcentagem.setPrefWidth(60);
		txtPorcentagem.setAlignment(Pos.CENTER);
		txtPorcentagem.setStyle("-fx-background-color: #0d0c15; -fx-text-fill: white; -fx-border-color: #3a3a4a; -fx-border-radius: 4; -fx-background-radius: 4;");

		HBox sliderBox = new HBox(10, slider, txtPorcentagem);
		sliderBox.setAlignment(Pos.CENTER);

		Label lblPrecoRecalculado = new Label();
		lblPrecoRecalculado.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: white;");

		Runnable atualizarValores = () -> {
			try {
				double pct = slider.getValue();
				int pctInt = (int) Math.round(pct);
				
				double fator = 1.0 + (pctInt / 100.0);
				int precoFinalUnitario = (int) Math.round(precoOriginalUnitario * fator);
				if (precoFinalUnitario < 0) precoFinalUnitario = 0;
				int precoFinalTotal = precoFinalUnitario * quantidade;

				if (pctInt < 0) {
					lblPrecoRecalculado.setText(String.format("Preço Final: %d %s (Desconto de %d%%)", precoFinalTotal, traduzirMoeda(moedaTipo), Math.abs(pctInt)));
					lblPrecoRecalculado.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2ecc71;");
				} else if (pctInt > 0) {
					lblPrecoRecalculado.setText(String.format("Preço Final: %d %s (Acréscimo de %d%%)", precoFinalTotal, traduzirMoeda(moedaTipo), pctInt));
					lblPrecoRecalculado.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #e74c3c;");
				} else {
					lblPrecoRecalculado.setText(String.format("Preço Final: %d %s (Sem alteração)", precoFinalTotal, traduzirMoeda(moedaTipo)));
					lblPrecoRecalculado.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: white;");
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		};

		slider.valueProperty().addListener((obs, oldVal, newVal) -> {
			int val = (int) Math.round(newVal.doubleValue());
			if (!txtPorcentagem.isFocused()) {
				txtPorcentagem.setText(String.valueOf(val));
			}
			atualizarValores.run();
		});

		txtPorcentagem.textProperty().addListener((obs, oldVal, newVal) -> {
			if (txtPorcentagem.isFocused()) {
				if (newVal.isEmpty()) return;
				try {
					if (newVal.equals("-")) return;
					int val = Integer.parseInt(newVal);
					if (val < -100) val = -100;
					if (val > 100) val = 100;
					slider.setValue(val);
					atualizarValores.run();
				} catch (NumberFormatException e) {
					txtPorcentagem.setText(oldVal);
				}
			}
		});

		txtPorcentagem.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
			if (!isFocused) {
				if (txtPorcentagem.getText().isEmpty() || txtPorcentagem.getText().equals("-")) {
					txtPorcentagem.setText("0");
					slider.setValue(0);
				} else {
					try {
						int val = Integer.parseInt(txtPorcentagem.getText());
						if (val < -100) val = -100;
						if (val > 100) val = 100;
						txtPorcentagem.setText(String.valueOf(val));
						slider.setValue(val);
					} catch (Exception e) {
						txtPorcentagem.setText("0");
						slider.setValue(0);
					}
				}
				atualizarValores.run();
			}
		});

		atualizarValores.run();

		content.getChildren().addAll(lblItemNome, lblPrecoOriginal, sliderBox, lblPrecoRecalculado);
		dialogPane.setContent(content);

		dialogPane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		
		Button okButton = (Button) dialogPane.lookupButton(ButtonType.OK);
		okButton.setText("Confirmar Compra");
		okButton.setStyle("-fx-background-color: #1a3a1a; -fx-text-fill: #2ecc71; -fx-border-color: #2ecc71; -fx-border-radius: 4; -fx-background-radius: 4; -fx-cursor: hand;");
		
		Button cancelButton = (Button) dialogPane.lookupButton(ButtonType.CANCEL);
		cancelButton.setText("Cancelar");
		cancelButton.setStyle("-fx-background-color: #2a1a1a; -fx-text-fill: #e67e22; -fx-border-color: #e67e22; -fx-border-radius: 4; -fx-background-radius: 4; -fx-cursor: hand;");

		okButton.setOnMouseEntered(e -> okButton.setStyle("-fx-background-color: #2a5a2a; -fx-text-fill: #2ecc71; -fx-border-color: #2ecc71; -fx-border-radius: 4; -fx-background-radius: 4;"));
		okButton.setOnMouseExited(e -> okButton.setStyle("-fx-background-color: #1a3a1a; -fx-text-fill: #2ecc71; -fx-border-color: #2ecc71; -fx-border-radius: 4; -fx-background-radius: 4;"));
		cancelButton.setOnMouseEntered(e -> cancelButton.setStyle("-fx-background-color: #3a2a1a; -fx-text-fill: #e67e22; -fx-border-color: #e67e22; -fx-border-radius: 4; -fx-background-radius: 4;"));
		cancelButton.setOnMouseExited(e -> cancelButton.setStyle("-fx-background-color: #2a1a1a; -fx-text-fill: #e67e22; -fx-border-color: #e67e22; -fx-border-radius: 4; -fx-background-radius: 4;"));

		Optional<ButtonType> result = dialog.showAndWait();
		if (result.isPresent() && result.get() == ButtonType.OK) {
			int pctInt = (int) Math.round(slider.getValue());
			double fator = 1.0 + (pctInt / 100.0);
			int precoFinalUnitario = (int) Math.round(precoOriginalUnitario * fator);
			if (precoFinalUnitario < 0) precoFinalUnitario = 0;
			comprarItem(oferta, quantidade, precoFinalUnitario);
		}
	}

	private String traduzirMoeda(String moedaTipo) {
		if ("OURO".equalsIgnoreCase(moedaTipo)) return "Ouro";
		if ("PRATA".equalsIgnoreCase(moedaTipo)) return "Prata";
		return "Bronze";
	}

	private void mostrarAlertaErro(String titulo, String mensagem) {
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle(titulo);
		alert.setHeaderText(null);
		alert.setContentText(mensagem);
		alert.getDialogPane().setStyle("-fx-background-color: #16161e; -fx-text-fill: white;");
		alert.getDialogPane().lookup(".label").setStyle("-fx-text-fill: white;");
		alert.showAndWait();
	}

	private void venderItemManual(Item item) {
		TextInputDialog dialog = new TextInputDialog("0");
		dialog.setTitle("Venda Manual");
		dialog.setHeaderText("Vendendo: " + item.getNome());
		dialog.setContentText("Por quanto (Bronze) você vai vender?");

		dialog.getDialogPane().setStyle("-fx-background-color: #1a1a2e;");
		dialog.getDialogPane().lookup(".label").setStyle("-fx-text-fill: white;");
		dialog.getEditor().setStyle("-fx-text-fill: black;");

		Optional<String> result = dialog.showAndWait();
		if (result.isPresent()) {
			try {
				int valorVenda = Integer.parseInt(result.get());
				if (valorVenda < 0) valorVenda = 0;

				jogadorAtual.getInventario().removerItem(item);
				jogadorAtual.getInventario().receber(valorVenda);

				mainController.salvarEstadoJogadores();
				atualizarUI();

			} catch (NumberFormatException e) {
				Alert alert = new Alert(Alert.AlertType.ERROR, "Valor inválido!");
				alert.show();
			}
		}
	}

	// =============================================
	// === PREVIEW DE ITEM
	// =============================================

	private void configurarPreview3D() {
		if (previewImageContainer == null || previewViewer3D != null) {
			return;
		}
		previewViewer3D = new Visualizador3D(168, 168, 36, Color.web("#ffe08a"));
		previewViewer3D.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
		previewImageContainer.getChildren().add(previewViewer3D);
		limparPreviewVisual();
	}

	private void limparPreviewVisual() {
		if (previewImageView != null) {
			previewImageView.setImage(null);
			previewImageView.setVisible(false);
			previewImageView.setManaged(false);
		}
		if (previewViewer3D != null) {
			previewViewer3D.setConteudo(null);
			previewViewer3D.setVisible(false);
			previewViewer3D.setManaged(false);
		}
	}

	public void parar() {
		limparPreviewVisual();
		if (previewViewer3D != null) {
			previewViewer3D.parar();
		}
	}

	private Image carregarImagemEspecificaItem(Item item) {
		if (item == null || item.getNome() == null || item.getNome().isBlank()) {
			return null;
		}
		String nomeImg = item.getNome().toLowerCase(Locale.ROOT).replace(" ", "_").replace("'", "");
		Image img = br.com.dantesrpg.model.resources.images.ImageCache.getOpcional("/items/" + nomeImg + ".png", 150, 150);
		return (img != null && !img.isError()) ? img : null;
	}

	private void popularPreview(Item item) {
		configurarPreview3D();

		if (item == null) {
			limparPreviewVisual();
			if (previewNome != null) {
				previewNome.setText("Selecione um Item");
				ItemVisualUtils.aplicarClasseRaridade(previewNome, null);
				previewNome.getStyleClass().remove("loja-item-overclock-nome");
			}
			if (previewDescricao != null) {
				previewDescricao.setText("A descrição do item aparecerá aqui.");
			}
			if (previewStatsPane != null) {
				previewStatsPane.getChildren().clear();
			}
			return;
		}

		Image img = carregarImagemEspecificaItem(item);
		if (img != null) {
			if (previewViewer3D != null) {
				previewViewer3D.setConteudo(null);
				previewViewer3D.setVisible(false);
				previewViewer3D.setManaged(false);
			}
			if (previewImageView != null) {
				previewImageView.setImage(img);
				previewImageView.setVisible(true);
				previewImageView.setManaged(true);
			}
		} else {
			if (previewImageView != null) {
				previewImageView.setImage(null);
				previewImageView.setVisible(false);
				previewImageView.setManaged(false);
			}
			if (previewViewer3D != null) {
				previewViewer3D.setVisible(true);
				previewViewer3D.setManaged(true);
				previewViewer3D.setConteudo(ModelosEquipamento3D.paraItem(item));
			}
		}

		// Nome com cor de raridade
		String nomeExibicao = item.isOverclockado() ? item.getNomeComOverclock() : item.getNome();
		previewNome.setText(nomeExibicao);
		ItemVisualUtils.aplicarClasseRaridade(previewNome, item);
		previewNome.getStyleClass().remove("loja-item-overclock-nome");
		if (item.isOverclockado()) {
			previewNome.getStyleClass().add("loja-item-overclock-nome");
		}

		// Descrição
		previewDescricao.setText(item.getDescricao() != null ? item.getDescricao() : "Sem descrição.");

		previewStatsPane.getChildren().clear();

		// Overclock info
		if (item.isOverclockado()) {
			addPreviewStat("Overclock: Grau " + item.getGrauOverclock() + "/" + Item.OVERCLOCK_MAXIMO
					+ " (+" + (int) (item.getGrauOverclock() * Item.OVERCLOCK_BONUS_POR_GRAU * 100) + "%)", "cyan");
			addPreviewSeparator();
		}

		if (item instanceof Arma) {
			renderPreviewArma((Arma) item);
		} else if (item instanceof Armadura) {
			Armadura armadura = (Armadura) item;
			addPreviewStat("Defesa: " + armadura.getArmaduraBase(), "#2ecc71");
			if (armadura.getNomeEfeitoOnDamageTaken() != null && !armadura.getNomeEfeitoOnDamageTaken().isEmpty()) {
				addPreviewSeparator();
				addPreviewStat("Ao Sofrer Dano: " + armadura.getNomeEfeitoOnDamageTaken(), "cyan");
				addPreviewStat("Chance: " + (int)(armadura.getChanceEfeitoOnDamageTaken() * 100) + "%", "#2ecc71");
				addPreviewStat("Alvo: " + armadura.getAlvoEfeitoOnDamageTaken(), "#cccccc");
			}
			addPreviewSeparator();
			exibirModificadoresPreview(armadura.getModificadoresDeAtributo(), armadura.getModificadoresStatus());
			exibirHabilidadesConcedidasPreview(armadura);
		} else if (item instanceof Amuleto) {
			Amuleto amuleto = (Amuleto) item;
			if (amuleto.getArmaduraBonus() > 0)
				addPreviewStat("Defesa: +" + amuleto.getArmaduraBonus(), "#2ecc71");
			addPreviewSeparator();
			exibirModificadoresPreview(amuleto.getModificadoresDeAtributo(), amuleto.getModificadoresStatus());
			exibirHabilidadesConcedidasPreview(amuleto);
		} else if (item instanceof Consumivel) {
			Consumivel cons = (Consumivel) item;
			addPreviewStat("Custo TU: " + cons.getCustoTU(), "#f39c12");
			if (cons.getEfeitos() != null) {
				addPreviewSeparator();
				cons.getEfeitos().forEach((k, v) -> addPreviewStat(traduzirNomeStatus(k) + ": " + formatarNumero(v), "#2ecc71"));
			}
		}
	}

	private void renderPreviewArma(Arma arma) {
		// Atributo multiplicador
		Atributo atr = arma.getAtributoMultiplicador();
		addPreviewStat("Atributo: " + atr.name(), getCorAtributo(atr));

		// Calcular min/max damage
		int atrValue = jogadorAtual != null ? jogadorAtual.getAtributosFinais().getOrDefault(atr, 1) : 1;
		int tipoDado = br.com.dantesrpg.model.util.DiceRoller.getTipoDado(atrValue);
		
		int ticks = Math.max(1, arma.getTicksDeDano());
		int minDano = (int) Math.round(arma.getDanoBase() * (1 + (0.075 * 1)) * ticks);
		int maxDano = (int) Math.round(arma.getDanoBase() * (1 + (0.075 * tipoDado)) * ticks);
		
		addPreviewStat("Dado Utilizado: d" + tipoDado, "#00ffff");
		addPreviewStat("Previsão de Dano: " + minDano + " - " + maxDano, "#e74c3c");

		// Stats base
		addPreviewStat("Dano Base: " + arma.getDanoBase() + " (x" + ticks + ")", "#e74c3c");
		addPreviewStat("Wielding: " + arma.getWielding(), "#cccccc");
		if (arma.getPenetracaoArmadura() > 0.0) {
			addPreviewStat(String.format("Penetração de Armadura: %.0f%%",
					arma.getPenetracaoArmadura() * 100.0), "#f39c12");
		}
		addPreviewStat("Alcance: " + arma.getAlcance(), "#f1c40f");
		addPreviewStat("Custo TU: " + arma.getCustoTU(), "#3498db");

		// AoE Preview para a Arma
		addPreviewSeparator();
		Label lblAoe = new Label("Alcance / Área de Efeito (Preview)");
		lblAoe.getStyleClass().addAll("texto-preview-aviso", "loja-preview-subtitulo");
		previewStatsPane.getChildren().add(lblAoe);
		previewStatsPane.getChildren().add(criarGraficoAoE(arma.getTipoAlvo(), arma.getTamanhoArea(), arma.getAlcance(), arma.getAnguloCone()));

		// Efeito on hit
		if (arma.getNomeEfeitoOnHit() != null) {
			addPreviewSeparator();
			addPreviewStat("Ao Acertar: " + arma.getNomeEfeitoOnHit(), "cyan");
			double chance = arma.getChanceEfeitoOnHit();
			String corChance = chance >= 0.8 ? "#ffd700" : chance >= 0.5 ? "#2ecc71" : chance >= 0.3 ? "#e67e22" : "#e74c3c";
			addPreviewStat("Chance: " + (int)(chance * 100) + "%", corChance);
		}

		// Habilidades
		exibirHabilidadesConcedidasPreview(arma);

		// Modificadores
		if ((arma.getModificadoresDeAtributo() != null && !arma.getModificadoresDeAtributo().isEmpty())
				|| (arma.getModificadoresStatus() != null && !arma.getModificadoresStatus().isEmpty())) {
			addPreviewSeparator();
			exibirModificadoresPreview(arma.getModificadoresDeAtributo(), arma.getModificadoresStatus());
		}
	}

	private void exibirHabilidadesConcedidasPreview(Item item) {
		var concessoes = HabilidadesEquipamento.listar(item);
		if (!concessoes.isEmpty()) {
			addPreviewSeparator();
			Label lblHeader = new Label("Habilidades Concedidas");
			lblHeader.getStyleClass().addAll("texto-preview-aviso", "loja-preview-link");
			previewStatsPane.getChildren().add(lblHeader);

			for (var concessao : concessoes) {
				Habilidade hab = concessao.habilidade();
				Label lblHab = new Label("\u2022 " + (hab != null ? hab.getNome() : concessao.id()));
				lblHab.getStyleClass().addAll("texto-preview-aviso", "loja-preview-link");

				if (hab != null) {
					lblHab.setOnMouseClicked(e -> mostrarDetalhesHabilidade(hab, item instanceof Arma ? (Arma) item : null));
				}

				previewStatsPane.getChildren().add(lblHab);
			}
		}
	}

	private void mostrarDetalhesHabilidade(Habilidade hab, Arma arma) {
		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Detalhes da Habilidade");
		dialog.setHeaderText("Habilidade: " + hab.getNome());

		DialogPane dialogPane = dialog.getDialogPane();
		dialogPane.setStyle("-fx-background-color: #0d0c15; -fx-border-color: #00ffff; -fx-border-width: 1.5; -fx-border-radius: 8; -fx-background-radius: 8;");
		
		try {
			String cssPath = getClass().getResource("/br/com/dantesrpg/view/style.css").toExternalForm();
			dialogPane.getScene().getStylesheets().add(cssPath);
		} catch (Exception e) {}

		javafx.scene.Node headerPanel = dialogPane.lookup(".header-panel");
		if (headerPanel != null) {
			headerPanel.setStyle("-fx-background-color: #09080d;");
		}

		VBox content = new VBox(12);
		content.setPadding(new Insets(15));
		content.setAlignment(Pos.CENTER);
		content.setStyle("-fx-background-color: #0d0c15;");

		Label lblDesc = new Label(hab.getDescricao());
		lblDesc.setStyle("-fx-text-fill: #c0c0c0; -fx-font-size: 13px;");
		lblDesc.setWrapText(true);
		lblDesc.setMaxWidth(300);
        
		HBox custosBox = new HBox(15);
		custosBox.setAlignment(Pos.CENTER);
		Label lblMana = new Label("Mana: " + hab.getCustoMana());
		lblMana.setStyle("-fx-text-fill: #3498db; -fx-font-weight: bold;");
		Label lblTu = new Label("TU: " + hab.getCustoTU());
		lblTu.setStyle("-fx-text-fill: #f39c12; -fx-font-weight: bold;");
		custosBox.getChildren().addAll(lblMana, lblTu);

		content.getChildren().addAll(lblDesc, custosBox);

		if (hab.getMultiplicadorDeDano() > 0 && arma != null) {
			Label lblDanoMult = new Label(String.format("Dano da Habilidade: %.0f%% do Dano Base", hab.getMultiplicadorDeDano() * 100));
			lblDanoMult.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
            
			Atributo atr = arma.getAtributoMultiplicador();
			int atrValue = jogadorAtual != null ? jogadorAtual.getAtributosFinais().getOrDefault(atr, 1) : 1;
			int tipoDado = br.com.dantesrpg.model.util.DiceRoller.getTipoDado(atrValue);
			int ticks = Math.max(1, arma.getTicksDeDano());
            
			int minDano = (int) Math.round(arma.getDanoBase() * (1 + (0.075 * 1)) * ticks * hab.getMultiplicadorDeDano());
			int maxDano = (int) Math.round(arma.getDanoBase() * (1 + (0.075 * tipoDado)) * ticks * hab.getMultiplicadorDeDano());
            
			Label lblDanoPrev = new Label("Previsão (com " + arma.getNome() + "): " + minDano + " - " + maxDano);
			lblDanoPrev.setStyle("-fx-text-fill: #ff6b6b; -fx-font-size: 12px;");
            
			content.getChildren().addAll(lblDanoMult, lblDanoPrev);
		}

		Label lblAoe = new Label("Alcance / Área de Efeito");
		lblAoe.setStyle("-fx-text-fill: #00ffff; -fx-font-weight: bold; -fx-font-size: 12px;");
		content.getChildren().addAll(lblAoe, criarGraficoAoE(hab.getTipoAlvoEfetivo(),
				hab.getTamanhoArea(), hab.getAlcanceMaximo(), hab.getAnguloCone()));

		dialogPane.setContent(content);
		dialog.getDialogPane().getButtonTypes().add(ButtonType.OK);
        
		javafx.scene.control.Button okBtn = (javafx.scene.control.Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
		if (okBtn != null) {
			okBtn.setStyle("-fx-background-color: #00ffff; -fx-text-fill: #000000; -fx-font-weight: bold; -fx-cursor: hand;");
		}

		dialog.showAndWait();
	}

	private void addPreviewStat(String text, String color) {
		Label l = new Label(text);
		l.getStyleClass().addAll("loja-preview-stat", getClasseCorPreview(color));
		previewStatsPane.getChildren().add(l);
	}

	private String getClasseCorPreview(String cor) {
		String corNormalizada = cor == null ? "" : cor.toLowerCase(Locale.ROOT);
		return switch (corNormalizada) {
			case "cyan", "#00ffff", "#00e5ff" -> "texto-preview-informativo";
			case "#2ecc71", "#66ff66" -> "texto-preview-positivo";
			case "#e74c3c", "#ff6b6b", "#ff5555" -> "texto-preview-perigo";
			case "#f39c12", "#f1c40f", "#ffd700", "#e67e22", "#ffcc44" -> "texto-preview-aviso";
			case "#3498db", "#66bbff" -> "texto-preview-azul";
			case "#9b59b6", "#bb88ff", "#ff00ff" -> "texto-preview-roxo";
			case "#e91e9c" -> "texto-preview-rosa";
			default -> "texto-preview-neutro";
		};
	}

	private void addPreviewSeparator() {
		Region sep = new Region();
		sep.getStyleClass().add("loja-preview-separator");
		sep.setPrefHeight(1);
		previewStatsPane.getChildren().add(sep);
	}

	private void exibirModificadoresPreview(Map<Atributo, Integer> modAtr, Map<String, Double> modStatus) {
		if (modAtr != null && !modAtr.isEmpty()) {
			Label lblHeader = new Label("Atributos");
			lblHeader.getStyleClass().addAll("texto-preview-neutro", "loja-preview-categoria");
			previewStatsPane.getChildren().add(lblHeader);

			modAtr.forEach((atr, val) -> {
				String cor = val > 0 ? "#2ecc71" : "#e74c3c";
				addPreviewStat(atr.name().substring(0, 3) + ": " + (val > 0 ? "+" : "") + val, cor);
			});
		}
		if (modStatus != null && !modStatus.isEmpty()) {
			Label lblHeader = new Label("Modificadores");
			lblHeader.getStyleClass().addAll("texto-preview-neutro", "loja-preview-categoria");
			previewStatsPane.getChildren().add(lblHeader);

			modStatus.forEach((key, val) -> {
				String nome = traduzirNomeStatus(key);
				double valor = val;
				String sufixo = "";
				if (key.contains("PERCENTUAL") || key.contains("MODIFICADOR") || key.contains("CRITICA") || key.contains("CRITICO")) {
					valor = val * 100;
					sufixo = "%";
				}
				String cor = valor > 0 ? "#2ecc71" : "#e74c3c";
				addPreviewStat(nome + ": " + (valor > 0 ? "+" : "") + String.format("%.1f", valor) + sufixo, cor);
			});
		}
	}

	// =============================================
	// === UTILITÁRIOS
	// =============================================

	private javafx.scene.layout.StackPane criarGraficoAoE(TipoAlvo tipoAlvo, int tamanhoArea, int alcance, int anguloCone) {
		int maxDist = alcance;
		if (tipoAlvo == TipoAlvo.AREA || tipoAlvo == TipoAlvo.AREA_CIRCULAR || tipoAlvo == TipoAlvo.AREA_QUADRADA) {
			maxDist = alcance + (tamanhoArea / 2);
		}
		if (maxDist > 12) maxDist = 12; // cap visual
		if (maxDist < 5) maxDist = 5;
		
		int size = (maxDist * 2) + 1;
		int center = size / 2;
		
		double totalSpace = 250.0;
		double cellSize = Math.floor(totalSpace / size);
		if (cellSize > 18) cellSize = 18;
		if (cellSize < 4) cellSize = 4;
		
		double gridSize = size * cellSize;
		
		// 1. Grid de fundo
		javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
		grid.setAlignment(Pos.CENTER);
		grid.setPrefSize(gridSize, gridSize);
		grid.setMaxSize(gridSize, gridSize);
		
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				javafx.scene.layout.Region cell = new javafx.scene.layout.Region();
				cell.setPrefSize(cellSize, cellSize);
				
				int dx = x - center;
				int dy = y - center;
				int dist = Math.max(Math.abs(dx), Math.abs(dy));
				
				String color = "#1a1a24"; // Base vazia
				if (dist <= alcance) {
					color = "#2a2a34"; // Indicador de alcance
				}
				
				cell.setStyle("-fx-background-color: " + color + "; -fx-border-color: #3a3a4a; -fx-border-width: 1px;");
				grid.add(cell, x, y);
			}
		}
		
		// 2. Pane vetorial sobreposto
		javafx.scene.layout.Pane pane = new javafx.scene.layout.Pane();
		pane.setPrefSize(gridSize, gridSize);
		pane.setMaxSize(gridSize, gridSize);
		
		double pixelPerUnit = cellSize;
		double centerPixels = gridSize / 2.0; 
		
		// Jogador
		Circle player = new Circle(centerPixels, centerPixels, cellSize * 0.4);
		player.setFill(javafx.scene.paint.Color.web("#3498db"));
		player.setStroke(javafx.scene.paint.Color.web("#000000"));
		pane.getChildren().add(player);
		
		double targetY = centerPixels - (alcance * pixelPerUnit);
		javafx.scene.paint.Color aoeColor = javafx.scene.paint.Color.web("#e74c3c", 0.65);
		javafx.scene.paint.Color aoeStroke = javafx.scene.paint.Color.web("#ff6b6b");
		
		if (tipoAlvo == TipoAlvo.INDIVIDUAL || tipoAlvo == TipoAlvo.MULTIPLOS) {
			javafx.scene.shape.Rectangle target = new javafx.scene.shape.Rectangle(
				centerPixels - (cellSize / 2.0),
				targetY - (cellSize / 2.0),
				cellSize, cellSize
			);
			target.setFill(aoeColor);
			target.setStroke(aoeStroke);
			
			Line line = new Line(centerPixels, centerPixels, centerPixels, targetY);
			line.setStroke(javafx.scene.paint.Color.web("#e74c3c", 0.6));
			line.getStrokeDashArray().addAll(4d, 4d);
			
			pane.getChildren().addAll(line, target);
			
		} else if (tipoAlvo == TipoAlvo.AREA || tipoAlvo == TipoAlvo.AREA_CIRCULAR) {
			double radiusPixels = (tamanhoArea / 2.0) * pixelPerUnit;
			Circle aoe = new Circle(centerPixels, targetY, radiusPixels);
			aoe.setFill(aoeColor);
			aoe.setStroke(aoeStroke);
			
			Line line = new Line(centerPixels, centerPixels, centerPixels, targetY);
			line.setStroke(javafx.scene.paint.Color.web("#e74c3c", 0.6));
			line.getStrokeDashArray().addAll(4d, 4d);
			
			pane.getChildren().addAll(line, aoe);
			
		} else if (tipoAlvo == TipoAlvo.AREA_QUADRADA) {
			double sizePixels = Math.max(cellSize, tamanhoArea * pixelPerUnit);
			Rectangle aoe = new Rectangle(
				centerPixels - sizePixels / 2.0, 
				targetY - sizePixels / 2.0, 
				sizePixels, sizePixels
			);
			aoe.setFill(aoeColor);
			aoe.setStroke(aoeStroke);
			
			Line line = new Line(centerPixels, centerPixels, centerPixels, targetY);
			line.setStroke(javafx.scene.paint.Color.web("#e74c3c", 0.6));
			line.getStrokeDashArray().addAll(4d, 4d);
			
			pane.getChildren().addAll(line, aoe);
			
		} else if (tipoAlvo == TipoAlvo.LINHA) {
			double widthPixels = Math.max(cellSize, (tamanhoArea * pixelPerUnit));
			Rectangle aoe = new Rectangle(
				centerPixels - widthPixels / 2.0, 
				targetY, 
				widthPixels, 
				alcance * pixelPerUnit
			);
			aoe.setFill(aoeColor);
			aoe.setStroke(aoeStroke);
			pane.getChildren().add(aoe);
			
		} else if (tipoAlvo == TipoAlvo.CONE) {
			double radius = alcance * pixelPerUnit;
			Arc aoe = new Arc(
				centerPixels, centerPixels, 
				radius, radius, 
				90 - (anguloCone / 2.0), anguloCone
			);
			aoe.setType(ArcType.ROUND);
			aoe.setFill(aoeColor);
			aoe.setStroke(aoeStroke);
			pane.getChildren().add(aoe);
			
		} else if (tipoAlvo == TipoAlvo.SI_MESMO) {
			Circle aoe = new Circle(centerPixels, centerPixels, cellSize);
			aoe.setFill(aoeColor);
			aoe.setStroke(aoeStroke);
			pane.getChildren().add(aoe);
		}
		
		javafx.scene.layout.StackPane wrapper = new javafx.scene.layout.StackPane(grid, pane);
		wrapper.setStyle("-fx-background-color: #0d0c15; -fx-border-color: #3a3a4a; -fx-border-radius: 4; -fx-border-width: 1;");
		wrapper.setPadding(new javafx.geometry.Insets(5));
		
		return wrapper;
	}

	private String getIconeTipo(Item item) {
		if (item instanceof Arma) return "\u2694";
		if (item instanceof Armadura) return "\uD83D\uDEE1";
		if (item instanceof Amuleto) return "\uD83D\uDCAE";
		if (item instanceof Consumivel) return "\uD83E\uDDEA";
		return "\uD83D\uDCE6";
	}

	private String getCorRaridadeItem(Item item) {
		return ItemVisualUtils.obterCorRaridade(item);
	}

	private String getCorAtributo(Atributo atr) {
		switch (atr) {
			case FORCA: return "#e74c3c";
			case DESTREZA: return "#00ffff";
			case ENDURANCE: return "#2ecc71";
			case CARISMA: return "#e91e9c";
			case INTELIGENCIA: return "#e67e22";
			case PERCEPCAO: return "#f1c40f";
			case SORTE: return "#00ff00";
			case INSPIRACAO: return "#3498db";
			case SAGACIDADE: return "#ff6347";
			case TOPOR: return "#708090";
			default: return "#808080";
		}
	}

	private Label criarLabelPreco(int preco, Oferta oferta) {
		String classePreco;

		if (oferta.tipoCusto == TipoCustoOferta.PECADOS) {
			classePreco = "loja-preco-sangue";
		} else if (oferta.tipoCusto == TipoCustoOferta.VIDA_MAXIMA_BASE) {
			classePreco = "loja-preco-vida";
		} else if ("OURO".equalsIgnoreCase(oferta.item.getTipoMoeda())) {
			classePreco = "loja-preco-ouro";
		} else if ("PRATA".equalsIgnoreCase(oferta.item.getTipoMoeda())) {
			classePreco = "loja-preco-prata";
		} else {
			classePreco = "loja-preco-bronze";
		}

		Label lbl = new Label(formatarPreco(preco, oferta));
		lbl.getStyleClass().add(classePreco);
		return lbl;
	}

	private String formatarPreco(int preco, Oferta oferta) {
		if (oferta.tipoCusto == TipoCustoOferta.PECADOS) {
			return "\u2620 +" + preco;
		}
		if (oferta.tipoCusto == TipoCustoOferta.VIDA_MAXIMA_BASE) {
			return "\u2764 -" + preco;
		}
		if ("OURO".equalsIgnoreCase(oferta.item.getTipoMoeda())) return "\u2B50 " + preco;
		if ("PRATA".equalsIgnoreCase(oferta.item.getTipoMoeda())) return "\u25C9 " + preco;
		return "\u25CF " + preco;
	}

	private boolean verificarPodeComprar(int preco, String moedaTipo) {
		Inventario inv = jogadorAtual.getInventario();
		if ("OURO".equalsIgnoreCase(moedaTipo)) return inv.getMoedasOuro() >= preco;
		if ("PRATA".equalsIgnoreCase(moedaTipo)) return inv.getMoedasPrata() >= preco;
		return inv.getMoedasBronze() >= preco;
	}

	private boolean verificarPodeComprar(int preco, Oferta oferta) {
		if (preco < 0 || jogadorAtual == null) return false;
		if (oferta.tipoCusto == TipoCustoOferta.PECADOS) {
			return true;
		}
		if (oferta.tipoCusto == TipoCustoOferta.VIDA_MAXIMA_BASE) {
			return jogadorAtual.getVidaMaximaBase() - preco >= 1.0;
		}
		return verificarPodeComprar(preco, oferta.item.getTipoMoeda());
	}

	private String getBadgeDescontoClass(double desconto) {
		if (desconto <= 0.20) return "loja-badge-desconto-baixo";
		if (desconto <= 0.40) return "loja-badge-desconto-medio";
		if (desconto <= 0.60) return "loja-badge-desconto-alto";
		return "loja-badge-desconto-extremo";
	}

	private String getCorDesconto(double desconto) {
		if (desconto <= 0.20) return "#2ecc71";
		if (desconto <= 0.40) return "#f1c40f";
		if (desconto <= 0.60) return "#e67e22";
		return "#e74c3c";
	}

	private String traduzirNomeStatus(String key) {
		switch (key) {
			case "HP_MAXIMO": return "Vida Máx";
			case "MP_MAXIMO": return "Mana Máx";
			case "MOVIMENTO": return "Movimento";
			case "REDUCAO_DANO_MODIFICADOR": return "Red. Dano";
			case "DANO_BONUS_PERCENTUAL": return "Dano";
			case "TAXA_CRITICA": return "Taxa Crit";
			case "DANO_CRITICO": return "Dano Crit";
			case "RECEBE_PRATA": return "Recebe Prata";
			case "RECEBE_OURO": return "Recebe Ouro";
			case "CURA": return "Cura";
			case "CURA_MANA": return "Recupera Mana";
			default: return key.replace("_", " ");
		}
	}

	private String formatarNumero(double valor) {
		double valorArredondado = Math.round(valor * 10.0) / 10.0;
		if (valorArredondado == (long) valorArredondado) {
			return String.format("%d", (long) valorArredondado);
		}
		return String.format("%.1f", valorArredondado);
	}
}
