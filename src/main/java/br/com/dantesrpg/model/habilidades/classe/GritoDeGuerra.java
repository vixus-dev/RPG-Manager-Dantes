package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GritoDeGuerra extends Habilidade {

	public GritoDeGuerra() {
		this(false);
	}

	public GritoDeGuerra(boolean evoluida) {
		super("Grito de Guerra", evoluida ? "Por 300 TU, fortalece a equipe inteira com 30% de redução de dano e +20% de dano."
				: "Fortalece a equipe inteira, reduzindo o dano sofrido em 20% por 220 TU.",
				TipoHabilidade.ATIVA, 3, 100, 5, TipoAlvo.EQUIPE, 99, 0, 0, Collections.emptyList());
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
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (alvos == null) return;
		boolean evoluida = conjurador.getNivel() >= 10;
		Map<String, Double> mods = new HashMap<>();
		mods.put("REDUCAO_DANO_MODIFICADOR", evoluida ? 0.30 : 0.20);
		if (evoluida) mods.put("DANO_BONUS_PERCENTUAL", 0.20);

		for (Personagem alvo : alvos) {
			if (alvo == null || !alvo.isAtivoNoCombate()
					|| !java.util.Objects.equals(conjurador.getFaccao(), alvo.getFaccao())) continue;
			Efeito existente = alvo.getEfeitosAtivos().get(getNome());
			if (existente != null && existente.getModificadores() != null) {
				// A reaplicação atualiza a potência sem somar o mesmo bônus novamente.
				mods.forEach((chave, valor) -> existente.getModificadores().merge(chave, valor, Math::max));
			}
			Efeito buff = new Efeito(getNome(), TipoEfeito.BUFF, evoluida ? 300 : 220, new HashMap<>(mods), 0, 0);
			manager.getEffectProcessor().aplicarEfeito(alvo, buff);
		}

		System.out.println(">>> " + conjurador.getNome() + " ergueu um Grito de Guerra sobre a equipe.");
	}
}
