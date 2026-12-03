package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.Collections;
import java.util.List;

public class Overpunch extends Habilidade {
	public Overpunch() {
		super("Overpunch", "Por 400 TU, cada tick original que acerta concede um acúmulo. Somente o primeiro tick que causa dano em cada ataque ou habilidade gera uma cópia de 30% por acúmulo, mesmo com múltiplos alvos. As cópias não acumulam Overpunch.",
				TipoHabilidade.ATIVA, 2, 80, 10, TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		manager.getEffectProcessor().aplicarEfeito(conjurador,
				new Efeito("Overpunch", TipoEfeito.BUFF, 400, null, 0, 0));
	}
}
