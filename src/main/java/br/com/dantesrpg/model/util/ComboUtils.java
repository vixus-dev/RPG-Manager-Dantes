package br.com.dantesrpg.model.util;

import br.com.dantesrpg.model.combat.damage.DamageEvent;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.classes.Pugilista;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Evolução do Combo e cópias de dano sem recursão ou mutação durante a prévia. */
public final class ComboUtils {
	private ComboUtils() { }

	public static boolean isPermanente(Personagem ator) {
		return ator != null && ator.getClasse() instanceof Pugilista pugilista && pugilista.isV2Desbloqueada(ator);
	}

	public static List<DamageEvent> prepararEventos(Personagem ator, List<DamageEvent> eventos) {
		if (!isPermanente(ator)) return eventos;
		return prepararEventos(ator, eventos, new ControleOverpunch());
	}

	/** Todos os alvos compartilham um único disparo de Overpunch por ação. */
	public static void prepararEventos(Personagem ator, Map<Personagem, List<DamageEvent>> eventosPorAlvo) {
		if (!isPermanente(ator)) return;
		ControleOverpunch controle = new ControleOverpunch();
		eventosPorAlvo.replaceAll((alvo, eventos) -> prepararEventos(ator, eventos, controle));
	}

	private static List<DamageEvent> prepararEventos(Personagem ator, List<DamageEvent> eventos,
			ControleOverpunch controle) {
		List<DamageEvent> resultado = new ArrayList<>();
		for (DamageEvent original : eventos) {
			if (original.getLabel().contains("Eco")) continue;
			boolean primeiro = !controle.primeiroPrevisto && original.getValorDano() > 0;
			if (primeiro) controle.primeiroPrevisto = true;
			resultado.add(new DamageEvent(original.getValorDano(), original.getLabel(), original.isCritico(), original::aplicarEfeitos) {
				@Override
				public List<DamageEvent> preverEventosAposAcerto() {
					Efeito efeito = ator.getEfeitosAtivos().get("Overpunch");
					return copias(original, primeiro && efeito != null ? efeito.getStacks() + 1 : 0);
				}

				@Override
				public List<DamageEvent> criarEventosAposAcerto() {
					Efeito efeito = ator.getEfeitosAtivos().get("Overpunch");
					if (efeito != null) efeito.setStacks(efeito.getStacks() + 1);
					boolean primeiroAcerto = !controle.disparado;
					controle.disparado = true;
					return copias(original, primeiroAcerto && efeito != null ? efeito.getStacks() : 0);
				}
			});
		}
		return resultado;
	}

	private static final class ControleOverpunch {
		private boolean primeiroPrevisto;
		private boolean disparado;
	}

	private static List<DamageEvent> copias(DamageEvent original, int overpunch) {
		List<DamageEvent> copias = new ArrayList<>();
		copias.add(new DamageEvent(original.getValorDano() * 0.30, "Eco Combo", false, null));
		for (int i = 0; i < overpunch; i++) {
			copias.add(new DamageEvent(original.getValorDano() * 0.30, "Eco Overpunch " + (i + 1), false, null));
		}
		return copias;
	}
}
