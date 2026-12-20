package br.com.dantesrpg.controller.service;

import br.com.dantesrpg.model.map.generation.salas.MapaSalas;
import br.com.dantesrpg.model.map.generation.salas.Encontros;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;


import br.com.dantesrpg.controller.MapController;
import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
import br.com.dantesrpg.model.map.Dominio;
import br.com.dantesrpg.model.map.persistence.MapMetadata;
import br.com.dantesrpg.model.map.persistence.ArquivoMapa;
import br.com.dantesrpg.model.racas.Anao;
import br.com.dantesrpg.model.racas.Humano;
import br.com.dantesrpg.model.util.ContratoDeVidaUtils;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import br.com.dantesrpg.model.map.TileDefinition;
import br.com.dantesrpg.model.resources.FileLoader;

public class MapaCombateCoordinator {

	private final Supplier<EstadoCombate> estadoSupplier;
	private final Supplier<CombatManager> combatManagerSupplier;
	private final Supplier<MapController> primaryMapSupplier;
	private final Consumer<Consumer<MapController>> forEachMap;
	private final Supplier<File> arquivoMapaAtualSupplier;
	private final Consumer<File> arquivoMapaAtualSetter;
	private final Supplier<Window> ownerWindowSupplier;
	private final Supplier<Button> btnConfirmarMovimentoSupplier;
	private final Supplier<Stage> detailedTurnHudStageSupplier;
	private final Consumer<Personagem> reabrirHudParaAtor;
	private final Runnable popularListasDeCombatentes;
	private final Runnable atualizarTimelineTU;
	private final Runnable limparEstadoSquadTemporario;
	private final Predicate<Personagem> isPlayer;
	private final Consumer<AcaoMestreInput> resolverAcaoPassarVez;

	private boolean movimentoComRetorno;

	public MapaCombateCoordinator(Supplier<EstadoCombate> estadoSupplier,
			Supplier<CombatManager> combatManagerSupplier, Supplier<MapController> primaryMapSupplier,
			Consumer<Consumer<MapController>> forEachMap, Supplier<File> arquivoMapaAtualSupplier,
			Consumer<File> arquivoMapaAtualSetter, Supplier<Window> ownerWindowSupplier,
			Supplier<Button> btnConfirmarMovimentoSupplier, Supplier<Stage> detailedTurnHudStageSupplier,
			Consumer<Personagem> reabrirHudParaAtor, Runnable popularListasDeCombatentes,
			Runnable atualizarTimelineTU, Runnable limparEstadoSquadTemporario, Predicate<Personagem> isPlayer,
			Consumer<AcaoMestreInput> resolverAcaoPassarVez) {
		this.estadoSupplier = estadoSupplier;
		this.combatManagerSupplier = combatManagerSupplier;
		this.primaryMapSupplier = primaryMapSupplier;
		this.forEachMap = forEachMap;
		this.arquivoMapaAtualSupplier = arquivoMapaAtualSupplier;
		this.arquivoMapaAtualSetter = arquivoMapaAtualSetter;
		this.ownerWindowSupplier = ownerWindowSupplier;
		this.btnConfirmarMovimentoSupplier = btnConfirmarMovimentoSupplier;
		this.detailedTurnHudStageSupplier = detailedTurnHudStageSupplier;
		this.reabrirHudParaAtor = reabrirHudParaAtor;
		this.popularListasDeCombatentes = popularListasDeCombatentes;
		this.atualizarTimelineTU = atualizarTimelineTU;
		this.limparEstadoSquadTemporario = limparEstadoSquadTemporario;
		this.isPlayer = isPlayer;
		this.resolverAcaoPassarVez = resolverAcaoPassarVez;
	}

	public void carregarArenaComSeletor() {
		try {
			FXMLLoader loader = new FXMLLoader(getClass().getResource("/br/com/dantesrpg/view/SeletorMapaView.fxml"));
			Parent root = loader.load();
			
			br.com.dantesrpg.controller.SeletorMapaController controller = loader.getController();
			controller.initData(this);
			
			Stage stage = new Stage();
			stage.setTitle("Seleção de Arena Tática");
			stage.initOwner(ownerWindowSupplier.get());
			stage.initModality(javafx.stage.Modality.WINDOW_MODAL);
			stage.setScene(new Scene(root));
			stage.show();
		} catch (Exception e) {
			System.err.println("Erro ao abrir SeletorMapaView.fxml:");
			e.printStackTrace();
		}
	}

	private void limparDominiosAntesDeNovaArena(EstadoCombate estado) {
		CombatManager cm = combatManagerSupplier.get();
		if (cm != null) {
			cm.getDomainManager().limparTodosOsDominios(estado);
		} else {
			forEachMap.accept(MapController::desativarTabuleiroHougou);
			forEachMap.accept(MapController::limparTodosDominios);
		}
	}

	public void carregarArenaProcedural(TileDefinition[][] matriz) {
		prepararArenaProcedural(() -> primaryMapSupplier.get().carregarMapaProcedural(matriz));
	}

	public void carregarArenaSalas(MapaSalas salas, Encontros encontros) {
		prepararArenaProcedural(() -> primaryMapSupplier.get().carregarSalas(salas, encontros));
	}

	private void prepararArenaProcedural(Runnable carregar) {
		EstadoCombate estado = estadoSupplier.get();
		limparDominiosAntesDeNovaArena(estado);
		encerrarEmprestimosOvertime();
		encerrarContratosBarbaros();
		encerrarCombatesRaciais();
		limparClonesDoCombate();
		if (estado != null && estado.getCombatentes() != null) {
			estado.getCombatentes().removeIf(p -> p instanceof ObjetoDestrutivel);
		}
		
		arquivoMapaAtualSetter.accept(null); // Sem arquivo associado
		
		carregar.run();
		
		estado.resetarIniciativa();

		for (Personagem personagem : estado.getCombatentes()) {
			personagem.setMovimentoRestanteTurno(personagem.getMovimento());
		}

		popularListasDeCombatentes.run();
		atualizarTimelineTU.run();
		System.out.println("NOVA ARENA PROCEDURAL CARREGADA COM SUCESSO.");
	}

	private File resolverDiretorioInicialMapas(String mapPath) {
		File initialDirectory = new File(mapPath);
		if (!initialDirectory.exists() || !initialDirectory.isDirectory()) {
			System.err.println("Aviso: Pasta de Mapas não encontrada em " + mapPath + ". Usando diretório padrão.");
			initialDirectory = new File(System.getProperty("user.dir"));
			if (!initialDirectory.exists()) {
				initialDirectory = new File(System.getProperty("user.home"));
			}
		}
		return initialDirectory;
	}

	public void carregarNovaArenaLogic() {
		System.out.println(">>> Viajando para nova área...");
		EstadoCombate estado = estadoSupplier.get();
		limparDominiosAntesDeNovaArena(estado);
		encerrarEmprestimosOvertime();
		encerrarContratosBarbaros();
		encerrarPosturasAnao();
		encerrarCombatesRaciais();
		limparClonesDoCombate();
		estado.resetarIniciativa();
		popularListasDeCombatentes.run();
		atualizarTimelineTU.run();
		forEachMap.accept(m -> m.desenharPeoes(estado.getCombatentes()));
	}

	public void carregarNovaArenaLogic(File mapaFile) {
		try {
			var meta = ArquivoMapa.ler(mapaFile.toPath());
			carregarArenaSalva(meta, () -> primaryMapSupplier.get().carregarMapaDeImagem(mapaFile), mapaFile);
		} catch (IOException | RuntimeException erro) {
			erroMapa(mapaFile.toString(), erro);
		}
	}

	public void carregarNovaArenaLogic(String recurso) {
		try {
			var meta = lerRecurso(recurso);
			try (InputStream fluxo = FileLoader.carregarArquivo(recurso)) {
				if (fluxo == null) throw new IOException("Imagem não encontrada");
				carregarArenaSalva(meta, () -> primaryMapSupplier.get().carregarMapaDeImagem(fluxo, recurso), null);
			}
		} catch (IOException | RuntimeException erro) {
			erroMapa(recurso, erro);
		}
	}

	private void carregarArenaSalva(MapMetadata meta, Runnable abrirImagem, File arquivo) {
		EstadoCombate estado = estadoSupplier.get();
		limparDominiosAntesDeNovaArena(estado);
		encerrarEmprestimosOvertime();
		encerrarContratosBarbaros();
		encerrarCombatesRaciais();
		limparClonesDoCombate();
		estado.getCombatentes().removeIf(p -> p instanceof ObjetoDestrutivel);
		MapController mapa = primaryMapSupplier.get();
		if (meta != null && meta.salas != null) {
			// O JSON já contém as dimensões finais. Evita criar milhares de paredes na reserva do PNG.
			mapa.aplicarMetadados(meta);
		} else {
			abrirImagem.run();
			mapa.aplicarMetadados(meta);
			estado.resetarIniciativa();
		}
		arquivoMapaAtualSetter.accept(arquivo);
		for (Personagem p : estado.getCombatentes()) p.setMovimentoRestanteTurno(p.getMovimento());
		popularListasDeCombatentes.run();
		atualizarTimelineTU.run();
	}

	public void limparClonesDoCombate() {
		EstadoCombate estado = estadoSupplier.get();
		if (estado == null) {
			return;
		}

		for (Personagem personagem : estado.getCombatentes()) {
			if (personagem != null && !personagem.isClone()) {
				personagem.limparClonesAtivos();
			}
		}

		estado.getCombatentes().removeIf(Personagem::isClone);
		limparEstadoSquadTemporario.run();

		Stage detailedTurnHudStage = detailedTurnHudStageSupplier.get();
		if (detailedTurnHudStage != null) {
			detailedTurnHudStage.hide();
		}

		forEachMap.accept(MapController::sairModoSelecao);
	}

	public void encerrarContratosBarbaros() {
		EstadoCombate estado = estadoSupplier.get();
		if (estado == null) {
			return;
		}
		for (Personagem personagem : estado.getCombatentes()) {
			ContratoDeVidaUtils.limparEfemeros(personagem);
		}
	}

	public void encerrarEmprestimosOvertime() {
		EstadoCombate estado = estadoSupplier.get();
		if (estado == null) {
			return;
		}
		for (Personagem personagem : estado.getCombatentes()) {
			if (personagem.getRaca() instanceof Humano && personagem.getRaca().isV2()) {
				((Humano) personagem.getRaca()).encerrarCombateOvertime(personagem);
			}
		}
	}

	public void encerrarPosturasAnao() {
		EstadoCombate estado = estadoSupplier.get();
		if (estado == null) {
			return;
		}
		for (Personagem personagem : estado.getCombatentes()) {
			if (personagem.getRaca() instanceof Anao) {
				((Anao) personagem.getRaca()).encerrarPostura(personagem);
			}
		}
	}

	public void encerrarCombatesRaciais() {
		EstadoCombate estado = estadoSupplier.get();
		if (estado == null) {
			return;
		}
		for (Personagem personagem : estado.getCombatentes()) {
			if (personagem != null && personagem.getRaca() != null) {
				personagem.getRaca().onCombatEnd(personagem, estado);
			}
		}
	}

	private MapMetadata lerRecurso(String caminho) throws IOException {
		String json = caminho.substring(0, caminho.lastIndexOf('.')) + ".json";
		return ArquivoMapa.ler(FileLoader.carregarArquivo(json));
	}

	public void carregarMetadadosDoMapa(File imagemFile) {
		try {
			primaryMapSupplier.get().aplicarMetadados(ArquivoMapa.ler(imagemFile.toPath()));
		} catch (IOException | RuntimeException erro) {
			erroMapa(imagemFile.toString(), erro);
		}
	}

	public void carregarMetadadosDoMapa(String recurso) {
		try {
			primaryMapSupplier.get().aplicarMetadados(lerRecurso(recurso));
		} catch (IOException | RuntimeException erro) {
			erroMapa(recurso, erro);
		}
	}

	private void erroMapa(String arquivo, Exception erro) {
		String motivo = "Falha no mapa " + arquivo + "\n" + erro.getMessage();
		System.err.println(motivo);
		new Alert(Alert.AlertType.ERROR, motivo).show();
	}

	public void salvarMapaJson() {
		MapController mapa = primaryMapSupplier.get();
		File destino = arquivoMapaAtualSupplier.get();
		if (mapa == null || mapa.isVisualizandoHougou()) {
			new Alert(Alert.AlertType.WARNING, "Selecione o tabuleiro principal para salvar.").show();
			return;
		}
		if (destino == null && mapa.emSalas()) {
			var seletor = new FileChooser();
			seletor.setTitle("Salvar partida de salas");
			seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter("Mapa PNG + JSON", "*.png"));
			seletor.setInitialFileName("Salas.png");
			destino = seletor.showSaveDialog(ownerWindowSupplier.get());
			if (destino == null) return;
			if (!destino.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
				destino = new File(destino.getAbsolutePath() + ".png");
			if (java.nio.file.Files.exists(ArquivoMapa.json(destino.toPath()))) {
				var aviso = new Alert(Alert.AlertType.CONFIRMATION, "Substituir o mapa e seu progresso em "
						+ ArquivoMapa.json(destino.toPath()) + "?", ButtonType.YES, ButtonType.NO);
				if (aviso.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
			}
		}
		if (destino == null) {
			new Alert(Alert.AlertType.WARNING, "Nenhum arquivo de mapa selecionado.").show();
			return;
		}
		try {
			ArquivoMapa.salvar(destino.toPath(), mapa.getEstadoMapaPrincipal(), mapa.extrairMetadados());
			arquivoMapaAtualSetter.accept(destino);
			new Alert(Alert.AlertType.INFORMATION, "Mapa salvo em " + ArquivoMapa.json(destino.toPath())).show();
		} catch (IOException | RuntimeException erro) {
			erroMapa(destino.toString(), erro);
		}
	}

	public void registrarDominio(Dominio dominio) {
		forEachMap.accept(m -> m.registrarDominio(dominio));
	}

	public void removerDominio(String dominioId) {
		forEachMap.accept(m -> m.removerDominio(dominioId));
	}

	public boolean isPersonagemNoDominio(Personagem personagem, String dominioId) {
		MapController source = primaryMapSupplier.get();
		if (source == null) {
			return false;
		}
		return source.isPersonagemNoDominio(personagem, dominioId);
	}

	public java.util.Map<String, Dominio> getDominiosAtivos() {
		MapController source = primaryMapSupplier.get();
		if (source == null) {
			return java.util.Collections.emptyMap();
		}
		return source.getDominiosAtivos();
	}

	public Dominio getDominio(String dominioId) {
		MapController source = primaryMapSupplier.get();
		if (source == null) {
			return null;
		}
		return source.getDominio(dominioId);
	}

	public void desenharRingueDoMapa(Personagem centro, int tamanho) {
		forEachMap.accept(m -> m.desenharRingueAlexei(centro, tamanho));
	}

	public void desenharDominioLyriaNoMapa(Personagem centro, int tamanho) {
		forEachMap.accept(m -> m.desenharDominioLyria(centro, tamanho));
	}

	public void acionarTransicaoDeMapa(Personagem jogadorQuePisou) {
		System.out.println(">>> TRANSICAO: " + jogadorQuePisou.getNome() + " encontrou a saída!");

		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Transição de Mapa");
		alert.setHeaderText(jogadorQuePisou.getNome() + " pisou na Zona de Saída.");
		alert.setContentText("Deseja encerrar o combate atual, distribuir XP e carregar a próxima arena?");

		Optional<ButtonType> result = alert.showAndWait();
		if (result.isPresent() && result.get() == ButtonType.OK) {

combatManagerSupplier.get().distribuirXpAposCombate(estadoSupplier.get());

			FileChooser fileChooser = new FileChooser();
			fileChooser.setTitle("Selecione a Próxima Arena");
			fileChooser.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Imagens", "*.png", "*.jpg"));

			String mapPath = System.getProperty("user.dir") + File.separator + "src" + File.separator + "main"
					+ File.separator + "resources" + File.separator + "mapas";
			File initialDir = new File(mapPath);
			if (initialDir.exists()) {
				fileChooser.setInitialDirectory(initialDir);
			}

			File selectedFile = fileChooser.showOpenDialog(ownerWindowSupplier.get());
			if (selectedFile != null) {
				carregarNovaArenaLogic(selectedFile);
			}
		}
	}

	public void iniciarMovimentoTatico(Personagem ator) {
		movimentoComRetorno = false;
		iniciarMovimentoNoMapa(ator);
	}

	public void iniciarMovimentoTaticoComRetorno(Personagem ator) {
		movimentoComRetorno = true;
		iniciarMovimentoNoMapa(ator);
	}

	private void iniciarMovimentoNoMapa(Personagem ator) {
		Stage detailedTurnHudStage = detailedTurnHudStageSupplier.get();
		if (detailedTurnHudStage != null) {
			detailedTurnHudStage.hide();
		}

		forEachMap.accept(m -> m.entrarModoSelecao(null, ator));
		Button btnConfirmarMovimento = btnConfirmarMovimentoSupplier.get();
		if (btnConfirmarMovimento != null) {
			btnConfirmarMovimento.setVisible(true);
			btnConfirmarMovimento.setManaged(true);
			btnConfirmarMovimento.setText("CONCLUIR MOVIMENTO (" + ator.getNome() + ")");
			btnConfirmarMovimento.toFront();
		}
	}

	public void confirmarMovimento() {
		forEachMap.accept(MapController::sairModoSelecao);
		forEachMap.accept(m -> {
			if (m.isModoMovimentoLivre()) {
				m.toggleModoMovimentoLivre(false);
			}
		});

		Button btnConfirmarMovimento = btnConfirmarMovimentoSupplier.get();
		if (btnConfirmarMovimento != null) {
			btnConfirmarMovimento.setVisible(false);
			btnConfirmarMovimento.setManaged(false);
		}

		EstadoCombate estado = estadoSupplier.get();
		Personagem ator = estado.getAtorAtual();
		if (ator != null) {
			ator.setContadorTU(ator.getContadorTU() + 100);
			System.out.println(">>> Movimento Tático concluído. +100 TU.");
			atualizarAuras();

			if (movimentoComRetorno) {
				movimentoComRetorno = false;
				reabrirHudParaAtor.accept(ator);
			} else {
				resolverAcaoPassarVez.accept(new AcaoMestreInput(ator, new ArrayList<>(), (Habilidade) null));
			}
		}
	}

	public void notificarMovimentoRealizado() {
		EstadoCombate estado = estadoSupplier.get();
		Personagem ator = estado.getAtorAtual();
		if (ator == null) {
			return;
		}

		if (movimentoComRetorno) {
			forEachMap.accept(MapController::sairModoSelecao);
			forEachMap.accept(m -> {
				if (m.isModoMovimentoLivre()) {
					m.toggleModoMovimentoLivre(false);
				}
			});

			Button btnConfirmarMovimento = btnConfirmarMovimentoSupplier.get();
			if (btnConfirmarMovimento != null) {
				btnConfirmarMovimento.setVisible(false);
				btnConfirmarMovimento.setManaged(false);
			}

			atualizarAuras();
			movimentoComRetorno = false;
			reabrirHudParaAtor.accept(ator);
		} else {
			Button btnConfirmarMovimento = btnConfirmarMovimentoSupplier.get();
			if (btnConfirmarMovimento != null) {
				btnConfirmarMovimento.setText("CONCLUIR MOVIMENTO (" + ator.getMovimentoRestanteTurno() + " restos)");
			}
		}
	}

	private void atualizarAuras() {
		CombatManager combatManager = combatManagerSupplier.get();
		if (combatManager != null) {
			combatManager.atualizarAuras(estadoSupplier.get());
		}
	}

	public void criarObjetoNoMapa(int x, int y) {
		criarObjetoNoMapa(x, y, 50);
	}

	public void criarObjetoNoMapa(int x, int y, int hp) {
		criarObjetoNoMapa(x, y, hp, "Barricada / Parede", "object");
	}

	public ObjetoDestrutivel criarObjetoNoMapa(int x, int y, int hp, String nome, String tileId) {
		removerObjetoNoMapa(x, y);
		String nomeFinal = (nome != null && !nome.isBlank()) ? nome : "Parede";
		ObjetoDestrutivel barreira = new ObjetoDestrutivel(nomeFinal, Math.max(1, hp), 0, true);
		barreira.setPosX(x);
		barreira.setPosY(y);
		barreira.setParedeDeMapa(true);
		barreira.setTileId(tileId);
		EstadoCombate estado = estadoSupplier.get();
		if (estado != null && estado.getCombatentes() != null) {
			estado.getCombatentes().add(barreira);
		}
		return barreira;
	}

	public void removerObjetoNoMapa(int x, int y) {
		EstadoCombate estado = estadoSupplier.get();
		if (estado == null) {
			return;
		}
		estado.getCombatentes()
				.removeIf(p -> p instanceof ObjetoDestrutivel && p.getPosX() == x && p.getPosY() == y);
	}

	public void toggleMovimentoLivre() {
		System.out.println("Botão 'Movimento Livre' clicado no Painel Mestre.");
		MapController primaryMap = primaryMapSupplier.get();
		boolean ativar = !primaryMap.isModoMovimentoLivre();
        forEachMap.accept(m -> m.toggleModoMovimentoLivre(ativar));
	}

	public void toggleEditorMapa() {
		System.out.println("Botão 'Editor de Mapa' clicado no Painel Mestre.");
		boolean ativar = !primaryMapSupplier.get().isModoEditor();
		forEachMap.accept(m -> m.setModoEditor(ativar));
	}
}
