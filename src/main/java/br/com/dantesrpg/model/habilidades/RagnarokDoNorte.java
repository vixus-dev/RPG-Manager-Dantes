package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter;

import java.util.Collections;
import java.util.List;

/**
 * Habilidade temporária concedida pelo Fimbulwinter.
 *
 * Custo: 3 mana, 160 TU.
 * Cone de 15° com alcance 10.
 * Multiplicador de dano: 3x.
 * Aplica 5 stacks de Congelamento em quem acertar.
 * Crítico aplica Hemorragia (tratado via hook no Fantasma Nobre).
 */
public class RagnarokDoNorte extends Habilidade {

	private final boolean evoluida;

	public RagnarokDoNorte() {
		this(false);
	}

	public RagnarokDoNorte(boolean evoluida) {
		super("Ragnarok do Norte",
				evoluida
						? "Habilidade temporária do Fimbulwinter (Evoluída). Causa 5x de dano em cone (30º), alcance 11. Aplica 5 stacks de Congelando."
						: "Habilidade temporária do Fimbulwinter. Causa 3x de dano em cone (15º), alcance 10. Aplica 5 stacks de Congelamento. Críticos causam Hemorragia.",
				TipoHabilidade.ATIVA, 3, 160, 1, TipoAlvo.CONE, evoluida ? 11 : 10, evoluida ? 5.0 : 3.0, 1,
				Collections.emptyList());
		this.evoluida = evoluida;
	}

	public boolean isEvoluida() {
		return evoluida;
	}

	@Override
	public int getAnguloCone() {
		return evoluida ? 30 : 15;
	}

	@Override
	public int getAlcanceMaximo() {
		return evoluida ? 11 : 10;
	}

	@Override
	public boolean afetaAliados() {
		return false; // Não causa fogo amigo
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(">>> " + conjurador.getNome() + " conjura " + getNome() + "!");

		for (Personagem alvo : alvos) {
			if (alvo != null && alvo.isAtivoNoCombate()) {
				if (evoluida) {
					Fimbulwinter.aplicarCongelando(alvo, manager, 5);
				} else {
					Fimbulwinter.aplicarCongelamento(alvo, manager, 5);
				}
			}
		}
	}
}
