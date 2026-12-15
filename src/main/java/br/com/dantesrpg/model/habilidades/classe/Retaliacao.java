package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.util.LadinoUtils;

import java.util.Collections;
import java.util.List;

/** Segunda etapa de Dor Compartilhada (Ladino V2): descarrega o dano acumulado em um golpe com esfera 2x2. */
public class Retaliacao extends Habilidade {

	public Retaliacao() {
		super("Retaliação",
				"Requer [Retaliação]. Golpe individual com todo o dano causado e sofrido durante Dor Compartilhada (+30% em Stealth). Causa 25% do dano em esfera de raio 2 ao redor do alvo, sem ferir aliados ou a si mesmo (empurra aliados), e remove [Retaliação] ao contato.",
				TipoHabilidade.ATIVA, 3, 150, 10, TipoAlvo.INDIVIDUAL, 0, 1, Collections.emptyList());
	}

	@Override
	public String getMotivoBloqueio(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado) {
		if (conjurador == null || !conjurador.getEfeitosAtivos().containsKey(LadinoUtils.EFEITO_RETALIACAO)) {
			return "Bloqueada enquanto não possuir o efeito [Retaliação].";
		}
		return null;
	}

	@Override
	public boolean afetaAliados() {
		return false;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (conjurador != null) {
			System.out.println(">>> " + conjurador.getNome() + " prepara [Retaliação]!");
		}
	}
}
