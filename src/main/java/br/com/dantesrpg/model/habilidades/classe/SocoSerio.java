package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.Collections;
import java.util.List;

public class SocoSerio extends Habilidade {
	private final boolean evoluida;

	public SocoSerio() {
		this(false);
	}

	public SocoSerio(boolean evoluida) {
		super("Soco Sério", // Nome
				evoluida ? "Causa 500% de dano no cone central de 90° e 300% no cone externo de 135°."
						: "Causa 500% de dano em uma linha central e 300% em um cone.",
				TipoHabilidade.ATIVA, evoluida ? 4 : 6, 200, 8,
				TipoAlvo.CONE, 5, // Tamanho
				3.0, // Multiplicador BASE
				1, Collections.emptyList());
		this.evoluida = evoluida;
	}

	public boolean isEvoluida() { return evoluida; }

	/** Usa a direção escolhida no mapa e considera todas as células de alvos grandes. */
	public boolean isEpicentro(Personagem ator, Personagem alvo, int cursorX, int cursorY) {
		if (!evoluida) {
			boolean horizontal = Math.abs(cursorX - ator.getPosX()) > Math.abs(cursorY - ator.getPosY());
			return horizontal ? alvo.getPosY() == ator.getPosY() : alvo.getPosX() == ator.getPosX();
		}
		double px = ator.getPosX() + (ator.getTamanhoX() - 1) / 2.0;
		double py = ator.getPosY() + (ator.getTamanhoY() - 1) / 2.0;
		double direcao = Math.atan2(cursorY - py, cursorX - px);
		for (int y = alvo.getPosY(); y < alvo.getPosY() + alvo.getTamanhoY(); y++) {
			for (int x = alvo.getPosX(); x < alvo.getPosX() + alvo.getTamanhoX(); x++) {
				if (x >= ator.getPosX() && x < ator.getPosX() + ator.getTamanhoX()
						&& y >= ator.getPosY() && y < ator.getPosY() + ator.getTamanhoY()) continue;
				int dx = Math.max(0, Math.max(ator.getPosX() - x, x - (ator.getPosX() + ator.getTamanhoX() - 1)));
				int dy = Math.max(0, Math.max(ator.getPosY() - y, y - (ator.getPosY() + ator.getTamanhoY() - 1)));
				double delta = Math.atan2(y - py, x - px) - direcao;
				delta = Math.atan2(Math.sin(delta), Math.cos(delta));
				if (Math.max(dx, dy) <= getAlcanceEfetivo(ator) && Math.abs(delta) <= Math.PI / 4 + 1e-9) return true;
			}
		}
		return false;
	}

	// --- FLAGS DE AOE ---

	@Override
	public int getAlcanceMaximo() {
		return 5; // Define o alcance do Cone/Linha
	}

	@Override
	public int getAnguloCone() {
		return evoluida ? 135 : 90;
	}

	@Override
	public boolean ignoraParedes() {
		return true; // A Onda de Choque atravessa paredes
	}

	@Override
	public boolean afetaAliados() {
		return false; // Não causa fogo amigo
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		System.out.println(conjurador.getNome() + " usa " + getNome() + "!");
	}
}
