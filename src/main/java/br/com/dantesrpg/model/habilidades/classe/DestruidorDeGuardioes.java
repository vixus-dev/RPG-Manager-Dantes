package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;

public class DestruidorDeGuardioes extends Habilidade {
	private final boolean evoluida;

	public DestruidorDeGuardioes() {
		this(false);
	}

	public DestruidorDeGuardioes(boolean evoluida) {
		super(evoluida ? "Destruidor de Campeões" : "Destruidor de Guardiões",
				evoluida ? "Passiva: Causa 50% de dano extra após o crítico em qualquer golpe contra campeões (efeito de campeão/guardião, pesados, chefes, radiantes ou poderosos)."
						: "Dano massivo contra alvos com efeito Guardião.",
				evoluida ? TipoHabilidade.PASSIVA : TipoHabilidade.ATIVA,
				evoluida ? 0 : 2, evoluida ? 0 : 175,
				3, // Nível 3
				evoluida ? TipoAlvo.SI_MESMO : TipoAlvo.INDIVIDUAL,
				evoluida ? 0.0 : 1.0, evoluida ? 0 : 1, Collections.emptyList());
		this.evoluida = evoluida;
	}

	public boolean isEvoluida() {
		return evoluida;
	}

	@Override
	public double getMultiplicadorModificado(Personagem ator, Personagem alvo, EstadoCombate estado) {
		if (evoluida) {
			return 0.0;
		}
		if (alvo != null && alvo.getEfeitosAtivos().containsKey("Shield")) {
			System.out.println(">>> Destruidor de Guardiões acerta um Guardião! Dano 300%!");
			return 3.0; // Retorna o multiplicador de 300%
		}

		// Se o alvo não for um Guardião, retorna o dano base (1.0)
		return super.getMultiplicadorModificado(ator, alvo, estado);
	}

	@Override
	public void executar(Personagem c, List<Personagem> a, EstadoCombate estado, CombatManager manager) {
		System.out.println(c.getNome() + " prepara um golpe contra " + (evoluida ? "campeões!" : "guardiões!"));
	}
}
