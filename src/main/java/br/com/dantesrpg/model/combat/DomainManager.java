package br.com.dantesrpg.model.combat;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.elementos.BarreiraDominio;
import br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.TipoAcao;
import br.com.dantesrpg.model.enums.TipoDominio;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.fantasmasnobres.AndJusticeForMySelf;
import br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter;
import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.Dominio;
import br.com.dantesrpg.model.map.EstadoMapa;
import br.com.dantesrpg.model.map.TerrainData;
import br.com.dantesrpg.model.map.TileDefinition;
import br.com.dantesrpg.model.map.persistence.TileRegistry;
import br.com.dantesrpg.model.util.ContratoDeVidaUtils;
import br.com.dantesrpg.model.util.CorrupcaoUtils;
import br.com.dantesrpg.model.util.DiceRoller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * Gerencia o ciclo completo dos 3 graus de domínio: matriz de colisão,
 * isolamento de ataques/alvos, tabuleiro alternativo do Hougou e encerramento
 * prematuro com limpeza seletiva de debuffs.
 */
public class DomainManager {

	/** Porta desacoplada para operações de mapa, permitindo execução com UI JavaFX ou em testes headless. */
	public interface DomainMapPort {
		Map<String, Dominio> getDominiosAtivos();
		Dominio getDominio(String id);
		void registrarDominio(Dominio dominio);
		void removerDominio(String id);
		EstadoMapa getEstadoMapaPrincipal();
		void ativarTabuleiroHougou(Dominio hougou, EstadoMapa mapaHougou);
		void desativarTabuleiroHougou();
		void redesenharPeoes(List<Personagem> combatentes);
		default void animarQuebraBarreira(Dominio dominio) {}
		default void atualizarVisualDominios() {}
	}

	/** Resolvedor de rolagem em disputas de domínio. */
	@FunctionalInterface
	public interface DisputaDominioResolver {
		int[] resolver(Personagem atacante, int dadoAtacante, Personagem defensor, int dadoDefensor, boolean permiteEmpate);
	}

	private static final String ID_RINGUE = "ringue_alexei";
	private static final String ID_LYRIA = "dominio_lyria";
	private static final String ID_JIHO = "jiho_lillith";
	private static final String ID_FIMBUL = "fimbulwinter_brunhilda";
	private static final String ID_LUA_SOMBRIA = "lua_sombria";
	private static final String ID_FALSA_JUSTICA = "falsa_justica";

	private final CombatManager combatManager;
	private DomainMapPort mapPortOverride;
	private DisputaDominioResolver disputaResolver;
	// Paredes originais temporariamente ocultadas por domínios Grau 1 ativos (interior + divisa).
	private final Map<CoordenadaMapa, TileDefinition> paredesTemporariamenteOcultas = new LinkedHashMap<>();
	private final Map<CoordenadaMapa, ObjetoDestrutivel> objetosParedesTemporariamenteOcultas = new LinkedHashMap<>();
	// Células que receberam overlay de neve pelo Fimbulwinter Irrestrito ativo (para limpeza ao dissipar).
	private final Map<CoordenadaMapa, Personagem> neveFimbulwinterAplicada = new LinkedHashMap<>();

	public DomainManager(CombatManager combatManager) {
		this.combatManager = combatManager;
	}

	private CombatController getController() {
		return combatManager != null ? combatManager.getMainController() : null;
	}

	public void setMapPort(DomainMapPort mapPort) {
		this.mapPortOverride = mapPort;
	}

	public void setDisputaResolver(DisputaDominioResolver disputaResolver) {
		this.disputaResolver = disputaResolver;
	}

	public boolean hasMapPort() {
		return getMapPort() != null;
	}

	public EstadoMapa getEstadoMapaAtual() {
		DomainMapPort port = getMapPort();
		return port != null ? port.getEstadoMapaPrincipal() : null;
	}

	private DomainMapPort getMapPort() {
		if (mapPortOverride != null) {
			return mapPortOverride;
		}
		CombatController controller = getController();
		if (controller == null) {
			return null;
		}
		return new DomainMapPort() {
			@Override
			public Map<String, Dominio> getDominiosAtivos() {
				return controller.getDominiosAtivos();
			}

			@Override
			public Dominio getDominio(String id) {
				return controller.getDominio(id);
			}

			@Override
			public void registrarDominio(Dominio dominio) {
				controller.registrarDominio(dominio);
			}

			@Override
			public void removerDominio(String id) {
				controller.removerDominio(id);
			}

			@Override
			public EstadoMapa getEstadoMapaPrincipal() {
				if (controller.getPrimaryMap() != null) {
					return controller.getPrimaryMap().getEstadoMapaPrincipal();
				}
				return controller.getEstadoMapa();
			}

			@Override
			public void ativarTabuleiroHougou(Dominio hougou, EstadoMapa mapaHougou) {
				controller.ativarTabuleiroHougou(hougou, mapaHougou);
			}

			@Override
			public void desativarTabuleiroHougou() {
				controller.desativarTabuleiroHougou();
			}

			@Override
			public void redesenharPeoes(List<Personagem> combatentes) {
				controller.forEachMap(m -> m.desenharPeoes(combatentes));
			}

			@Override
			public void animarQuebraBarreira(Dominio dominio) {
				controller.forEachMap(m -> m.animarQuebraBarreira(dominio));
			}

			@Override
			public void atualizarVisualDominios() {
				controller.forEachMap(br.com.dantesrpg.controller.MapController::atualizarVisualDominiosGrau1);
			}
		};
	}

	// ========== CONSULTAS E ISOLAMENTO ==========

	/** A expansão para norte/oeste move também o terreno que voltará ao encerrar o domínio. */
	public void deslocarTerreno(int dx, int dy) {
		for (var obj : objetosParedesTemporariamenteOcultas.values()) {
			obj.setPosX(obj.getPosX()+dx);
			obj.setPosY(obj.getPosY()+dy);
		}
		deslocarChaves(paredesTemporariamenteOcultas, dx, dy);
		deslocarChaves(objetosParedesTemporariamenteOcultas, dx, dy);
		deslocarChaves(neveFimbulwinterAplicada, dx, dy);
	}

	private static <T> void deslocarChaves(Map<CoordenadaMapa,T> dados, int dx, int dy) {
		var antigos = new LinkedHashMap<>(dados);
		dados.clear();
		antigos.forEach((c,v) -> dados.put(new CoordenadaMapa(c.x()+dx, c.y()+dy), v));
	}

	public Map<String, Dominio> getDominiosAtivos() {
		DomainMapPort port = getMapPort();
		return port != null ? port.getDominiosAtivos() : Collections.emptyMap();
	}

	public Dominio getDominio(String dominioId) {
		DomainMapPort port = getMapPort();
		return port != null ? port.getDominio(dominioId) : null;
	}

	public boolean temDominioOuFusao(String dominioId) {
		if (dominioId == null) {
			return false;
		}
		Map<String, Dominio> ativos = getDominiosAtivos();
		if (ativos.containsKey(dominioId)) {
			return true;
		}
		for (Dominio dom : ativos.values()) {
			if (dom != null && dom.isFusao()) {
				for (Dominio orig : dom.getDominiosOriginais()) {
					if (dominioId.equals(orig.getId())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public boolean isPersonagemNoDominio(Personagem p, String dominioId) {
		if (p == null || dominioId == null) {
			return false;
		}
		Dominio dom = getDominio(dominioId);
		if (dom != null && dom.contemPersonagem(p)) {
			return true;
		}
		for (Dominio ativo : getDominiosAtivos().values()) {
			if (ativo != null && ativo.isFusao() && ativo.contemPersonagem(p)) {
				for (Dominio original : ativo.getDominiosOriginais()) {
					if (dominioId.equals(original.getId())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public Dominio getHougouAtivo() {
		for (Dominio dom : getDominiosAtivos().values()) {
			if (dom != null && dom.isHougou()) {
				return dom;
			}
		}
		return null;
	}

	public boolean temHougouAtivo() {
		return getHougouAtivo() != null;
	}

	public boolean estaEmHougou(Personagem p) {
		Dominio hougou = getHougouAtivo();
		return hougou != null && hougou.contemParticipanteHougou(p);
	}

	public boolean podemInteragir(Personagem ator, Personagem alvo) {
		return podemInteragir(ator, alvo, getDominiosAtivos().values());
	}

	public boolean bloqueiaInteracaoEntreCoordenadas(int x1, int y1, int x2, int y2) {
		return bloqueiaInteracaoEntreCoordenadas(x1, y1, x2, y2, getDominiosAtivos().values());
	}

	/** Retorna {@code true} quando algum domínio Grau 1 bloqueia ataques/alvos entre as coordenadas. */
	public static boolean bloqueiaInteracaoEntreCoordenadas(int x1, int y1, int x2, int y2,
			Collection<Dominio> dominios) {
		if (dominios == null || dominios.isEmpty()) {
			return false;
		}
		for (Dominio dom : dominios) {
			if (dom != null && dom.isGrau1() && dom.bloqueiaAtaquesEntre(x1, y1, x2, y2)) {
				return true;
			}
		}
		return false;
	}

	/** Retorna {@code true} quando algum domínio Grau 1 bloqueia o ator de atingir a coordenada destino. */
	public static boolean bloqueiaInteracaoEntreAtorECoordenada(Personagem ator, int destinoX, int destinoY,
			Collection<Dominio> dominios) {
		if (ator == null || dominios == null || dominios.isEmpty()) {
			return false;
		}
		for (Dominio dom : dominios) {
			if (dom != null && dom.isGrau1()
					&& dom.contemPersonagem(ator) != dom.contemCoordenada(destinoX, destinoY)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Verifica se algum outro domínio (Grau 1 diferente de {@code barreiraDom} ou Hougou)
	 * impede que {@code ator} atinja a borda externa {@code (x, y)} da barreira de {@code barreiraDom}.
	 */
	public static boolean bloqueiaInteracaoParaBarreira(Personagem ator, int x, int y,
			Dominio barreiraDom, Collection<Dominio> dominios) {
		if (ator == null || barreiraDom == null || !barreiraDom.isGrau1() || !barreiraDom.possuiBarreiraAtiva()) {
			return true;
		}
		if (barreiraDom.contemPersonagem(ator)) {
			return true;
		}
		if (dominios == null || dominios.isEmpty()) {
			return false;
		}
		for (Dominio dom : dominios) {
			if (dom == null || dom == barreiraDom) {
				continue;
			}
			if (dom.isHougou() && dom.contemParticipanteHougou(ator)) {
				return true;
			}
			if (dom.isGrau1() && dom.contemPersonagem(ator) != dom.contemCoordenada(x, y)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Verifica se ator e alvo podem interagir (atacar, mirar ou afetar por AoE/buff global),
	 * respeitando o isolamento de Hougou (Grau 3) e Domínio (Grau 1).
	 */
	public static boolean podemInteragir(Personagem ator, Personagem alvo, Collection<Dominio> dominios) {
		if (ator == null || alvo == null) {
			return false;
		}
		if (ator instanceof BarreiraDominio) {
			return false;
		}
		if (alvo instanceof BarreiraDominio barreira) {
			Dominio alvoDom = barreira.getDominio();
			if (alvoDom == null || !alvoDom.possuiBarreiraAtiva()) {
				return false;
			}
			if (dominios != null) {
				for (Dominio dom : dominios) {
					if (dom == null) {
						continue;
					}
					if (dom.isHougou() && dom.contemParticipanteHougou(ator)) {
						return false;
					}
					if (dom.isGrau1() && dom.contemPersonagem(ator)) {
						return false;
					}
				}
			}
			return true;
		}
		if (ator == alvo) {
			return true;
		}
		if (dominios == null || dominios.isEmpty()) {
			return true;
		}
		for (Dominio dom : dominios) {
			if (dom == null) {
				continue;
			}
			if (dom.isHougou()) {
				if (dom.contemParticipanteHougou(ator) != dom.contemParticipanteHougou(alvo)) {
					return false;
				}
			} else if (dom.isGrau1()) {
				if (dom.contemPersonagem(ator) != dom.contemPersonagem(alvo)) {
					return false;
				}
			}
		}
		return true;
	}

	// ========== ATIVAÇÃO DE DOMÍNIO & MATRIZ DE COLISÃO ==========

	public void ativarDominioNoMapa(Dominio novoDominio, Personagem ator, EstadoCombate estado) {
		DomainMapPort port = getMapPort();
		if (port == null || novoDominio == null) {
			return;
		}

		Personagem donoNovo = (ator != null) ? ator : novoDominio.getDono();

		// 1. Grau 3 (Hougou) entrando
		if (novoDominio.isHougou()) {
			// Hougou vs Domínio / Irrestrito: quebra TODOS imediatamente sem dados
			for (Dominio existente : new ArrayList<>(port.getDominiosAtivos().values())) {
				if (existente != null && !existente.isHougou() && !existente.getId().equals(novoDominio.getId())) {
					System.out.println(">>> HOUGOU PREVALECE! Quebrando [" + existente.getId() + "] imediatamente.");
					encerrarDominioInterno(existente, estado, true);
				}
			}

			// Hougou vs Hougou: disputa de dados sem empate permitido
			Dominio hougouExistente = null;
			for (Dominio existente : port.getDominiosAtivos().values()) {
				if (existente != null && existente.isHougou() && !existente.getId().equals(novoDominio.getId())) {
					hougouExistente = existente;
					break;
				}
			}

			if (hougouExistente != null) {
				Personagem donoExistente = hougouExistente.getDono();
				if (donoExistente == null || donoNovo == null) {
					encerrarDominioInterno(hougouExistente, estado, true);
					ativarNovoHougou(novoDominio, donoNovo, estado, port);
					return;
				}

				int dadoNovo = getDadoArmaPersonagem(donoNovo);
				int dadoExistente = getDadoArmaPersonagem(donoExistente);
				int[] resultados = resolverDisputa(donoNovo, dadoNovo, donoExistente, dadoExistente, false);
				int tentativas = 0;
				while (resultados[0] == resultados[1] && tentativas++ < 100) {
					System.out.println(">>> HOUGOU vs HOUGOU: Empate! Desempate obrigatório.");
					resultados = resolverDisputa(donoNovo, dadoNovo, donoExistente, dadoExistente, false);
				}

				if (resultados[0] > resultados[1]) {
					System.out.println(">>> HOUGOU: " + donoNovo.getNome() + " VENCEU! Assumindo tabuleiro alternativo.");
					encerrarDominioInterno(hougouExistente, estado, true);
					ativarNovoHougou(novoDominio, donoNovo, estado, port);
				} else {
					System.out.println(">>> HOUGOU: " + donoExistente.getNome() + " MANTEVE o tabuleiro alternativo!");
					quebrarDominioSemRegistro(novoDominio, donoNovo, estado);
				}
				return;
			}

			ativarNovoHougou(novoDominio, donoNovo, estado, port);
			return;
		}

		// 2. Domínio / Irrestrito tentando entrar com Hougou ativo (simétrico)
		Dominio hougouAtivo = getHougouAtivo();
		if (hougouAtivo != null) {
			System.out.println(">>> HOUGOU ATIVO PREVALECE! Quebrando [" + novoDominio.getId() + "] imediatamente.");
			quebrarDominioSemRegistro(novoDominio, donoNovo, estado);
			return;
		}

		// 3. Domínio (Grau 1) / Domínio Irrestrito (Grau 2)
		if (!novoDominio.isDisputavel()) {
			inicializarBarreiraSeNecessario(novoDominio, donoNovo);
			port.registrarDominio(novoDominio);
			aplicarEfeitosTerrenoDominio(novoDominio, estado, port);
			return;
		}

		Dominio dominioEmCurso = novoDominio;
		Personagem donoEmCurso = donoNovo;
		List<Dominio> snapshotExistentes = new ArrayList<>(port.getDominiosAtivos().values());
		if (dominioEmCurso.isIrrestrito()) {
			// Quando um Irrestrito entra, resolve primeiro colisões com outros Irrestritos antes de quebrar Graus 1.
			snapshotExistentes.sort((a, b) -> Boolean.compare(a != null && a.isGrau1(), b != null && b.isGrau1()));
		}

		for (Dominio existente : snapshotExistentes) {
			if (existente == null || !port.getDominiosAtivos().containsKey(existente.getId())) {
				continue;
			}
			if (!existente.isDisputavel() || existente.isHougou()) {
				continue;
			}
			if (existente.getId().equals(dominioEmCurso.getId())) {
				continue;
			}
			if (!dominioEmCurso.sobrepoe(existente)) {
				continue;
			}

			// Domínio (Grau 1) aberto APÓS um Domínio Irrestrito (Grau 2) coexiste normalmente sem colidir com o Irrestrito.
			if (dominioEmCurso.isGrau1() && existente.isIrrestrito()) {
				continue;
			}

			System.out.println(">>> COLISÃO DE DOMÍNIOS! [" + dominioEmCurso.getId()
					+ " (" + dominioEmCurso.getTipo() + ", área=" + dominioEmCurso.getArea() + ")] vs ["
					+ existente.getId() + " (" + existente.getTipo() + ", área=" + existente.getArea() + ")]");

			// Irrestrito (Grau 2) aberto quando já existem Domínios (Grau 1): aplica a regra existente de área/disputa.
			if (dominioEmCurso.isIrrestrito() && existente.isGrau1()
					&& existente.getArea() <= dominioEmCurso.getArea()) {
				System.out.println(">>> Irrestrito prevalece sem dados (área Domínio "
						+ existente.getArea() + " <= área Irrestrito " + dominioEmCurso.getArea() + ").");
				encerrarDominioInterno(existente, estado, true);
				continue;
			}

			Personagem donoExistente = resolverDonoParaDisputa(existente);
			if (donoExistente == null || donoEmCurso == null) {
				encerrarDominioInterno(existente, estado, true);
				continue;
			}

			int dadoNovo = getDadoArmaPersonagem(donoEmCurso);
			int dadoExistente = getDadoArmaPersonagem(donoExistente);
			int[] resultados = resolverDisputa(donoEmCurso, dadoNovo, donoExistente, dadoExistente, true);
			int rolagemNovo = resultados[0];
			int rolagemExistente = resultados[1];

			System.out.println(">>> Disputa: " + donoEmCurso.getNome() + " rolou " + rolagemNovo
					+ " (d" + dadoNovo + ") vs " + donoExistente.getNome() + " rolou " + rolagemExistente
					+ " (d" + dadoExistente + ")");

			if (rolagemNovo > rolagemExistente) {
				System.out.println(">>> " + donoEmCurso.getNome() + " VENCEU a disputa! Domínio expandido!");
				encerrarDominioInterno(existente, estado, true, false);
				dominioEmCurso = Dominio.criarExpandido(dominioEmCurso, existente);
			} else if (rolagemExistente > rolagemNovo) {
				System.out.println(">>> " + donoExistente.getNome() + " VENCEU a disputa! Domínio expandido!");
				port.removerDominio(existente.getId());
				Dominio expandido = Dominio.criarExpandido(existente, dominioEmCurso);
				inicializarBarreiraSeNecessario(expandido, donoExistente);
				port.registrarDominio(expandido);
				aplicarEfeitosTerrenoDominio(expandido, estado, port);
				quebrarDominioSemRegistro(dominioEmCurso, donoEmCurso, estado);
				return;
			} else {
				System.out.println(">>> EMPATE! Domínios FUNDIDOS! Ambos os efeitos se aplicam na área unida.");
				port.removerDominio(existente.getId());
				String fusaoId = "fusao_" + dominioEmCurso.getId() + "_" + existente.getId();
				Dominio fusao = Dominio.criarFusao(dominioEmCurso, existente, fusaoId,
						"Fusão: " + dominioEmCurso.getNomeEfeito() + " + " + existente.getNomeEfeito());
				inicializarBarreiraSeNecessario(fusao, resolverDonoParaDisputa(fusao));
				port.registrarDominio(fusao);
				aplicarEfeitosTerrenoDominio(fusao, estado, port);
				ajustarMediaDuracaoFusao(donoEmCurso, dominioEmCurso, donoExistente, existente);
				return;
			}
		}

		inicializarBarreiraSeNecessario(dominioEmCurso, donoEmCurso);
		port.registrarDominio(dominioEmCurso);
		aplicarEfeitosTerrenoDominio(dominioEmCurso, estado, port);
	}

	// ========== QUEBRA DE OBJETOS NA DIVISA E PAREDES TEMPORÁRIAS (GRAU 1) ==========

	private TileDefinition obterTileChao() {
		TileRegistry registro = TileRegistry.getInstance();
		if (registro.getDefault() == null) {
			registro.load();
		}
		return Optional.ofNullable(registro.getById("floor")).orElse(registro.getDefault());
	}

	private void aplicarEfeitosTerrenoDominio(Dominio dominio, EstadoCombate estado, DomainMapPort port) {
		if (port == null) {
			return;
		}
		if (dominio != null && dominio.isGrau1()) {
			quebrarObjetosNaDivisa(dominio, estado, port);
		}
		sincronizarParedesTemporariasDominios(estado, port);
		sincronizarNeveFimbulwinterIrrestrito(port);
		if (estado != null) {
			port.redesenharPeoes(estado.getCombatentes());
		}
	}

	/**
	 * Sincroniza o overlay de neve ({@link TerrainData.TipoEfeitoSolo#NEVE}) nas células transitáveis
	 * cobertas por domínios Fimbulwinter Irrestritos ativos, removendo-o apenas das células que
	 * receberam neve do domínio ao encerrar.
	 */
	public void sincronizarNeveFimbulwinterNoMapa() {
		sincronizarNeveFimbulwinterIrrestrito(getMapPort());
	}

	private boolean isDominioFimbulwinterIrrestrito(Dominio dom) {
		if (dom == null || !dom.isIrrestrito()) {
			return false;
		}
		if (ID_FIMBUL.equals(dom.getId())) {
			return true;
		}
		if (dom.isFusao() && dom.getDominiosOriginais() != null) {
			for (Dominio orig : dom.getDominiosOriginais()) {
				if (orig != null && ID_FIMBUL.equals(orig.getId())) {
					return true;
				}
			}
		}
		return false;
	}

	private Personagem resolverDonoFimbulwinter(Dominio dom) {
		if (dom == null) {
			return null;
		}
		if (ID_FIMBUL.equals(dom.getId())) {
			return dom.getDono();
		}
		if (dom.isFusao() && dom.getDominiosOriginais() != null) {
			for (Dominio orig : dom.getDominiosOriginais()) {
				if (orig != null && ID_FIMBUL.equals(orig.getId())) {
					return orig.getDono();
				}
			}
		}
		return dom.getDono();
	}

	private void sincronizarNeveFimbulwinterIrrestrito(DomainMapPort port) {
		if (port == null) {
			neveFimbulwinterAplicada.clear();
			return;
		}
		EstadoMapa mapa = port.getEstadoMapaPrincipal();
		if (mapa == null || mapa.getLargura() <= 0 || mapa.getAltura() <= 0) {
			neveFimbulwinterAplicada.clear();
			return;
		}

		Map<CoordenadaMapa, Personagem> desejadas = new LinkedHashMap<>();
		for (Dominio dom : port.getDominiosAtivos().values()) {
			if (!isDominioFimbulwinterIrrestrito(dom)) {
				continue;
			}
			Personagem dono = resolverDonoFimbulwinter(dom);
			for (long chave : dom.getCoordenadas()) {
				int x = (int) (chave >> 32);
				int y = (int) chave;
				if (mapa.contem(x, y) && !mapa.isParede(x, y)
						&& mapa.getTerreno(x, y) != TerrainData.TipoTerreno.SAIDA) {
					desejadas.put(new CoordenadaMapa(x, y), dono);
				}
			}
		}

		for (Map.Entry<CoordenadaMapa, Personagem> entry : new ArrayList<>(neveFimbulwinterAplicada.entrySet())) {
			CoordenadaMapa coord = entry.getKey();
			if (!desejadas.containsKey(coord)) {
				Personagem criador = entry.getValue();
				mapa.removerSobreposicao(coord.x(), coord.y(),
						ef -> ef.getTipo() == TerrainData.TipoEfeitoSolo.NEVE && ef.getCriador() == criador);
				neveFimbulwinterAplicada.remove(coord);
			}
		}

		for (Map.Entry<CoordenadaMapa, Personagem> entry : desejadas.entrySet()) {
			CoordenadaMapa coord = entry.getKey();
			boolean jaTemNeve = mapa.getSobreposicoes(coord.x(), coord.y()).stream()
					.anyMatch(ef -> ef != null && ef.getTipo() == TerrainData.TipoEfeitoSolo.NEVE);
			if (!jaTemNeve) {
				TerrainData.EfeitoInstance neve = new TerrainData.EfeitoInstance(
						TerrainData.TipoEfeitoSolo.NEVE, 0, 0, entry.getValue());
				neve.setPermanente(true);
				mapa.adicionarSobreposicao(coord.x(), coord.y(), neve);
				neveFimbulwinterAplicada.put(coord, entry.getValue());
			}
		}
	}

	/**
	 * Quebra permanentemente todos os objetos destrutíveis (entidades {@link ObjetoDestrutivel}
	 * e tiles {@link TerrainData.TipoTerreno#OBJETO}) em contato com a borda/divisa do domínio Grau 1.
	 */
	private void quebrarObjetosNaDivisa(Dominio dominio, EstadoCombate estado, DomainMapPort port) {
		EstadoMapa mapa = port.getEstadoMapaPrincipal();
		TileDefinition chao = obterTileChao();
		Set<CoordenadaMapa> divisa = dominio.getCoordenadasDivisa();

		if (estado != null && estado.getCombatentes() != null) {
			List<ObjetoDestrutivel> quebrados = new ArrayList<>();
			for (Personagem p : new ArrayList<>(estado.getCombatentes())) {
				boolean ehParedeTemporaria = mapa != null && mapa.contem(p.getPosX(), p.getPosY())
						&& mapa.getTerreno(p.getPosX(), p.getPosY()) == TerrainData.TipoTerreno.PAREDE;
				if (p instanceof ObjetoDestrutivel obj && obj.isIntacto() && !ehParedeTemporaria && dominio.tocaDivisa(obj)) {
					obj.setVidaAtual(0);
					quebrados.add(obj);
					if (mapa != null) {
						int tx = Math.max(1, obj.getTamanhoX());
						int ty = Math.max(1, obj.getTamanhoY());
						for (int ox = obj.getPosX(); ox < obj.getPosX() + tx; ox++) {
							for (int oy = obj.getPosY(); oy < obj.getPosY() + ty; oy++) {
								if (mapa.contem(ox, oy) && mapa.getTerreno(ox, oy) == TerrainData.TipoTerreno.OBJETO) {
									mapa.aplicarTile(ox, oy, chao);
								}
							}
						}
					}
					System.out.println(">>> DOMÍNIO (" + dominio.getNomeEfeito() + "): Objeto ["
							+ obj.getNome() + "] na divisa foi quebrado!");
				}
			}
			if (!quebrados.isEmpty()) {
				estado.getCombatentes().removeAll(quebrados);
			}
		}

		if (mapa != null) {
			for (CoordenadaMapa coord : divisa) {
				if (mapa.contem(coord.x(), coord.y())
						&& mapa.getTerreno(coord.x(), coord.y()) == TerrainData.TipoTerreno.OBJETO) {
					mapa.aplicarTile(coord.x(), coord.y(), chao);
				}
			}
		}
	}

	/**
	 * Mantém ocultas temporariamente todas as paredes ({@link TerrainData.TipoTerreno#PAREDE})
	 * no interior e na divisa dos domínios Grau 1 ativos, restaurando exatamente o tile original
	 * quando nenhum domínio Grau 1 ativo voltar a cobri-las.
	 */
	private void sincronizarParedesTemporariasDominios(EstadoCombate estado, DomainMapPort port) {
		if (port == null) {
			return;
		}
		EstadoMapa mapa = port.getEstadoMapaPrincipal();
		if (mapa == null || mapa.getLargura() <= 0 || mapa.getAltura() <= 0) {
			paredesTemporariamenteOcultas.clear();
			objetosParedesTemporariamenteOcultas.clear();
			return;
		}

		Set<CoordenadaMapa> coordsOcultasAtuais = new LinkedHashSet<>();
		for (Dominio dom : port.getDominiosAtivos().values()) {
			if (dom != null && dom.isGrau1()) {
				for (CoordenadaMapa coord : dom.getCoordenadasInteriorEDivisa()) {
					if (mapa.contem(coord.x(), coord.y()) && !mapa.foraDasSalas(coord.x(), coord.y())) {
						coordsOcultasAtuais.add(coord);
					}
				}
			}
		}

		// 1. Ocultar novas paredes dentro ou na divisa de domínios Grau 1 ativos
		if (!coordsOcultasAtuais.isEmpty()) {
			TileDefinition chao = obterTileChao();
			for (CoordenadaMapa coord : coordsOcultasAtuais) {
				if (!paredesTemporariamenteOcultas.containsKey(coord)
						&& mapa.getTerreno(coord.x(), coord.y()) == TerrainData.TipoTerreno.PAREDE) {
					paredesTemporariamenteOcultas.put(coord, mapa.getTile(coord.x(), coord.y()));
					if (estado != null && estado.getCombatentes() != null) {
						ObjetoDestrutivel objParede = estado.getCombatentes().stream()
								.filter(c -> c instanceof ObjetoDestrutivel o && o.getPosX() == coord.x() && o.getPosY() == coord.y())
								.map(c -> (ObjetoDestrutivel) c)
								.findFirst().orElse(null);
						if (objParede != null) {
							objetosParedesTemporariamenteOcultas.put(coord, objParede);
							estado.getCombatentes().remove(objParede);
						}
					}
					mapa.aplicarTile(coord.x(), coord.y(), chao);
				}
			}
		}

		// 2. Restaurar paredes que não estão mais cobertas por nenhum domínio Grau 1 ativo
		List<CoordenadaMapa> restauradas = new ArrayList<>();
		for (Map.Entry<CoordenadaMapa, TileDefinition> entry : new ArrayList<>(paredesTemporariamenteOcultas.entrySet())) {
			CoordenadaMapa coord = entry.getKey();
			if (!coordsOcultasAtuais.contains(coord)) {
				if (mapa.contem(coord.x(), coord.y())) {
					mapa.aplicarTile(coord.x(), coord.y(), entry.getValue());
					ObjetoDestrutivel objRestaurado = objetosParedesTemporariamenteOcultas.remove(coord);
					if (objRestaurado != null && estado != null && estado.getCombatentes() != null
							&& !estado.getCombatentes().contains(objRestaurado)) {
						estado.getCombatentes().add(objRestaurado);
					}
				}
				paredesTemporariamenteOcultas.remove(coord);
				restauradas.add(coord);
			}
		}

		// 3. Realocar combatentes vivos caso uma parede restaurada reapareça sob seus pés
		if (!restauradas.isEmpty() && estado != null && estado.getCombatentes() != null) {
			Dominio hougou = getHougouAtivo();
			List<Personagem> ocupantes = new ArrayList<>();
			for (Personagem c : estado.getCombatentes()) {
				if (c == null) {
					continue;
				}
				if (hougou != null && hougou.contemParticipanteHougou(c)) {
					continue;
				}
				if (c.isAtivoNoCombate() || (c instanceof ObjetoDestrutivel obj && obj.isIntacto())) {
					ocupantes.add(c);
				}
			}
			for (Personagem p : estado.getCombatentes()) {
				if (p == null || !p.isAtivoNoCombate() || p instanceof ObjetoDestrutivel) {
					continue;
				}
				if (hougou != null && hougou.contemParticipanteHougou(p)) {
					continue;
				}
				int tx = Math.max(1, p.getTamanhoX());
				int ty = Math.max(1, p.getTamanhoY());
				if (possuiParedeNoFootprint(mapa, p.getPosX(), p.getPosY(), tx, ty)) {
					CoordenadaMapa livre = buscarBfs(mapa, p.getPosX(), p.getPosY(), tx, ty, p, ocupantes, true, false);
					if (livre != null) {
						p.setPosX(livre.x());
						p.setPosY(livre.y());
						System.out.println(">>> DOMÍNIO (Fim): " + p.getNome()
								+ " realocado para (" + livre.x() + "," + livre.y() + ") após retorno da parede.");
					}
				}
			}
		}
	}

	/** Retorna a quantidade de paredes atualmente ocultadas temporariamente por domínios Grau 1. */
	public int getQuantidadeParedesOcultas() {
		return paredesTemporariamenteOcultas.size();
	}

	private Personagem resolverDonoParaDisputa(Dominio dom) {
		if (dom.getDono() != null) {
			return dom.getDono();
		}
		if (dom.isFusao()) {
			Personagem melhor = null;
			int maiorDado = -1;
			for (Dominio orig : dom.getDominiosOriginais()) {
				if (orig != null && orig.getDono() != null) {
					int dado = getDadoArmaPersonagem(orig.getDono());
					if (dado > maiorDado) {
						maiorDado = dado;
						melhor = orig.getDono();
					}
				}
			}
			return melhor;
		}
		return null;
	}

	private void ajustarMediaDuracaoFusao(Personagem donoA, Dominio domA, Personagem donoB, Dominio domB) {
		if (donoA == null || donoB == null || domA == null || domB == null) {
			return;
		}
		Efeito efeitoNovo = donoA.getEfeitosAtivos().get(domA.getNomeEfeito());
		Efeito efeitoExist = donoB.getEfeitosAtivos().get(domB.getNomeEfeito());
		if (efeitoNovo != null && efeitoExist != null) {
			int media = (efeitoNovo.getDuracaoTURestante() + efeitoExist.getDuracaoTURestante()) / 2;
			efeitoNovo.setDuracaoTURestante(media);
			efeitoExist.setDuracaoTURestante(media);
			System.out.println(">>> Duração dos efeitos ajustada para média: " + media + " TU");
		}
	}

	// ========== HOUGOU (TABULEIRO ALTERNATIVO) ==========

	private void ativarNovoHougou(Dominio hougou, Personagem ator, EstadoCombate estado, DomainMapPort port) {
		EstadoMapa mapaPrincipal = port.getEstadoMapaPrincipal();
		int largura = (mapaPrincipal != null && mapaPrincipal.getLargura() > 0) ? mapaPrincipal.getLargura() : 20;
		int altura = (mapaPrincipal != null && mapaPrincipal.getAltura() > 0) ? mapaPrincipal.getAltura() : 20;

		EstadoMapa mapaHougou = criarMapaHougouLimpo(largura, altura);

		Set<Personagem> capturados = new LinkedHashSet<>();
		if (ator != null && ator.isAtivoNoCombate()) {
			capturados.add(ator);
		}
		if (estado != null && estado.getCombatentes() != null) {
			for (Personagem p : estado.getCombatentes()) {
				if (p == null || !p.isAtivoNoCombate() || p instanceof ObjetoDestrutivel) {
					continue;
				}
				if (hougou.intersecaPersonagem(p)) {
					capturados.add(p);
				}
			}
		}
		hougou.definirParticipantesHougou(capturados);

		port.registrarDominio(hougou);
		port.ativarTabuleiroHougou(hougou, mapaHougou);
		if (estado != null) {
			port.redesenharPeoes(estado.getCombatentes());
		}
		if (combatManager != null) {
			combatManager.atualizarAuras(estado);
		}
		System.out.println(">>> HOUGOU ATIVADO: [" + hougou.getId() + "] (" + largura + "x" + altura
				+ ") capturou " + capturados.size() + " combatente(s).");
	}

	private EstadoMapa criarMapaHougouLimpo(int largura, int altura) {
		TileRegistry registro = TileRegistry.getInstance();
		if (registro.getDefault() == null) {
			registro.load();
		}
		TileDefinition chao = Optional.ofNullable(registro.getById("floor")).orElse(registro.getDefault());
		TileDefinition[][] matriz = new TileDefinition[largura][altura];
		for (int x = 0; x < largura; x++) {
			Arrays.fill(matriz[x], chao);
		}
		EstadoMapa mapaHougou = new EstadoMapa();
		mapaHougou.carregar(matriz, chao);
		for (int x = 0; x < largura; x++) {
			for (int y = 0; y < altura; y++) {
				if (x == 0 || y == 0 || x == largura - 1 || y == altura - 1) {
					mapaHougou.definirMarcas(x, y, List.of("zona-dominio-hougou"));
				}
			}
		}
		return mapaHougou;
	}

	private void encerrarTabuleiroHougou(Dominio hougou, EstadoCombate estado, DomainMapPort port) {
		EstadoMapa mapaPrincipal = port.getEstadoMapaPrincipal();
		if (mapaPrincipal != null && mapaPrincipal.getLargura() > 0 && mapaPrincipal.getAltura() > 0) {
			TileRegistry registro = TileRegistry.getInstance();
			if (registro.getDefault() == null) {
				registro.load();
			}
			TileDefinition chao = Optional.ofNullable(registro.getById("floor")).orElse(registro.getDefault());
			int largura = mapaPrincipal.getLargura();
			int altura = mapaPrincipal.getAltura();

			Set<Personagem> participantes = new LinkedHashSet<>(hougou.getParticipantesHougou());
			List<Personagem> ocupantesNoPrincipal = new ArrayList<>();
			if (estado != null && estado.getCombatentes() != null) {
				for (Personagem c : estado.getCombatentes()) {
					if (c == null) {
						continue;
					}
					boolean ativoOuObjeto = c.isAtivoNoCombate()
							|| (c instanceof ObjetoDestrutivel obj && obj.isIntacto());
					if (ativoOuObjeto && !participantes.contains(c)) {
						ocupantesNoPrincipal.add(c);
					}
				}
			}

			for (Personagem p : participantes) {
				if (p == null || !p.isAtivoNoCombate()) {
					continue;
				}
				int tx = Math.max(1, p.getTamanhoX());
				int ty = Math.max(1, p.getTamanhoY());
				int alvoX = Math.max(0, Math.min(largura - tx, p.getPosX()));
				int alvoY = Math.max(0, Math.min(altura - ty, p.getPosY()));

				if (ocupadaPorOutroPeao(alvoX, alvoY, p, ocupantesNoPrincipal)) {
					CoordenadaMapa realocado = encontrarCelulaLivreMaisProximaBFS(
							mapaPrincipal, alvoX, alvoY, tx, ty, p, ocupantesNoPrincipal);
					if (realocado != null) {
						alvoX = realocado.x();
						alvoY = realocado.y();
					}
				}

				quebrarParedesNoFootprint(mapaPrincipal, chao, alvoX, alvoY, tx, ty);
				p.setPosX(alvoX);
				p.setPosY(alvoY);
				ocupantesNoPrincipal.add(p);
			}
		}

		port.desativarTabuleiroHougou();
		if (estado != null) {
			port.redesenharPeoes(estado.getCombatentes());
		}
		System.out.println(">>> HOUGOU ENCERRADO: [" + hougou.getId() + "] retornou ao tabuleiro principal.");
	}

	private boolean ocupadaPorOutroPeao(int x, int y, Personagem alvo, List<Personagem> ocupantes) {
		int tx = Math.max(1, alvo.getTamanhoX());
		int ty = Math.max(1, alvo.getTamanhoY());
		for (int cx = x; cx < x + tx; cx++) {
			for (int cy = y; cy < y + ty; cy++) {
				for (Personagem outro : ocupantes) {
					if (outro != null && outro != alvo && outro.ocupa(cx, cy)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean possuiParedeNoFootprint(EstadoMapa mapa, int x, int y, int tx, int ty) {
		for (int cx = x; cx < x + tx; cx++) {
			for (int cy = y; cy < y + ty; cy++) {
				if (!mapa.contem(cx, cy) || mapa.isParede(cx, cy)) {
					return true;
				}
			}
		}
		return false;
	}

	private void quebrarParedesNoFootprint(EstadoMapa mapa, TileDefinition chao, int x, int y, int tx, int ty) {
		for (int cx = x; cx < x + tx; cx++) {
			for (int cy = y; cy < y + ty; cy++) {
				if (mapa.contem(cx, cy) && mapa.isParede(cx, cy)) {
					mapa.aplicarTile(cx, cy, chao);
					System.out.println(">>> HOUGOU (Retorno): Parede quebrada em (" + cx + "," + cy + ").");
				}
			}
		}
	}

	private CoordenadaMapa encontrarCelulaLivreMaisProximaBFS(EstadoMapa mapa, int origemX, int origemY,
			int tx, int ty, Personagem p, List<Personagem> ocupantes) {
		CoordenadaMapa livreSemAtravessarParede = buscarBfs(mapa, origemX, origemY, tx, ty, p, ocupantes, false, false);
		if (livreSemAtravessarParede != null) {
			return livreSemAtravessarParede;
		}
		CoordenadaMapa livreQualquerChao = buscarBfs(mapa, origemX, origemY, tx, ty, p, ocupantes, true, false);
		if (livreQualquerChao != null) {
			return livreQualquerChao;
		}
		return buscarBfs(mapa, origemX, origemY, tx, ty, p, ocupantes, true, true);
	}

	private CoordenadaMapa buscarBfs(EstadoMapa mapa, int origemX, int origemY, int tx, int ty,
			Personagem p, List<Personagem> ocupantes, boolean atravessarParedes, boolean permitirParedeNoDestino) {
		int maxW = mapa.getLargura() - tx + 1;
		int maxH = mapa.getAltura() - ty + 1;
		if (maxW <= 0 || maxH <= 0) {
			return null;
		}

		boolean[][] visitado = new boolean[maxW][maxH];
		Queue<CoordenadaMapa> fila = new ArrayDeque<>();
		fila.add(new CoordenadaMapa(origemX, origemY));
		visitado[origemX][origemY] = true;

		int[] dx = { 1, -1, 0, 0 };
		int[] dy = { 0, 0, 1, -1 };

		while (!fila.isEmpty()) {
			CoordenadaMapa atual = fila.poll();
			int ax = atual.x();
			int ay = atual.y();

			boolean destinoValido = !ocupadaPorOutroPeao(ax, ay, p, ocupantes)
					&& (permitirParedeNoDestino || !possuiParedeNoFootprint(mapa, ax, ay, tx, ty));
			if (destinoValido) {
				return atual;
			}

			for (int i = 0; i < 4; i++) {
				int nx = ax + dx[i];
				int ny = ay + dy[i];
				if (nx < 0 || ny < 0 || nx >= maxW || ny >= maxH || visitado[nx][ny]) {
					continue;
				}
				if (!atravessarParedes && possuiParedeNoFootprint(mapa, nx, ny, tx, ty)) {
					continue;
				}
				visitado[nx][ny] = true;
				fila.add(new CoordenadaMapa(nx, ny));
			}
		}
		return null;
	}

	// ========== ENCERRAMENTO PREMATURO, EXPIRAÇÃO E LIMPEZA DE DEBUFFS ==========

	public Dominio getDominioAtivoDoDono(Personagem dono) {
		if (dono == null) {
			return null;
		}
		for (Dominio dom : getDominiosAtivos().values()) {
			if (dom == null) {
				continue;
			}
			if (dom.getDono() == dono) {
				return dom;
			}
			if (dom.isFusao()) {
				for (Dominio orig : dom.getDominiosOriginais()) {
					if (orig != null && orig.getDono() == dono) {
						return orig;
					}
				}
			}
		}
		return null;
	}

	/**
	 * Encerra prematuramente o domínio ativo pertencente ao {@code dono}, gastando o mesmo TU da ativação
	 * e limpando debuffs comuns dos afetados (preservando DoTs, Contratos de Vida, CD:* e Corrupção).
	 */
	public boolean encerrarDominioPrematuramente(Personagem dono, EstadoCombate estado) {
		if (dono == null) {
			return false;
		}
		Dominio dom = getDominioAtivoDoDono(dono);
		if (dom == null) {
			return false;
		}

		int custoTU = Math.max(0, dom.getCustoTUAtivacao());
		System.out.println(">>> ENCERRAMENTO PREMATURO: " + dono.getNome()
				+ " encerra [" + dom.getNomeEfeito() + "] gastando " + custoTU + " TU.");

		encerrarDominioInterno(dom, estado, true);

		dono.setContadorTU(dono.getContadorTU() + custoTU);
		if (combatManager != null) {
			combatManager.setUltimoTipoAcao(dono, TipoAcao.OUTRO);
		}
		return true;
	}

	/** Encerra um domínio específico pelo ID (ex.: JACKPOT de Idle Death Gamble). */
	public void encerrarDominioPorId(String dominioId, EstadoCombate estado) {
		if (dominioId == null) {
			return;
		}
		Dominio dom = localizarDominioOuOriginal(dominioId);
		if (dom != null) {
			encerrarDominioInterno(dom, estado, false);
		} else {
			DomainMapPort port = getMapPort();
			if (port != null) {
				port.removerDominio(dominioId);
				limparFusoesComDominio(dominioId);
				sincronizarParedesTemporariasDominios(estado, port);
			}
		}
	}

	/** Encerra o domínio correspondente quando o efeito marcador expira por tempo. */
	public void aoExpirarEfeitoDominio(Personagem dono, String nomeEfeito, EstadoCombate estado) {
		if (dono == null || nomeEfeito == null) {
			return;
		}
		Dominio dom = localizarDominioPorEfeito(dono, nomeEfeito);
		if (dom != null) {
			encerrarDominioInterno(dom, estado, true);
		} else {
			aplicarReversoesEspecificas(null, dono, nomeEfeito);
		}
	}

	/** Verifica se {@code p} saiu da área de algum domínio ativo ao se deslocar e limpa seus debuffs comuns. */
	public void aoSairDeDominio(Personagem p, int oldX, int oldY, int newX, int newY) {
		if (p == null) {
			return;
		}
		DomainMapPort port = getMapPort();
		if (port == null) {
			return;
		}
		boolean saiu = false;
		for (Dominio dom : port.getDominiosAtivos().values()) {
			if (dom == null || dom.isHougou()) {
				continue;
			}
			if (dom.contemCoordenada(oldX, oldY) && !dom.contemCoordenada(newX, newY)) {
				saiu = true;
				break;
			}
		}
		if (saiu) {
			limparDebuffsComunsAoSairDominio(p);
		}
	}

	/**
	 * Define se um efeito deve ser removido ao sair ou encerrar um domínio.
	 * Remove apenas debuffs comuns ({@link TipoEfeito#DEBUFF}), preservando sempre
	 * {@link TipoEfeito#DOT}, Contratos de Vida, cooldowns ({@code CD:*}) e Corrupção.
	 */
	public static boolean deveRemoverDebuffAoSairDominio(String nome, Efeito efeito) {
		if (nome == null || efeito == null) {
			return false;
		}
		if (efeito.getTipo() != TipoEfeito.DEBUFF) {
			return false;
		}
		if (nome.startsWith("CD:") || CorrupcaoUtils.NOME.equals(nome)
				|| ContratoDeVidaUtils.EFEITO_VISUAL.equals(nome)) {
			return false;
		}
		return true;
	}

	/** Remove debuffs comuns de {@code personagem}, preservando DoTs, Contratos de Vida, {@code CD:*} e Corrupção. */
	public static List<String> limparDebuffsComunsAoSairDominio(Personagem personagem) {
		if (personagem == null || personagem.getEfeitosAtivos().isEmpty()) {
			return List.of();
		}
		List<String> removidos = new ArrayList<>();
		for (Map.Entry<String, Efeito> entry : new ArrayList<>(personagem.getEfeitosAtivos().entrySet())) {
			if (deveRemoverDebuffAoSairDominio(entry.getKey(), entry.getValue())) {
				removidos.add(entry.getKey());
			}
		}
		for (String nome : removidos) {
			personagem.removerEfeito(nome);
		}
		if (!removidos.isEmpty()) {
			personagem.recalcularAtributosEstatisticas();
		}
		return removidos;
	}

	public void limparTodosOsDominios(EstadoCombate estado) {
		DomainMapPort port = getMapPort();
		if (port == null) {
			return;
		}
		for (Dominio dom : new ArrayList<>(port.getDominiosAtivos().values())) {
			if (dom != null) {
				encerrarDominioInterno(dom, estado, true, true);
			}
		}
		sincronizarParedesTemporariasDominios(estado, port);
	}

	private void encerrarDominioInterno(Dominio dom, EstadoCombate estado, boolean removerEfeitoDoDono) {
		encerrarDominioInterno(dom, estado, removerEfeitoDoDono, true);
	}

	private void encerrarDominioInterno(Dominio dom, EstadoCombate estado, boolean removerEfeitoDoDono,
			boolean sincronizarParedes) {
		if (dom == null) {
			return;
		}
		DomainMapPort port = getMapPort();
		Set<Personagem> afetados = coletarAfetadosDoDominio(dom, estado);
		List<Dominio> componentes = dom.isFusao() ? new ArrayList<>(dom.getDominiosOriginais()) : List.of(dom);

		if (dom.isHougou() && port != null) {
			encerrarTabuleiroHougou(dom, estado, port);
		}

		if (port != null) {
			port.removerDominio(dom.getId());
			limparFusoesComDominio(dom.getId());
			if (sincronizarParedes) {
				sincronizarParedesTemporariasDominios(estado, port);
			}
			sincronizarNeveFimbulwinterIrrestrito(port);
		}

		for (Dominio comp : componentes) {
			Personagem dono = comp.getDono();
			if (dono == null) {
				continue;
			}
			if (removerEfeitoDoDono && comp.getNomeEfeito() != null) {
				dono.removerEfeito(comp.getNomeEfeito());
			}
			aplicarReversoesEspecificas(comp.getId(), dono, comp.getNomeEfeito());
		}

		if (combatManager != null && estado != null) {
			combatManager.atualizarAuras(estado);
		}

		for (Personagem p : afetados) {
			limparDebuffsComunsAoSairDominio(p);
		}

		for (Dominio comp : componentes) {
			aplicarExaustaoPosLimpezaSeNecessario(comp.getId(), comp.getDono(), comp.getNomeEfeito());
		}

		if (port != null && estado != null) {
			port.redesenharPeoes(estado.getCombatentes());
		}
	}

	private void quebrarDominioSemRegistro(Dominio dom, Personagem dono, EstadoCombate estado) {
		if (dom == null) {
			return;
		}
		Personagem donoEfetivo = (dono != null) ? dono : dom.getDono();
		if (donoEfetivo != null) {
			if (dom.getNomeEfeito() != null) {
				donoEfetivo.removerEfeito(dom.getNomeEfeito());
			}
			aplicarReversoesEspecificas(dom.getId(), donoEfetivo, dom.getNomeEfeito());
			limparDebuffsComunsAoSairDominio(donoEfetivo);
			aplicarExaustaoPosLimpezaSeNecessario(dom.getId(), donoEfetivo, dom.getNomeEfeito());
			donoEfetivo.recalcularAtributosEstatisticas();
		}
		if (combatManager != null && estado != null) {
			combatManager.atualizarAuras(estado);
		}
	}

	private Set<Personagem> coletarAfetadosDoDominio(Dominio dom, EstadoCombate estado) {
		Set<Personagem> afetados = new LinkedHashSet<>();
		if (dom.isHougou()) {
			afetados.addAll(dom.getParticipantesHougou());
			if (dom.getDono() != null) {
				afetados.add(dom.getDono());
			}
			return afetados;
		}
		if (dom.getDono() != null) {
			afetados.add(dom.getDono());
		}
		for (Dominio orig : dom.getDominiosOriginais()) {
			if (orig != null && orig.getDono() != null) {
				afetados.add(orig.getDono());
			}
		}
		Dominio container = getDominioNaAtivaQueContem(dom.getId());
		Dominio areaRef = (container != null) ? container : dom;
		if (estado != null && estado.getCombatentes() != null) {
			for (Personagem p : estado.getCombatentes()) {
				if (p != null && p.isAtivoNoCombate() && areaRef.contemPersonagem(p)) {
					afetados.add(p);
				}
			}
		}
		return afetados;
	}

	private Dominio getDominioNaAtivaQueContem(String dominioId) {
		if (dominioId == null) {
			return null;
		}
		Map<String, Dominio> ativos = getDominiosAtivos();
		if (ativos.containsKey(dominioId)) {
			return ativos.get(dominioId);
		}
		for (Dominio ativo : ativos.values()) {
			if (ativo != null && ativo.isFusao()) {
				for (Dominio orig : ativo.getDominiosOriginais()) {
					if (dominioId.equals(orig.getId())) {
						return ativo;
					}
				}
			}
		}
		return null;
	}

	private Dominio localizarDominioOuOriginal(String dominioId) {
		Map<String, Dominio> ativos = getDominiosAtivos();
		if (ativos.containsKey(dominioId)) {
			return ativos.get(dominioId);
		}
		for (Dominio dom : ativos.values()) {
			if (dom != null && dom.isFusao()) {
				for (Dominio orig : dom.getDominiosOriginais()) {
					if (dominioId.equals(orig.getId())) {
						return orig;
					}
				}
			}
		}
		return null;
	}

	private Dominio localizarDominioPorEfeito(Personagem dono, String nomeEfeito) {
		for (Dominio dom : getDominiosAtivos().values()) {
			if (dom == null) {
				continue;
			}
			if (dom.getDono() == dono && nomeEfeito.equals(dom.getNomeEfeito())) {
				return dom;
			}
			if (dom.isFusao()) {
				for (Dominio orig : dom.getDominiosOriginais()) {
					if (orig != null && orig.getDono() == dono && nomeEfeito.equals(orig.getNomeEfeito())) {
						return orig;
					}
				}
			}
		}
		String idConhecido = switch (nomeEfeito) {
			case "Ringue da Vontade" -> ID_RINGUE;
			case "Domínio: Idle Death Gamble" -> ID_LYRIA;
			case "Jihō Gekkyūden" -> ID_JIHO;
			case "Lua Sombria" -> ID_LUA_SOMBRIA;
			case "Fimbulwinter" -> ID_FIMBUL;
			case "Falsa Justiça" -> ID_FALSA_JUSTICA;
			case "Gravity Ciclone" -> br.com.dantesrpg.model.fantasmasnobres.GravityCiclone.ID_DOMINIO;
			case "Cerca Elétrica" -> br.com.dantesrpg.model.fantasmasnobres.AstrapiVasileas.ID_DOMINIO;
			case "Onda de Calor (Ativa)" -> "heatWave_" + dono.getNome();
			default -> null;
		};
		return idConhecido != null ? localizarDominioOuOriginal(idConhecido) : null;
	}

	private void aplicarReversoesEspecificas(String dominioId, Personagem dono, String nomeEfeito) {
		if (dono == null) {
			return;
		}
		if (ID_FIMBUL.equals(dominioId) || "Fimbulwinter".equals(nomeEfeito)) {
			Fimbulwinter.reverterFimbulwinter(dono);
		}
		if (ID_FALSA_JUSTICA.equals(dominioId) || "Falsa Justiça".equals(nomeEfeito)) {
			AndJusticeForMySelf.reverterHabilidades(dono);
		}
		if (ID_LYRIA.equals(dominioId) || "Domínio: Idle Death Gamble".equals(nomeEfeito)) {
			dono.removerEfeito("Estrelas da Sorte");
		}
	}

	private void aplicarExaustaoPosLimpezaSeNecessario(String dominioId, Personagem dono, String nomeEfeito) {
		if (dono == null) {
			return;
		}
		if (ID_JIHO.equals(dominioId) || "Jihō Gekkyūden".equals(nomeEfeito)) {
			Efeito exausto = new Efeito("Exausto pelo Jihō Gekkyūden",
					TipoEfeito.DEBUFF, 100, java.util.Map.of(), 0, 0);
			dono.adicionarEfeito(exausto);
			System.out.println(">>> " + dono.getNome()
					+ " está exausta pela Expansão de Domínio por 100 TU.");
		}
	}

	// ========== LIMPEZA DE FUSÕES ==========

	public void limparFusoesComDominio(String dominioIdOriginal) {
		DomainMapPort port = getMapPort();
		if (port == null || dominioIdOriginal == null) {
			return;
		}
		Map<String, Dominio> ativos = port.getDominiosAtivos();
		List<String> fusoesParaRemover = new ArrayList<>();
		for (Dominio dom : ativos.values()) {
			if (dom != null && dom.isFusao()) {
				for (Dominio original : dom.getDominiosOriginais()) {
					if (dominioIdOriginal.equals(original.getId())) {
						fusoesParaRemover.add(dom.getId());
						break;
					}
				}
			}
		}
		for (String fusaoId : fusoesParaRemover) {
			System.out.println(">>> Removendo domínio fundido [" + fusaoId + "] (componente expirou/quebrou).");
			port.removerDominio(fusaoId);
		}
	}

	/** Processa dano sofrido pela barreira externa, atualizando rachaduras ou quebrando o domínio em 0 HP. */
	public void aoDanificarBarreira(Dominio dom, EstadoCombate estado) {
		if (dom == null || !dom.isGrau1()) {
			return;
		}
		DomainMapPort port = getMapPort();
		if (dom.getBarreiraHpAtual() <= 0.0) {
			System.out.println(">>> INVASÃO DE DOMÍNIO: Barreira de [" + dom.getNomeEfeito()
					+ "] foi QUEBRADA (0 HP)! O domínio se encerra.");
			if (port != null) {
				port.animarQuebraBarreira(dom);
			}
			encerrarDominioInterno(dom, estado, true, true);
		} else if (port != null) {
			port.atualizarVisualDominios();
			if (estado != null) {
				port.redesenharPeoes(estado.getCombatentes());
			}
		}
	}

	/** Inicializa o HP da barreira de um domínio Grau 1 caso ainda não possua HP configurado. */
	public void inicializarBarreiraSeNecessario(Dominio dom, Personagem donoFallback) {
		if (dom == null || !dom.isGrau1() || dom.getBarreiraHpMaximo() > 0.0) {
			return;
		}
		Personagem dono = (donoFallback != null) ? donoFallback : resolverDonoParaDisputa(dom);
		dom.inicializarBarreira(calcularHpBarreiraDominio(dono));
	}

	/** Retorna o valor do atributo prioritário do personagem (mesmo atributo usado nas disputas de domínio). */
	public static int getValorAtributoPrioritario(Personagem p) {
		if (p == null) {
			return 2;
		}
		Arma arma = p.getArmaEquipada();
		Atributo atrib = (arma != null && arma.getAtributoMultiplicador() != null)
				? arma.getAtributoMultiplicador()
				: Atributo.FORCA;
		return Math.max(1, p.getAtributosFinais().getOrDefault(atrib, 2));
	}

	/** Calcula o HP máximo da barreira de domínio: atributo prioritário * 250. */
	public static double calcularHpBarreiraDominio(Personagem dono) {
		return getValorAtributoPrioritario(dono) * 250.0;
	}

	// ========== HELPERS DE DISPUTA ==========

	private int getDadoArmaPersonagem(Personagem p) {
		if (p == null) {
			return 4;
		}
		Arma arma = p.getArmaEquipada();
		if (arma == null) {
			return 4;
		}
		Atributo atrib = arma.getAtributoMultiplicador();
		int valorAtrib = p.getAtributosFinais().getOrDefault(atrib, 2);
		return DiceRoller.getTipoDado(valorAtrib);
	}

	private int[] resolverDisputa(Personagem jogador1, int dado1, Personagem jogador2, int dado2, boolean permiteEmpate) {
		if (disputaResolver != null) {
			return disputaResolver.resolver(jogador1, dado1, jogador2, dado2, permiteEmpate);
		}
		return abrirDialogDisputaDominio(jogador1, dado1, jogador2, dado2, permiteEmpate);
	}

	// ========== DIÁLOGO DE DISPUTA ==========

	private int[] abrirDialogDisputaDominio(Personagem jogador1, int dado1, Personagem jogador2, int dado2,
			boolean permiteEmpate) {
		javafx.scene.control.Dialog<int[]> dialog = new javafx.scene.control.Dialog<>();
		dialog.setTitle("COLISÃO DE DOMÍNIOS!");
		dialog.setHeaderText(permiteEmpate
				? "Os domínios se sobrepõem! Rolagem de disputa necessária."
				: "Colisão de Hougou! Empate não é permitido — role até desempatar.");

		javafx.scene.layout.VBox content = new javafx.scene.layout.VBox(10);
		content.setStyle("-fx-padding: 20; -fx-background-color: #1a1a2a;");

		javafx.scene.control.Label lblTitulo = new javafx.scene.control.Label(
				permiteEmpate ? "DISPUTA DE DOMÍNIOS" : "DISPUTA DE HOUGOU");
		lblTitulo.setStyle("-fx-text-fill: #ff4444; -fx-font-size: 18px; -fx-font-weight: bold;"
				+ " -fx-effect: dropshadow(gaussian, red, 6, 0.3, 0, 0);");

		javafx.scene.control.Label lbl1 = new javafx.scene.control.Label(jogador1.getNome() + " — d" + dado1);
		lbl1.setStyle("-fx-text-fill: cyan; -fx-font-size: 14px; -fx-font-weight: bold;");
		javafx.scene.control.TextField input1 = new javafx.scene.control.TextField();
		input1.setPromptText("Resultado do d" + dado1 + "...");
		input1.setStyle("-fx-background-color: #333; -fx-text-fill: white; -fx-font-size: 16px;"
				+ " -fx-alignment: center;");

		javafx.scene.control.Label lblVs = new javafx.scene.control.Label("VS");
		lblVs.setStyle("-fx-text-fill: #ff6666; -fx-font-size: 22px; -fx-font-weight: bold;"
				+ " -fx-alignment: center;");
		lblVs.setMaxWidth(Double.MAX_VALUE);
		lblVs.setAlignment(javafx.geometry.Pos.CENTER);

		javafx.scene.control.Label lbl2 = new javafx.scene.control.Label(jogador2.getNome() + " — d" + dado2);
		lbl2.setStyle("-fx-text-fill: orange; -fx-font-size: 14px; -fx-font-weight: bold;");
		javafx.scene.control.TextField input2 = new javafx.scene.control.TextField();
		input2.setPromptText("Resultado do d" + dado2 + "...");
		input2.setStyle("-fx-background-color: #333; -fx-text-fill: white; -fx-font-size: 16px;"
				+ " -fx-alignment: center;");

		javafx.scene.control.Label lblResultado = new javafx.scene.control.Label("");
		lblResultado.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
		lblResultado.setMaxWidth(Double.MAX_VALUE);
		lblResultado.setAlignment(javafx.geometry.Pos.CENTER);

		content.getChildren().addAll(lblTitulo, lbl1, input1, lblVs, lbl2, input2, lblResultado);
		dialog.getDialogPane().setContent(content);
		dialog.getDialogPane().setStyle("-fx-background-color: #1a1a2a;");

		javafx.scene.control.ButtonType btnConfirmar = new javafx.scene.control.ButtonType("Confirmar Disputa",
				javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
		dialog.getDialogPane().getButtonTypes().add(btnConfirmar);
		javafx.scene.Node botaoConfirmar = dialog.getDialogPane().lookupButton(btnConfirmar);
		if (botaoConfirmar != null) {
			botaoConfirmar.setDisable(true);
		}

		javafx.beans.value.ChangeListener<String> previewListener = (obs, oldVal, newVal) -> {
			try {
				int v1 = Integer.parseInt(input1.getText().trim());
				int v2 = Integer.parseInt(input2.getText().trim());
				boolean bloqueadoEmpate = !permiteEmpate && v1 == v2;
				if (botaoConfirmar != null) {
					botaoConfirmar.setDisable(bloqueadoEmpate);
				}
				if (v1 > v2) {
					lblResultado.setText(jogador1.getNome() + " VENCE — Domínio prevalece!");
					lblResultado.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: cyan;");
				} else if (v2 > v1) {
					lblResultado.setText(jogador2.getNome() + " VENCE — Domínio prevalece!");
					lblResultado.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: orange;");
				} else if (permiteEmpate) {
					lblResultado.setText("EMPATE — Domínios FUNDIDOS!");
					lblResultado.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #cc44cc;"
							+ " -fx-effect: dropshadow(gaussian, purple, 4, 0.3, 0, 0);");
				} else {
					lblResultado.setText("EMPATE — Hougou exige desempate! Role novamente.");
					lblResultado.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #f87171;");
				}
			} catch (NumberFormatException e) {
				lblResultado.setText("");
				if (botaoConfirmar != null) {
					botaoConfirmar.setDisable(true);
				}
			}
		};
		input1.textProperty().addListener(previewListener);
		input2.textProperty().addListener(previewListener);

		dialog.setOnCloseRequest(e -> {
			try {
				int v1 = Integer.parseInt(input1.getText().trim());
				int v2 = Integer.parseInt(input2.getText().trim());
				if (!permiteEmpate && v1 == v2) {
					e.consume();
				}
			} catch (Exception ex) {
				e.consume();
			}
		});

		dialog.setResultConverter(buttonType -> {
			if (buttonType == btnConfirmar) {
				try {
					int v1 = Integer.parseInt(input1.getText().trim());
					int v2 = Integer.parseInt(input2.getText().trim());
					return new int[] { v1, v2 };
				} catch (NumberFormatException e) {
					return new int[] { 2, 1 };
				}
			}
			return new int[] { 2, 1 };
		});

		Optional<int[]> result = dialog.showAndWait();
		return result.orElse(new int[] { 2, 1 });
	}
}
