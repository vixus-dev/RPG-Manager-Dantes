package br.com.dantesrpg.model.racas;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.Raça;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.TipoAcao;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.map.EstadoMapa;

public class Orc extends Raça {

	public static final String EFEITO_FURIA_DO_ORC = "Furia do Orc";
	public static final double DANO_CRITICO_POR_STACK = 0.025;

	private static final double HP_BASE_POR_DANO_ARMA = 5.0;
	private static final double TAXA_CRITICA_POR_10_HP_BASE = 0.01;
	private static final int STACKS_POR_ONDA = 5;
	private static final double PERCENTUAL_DANO_ADJACENTE_POR_BLOCO = 0.20;

	@Override
	public String getNome() {
		return "Orc";
	}

	@Override
	public String getNomeV2() {
		return "Orc V2";
	}

	@Override
	public String getDescricaoPassiva() {
		if (isV2) {
			return "Orc V2: Mantém a passiva V1 (Inspiração e Inteligência fixos em 1, pontos investidos redirecionados para Força e Endurance). Cada 2 pontos em Endurance concedem +1 de Mana. Recebe +5 de HP base para cada 1 de dano da arma equipada e +1% de Taxa Crítica para cada 10 pontos de HP base. Acertos críticos concedem +1 acúmulo de Furia do Orc (+2,5% Dano Crítico por acúmulo até o fim do combate); a cada 5 acúmulos causa 20% do dano total em todas as tiles adjacentes (+20% a cada 5 acúmulos), ignorando aliados.";
		}
		return "Ganha mais vida e ataque físico, porém perde intelecto, o ápice da força física. Inspiração e Inteligência fixos em 1. Pontos investidos são redirecionados para Força e Endurance.";
	}

	@Override
	public Map<Atributo, Integer> getAttributeModifiers(Personagem personagem) {
		Map<Atributo, Integer> mods = new HashMap<>();
		int baseInt = personagem.getAtributosBase().getOrDefault(Atributo.INTELIGENCIA, 1);
		int baseIns = personagem.getAtributosBase().getOrDefault(Atributo.INSPIRACAO, 1);

		if (baseInt > 1) {
			mods.put(Atributo.INTELIGENCIA, -(baseInt - 1));
			mods.put(Atributo.ENDURANCE, (baseInt - 1));
		}
		if (baseIns > 1) {
			mods.put(Atributo.INSPIRACAO, -(baseIns - 1));
			mods.put(Atributo.FORCA, (baseIns - 1));
		}
		return mods;
	}

	@Override
	public boolean usaEnduranceParaMana() {
		return isV2;
	}

	@Override
	public double getBonusHpBase(Personagem personagem) {
		if (!isV2 || personagem == null) {
			return 0.0;
		}
		int danoTotalArmas = 0;
		for (Arma arma : personagem.getArmasEquipadas()) {
			if (arma != null) {
				danoTotalArmas += Math.max(0, arma.getDanoBase());
			}
		}
		return danoTotalArmas * HP_BASE_POR_DANO_ARMA;
	}

	@Override
	public double getBonusTaxaCritica(Personagem personagem) {
		if (!isV2 || personagem == null) {
			return 0.0;
		}
		int blocosDe10 = Math.max(0, (int) (personagem.getHpBaseEfetivo() / 10.0));
		return blocosDe10 * TAXA_CRITICA_POR_10_HP_BASE;
	}

	@Override
	public void onCombatStart(Personagem personagem, EstadoCombate estado) {
		limparFuriaDoOrc(personagem);
	}

	@Override
	public void onCombatEnd(Personagem personagem, EstadoCombate estado) {
		limparFuriaDoOrc(personagem);
	}

	@Override
	public void onEffectUpdate(Personagem personagem, Efeito efeito, boolean isAplicado) {
		if (efeito != null && EFEITO_FURIA_DO_ORC.equals(efeito.getNome())) {
			this.currentStacks = isAplicado ? Math.max(0, efeito.getStacks()) : 0;
		}
	}

	@Override
	public void onCriticalHit(Personagem personagem, Personagem alvo, EstadoCombate estado,
			double danoCausado, CombatManager manager) {
		if (!isV2 || personagem == null || danoCausado <= 0) {
			return;
		}

		Map<String, Double> mods = new HashMap<>();
		mods.put("DANO_CRITICO", DANO_CRITICO_POR_STACK);
		Efeito furia = new Efeito(EFEITO_FURIA_DO_ORC, TipoEfeito.BUFF, 99999, mods, 0, 0);
		furia.setStacks(1);
		personagem.adicionarEfeito(furia, estado, manager);

		Efeito furiaAtual = personagem.getEfeitosAtivos().get(EFEITO_FURIA_DO_ORC);
		int stacks = furiaAtual != null ? furiaAtual.getStacks() : this.currentStacks;
		if (stacks > 0 && stacks % STACKS_POR_ONDA == 0) {
			aplicarOndaFuriaAdjacente(personagem, estado, danoCausado, stacks, manager);
		}
	}

	private void aplicarOndaFuriaAdjacente(Personagem personagem, EstadoCombate estado, double danoCausado,
			int stacks, CombatManager manager) {
		CombatManager mgr = manager != null ? manager : (estado != null ? estado.getCombatManager() : null);
		if (mgr == null || estado == null || personagem.getPosX() < 0 || personagem.getPosY() < 0) {
			return;
		}

		int blocos = stacks / STACKS_POR_ONDA;
		double percentual = blocos * PERCENTUAL_DANO_ADJACENTE_POR_BLOCO;
		double danoAdjacente = danoCausado * percentual;
		if (danoAdjacente <= 0) {
			return;
		}

		EstadoMapa mapa = mgr.getMainController() != null ? mgr.getMainController().getEstadoMapa() : null;
		String faccao = personagem.getFaccao();
		System.out.println(">>> FURIA DO ORC (" + stacks + " stacks): " + personagem.getNome()
				+ " causa " + String.format("%.1f", percentual * 100) + "% ("
				+ String.format("%.1f", danoAdjacente) + ") nas tiles adjacentes!");

		for (Personagem vizinho : List.copyOf(estado.getCombatentes())) {
			if (vizinho == null || vizinho == personagem || !vizinho.isAtivoNoCombate()) {
				continue;
			}
			if (vizinho.getPosX() < 0 || vizinho.getPosY() < 0) {
				continue;
			}
			if (Objects.equals(faccao, vizinho.getFaccao())) {
				continue;
			}
			if (mgr.getDomainManager() != null && !mgr.getDomainManager().podemInteragir(personagem, vizinho)) {
				continue;
			}
			if (estaEmTileAdjacente(personagem, vizinho, mapa)) {
				mgr.getDamageApplicator().aplicarDanoSecundarioResolvido(
						personagem, vizinho, danoAdjacente, TipoAcao.ECO, estado);
			}
		}
	}

	private boolean estaEmTileAdjacente(Personagem centro, Personagem vizinho, EstadoMapa mapa) {
		int cxMin = centro.getPosX() - 1;
		int cxMax = centro.getPosX() + Math.max(1, centro.getTamanhoX());
		int cyMin = centro.getPosY() - 1;
		int cyMax = centro.getPosY() + Math.max(1, centro.getTamanhoY());

		int vxMin = vizinho.getPosX();
		int vxMax = vxMin + Math.max(1, vizinho.getTamanhoX()) - 1;
		int vyMin = vizinho.getPosY();
		int vyMax = vyMin + Math.max(1, vizinho.getTamanhoY()) - 1;

		for (int x = Math.max(cxMin, vxMin); x <= Math.min(cxMax, vxMax); x++) {
			for (int y = Math.max(cyMin, vyMin); y <= Math.min(cyMax, vyMax); y++) {
				if (x >= 0 && y >= 0 && (mapa == null || mapa.getLargura() == 0 || !mapa.isParede(x, y))) {
					return true;
				}
			}
		}
		return false;
	}

	public void limparFuriaDoOrc(Personagem personagem) {
		this.currentStacks = 0;
		if (personagem != null && personagem.getEfeitosAtivos().containsKey(EFEITO_FURIA_DO_ORC)) {
			personagem.removerEfeito(EFEITO_FURIA_DO_ORC);
		}
	}

	@Override
	public List<Habilidade> getRacialAbilities(Personagem personagem) {
		return new ArrayList<>();
	}

}
