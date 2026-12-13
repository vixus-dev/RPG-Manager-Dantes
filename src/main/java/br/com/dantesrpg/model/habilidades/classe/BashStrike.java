package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;

public class BashStrike extends Habilidade {
	public BashStrike() {
		this(false);
	}

	public BashStrike(boolean evoluida) {
		super("Bash Strike", evoluida
				? "Golpe brutal que causa 200% de dano e devolve 10% ao usuário como um tick de dano do alvo."
				: "Golpe brutal que causa 175% de dano e devolve 7.5% ao usuário.", TipoHabilidade.ATIVA, 1,
				90, 1, TipoAlvo.INDIVIDUAL, evoluida ? 2.0 : 1.75, 1, Collections.emptyList());
	}

	@Override
	public int getAlcanceMaximo() {
		return 3;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(">>> " + conjurador.getNome() + " desfere um Bash Strike!");
	}

	/**
	 * Compatibilidade com o retorno anterior ao nível 10, sem origem ofensiva.
	 */
	public static void aplicarRetornoDeDano(Personagem ator, double danoCausado, EstadoCombate estado,
			CombatManager manager) {
		aplicarRetornoDeDano(ator, null, danoCausado, estado, manager);
	}

	/** O alvo atingido é a origem do tick de retorno do Campeão no nível 10. */
	public static void aplicarRetornoDeDano(Personagem ator, Personagem alvo, double danoCausado,
			EstadoCombate estado, CombatManager manager) {
		if (ator == null || !ator.isAtivoNoCombate() || estado == null || manager == null || danoCausado <= 0) return;
		boolean evoluida = ator.getClasse() instanceof br.com.dantesrpg.model.classes.Campeao campeao
				&& campeao.isV2Desbloqueada(ator);
		double danoRetorno = danoCausado * (evoluida ? 0.10 : 0.075);
		if (danoRetorno >= 1.0) {
			System.out.println(">>> Bash Strike: " + ator.getNome() + " sofre " + String.format("%.0f", danoRetorno)
					+ " de dano de retorno!");
			if (evoluida) {
				manager.getDamageApplicator().aplicarDanoDeRetorno(alvo, ator, danoRetorno, estado);
			} else {
				manager.aplicarDanoAoAlvoResolvido(null, ator, danoRetorno, true, TipoAcao.OUTRO, estado);
			}
		}
	}
}
