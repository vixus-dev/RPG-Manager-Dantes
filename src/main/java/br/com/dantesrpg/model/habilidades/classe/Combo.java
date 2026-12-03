package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.Collections;
import java.util.List;

public class Combo extends Habilidade {
	public Combo(boolean permanente) {
		super("Combo!", permanente
				? "Cada golpe original é seguido por uma cópia que causa 30% de dano, permanentemente."
				: "Durante 300 TU, todos os ataques e habilidades causam um tick extra de dano.",
				permanente ? TipoHabilidade.PASSIVA : TipoHabilidade.ATIVA,
				permanente ? 0 : 2, permanente ? 0 : 80, permanente ? 10 : 1,
				TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
	}

	public Combo() {
		this(false);
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(conjurador.getNome() + " ativa o " + getNome() + "!");

		// Cria o efeito
		Efeito efeitoCombo = new Efeito("Combo!", TipoEfeito.BUFF, 300, // Duração
				null, // Sem modificadores
				0, 0);

		// Aplica o efeito no próprio conjurador
		conjurador.adicionarEfeito(efeitoCombo);
		System.out.println(">>> Efeito [Combo!] aplicado em " + conjurador.getNome() + ".");

		conjurador.recalcularAtributosEstatisticas();
	}
}
