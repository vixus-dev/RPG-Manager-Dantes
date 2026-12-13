package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Rezar extends Habilidade {
	private final boolean evoluida;

	public Rezar() {
		this(false);
	}

	public Rezar(boolean evoluida) {
		super("Rezar", evoluida
				? "Por 200 TU, recebe +20% de dano, +2 de movimento e +20 de armadura. Também recebe um escudo de 20% da vida máxima, reduz seu TU atual em 20 e seu Pecado em 2."
				: "Escolha uma bênção para si mesmo.",
				TipoHabilidade.ATIVA, 0, 100, 1, TipoAlvo.SI_MESMO, 0, 0, Collections.emptyList());
		this.evoluida = evoluida;
	}

	public boolean isEvoluida() {
		return evoluida;
	}

	@Override
	public int getCustoMana() {
		return 2;
	}

	@Override
	public List<String> getOpcoesSelection() {
		return evoluida ? List.of() : Arrays.asList("Força", "Agilidade", "Proteção", "Resistência");
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado,
			CombatManager manager) {
		if (conjurador == null || !evoluida) return;

		conjurador.setPecado(conjurador.getPecado() - 2);
		conjurador.adicionarEfeito(new Efeito("Bênção: Força", TipoEfeito.BUFF, 200,
				Map.of("DANO_BONUS_PERCENTUAL", 0.20), 0, 0));
		conjurador.adicionarEfeito(new Efeito("Bênção: Agilidade", TipoEfeito.BUFF, 200,
				Map.of("MOVIMENTO", 2.0), 0, 0));
		conjurador.adicionarEfeito(new Efeito("Bênção: Resistência", TipoEfeito.BUFF, 200,
				Map.of("ARMADURA_TOTAL", 20.0), 0, 0));
		conjurador.adicionarEscudoNormal((int) (conjurador.getVidaMaxima() * 0.20));
		conjurador.setContadorTU(Math.max(0, conjurador.getContadorTU() - 20));
		conjurador.recalcularAtributosEstatisticas();
		System.out.println(">>> Rezar: todas as bênçãos aplicadas a " + conjurador.getNome() + " por 200 TU.");
	}

	/** Executa escolha na versão base ou redireciona para o modo V2 unificado. */
	public void executarComEscolha(Personagem conjurador, String escolha) {
		if (conjurador == null) return;
		if (evoluida) {
			executar(conjurador, List.of(conjurador), null, null);
			return;
		}
		Map<String, Double> mods = new HashMap<>();
		String nomeBuff = "Bênção: " + escolha;

		switch (escolha) {
		case "Força":
			mods.put("DANO_BONUS_PERCENTUAL", 0.20);
			break;
		case "Agilidade":
			conjurador.setContadorTU(Math.max(0, conjurador.getContadorTU() - 20));
			break;
		case "Proteção":
			conjurador.adicionarEscudoNormal((int) (conjurador.getVidaMaxima() * 0.20));
			break;
		case "Resistência":
			mods.put("ARMADURA_TOTAL", 20.0);
			break;
		}

		Efeito buff = new Efeito(nomeBuff, TipoEfeito.BUFF, 250, mods, 0, 0);
		conjurador.adicionarEfeito(buff);
		System.out.println(">>> Rezar (Escolha: " + escolha + "): " + nomeBuff);
		conjurador.recalcularAtributosEstatisticas();
	}
}
