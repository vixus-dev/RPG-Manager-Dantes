package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;

public class Purificar extends Habilidade {
	public Purificar() {
		super("Purificar", "Remove os efeitos negativos e maldições de toda a equipe, incluindo o Paladino.",
				TipoHabilidade.ATIVA, 0, 80, 10, TipoAlvo.EQUIPE, 0, 0, Collections.emptyList());
	}

	@Override
	public int getCustoMana() {
		return -1;
	}

	@Override
	public int getAlcanceMaximo() {
		return 4;
	}

	@Override
	public boolean afetaInimigos() {
		return false;
	}

	@Override
	public boolean afetaAliados() {
		return true;
	}

	@Override
	public boolean afetaSiMesmo() {
		return true;
	}

	@Override
	public void executar(Personagem c, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (c == null) return;
		List<Personagem> equipe = estado == null ? List.of(c) : estado.getCombatentes().stream()
				.filter(p -> p != null && p.isAtivoNoCombate()
						&& java.util.Objects.equals(p.getFaccao(), c.getFaccao()))
				.toList();
		for (Personagem alvo : equipe) {
			List<String> debuffs = new ArrayList<>();
			for (Efeito e : alvo.getEfeitosAtivos().values()) {
				if (e.getTipo() == TipoEfeito.DEBUFF || e.getTipo() == TipoEfeito.DOT) debuffs.add(e.getNome());
			}
			for (String nome : debuffs) alvo.removerEfeito(nome);
			br.com.dantesrpg.model.util.MaldicaoUtils.purificarMaldicoes(alvo);
			alvo.recalcularAtributosEstatisticas();
			System.out.println(">>> " + alvo.getNome() + " foi purificado.");
		}
	}
}
