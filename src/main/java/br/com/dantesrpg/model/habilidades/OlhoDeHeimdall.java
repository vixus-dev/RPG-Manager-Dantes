package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.armas.unicas.MachadoJotunbani;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.combat.effects.EffectFactory;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Habilidade de despertar da Bifrost no Machado Jötunbani (nível 10). */
public class OlhoDeHeimdall extends Habilidade {

	public static final int DURACAO_BIFROST_TU = 400;

	public OlhoDeHeimdall() {
		super("Olho de Heimdall",
				"Desperta a Bifrost por 400 TU: +20% dano da arma, +1 alcance, aplica Ljósstígur (100%), "
						+ "concede Facho de Gjallar e Travessia dos Nove Reinos e aprimora Arremesso de Machado para Sverð Bifröst.",
				TipoHabilidade.ATIVA, 2, 30, 10, TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
	}

	@Override
	public String getMotivoBloqueio(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado) {
		if (conjurador == null) {
			return "Conjurador inválido.";
		}
		if (conjurador.getNivel() < getNivelNecessario()) {
			return "Requer nível " + getNivelNecessario() + " para ativar a Bifrost.";
		}
		if (!conjurador.possuiArmaEquipada("Machado Jötunbani")) {
			return "Requer Machado Jötunbani equipado.";
		}
		if (conjurador.getEfeitosAtivos().containsKey(MachadoJotunbani.EFEITO_BIFROST_ATIVA)) {
			return "Bifrost já está ativa.";
		}
		return null;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (conjurador == null) {
			return;
		}
		for (Arma arma : conjurador.getArmasEquipadas()) {
			if (arma instanceof MachadoJotunbani machado) {
				machado.vincularPortador(conjurador);
			}
		}

		Efeito bifrost = EffectFactory.criarEfeito(MachadoJotunbani.EFEITO_BIFROST_ATIVA, DURACAO_BIFROST_TU, 0);
		if (bifrost == null || bifrost.getTipo() != TipoEfeito.BUFF) {
			bifrost = new Efeito(MachadoJotunbani.EFEITO_BIFROST_ATIVA, TipoEfeito.BUFF, DURACAO_BIFROST_TU,
					Map.of(), 0, 0);
		}
		if (manager != null) {
			manager.getEffectProcessor().aplicarEfeito(conjurador, bifrost);
		} else {
			conjurador.adicionarEfeito(bifrost, estado, null);
		}

		conjurador.recalcularAtributosEstatisticas();
		System.out.println(">>> " + conjurador.getNome() + " ativou OLHO DE HEIMDALL: Bifrost ativa por "
				+ DURACAO_BIFROST_TU + " TU!");

		if (manager != null && manager.getMainController() != null) {
			manager.getMainController().atualizarInterfaceTotal();
		}
	}
}
