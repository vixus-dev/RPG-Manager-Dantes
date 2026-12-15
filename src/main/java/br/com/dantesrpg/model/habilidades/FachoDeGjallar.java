package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;

import java.util.Collections;
import java.util.List;

/** Feixe bifrost em linha reta de largura 1, alcance 8 e 10 ticks de 0.25x dano. */
public class FachoDeGjallar extends Habilidade {

	public FachoDeGjallar() {
		super("Facho de Gjallar",
				"Dispara um feixe em linha reta (largura 1, alcance 8) com 10 ticks de 25% de dano.",
				TipoHabilidade.ATIVA, 2, 80, 1, TipoAlvo.LINHA, 1, 0.25, 10, Collections.emptyList());
	}

	@Override
	public int getAlcanceMaximo() {
		return 8;
	}

	@Override
	public boolean afetaAliados() {
		return false;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(">>> " + conjurador.getNome() + " dispara " + getNome() + "!");
	}
}
