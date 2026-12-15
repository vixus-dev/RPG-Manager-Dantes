package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import br.com.dantesrpg.model.util.LadinoUtils;
import java.util.*;

public class InvestidaTriunfante extends Habilidade {
	private final boolean evoluida;

	public InvestidaTriunfante() {
		this(false);
	}

	public InvestidaTriunfante(boolean evoluida) {
		super(evoluida ? "Evisceração Triunfante" : "Investida Triunfante",
				evoluida ? "Causa 4 ticks de 75% de dano (6 ticks caso esteja em Stealth)."
						: "Causa 175% de dano (125% a mais se em Stealth).",
				TipoHabilidade.ATIVA, 2, 200, 5, TipoAlvo.INDIVIDUAL,
				evoluida ? 0.75 : 1.75, evoluida ? 4 : 1, Collections.emptyList());
		this.evoluida = evoluida;
	}

	public boolean isEvoluida() {
		return evoluida;
	}

	@Override
	public int getAlcanceMaximo() {
		return 2;
	}

	@Override
	public int getTicksModificados(Personagem ator, AcaoMestreInput input) {
		if (!evoluida) {
			return super.getTicksModificados(ator, input);
		}
		if (LadinoUtils.estaEmStealth(ator)) {
			System.out.println(">>> Evisceração Triunfante em Stealth! 6 ticks de 75% de dano!");
			return 6;
		}
		return 4;
	}

	@Override
	public double getMultiplicadorModificado(Personagem ator, Personagem alvo, EstadoCombate estado) {
		if (evoluida) {
			return 0.75;
		}
		if (LadinoUtils.estaEmStealth(ator)) {
			System.out.println(">>> Investida Triunfante em Stealth! Dano multiplicado!");
			return 3.0; // Retorna o multiplicador de 300%
		}

		// Se não estava em Stealth, retorna o dano base (1.75)
		return super.getMultiplicadorModificado(ator, alvo, estado);
	}

	@Override
	public void executar(Personagem c, List<Personagem> a, EstadoCombate estado, CombatManager manager) {
	}
}