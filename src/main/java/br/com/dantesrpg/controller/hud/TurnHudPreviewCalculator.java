package br.com.dantesrpg.controller.hud;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.Armadura;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.items.equipamentos.EfeitoOnHit;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.armas.unicas.MachadoJotunbani;
import br.com.dantesrpg.model.armas.unicas.Murasame;
import br.com.dantesrpg.model.armas.unicas.Yaweh;
import br.com.dantesrpg.model.combat.damage.DamageCalculator;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter;
import br.com.dantesrpg.model.racas.Elfo;
import br.com.dantesrpg.model.racas.Marionette;
import br.com.dantesrpg.model.racas.Vampiro;
import br.com.dantesrpg.model.items.equipamentos.ArmaduraUtils;
import br.com.dantesrpg.model.util.DiceRoller;
import br.com.dantesrpg.model.combat.effects.EffectFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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

	public record EquippedWeaponInfo(String nome, int danoBase, int ticksDeDano, int custoTU) {
	}

	public record DotChanceInfo(String nomeDot, double chance, String fonte, String detalhe) {
	}

	private static final Set<String> DOTS_CONHECIDOS = Set.of(
			"toxina",
			"asfixia",
			"sangramento",
			"veneno",
			"queimação",
			"queimacao",
			"queimadura",
			"queimadura inefável",
			"queimadura inefavel",
			"hellfire",
			"chama divina",
			"hemorragia",
			"ljósstígur",
			"ljosstigur",
			"descolorido",
			"maldição umbraum",
			"maldicao umbraum",
			"maldição do gekkyūden",
			"maldicao do gekkyuden");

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
		return calcularDanoRealistaAlvos(ator, habilidade, armaPrincipal, danoBasePorImpacto,
				alvos, estado, combatManager, Map.of());
	}

	public static List<TargetDamagePreview> calcularDanoRealistaAlvos(Personagem ator, Habilidade habilidade,
			Arma armaPrincipal, int danoBasePorImpacto, List<Personagem> alvos, EstadoCombate estado,
			CombatManager combatManager, Map<Personagem, Double> multiplicadores) {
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
			double danoBruto = Math.max(0, danoBasePorImpacto) * multiplicadores.getOrDefault(alvo, 1.0) * impactos;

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

	/** Retorna as armas atualmente equipadas com dano base, ticks e custo em TU. */
	public static List<EquippedWeaponInfo> listarArmasEquipadas(Personagem ator) {
		if (ator == null || ator.getArmasEquipadas() == null || ator.getArmasEquipadas().isEmpty()) {
			return List.of();
		}
		List<EquippedWeaponInfo> lista = new ArrayList<>();
		for (Arma arma : ator.getArmasEquipadas()) {
			if (arma == null) {
				continue;
			}
			lista.add(new EquippedWeaponInfo(
					arma.getNome(),
					arma.getDanoBase(),
					Math.max(1, arma.getTicksDeDano()),
					arma.getCustoTU()));
		}
		return lista;
	}

	/** Coleta todas as chances de aplicar DoT provenientes de armas, armadura, passivas, efeitos e transformações. */
	public static List<DotChanceInfo> calcularChancesDoT(Personagem ator) {
		if (ator == null) {
			return List.of();
		}
		List<DotChanceInfo> chances = new ArrayList<>();
		coletarChancesArmas(ator, chances);
		coletarChancesArmadura(ator, chances);
		coletarChancesRacaTransformacao(ator, chances);
		coletarChancesPassivasEEfeitos(ator, chances);
		return chances;
	}

	private static void coletarChancesArmas(Personagem ator, List<DotChanceInfo> destino) {
		if (ator.getArmasEquipadas() == null) {
			return;
		}
		for (Arma arma : ator.getArmasEquipadas()) {
			if (arma == null) {
				continue;
			}
			String fonteArma = "Arma: " + arma.getNome();

			if (arma instanceof MachadoJotunbani machado) {
				if (machado.isBifrostAtiva(ator)) {
					destino.add(new DotChanceInfo(MachadoJotunbani.EFEITO_LJOSSTIGUR, 1.0,
							fonteArma, "Bifröst ativa (ao acertar)"));
				}
				continue;
			}

			if (arma instanceof Yaweh || "Yaweh".equalsIgnoreCase(arma.getNome())) {
				boolean despertarAtivo = ator.temPropriedade("DESPERTAR_DIVINO_ATIVO");
				double chanceChama = despertarAtivo ? 0.40 : 0.25;
				String detalhe = despertarAtivo
						? "Despertar Divino ativo (todos os inimigos)"
						: "Ao acertar (apenas contra demônios)";
				destino.add(new DotChanceInfo("Chama Divina", chanceChama, fonteArma, detalhe));
			}

			if (arma instanceof Murasame || "Murasame".equalsIgnoreCase(arma.getNome())) {
				Atributo atr = arma.getAtributoMultiplicador() != null
						? arma.getAtributoMultiplicador()
						: Atributo.DESTREZA;
				int valorAtr = ator.getAtributosFinais() != null ? ator.getAtributosFinais().getOrDefault(atr, 1) : 1;
				int faces = Math.max(1, DiceRoller.getTipoDado(valorAtr));
				int sucessos = 0;
				for (int rolagem = 1; rolagem <= faces; rolagem++) {
					if ((double) rolagem / faces > 0.50) {
						sucessos++;
					}
				}
				double chanceToxina = (double) sucessos / faces;
				destino.add(new DotChanceInfo("Toxina", chanceToxina, fonteArma,
						"Rolagem > 50% do dado (d" + faces + ")"));
			}

			List<EfeitoOnHit> efeitos = arma.getEfeitosOnHit();
			if (efeitos != null && !efeitos.isEmpty()) {
				for (EfeitoOnHit eoh : efeitos) {
					if (eoh != null && eoh.isValido() && isEfeitoDoT(eoh.getNome())) {
						destino.add(new DotChanceInfo(normalizarNomeDot(eoh.getNome()),
								clampChance(eoh.getChance()), fonteArma, "Ao acertar"));
					}
				}
			} else if (arma.getNomeEfeitoOnHit() != null && !arma.getNomeEfeitoOnHit().isBlank()
					&& arma.getChanceEfeitoOnHit() > 0.0 && isEfeitoDoT(arma.getNomeEfeitoOnHit())) {
				destino.add(new DotChanceInfo(normalizarNomeDot(arma.getNomeEfeitoOnHit()),
						clampChance(arma.getChanceEfeitoOnHit()), fonteArma, "Ao acertar"));
			}

			if (arma.getSpecialAttackEffect() != null && !arma.getSpecialAttackEffect().isBlank()
					&& arma.getSpecialAttackEffectChance() > 0.0 && isEfeitoDoT(arma.getSpecialAttackEffect())) {
				destino.add(new DotChanceInfo(normalizarNomeDot(arma.getSpecialAttackEffect()),
						clampChance(arma.getSpecialAttackEffectChance()), fonteArma, "Coronhada / Ataque especial"));
			}
		}
	}

	private static void coletarChancesArmadura(Personagem ator, List<DotChanceInfo> destino) {
		Armadura armadura = ator.getArmaduraEquipada();
		if (armadura == null) {
			return;
		}
		String efeito = armadura.getNomeEfeitoOnDamageTaken();
		double chance = armadura.getChanceEfeitoOnDamageTaken();
		if (efeito == null || efeito.isBlank() || chance <= 0.0 || !isEfeitoDoT(efeito)) {
			return;
		}
		String alvo = "USUARIO".equalsIgnoreCase(armadura.getAlvoEfeitoOnDamageTaken())
				? "no usuário"
				: "no atacante";
		destino.add(new DotChanceInfo(normalizarNomeDot(efeito), clampChance(chance),
				"Armadura: " + armadura.getNome(), "Ao sofrer dano (" + alvo + ")"));
	}

	private static void coletarChancesRacaTransformacao(Personagem ator, List<DotChanceInfo> destino) {
		if (ator.getRaca() instanceof Vampiro vampiro) {
			boolean formaCobra = vampiro.isTransformed()
					|| (ator.getEfeitosAtivos() != null && ator.getEfeitosAtivos().containsKey("Forma de Cobra"));
			if (!formaCobra) {
				return;
			}
			String fonte = "Transformação: Forma de Cobra";
			if (vampiro.isV2()) {
				destino.add(new DotChanceInfo("Sangramento", 0.60, fonte,
						"Bad Omen: 75% Sangramento, 20% Ruptura (60% só Sangramento)"));
				destino.add(new DotChanceInfo("Hemorragia", 0.15, fonte,
						"Bad Omen: 75% Sangramento × 20% Ruptura (2 ticks)"));
			} else {
				destino.add(new DotChanceInfo("Sangramento", 0.25, fonte,
						"50% Sangramento × 50% sem Veneno"));
				destino.add(new DotChanceInfo("Veneno", 0.25, fonte,
						"50% Veneno × 50% sem Sangramento"));
				destino.add(new DotChanceInfo("Toxina", 0.25, fonte,
						"50% Sangramento × 50% Veneno"));
			}
		}
	}

	private static void coletarChancesPassivasEEfeitos(Personagem ator, List<DotChanceInfo> destino) {
		if (ator.getFantasmaNobre() instanceof Fimbulwinter && !Fimbulwinter.isEvoluido(ator)
				&& ator.getHabilidadesExtras() != null
				&& ator.getHabilidadesExtras().stream().anyMatch(h -> h != null && "Ragnarok do Norte".equalsIgnoreCase(h.getNome()))) {
			double chanceCrit = clampChance(ator.getTaxaCritica());
			if (chanceCrit > 0.0) {
				destino.add(new DotChanceInfo("Hemorragia", chanceCrit,
						"Passiva: Ragnarok do Norte", "Aplicada ao acertar crítico"));
			}
		}
	}

	static boolean isEfeitoDoT(String nomeEfeito) {
		if (nomeEfeito == null || nomeEfeito.isBlank()) {
			return false;
		}
		String normalizado = nomeEfeito.trim().toLowerCase(Locale.ROOT);
		if (DOTS_CONHECIDOS.contains(normalizado)) {
			return true;
		}
		Efeito criado = EffectFactory.criarEfeito(nomeEfeito.trim(), 1, 1);
		return criado != null && criado.getTipo() == TipoEfeito.DOT;
	}

	private static String normalizarNomeDot(String nomeEfeito) {
		String trimmed = nomeEfeito.trim();
		if ("ljosstigur".equalsIgnoreCase(trimmed)) {
			return MachadoJotunbani.EFEITO_LJOSSTIGUR;
		}
		return trimmed;
	}

	private static double clampChance(double chance) {
		return Math.max(0.0, Math.min(1.0, chance));
	}
}
