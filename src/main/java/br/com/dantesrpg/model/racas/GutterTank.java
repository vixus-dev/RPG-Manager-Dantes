package br.com.dantesrpg.model.racas;

import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Personagem;

/** Variante tanque do construto GutterMan, sem o escudo inicial de spawn. */
public class GutterTank extends GutterMan {

	@Override
	public String getNome() {
		return "Maquina-Maior";
	}

	@Override
	public String getDescricaoPassiva() {
		return "Construto tanque variante do GutterMan que não possui escudo inicial no spawn.";
	}

	@Override
	public void onCombatStart(Personagem personagem, EstadoCombate estado) {
		// GutterTank não recebe Shield no spawn / início de combate
	}

	@Override
	public void onEffectUpdate(Personagem personagem, Efeito efeito, boolean isAplicado) {
		// GutterTank não possui shield Restock, então não aplica cooldown ao perder Shield.
	}
}

