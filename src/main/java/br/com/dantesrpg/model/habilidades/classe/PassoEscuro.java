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

public class PassoEscuro extends Habilidade {
	private final boolean evoluida;

	public PassoEscuro() {
		this(false);
	}

	public PassoEscuro(boolean evoluida) {
		super(evoluida ? "Passo ao Outro Lado" : "Passo Escuro",
				evoluida ? "Aplica Stealth V2: fica invisível no tabuleiro até o seu turno e só sai após ser atingido por um golpe. Ignora o dano do golpe, exceto ataques pesados ou críticos de habilidade (recebe 10% do dano, mitigado por armadura)."
						: "Entra no modo stealth, se escondendo de ataques basicos.",
				TipoHabilidade.ATIVA, 2, 50,
				1, // Nível 1
				TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
		this.evoluida = evoluida;
	}

	public boolean isEvoluida() {
		return evoluida;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(conjurador.getNome() + " usa " + getNome() + " e desaparece nas sombras...");

		if (evoluida) {
			conjurador.removerEfeito(LadinoUtils.EFEITO_STEALTH);
			Efeito stealthV2 = new Efeito(LadinoUtils.EFEITO_STEALTH_V2, TipoEfeito.BUFF, 9999, null, 0, 0);
			conjurador.adicionarEfeito(stealthV2);
			System.out.println(">>> Efeito [Stealth V2] aplicado.");
		} else {
			Efeito stealth = new Efeito(LadinoUtils.EFEITO_STEALTH, TipoEfeito.BUFF, 9999, null, 0, 0);
			conjurador.adicionarEfeito(stealth);
			System.out.println(">>> Efeito [Stealth] aplicado.");
		}

		// Recalcula stats (para a UI ver o novo efeito)
		conjurador.recalcularAtributosEstatisticas();
	}
}