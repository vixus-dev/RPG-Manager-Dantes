package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.Collections;
import java.util.List;

public class SequenciaDeSocos extends Habilidade {
	private final boolean evoluida;

	public SequenciaDeSocos() {
		this(false);
	}

	public SequenciaDeSocos(boolean evoluida) {
		super("Sequência de Socos", // Nome
				evoluida ? "Ataca 8 vezes em cone de 90° com alcance 2; cada golpe causa 50% de dano."
						: "Ataca 8 vezes, cada golpe causa 50% de dano.",
				TipoHabilidade.ATIVA, 2, // Custo de Mana
				100, // Custo de TU
				3, // Nível Necessário
				evoluida ? TipoAlvo.CONE : TipoAlvo.INDIVIDUAL, 0.50,
				8, // Ticks de Dano (8 acertos)
				Collections.emptyList());
		this.evoluida = evoluida;
	}

	@Override public int getAlcanceMaximo() { return evoluida ? 2 : -1; }
	@Override public int getAnguloCone() { return evoluida ? 90 : super.getAnguloCone(); }
	@Override public boolean afetaAliados() { return !evoluida; }

	@Override
	public void executar(Personagem c, List<Personagem> a, EstadoCombate estado, CombatManager manager) {
		System.out.println(c.getNome() + " usa " + getNome() + "!");
	}
}
