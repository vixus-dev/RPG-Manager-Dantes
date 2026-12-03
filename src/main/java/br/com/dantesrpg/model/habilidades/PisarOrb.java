package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;

import java.util.*;

public class PisarOrb extends Habilidade {

	public PisarOrb() {
		super("Pisotear", "Causa 100% de dano em uma área de tamanho 7, com alcance 4.", TipoHabilidade.ATIVA, 5, 125, 1, TipoAlvo.AREA, 7, 1, 1,
				Collections.emptyList());
	}

	@Override
	public int getAlcanceMaximo() {
		return 4;
	}

	// --- LÓGICA DE EXECUÇÃO ---
	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(conjurador.getNome() + " usa " + getNome() + "!");
	}
}