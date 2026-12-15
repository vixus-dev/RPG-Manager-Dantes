package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Arremesso de Machado aprimorado pela Bifrost: 110 TU, 2x base e +25% por alvo atravessado. */
public class SverdBifrost extends Habilidade {

	private static final double BONUS_POR_ALVO_ATRAVESSADO = 0.25;

	public SverdBifrost() {
		super("Sverð Bifröst",
				"Arremessa o Machado Jötunbani em linha reta causando 2x de dano; cada alvo atravessado soma +25% de dano no próximo inimigo acertado.",
				TipoHabilidade.ATIVA, 1, 110, 1, TipoAlvo.LINHA, 1, 2.0, 1, Collections.emptyList());
	}

	@Override
	public int getAlcanceMaximo() {
		return 4;
	}

	@Override
	public boolean afetaAliados() {
		return false;
	}

	@Override
	public double getMultiplicadorModificado(Personagem ator, Personagem alvo, EstadoCombate estado) {
		double base = getMultiplicadorDeDano();
		if (ator == null || alvo == null || estado == null || estado.getCombatManager() == null) {
			return base;
		}
		AcaoMestreInput input = estado.getCombatManager().getLastInput();
		if (input == null || input.getHabilidade() == null
				|| !getNome().equalsIgnoreCase(input.getHabilidade().getNome())) {
			return base;
		}

		int atravessados = contarAlvosAtravessadosAntes(ator, alvo, input.getAlvos());
		return base * (1.0 + (atravessados * BONUS_POR_ALVO_ATRAVESSADO));
	}

	private int contarAlvosAtravessadosAntes(Personagem ator, Personagem alvo, List<Personagem> alvos) {
		if (alvos == null || alvos.isEmpty()) {
			return 0;
		}

		double distAlvo = calcularDistanciaQuadrada(ator, alvo);
		int indiceAlvo = alvos.indexOf(alvo);
		Set<Personagem> unicos = new LinkedHashSet<>();

		for (int i = 0; i < alvos.size(); i++) {
			Personagem candidato = alvos.get(i);
			if (candidato == null || candidato == ator || candidato == alvo || !candidato.isAtivoNoCombate()) {
				continue;
			}
			if (Objects.equals(ator.getFaccao(), candidato.getFaccao())) {
				continue;
			}
			double distCandidato = calcularDistanciaQuadrada(ator, candidato);
			if (distCandidato < distAlvo - 1e-6
					|| (Math.abs(distCandidato - distAlvo) <= 1e-6 && indiceAlvo >= 0 && i < indiceAlvo)) {
				unicos.add(candidato);
			}
		}
		return unicos.size();
	}

	private double calcularDistanciaQuadrada(Personagem origem, Personagem destino) {
		double ox = origem.getPosX() + Math.max(1, origem.getTamanhoX()) / 2.0;
		double oy = origem.getPosY() + Math.max(1, origem.getTamanhoY()) / 2.0;
		double dx = destino.getPosX() + Math.max(1, destino.getTamanhoX()) / 2.0;
		double dy = destino.getPosY() + Math.max(1, destino.getTamanhoY()) / 2.0;
		return ((dx - ox) * (dx - ox)) + ((dy - oy) * (dy - oy));
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(">>> " + conjurador.getNome() + " arremessa " + getNome() + "!");
	}
}
