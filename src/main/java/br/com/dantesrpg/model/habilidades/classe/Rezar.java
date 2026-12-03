package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class Rezar extends Habilidade {
	public Rezar() {
		super("Rezar", "Por 200 TU, recebe +20% de dano, +2 de movimento e +20 de armadura. Também recebe um escudo de 20% da vida máxima, reduz seu TU atual em 20 e seu Pecado em 2.",
				TipoHabilidade.ATIVA, 0, 100, 10, TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
	}

	@Override
	public int getCustoMana() {
		return 2;
	}

	@Override
	public List<String> getOpcoesSelection() {
		return List.of();
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado,
			CombatManager manager) {
		if (conjurador == null) return;

		conjurador.setPecado(conjurador.getPecado() - 2);
		conjurador.adicionarEfeito(new Efeito("Bênção: Força", TipoEfeito.BUFF, 200,
				Map.of("DANO_BONUS_PERCENTUAL", 0.20), 0, 0));
		conjurador.adicionarEfeito(new Efeito("Bênção: Agilidade", TipoEfeito.BUFF, 200,
				Map.of("MOVIMENTO", 2.0), 0, 0));
		conjurador.adicionarEfeito(new Efeito("Bênção: Resistência", TipoEfeito.BUFF, 200,
				Map.of("ARMADURA_TOTAL", 20.0), 0, 0));
		conjurador.adicionarEscudoNormal((int) (conjurador.getVidaMaxima() * 0.20));
		conjurador.setContadorTU(Math.max(0, conjurador.getContadorTU() - 20));
		System.out.println(">>> Rezar: todas as bênçãos aplicadas a " + conjurador.getNome() + " por 200 TU.");
	}

	/** Compatibilidade com o despacho legado do CombatManager. */
	public void executarComEscolha(Personagem conjurador, String escolha) {
		if (conjurador != null) executar(conjurador, List.of(conjurador), null, null);
	}
}
