package br.com.dantesrpg.controller.hud;

import br.com.dantesrpg.model.Arma;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.combat.DamageCalculator;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.racas.Elfo;
import br.com.dantesrpg.model.racas.Marionette;
import br.com.dantesrpg.model.util.ArmaduraUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cálculos somente-leitura para a HUD de turno detalhado:
 * prévia de DoT acumulado até o próximo turno alheio, prévia de Passar a Vez
 * e estimativa realista de dano líquido por alvo (armadura, Topor e escudos).
 */
public final class TurnHudPreviewCalculator {

	public record DotPreview(double danoTotal, int deltaTU, String nomeProximoAtor, boolean letal,
			boolean possuiOutroCombatente) {
	}

	public record PassarVezPreview(double curaNominal, double curaLiquida, double manaRecuperada,
			int novoTU, double danoDotIntervalo, boolean dotLetal, boolean isMarionette,
			String observacaoRacial) {
	}

	public record TargetDamagePreview(Personagem alvo, int impactos, int danoTotal, int danoEmEscudo,
			int danoEmHP, boolean quebraEscudo, boolean letal, String resumoMitigacao) {
	}

	private TurnHudPreviewCalculator() {
	}

	public static DotPreview calcularPreviaDoT(Personagem ator, EstadoCombate estado) {
		if (ator == null || estado == null || estado.getCombatentes() == null) {
			return new DotPreview(0.0, 0, "", false, false);
		}

		Personagem proximoAlheio = null;
		int menorTU = Integer.MAX_VALUE;
		for (Personagem candidato : estado.getCombatentes()) {
			if (candidato == null || candidato == ator || !candidato.isAtivoNoCombate()) {
				continue;
			}
			if (candidato.getValorPropriedade("SEM_TURNO") > 0) {
				continue;
			}
			int tu = Math.max(0, candidato.getContadorTU());
			if (tu < menorTU) {
				menorTU = tu;
				proximoAlheio = candidato;
			}
		}

		if (proximoAlheio == null) {
			return new DotPreview(0.0, 0, "", false, false);
		}

		double dano = calcularDanoDoTNoIntervalo(ator, estado, menorTU);
		boolean letal = !ator.isProtagonista() && dano > 0.0 && dano >= ator.getVidaAtual();
		return new DotPreview(dano, menorTU, proximoAlheio.getNome(), letal, true);
	}

	public static double calcularDanoDoTNoIntervalo(Personagem ator, EstadoCombate estado, int deltaTU) {
		if (ator == null || deltaTU <= 0 || ator.getEfeitosAtivos() == null || ator.getEfeitosAtivos().isEmpty()) {
			return 0.0;
		}
		if (ator.getValorPropriedade("IMUNIDADE_DOT") > 0 || ator.getValorPropriedade("MALDITO") > 0) {
			return 0.0;
		}

		int tickBase = estado != null ? estado.getTickCounter() : 0;
		double acumulado = 0.0;

		for (Efeito efeito : ator.getEfeitosAtivos().values()) {
			if (efeito == null || efeito.getIntervaloTickTU() <= 0 || efeito.getDuracaoTURestante() <= 0) {
				continue;
			}

			boolean isDotPadrao = efeito.getTipo() == TipoEfeito.DOT;
			boolean isMaldicaoGekkyuden = "Maldição do Gekkyūden".equals(efeito.getNome());
			if (!isDotPadrao && !isMaldicaoGekkyuden) {
				continue;
			}

			int ticksMaximos = Math.min(deltaTU, efeito.getDuracaoTURestante());
			for (int offset = 1; offset <= ticksMaximos; offset++) {
				int tickGlobal = tickBase + offset;
				if (tickGlobal % efeito.getIntervaloTickTU() != 0) {
					continue;
				}
				if (isMaldicaoGekkyuden) {
					acumulado += Math.max(0.0, efeito.getDanoPorTick());
				} else if ("Hemorragia".equals(efeito.getNome())) {
					double percentual = 0.02;
					if (efeito.getModificadores() != null) {
						percentual = efeito.getModificadores().getOrDefault("PERCENTUAL_HP_MAX", percentual);
					}
					acumulado += Math.max(0.0, ator.getVidaMaxima() * percentual);
				} else {
					double bruto = efeito.getDanoPorTick();
					acumulado += Math.max(0.0, bruto * (1.0 - ator.getReducaoDoTTopor()));
				}
			}
		}

		return acumulado;
	}

	public static PassarVezPreview calcularPreviaPassarVez(Personagem ator, EstadoCombate estado) {
		if (ator == null) {
			return new PassarVezPreview(0, 0, 0, 100, 0, false, false, "");
		}

		boolean isMarionette = ator.getRaca() instanceof Marionette;
		double curaNominal = 0.0;
		double curaLiquida = 0.0;
		if (!isMarionette) {
			double curaBase = Math.max(1.0, ator.getVidaMaxima() * 0.05);
			double curaEfetiva = ator.getRaca() != null ? ator.getRaca().onCuraAttempt(ator, curaBase) : curaBase;
			curaNominal = Math.max(0.0, curaEfetiva * Math.max(0.0, 1.0 - ator.getReducaoCuraPercentual()));
			double espacoVida = Math.max(0.0, ator.getVidaMaxima() - ator.getVidaAtual());
			curaLiquida = Math.min(curaNominal, espacoVida);
		}

		double espacoMana = Math.max(0.0, ator.getManaMaxima() - ator.getManaAtual());
		double manaRecuperada = Math.min(1.0, espacoMana);
		int novoTU = ator.getContadorTU() + 100;

		double danoDot = calcularDanoDoTNoIntervalo(ator, estado, 100);
		double vidaAposCura = Math.min(ator.getVidaMaxima(), ator.getVidaAtual() + curaLiquida);
		boolean impedeMorte = ator.getRaca() != null && ator.getRaca().impedeMorte(ator);
		boolean dotLetal = !ator.isProtagonista() && !impedeMorte && danoDot > 0.0 && danoDot >= vidaAposCura;

		String observacao = "";
		if (isMarionette) {
			observacao = "Marionette não regenera HP ao passar a vez";
		} else if (ator.getRaca() instanceof Elfo) {
			observacao = "Hook Racial: Elfo ativo";
		}

		return new PassarVezPreview(curaNominal, curaLiquida, manaRecuperada, novoTU, danoDot, dotLetal,
				isMarionette, observacao);
	}

	public static List<TargetDamagePreview> calcularDanoRealistaAlvos(Personagem ator, Habilidade habilidade,
			Arma armaPrincipal, int danoBasePorImpacto, List<Personagem> alvos, EstadoCombate estado,
			CombatManager combatManager) {
		if (alvos == null || alvos.isEmpty()) {
			return List.of();
		}

		Map<Personagem, Integer> impactosPorAlvo = new LinkedHashMap<>();
		for (Personagem alvo : alvos) {
			if (alvo != null) {
				impactosPorAlvo.merge(alvo, 1, Integer::sum);
			}
		}

		boolean ignoraEscudo = false;
		List<TargetDamagePreview> previews = new ArrayList<>();
		DamageCalculator calc = combatManager != null ? combatManager.getDamageCalculator() : null;

		for (Map.Entry<Personagem, Integer> entry : impactosPorAlvo.entrySet()) {
			Personagem alvo = entry.getKey();
			int impactos = entry.getValue();
			double danoBruto = Math.max(0, danoBasePorImpacto) * impactos;

			double danoAposReducoes = calc != null
					? calc.aplicarReducaoArmadura(danoBruto, ator, alvo, estado, armaPrincipal)
					: calcularDanoAposArmaduraFallback(danoBruto, ator, alvo, armaPrincipal, estado);

			double fatorReducaoSangue = calcularFatorReducaoContraSangue(alvo, ator, armaPrincipal, estado);
			SimulacaoEscudos sim = simularEscudos(alvo, danoAposReducoes, fatorReducaoSangue, ignoraEscudo);

			int danoHP = (int) Math.round(sim.danoEmHP);
			int danoEscudo = (int) Math.round(sim.danoEmEscudo);
			int danoTotal = danoHP + danoEscudo;
			boolean impedeMorte = alvo.getRaca() != null && alvo.getRaca().impedeMorte(alvo);
			boolean letal = !(alvo instanceof br.com.dantesrpg.model.elementos.BarreiraDominio)
					&& !alvo.isProtagonista() && !impedeMorte
					&& sim.danoEmHP > 0 && sim.danoEmHP >= alvo.getVidaAtual();
			String resumo = montarResumoMitigacao(alvo, armaPrincipal, sim.quebraEscudo, letal);

			previews.add(new TargetDamagePreview(alvo, impactos, danoTotal, danoEscudo, danoHP,
					sim.quebraEscudo, letal, resumo));
		}

		return previews;
	}

	private static double calcularDanoAposArmaduraFallback(double danoBruto, Personagem ator, Personagem alvo,
			Arma arma, EstadoCombate estado) {
		if (danoBruto <= 0 || alvo == null) {
			return Math.max(0.0, danoBruto);
		}
		double preArmadura = danoBruto;
		if (alvo.getRaca() != null) {
			preArmadura *= Math.max(0.0, alvo.getRaca().getMultiplicadorDanoRecebidoPreArmadura(alvo, ator, estado, arma));
		}
		double penetracao = (ator != null && arma != null)
				? arma.getPenetracaoArmaduraPercentual(ator, alvo, estado) : 0.0;
		double armaduraEfetiva = ArmaduraUtils.calcularPontosAposPenetracao(alvo.getArmaduraTotal(), penetracao);
		double redArmadura = ArmaduraUtils.calcularReducaoPorPontos(armaduraEfetiva);
		double redTotal = redArmadura + alvo.getReducaoDanoTopor();
		double minRed = Math.min(0.0, redArmadura);
		redTotal = Math.max(minRed, Math.min(redTotal, ArmaduraUtils.REDUCAO_MAXIMA));
		boolean protegeDefesa = alvo.getRaca() != null && alvo.getRaca().protegeReducaoDefesa(alvo);
		if (!protegeDefesa && alvo.getEfeitosAtivos().containsKey("Ruptura")) {
			redTotal = Math.max(minRed, redTotal - 0.25);
		}
		return Math.max(0.0, preArmadura * (1.0 - redTotal));
	}

	private static double calcularFatorReducaoContraSangue(Personagem alvo, Personagem ator, Arma arma,
			EstadoCombate estado) {
		double penetracao = (ator != null && arma != null)
				? arma.getPenetracaoArmaduraPercentual(ator, alvo, estado) : 0.0;
		double armaduraEfetiva = ArmaduraUtils.calcularPontosAposPenetracao(alvo.getArmaduraTotal(), penetracao);
		double redArmadura = ArmaduraUtils.calcularReducaoPorPontos(armaduraEfetiva) + alvo.getReducaoDanoTopor();
		redArmadura = Math.min(redArmadura, ArmaduraUtils.REDUCAO_MAXIMA);
		boolean protegeDefesa = alvo.getRaca() != null && alvo.getRaca().protegeReducaoDefesa(alvo);
		if (!protegeDefesa && alvo.getEfeitosAtivos().containsKey("Ruptura")) {
			redArmadura -= 0.25;
		}
		if (alvo.getArmaduraTotal() < 0) {
			redArmadura = Math.max(alvo.getReducaoDanoArmadura(), redArmadura);
		}
		return Math.max(0.05, 1.0 - redArmadura);
	}

	private record SimulacaoEscudos(double danoEmEscudo, double danoEmHP, boolean quebraEscudo) {
	}

	private static SimulacaoEscudos simularEscudos(Personagem alvo, double danoReduzido, double fatorReducaoSangue,
			boolean ignoraEscudo) {
		if (alvo == null || danoReduzido <= 0) {
			return new SimulacaoEscudos(0.0, 0.0, false);
		}
		if (ignoraEscudo) {
			return new SimulacaoEscudos(0.0, danoReduzido, false);
		}

		double restante = danoReduzido;
		double absorvidoEscudo = 0.0;
		boolean quebrou = false;

		double inf = Math.max(0.0, alvo.getEscudoInfernalAtual());
		if (restante > 0 && inf > 0) {
			double gasto = Math.min(restante, inf);
			absorvidoEscudo += gasto;
			if (restante >= inf) quebrou = true;
			restante -= gasto;
		}

		double div = Math.max(0.0, alvo.getEscudoDivinoAtual());
		if (restante > 0 && div > 0) {
			double gasto = Math.min(restante, div);
			absorvidoEscudo += gasto;
			if (restante >= div) quebrou = true;
			restante -= gasto;
		}

		double sangue = Math.max(0.0, alvo.getEscudoSangueAtual());
		if (restante > 0 && sangue > 0) {
			double brutoContraSangue = restante / fatorReducaoSangue;
			if (brutoContraSangue >= sangue) {
				absorvidoEscudo += sangue;
				quebrou = true;
				restante = (brutoContraSangue - sangue) * fatorReducaoSangue;
			} else {
				absorvidoEscudo += brutoContraSangue;
				restante = 0.0;
			}
		}

		double normal = Math.max(0.0, alvo.getEscudoNormalAtual());
		if (restante > 0 && normal > 0) {
			double gasto = Math.min(restante, normal);
			absorvidoEscudo += gasto;
			if (restante >= normal) quebrou = true;
			restante -= gasto;
		}

		return new SimulacaoEscudos(absorvidoEscudo, Math.max(0.0, restante), quebrou);
	}

	private static String montarResumoMitigacao(Personagem alvo, Arma arma, boolean quebraEscudo, boolean letal) {
		if (alvo instanceof br.com.dantesrpg.model.elementos.BarreiraDominio barreira
				&& barreira.getDominio() != null) {
			return switch (barreira.getDominio().getEstadoRachaduraBarreira()) {
				case RACHADA -> "Barreira: Rachada";
				case CRITICA -> "Barreira: Crítica";
				case QUEBRADA -> "Barreira: Quebrada";
				default -> "Barreira: Intacta";
			};
		}
		List<String> partes = new ArrayList<>();
		if (alvo.getArmaduraTotal() != 0) {
			int pct = (int) Math.round(ArmaduraUtils.calcularReducaoPorPontos(alvo.getArmaduraTotal()) * 100);
			partes.add("Arm. " + pct + "%");
		}
		if (alvo.getEscudoAtual() > 0) {
			partes.add("Escudo " + (int) Math.round(alvo.getEscudoAtual()));
		}
		if (quebraEscudo) {
			partes.add("Quebra Escudo!");
		}
		if (letal) {
			partes.add("LETAL");
		}
		if (partes.isEmpty()) {
			return "Sem mitigação extra";
		}
		return String.join(" • ", partes);
	}
}
