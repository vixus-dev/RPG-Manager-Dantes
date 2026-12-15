package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.util.LadinoUtils;

import java.util.Collections;
import java.util.List;

/** Primeira etapa de Dor Compartilhada (Ladino V2): acumula dano causado e devolve 10% ao usuário por 300 TU. */
public class DorCompartilhada extends Habilidade {

	public DorCompartilhada() {
		super("Dor Compartilhada",
				"Durante 300 TU, todos os ticks de golpes causam 10% do dano de volta ao usuário. Ao terminar, concede [Retaliação] por 9999 TU e fica bloqueada até o efeito sair.",
				TipoHabilidade.ATIVA, 2, 50, 10, TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
	}

	@Override
	public String getMotivoBloqueio(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado) {
		if (conjurador == null) {
			return "Conjurador inválido.";
		}
		if (conjurador.getEfeitosAtivos().containsKey(LadinoUtils.EFEITO_RETALIACAO)) {
			return "Bloqueada enquanto o efeito [Retaliação] estiver ativo.";
		}
		if (conjurador.getEfeitosAtivos().containsKey(LadinoUtils.EFEITO_DOR_COMPARTILHADA)) {
			return "Dor Compartilhada já está ativa.";
		}
		return null;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (conjurador == null) {
			return;
		}
		LadinoUtils.limparAcumuladoDorCompartilhada(conjurador);
		Efeito efeito = new Efeito(LadinoUtils.EFEITO_DOR_COMPARTILHADA, TipoEfeito.BUFF,
				LadinoUtils.DURACAO_DOR_COMPARTILHADA_TU, null, 0, 0);
		if (manager != null && manager.getEffectProcessor() != null) {
			manager.getEffectProcessor().aplicarEfeito(conjurador, efeito);
		} else {
			conjurador.adicionarEfeito(efeito);
		}
		System.out.println(">>> " + conjurador.getNome() + " ativou [Dor Compartilhada] por 300 TU.");
	}
}
