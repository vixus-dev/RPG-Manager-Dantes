package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;

import java.util.*;

public class RodarSol extends Habilidade {

	public RodarSol() {
		super("Rodar Sol", "Causa 200% de dano em uma área de tamanho 7, com alcance 8.", TipoHabilidade.ATIVA, 2, 80, 1, TipoAlvo.AREA, 7, 2, 1,
				Collections.emptyList());
	}

	@Override
	public int getAlcanceMaximo() {
		return 8;
	}

	// --- LÓGICA DE EXECUÇÃO ---
	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(conjurador.getNome() + " usa " + getNome() + "!");
	}
}
