package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.controller.MapController;
import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.elementos.BarreiraDominio;
import br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.map.CoordenadaMapa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Travessia dos Nove Reinos — MULTI_AOE com duas áreas circulares.
 * Converte a 1ª bola em carvão queimado ativo, teleporta personagens para a 2ª bola
 * preservando a posição relativa, e concede +15% dano crítico e +20 armadura aos aliados por 125 TU.
 */
public class TravessiaDosNoveReinos extends Habilidade {

	public static final String EFEITO_BUFF_ALIADOS = "Travessia dos Nove Reinos";
	public static final int DURACAO_BUFF_TU = 125;
	public static final double BONUS_DANO_CRITICO = 0.15;
	public static final double BONUS_ARMADURA = 20.0;
	public static final int DANO_CARVAO_QUEIMADO = 10;

	public TravessiaDosNoveReinos() {
		super("Travessia dos Nove Reinos",
				"Seleciona duas áreas circulares. Transforma a 1ª em carvão queimado ativo, "
						+ "teleporta os personagens mantendo a tile relativa e concede +15% dano crítico e +20 armadura a aliados por 125 TU.",
				TipoHabilidade.ATIVA, 2, 80, 1, TipoAlvo.MULTI_AOE, 5, 0.0, 0, Collections.emptyList());
	}

	@Override
	public TipoAlvo getSubtipoArea() {
		return TipoAlvo.AREA_CIRCULAR;
	}

	@Override
	public int getNumeroDeAreas() {
		return 2;
	}

	@Override
	public int getAlcanceMaximo() {
		return 8;
	}

	@Override
	public boolean afetaAliados() {
		return true;
	}

	@Override
	public boolean afetaInimigos() {
		return true;
	}

	@Override
	public boolean afetaSiMesmo() {
		return true;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		// O pipeline MULTI_AOE utiliza a sobrecarga com AreaSelecionada.
	}

	@Override
	public void executar(Personagem conjurador, List<AcaoMestreInput.AreaSelecionada> areas,
			List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (conjurador == null || areas == null || areas.size() < 2) {
			return;
		}

		AcaoMestreInput.AreaSelecionada primeiraBola = areas.get(0);
		AcaoMestreInput.AreaSelecionada segundaBola = areas.get(1);
		CoordenadaMapa origem = primeiraBola.epicentro();
		CoordenadaMapa destino = segundaBola.epicentro();
		int raio = getTamanhoArea() / 2;

		Set<Personagem> personagensNaPrimeiraBola = coletarPersonagensNaBola(
				origem, raio, conjurador, primeiraBola.alvos(), estado, manager);

		// Aliados na 1ª bola recebem +15% dano crítico e +20 armadura por 125 TU
		for (Personagem p : personagensNaPrimeiraBola) {
			if (p != null && p.isAtivoNoCombate() && Objects.equals(conjurador.getFaccao(), p.getFaccao())) {
				aplicarBuffAliado(p, estado, manager);
			}
		}

		List<Personagem> elegiveisTeleporte = new ArrayList<>();
		for (Personagem p : personagensNaPrimeiraBola) {
			if (podeSerTeleportado(p)) {
				elegiveisTeleporte.add(p);
			}
		}

		CombatController controller = manager != null ? manager.getMainController() : null;
		MapController mapaPrincipal = controller != null ? controller.getMapController() : null;

		int teleportados = 0;
		if (!Objects.equals(origem, destino) && !elegiveisTeleporte.isEmpty()) {
			Map<Personagem, CoordenadaMapa> destinosPlanejados = planejarTeleportesSemSobreposicao(
					elegiveisTeleporte, origem, destino, raio, mapaPrincipal, estado);
			teleportados = destinosPlanejados.size();
			if (!destinosPlanejados.isEmpty()) {
				if (mapaPrincipal != null) {
					mapaPrincipal.aplicarTeleportesEmLote(destinosPlanejados);
				} else {
					for (Map.Entry<Personagem, CoordenadaMapa> entry : destinosPlanejados.entrySet()) {
						entry.getKey().setPosX(entry.getValue().x());
						entry.getKey().setPosY(entry.getValue().y());
					}
				}
			}
		}

		// Converte todas as tiles da 1ª bola em carvão queimado ativo (após retirar quem estava nela)
		if (controller != null) {
			List<Personagem> combatentes = estado != null ? estado.getCombatentes() : controller.getCombatentes();
			controller.forEachMap(mapa -> {
				mapa.converterAreaCircularEmCarvaoQueimado(
						origem.x(), origem.y(), getTamanhoArea(), DANO_CARVAO_QUEIMADO, conjurador);
				mapa.desenharPeoes(combatentes);
			});
			// Reavalia terreno para quem permaneceu ou aterrissou dentro da 1ª bola (mesmo epicentro, sobreposição ou bloqueio)
			if (combatentes != null) {
				for (Personagem p : new ArrayList<>(combatentes)) {
					if (p != null && p.isAtivoNoCombate()
							&& !(p instanceof ObjetoDestrutivel) && !(p instanceof BarreiraDominio)
							&& intersecaCirculoManhattan(p, origem.x(), origem.y(), raio)) {
						controller.verificarInteracaoTerreno(p);
					}
				}
			}
		}

		System.out.println(">>> " + conjurador.getNome() + " usou " + getNome() + ": "
				+ teleportados + " personagem(ns) teleportado(s) de ("
				+ origem.x() + "," + origem.y() + ") para (" + destino.x() + "," + destino.y() + ").");
	}

	private Map<Personagem, CoordenadaMapa> planejarTeleportesSemSobreposicao(List<Personagem> elegiveis,
			CoordenadaMapa origem, CoordenadaMapa destino, int raio, MapController mapaPrincipal,
			EstadoCombate estado) {
		Set<Personagem> ficaramNoLugar = new LinkedHashSet<>();
		while (true) {
			Set<Personagem> movendo = new LinkedHashSet<>(elegiveis);
			movendo.removeAll(ficaramNoLugar);
			if (movendo.isEmpty()) {
				return Collections.emptyMap();
			}

			Map<Personagem, CoordenadaMapa> plano = new LinkedHashMap<>();
			Set<String> celulasReservadas = new HashSet<>();
			boolean precisaReplanejar = false;

			for (Personagem p : movendo) {
				int idealX = destino.x() + (p.getPosX() - origem.x());
				int idealY = destino.y() + (p.getPosY() - origem.y());
				CoordenadaMapa escolhido = escolherDestinoLivreNaBola2(
						p, idealX, idealY, destino, raio, movendo, celulasReservadas, mapaPrincipal, estado);
				if (escolhido == null) {
					ficaramNoLugar.add(p);
					precisaReplanejar = true;
					break;
				}
				plano.put(p, escolhido);
				reservarFootprint(p, escolhido.x(), escolhido.y(), celulasReservadas);
			}

			if (!precisaReplanejar) {
				return plano;
			}
		}
	}

	private CoordenadaMapa escolherDestinoLivreNaBola2(Personagem p, int idealX, int idealY,
			CoordenadaMapa destino, int raio, Set<Personagem> movendo, Set<String> celulasReservadas,
			MapController mapaPrincipal, EstadoCombate estado) {
		if (podeOcuparParaTeleporte(p, idealX, idealY, movendo, celulasReservadas, mapaPrincipal, estado)) {
			return new CoordenadaMapa(idealX, idealY);
		}

		List<CoordenadaMapa> candidatas = new ArrayList<>();
		for (int y = destino.y() - raio; y <= destino.y() + raio; y++) {
			for (int x = destino.x() - raio; x <= destino.x() + raio; x++) {
				if (Math.abs(x - destino.x()) + Math.abs(y - destino.y()) <= raio) {
					candidatas.add(new CoordenadaMapa(x, y));
				}
			}
		}
		candidatas.sort(Comparator
				.comparingInt((CoordenadaMapa c) -> Math.abs(c.x() - idealX) + Math.abs(c.y() - idealY))
				.thenComparingInt(c -> (c.x() - idealX) * (c.x() - idealX) + (c.y() - idealY) * (c.y() - idealY))
				.thenComparingInt(CoordenadaMapa::y)
				.thenComparingInt(CoordenadaMapa::x));

		for (CoordenadaMapa c : candidatas) {
			if (podeOcuparParaTeleporte(p, c.x(), c.y(), movendo, celulasReservadas, mapaPrincipal, estado)) {
				return c;
			}
		}
		return null;
	}

	private boolean podeOcuparParaTeleporte(Personagem p, int destX, int destY, Set<Personagem> movendo,
			Set<String> celulasReservadas, MapController mapaPrincipal, EstadoCombate estado) {
		if (mapaPrincipal != null) {
			if (!mapaPrincipal.podeTeleportarPersonagemPara(p, destX, destY, movendo)) {
				return false;
			}
		} else {
			if (destX < 0 || destY < 0) {
				return false;
			}
			int tx = Math.max(1, p.getTamanhoX());
			int ty = Math.max(1, p.getTamanhoY());
			if (estado != null && estado.getCombatentes() != null) {
				for (Personagem outro : estado.getCombatentes()) {
					if (outro == null || outro == p || movendo.contains(outro) || outro instanceof BarreiraDominio) {
						continue;
					}
					boolean ativo = outro.isAtivoNoCombate()
							|| (outro instanceof ObjetoDestrutivel obj && obj.isIntacto());
					if (!ativo) {
						continue;
					}
					for (int x = destX; x < destX + tx; x++) {
						for (int y = destY; y < destY + ty; y++) {
							if (outro.ocupa(x, y)) {
								return false;
							}
						}
					}
				}
			}
		}

		int tx = Math.max(1, p.getTamanhoX());
		int ty = Math.max(1, p.getTamanhoY());
		for (int x = destX; x < destX + tx; x++) {
			for (int y = destY; y < destY + ty; y++) {
				if (celulasReservadas.contains(x + "," + y)) {
					return false;
				}
			}
		}
		return true;
	}

	private void reservarFootprint(Personagem p, int destX, int destY, Set<String> celulasReservadas) {
		int tx = Math.max(1, p.getTamanhoX());
		int ty = Math.max(1, p.getTamanhoY());
		for (int x = destX; x < destX + tx; x++) {
			for (int y = destY; y < destY + ty; y++) {
				celulasReservadas.add(x + "," + y);
			}
		}
	}

	private Set<Personagem> coletarPersonagensNaBola(CoordenadaMapa centro, int raio, Personagem conjurador,
			List<Personagem> alvosDaArea, EstadoCombate estado, CombatManager manager) {
		Set<Personagem> resultado = new LinkedHashSet<>();
		if (alvosDaArea != null) {
			resultado.addAll(alvosDaArea);
		}
		if (estado != null && estado.getCombatentes() != null) {
			for (Personagem p : estado.getCombatentes()) {
				if (p == null || !p.isAtivoNoCombate()) {
					continue;
				}
				if (manager != null && manager.getDomainManager() != null
						&& !manager.getDomainManager().podemInteragir(conjurador, p)) {
					continue;
				}
				if (intersecaCirculoManhattan(p, centro.x(), centro.y(), raio)) {
					resultado.add(p);
				}
			}
		}
		return resultado;
	}

	private boolean intersecaCirculoManhattan(Personagem p, int centroX, int centroY, int raio) {
		int tx = Math.max(1, p.getTamanhoX());
		int ty = Math.max(1, p.getTamanhoY());
		for (int x = p.getPosX(); x < p.getPosX() + tx; x++) {
			for (int y = p.getPosY(); y < p.getPosY() + ty; y++) {
				if (Math.abs(x - centroX) + Math.abs(y - centroY) <= raio) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean podeSerTeleportado(Personagem p) {
		if (p == null || !p.isAtivoNoCombate()) {
			return false;
		}
		if (p instanceof ObjetoDestrutivel || p instanceof BarreiraDominio) {
			return false;
		}
		return p.getRaca() == null || !p.getRaca().isImuneMovimentoForcado(p);
	}

	private void aplicarBuffAliado(Personagem aliado, EstadoCombate estado, CombatManager manager) {
		Map<String, Double> mods = new HashMap<>();
		mods.put("DANO_CRITICO", BONUS_DANO_CRITICO);
		mods.put("ARMADURA_TOTAL", BONUS_ARMADURA);
		Efeito buff = new Efeito(EFEITO_BUFF_ALIADOS, TipoEfeito.BUFF, DURACAO_BUFF_TU, mods, 0, 0);
		if (manager != null) {
			manager.getEffectProcessor().aplicarEfeito(aliado, buff);
		} else {
			aliado.adicionarEfeito(buff, estado, null);
		}
		aliado.recalcularAtributosEstatisticas();
	}
}
