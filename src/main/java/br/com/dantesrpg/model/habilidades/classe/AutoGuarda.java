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
import java.util.HashMap;
import java.util.Map;

public class AutoGuarda extends Habilidade {
	private final boolean evoluida;

	public AutoGuarda() {
		this(false);
	}

	public AutoGuarda(boolean evoluida) {
		super("Auto-Guarda", evoluida
				? "Redireciona golpes leves de aliados próximos para si e concede +50 de armadura, +15% de taxa crítica e +20% de dano por 500 TU."
				: "Redireciona golpes leves de aliados próximos para si.", TipoHabilidade.ATIVA, 2,
				50, 3, TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
		this.evoluida = evoluida;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (conjurador == null || !conjurador.isAtivoNoCombate() || manager == null) return;
		System.out.println(conjurador.getNome() + " ativa a " + getNome() + "!");

		Map<String, Double> mods = new HashMap<>();
		if (evoluida) {
			mods.put("ARMADURA_TOTAL", 50.0);
			mods.put("TAXA_CRITICA", 0.15);
			mods.put("DANO_BONUS_PERCENTUAL", 0.20);
		}
		Efeito guardiao = new Efeito("Guardião", TipoEfeito.BUFF, 500, mods, 0, 0);
		manager.getEffectProcessor().aplicarEfeito(conjurador, guardiao);
		// A reaplicação renova a duração sem somar bônus; também atualiza uma guarda antiga.
		Efeito aplicado = conjurador.getEfeitosAtivos().get("Guardião");
		if (aplicado != null) {
			aplicado.setModificadores(mods);
			conjurador.recalcularAtributosEstatisticas();
		}
	}
}
