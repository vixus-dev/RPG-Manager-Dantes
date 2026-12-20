package br.com.dantesrpg.model.habilidades.classe;

import java.util.Collections;
import java.util.List;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.combat.effects.EffectFactory;

public class GarrasMorte extends Habilidade {

	public GarrasMorte() {
		super("Garras da Morte", "Causa 100% de dano em um cone de 90° com alcance 3 e tem 50% de chance de aplicar Sangramento por 200 TU.", TipoHabilidade.ATIVA, 1, // Custo
																														// de
																														// Mana
				100, // Custo de TU
				1, // Nível Necessário
				TipoAlvo.CONE, 1.0, // Multiplicador de 100%
				1, Collections.emptyList());
	}

	@Override
	public int getAlcanceMaximo() {
		return 3;
	}

	@Override
	public int getAnguloCone() {
		return 90;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		Arma arma = conjurador.getArmaEquipada();
		double danoBase = arma.getDanoBase();
		for (Personagem alvo : alvos) {
			if (!alvo.isAtivoNoCombate())
				continue;
			for (int i = 0; i < this.getTicksDeDano(); i++) {

				if (Math.random() < 0.50) {
					Efeito queimadura = EffectFactory.criarEfeito("Sangramento", 200, (int) (danoBase / 2));

					// Se quiser acumular stacks (chama mais quente):
					if (alvo.getEfeitosAtivos().containsKey("Sangramento")) {
						Efeito existente = alvo.getEfeitosAtivos().get("Sangramento");
						existente.setStacks(existente.getStacks() + 1);
						existente.setDuracaoTURestante(200); // Renova duração
						System.out.println(">>> " + alvo.getNome() + " está queimando mais forte! ("
								+ existente.getStacks() + "x)");
					} else {
						alvo.adicionarEfeito(queimadura);
						System.out.println(">>> " + alvo.getNome() + " começou a sangrar!");
					}
					alvo.recalcularAtributosEstatisticas();
				}
			}
		}

	}

}
