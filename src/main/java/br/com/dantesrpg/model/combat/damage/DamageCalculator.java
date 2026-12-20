package br.com.dantesrpg.model.combat.damage;
import br.com.dantesrpg.model.util.ComboUtils;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.ArmaRanged;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.ModoAtaque;
import br.com.dantesrpg.model.combat.ModoAtaqueArma;
import br.com.dantesrpg.model.enums.TipoAcao;
import br.com.dantesrpg.model.racas.Marionette;
import br.com.dantesrpg.model.racas.HalfAngel;
import br.com.dantesrpg.model.fantasmasnobres.GrandeRegente;
import br.com.dantesrpg.model.util.DiceRoller;
import br.com.dantesrpg.model.items.equipamentos.ArmaduraUtils;
import br.com.dantesrpg.model.util.LadinoUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Responsável por todo cálculo de dano: estimativas, geração de DamageEvents,
 * modificadores de crítico, redução de armadura e mecânicas especiais (cascata, soco sério).
 */
public class DamageCalculator {

	private final CombatManager combatManager;

	public DamageCalculator(CombatManager combatManager) {
		this.combatManager = combatManager;
	}

	private CombatController getController() {
		return combatManager.getMainController();
	}

	// ========== ESTIMATIVA DE DANO ==========

	public int estimarDano(Personagem ator, Habilidade habilidade, Personagem alvo, int rolagemDadoAtributo,
			int rolagemNatural, int rolagemTrocado) {
		if (ator == null)
			return 0;
		if (habilidade instanceof br.com.dantesrpg.model.habilidades.classe.Retaliacao) {
			double acumulado = LadinoUtils.obterAcumuladoRetaliacao(ator);
			acumulado *= Math.max(0.0, 1.0 + ator.getBonusDanoPercentual());
			acumulado *= getMultiplicadorDanoDominio(ator);
			if (LadinoUtils.estaEmStealth(ator)) {
				acumulado *= 1.30;
			}
			if (alvo != null) {
				acumulado *= LadinoUtils.getMultiplicadorDestruidorDeCampeoes(ator, alvo);
			}
			return (int) Math.ceil(Math.max(0.0, acumulado));
		}
		Arma arma = ator.armaParaHabilidade(habilidade);
		if (arma == null) return 0;

		double multiplicadorHabilidade = 1.0;
		if (habilidade != null) {
			multiplicadorHabilidade = habilidade.getMultiplicadorModificado(ator, alvo, null);
		}

		int numeroDeTicks = 1;
		AcaoMestreInput inputDummy = new AcaoMestreInput(ator, new ArrayList<>(), habilidade);
		if (habilidade != null && habilidade.getNome().equals("Trocado")) {
			inputDummy.adicionarResultadoDado("DADO_CHANCE_TROCADO", rolagemTrocado);
			numeroDeTicks = habilidade.getTicksModificados(ator, inputDummy);
		} else if (habilidade != null) {
			numeroDeTicks = habilidade.getTicksModificados(ator, inputDummy);
		} else {
			numeroDeTicks = arma.getTicksDeDano();
		}

		double danoTotalEstimado = 0.0;
		rolagemDadoAtributo = Math.max(0, rolagemDadoAtributo);

		double fatorSorte = 1.0 + ator.getSortePercentual();

		boolean isTiroEspecial = ator.getEfeitosAtivos().containsKey("Tiro Especial");
		double bonusTiroEspecial = 0.0;
		if (isTiroEspecial) {
			int sag = ator.getAtributosFinais().getOrDefault(Atributo.SAGACIDADE, 0);
			bonusTiroEspecial = sag * 0.1;
		}

		for (int i = 0; i < numeroDeTicks; i++) {
			double modGolpePerfeito = 1.0;

			if (i == 0) {
				int tipoDado = DiceRoller
						.getTipoDado(ator.getAtributosFinais().getOrDefault(arma.getAtributoMultiplicador(), 1));
				int checkRolagem = (rolagemNatural > 0 || rolagemNatural == HalfAngel.SEM_ROLAGEM_NATURAL_DA_ARMA)
						? rolagemNatural : rolagemDadoAtributo;
				if (checkRolagem == tipoDado) {
					modGolpePerfeito = 1.25;
				}
			}

			double dano = arma.getDanoBase() * (1 + (0.075 * rolagemDadoAtributo));
			dano *= fatorSorte;

			dano *= Math.max(0.0, 1.0 + ator.getBonusDanoPercentual());
			dano *= getMultiplicadorDanoDominio(ator);
			dano *= (1.0 + bonusTiroEspecial);

			if (alvo != null) {
				dano *= getMultiplicadorBonusDanoComArma(ator, arma, alvo, null, inputDummy);
			}

			dano *= multiplicadorHabilidade;
			if (alvo != null) {
				dano *= LadinoUtils.getMultiplicadorDestruidorDeCampeoes(ator, alvo);
			}
			dano *= modGolpePerfeito;

			if (habilidade != null && habilidade.getNome().equals("Trocado")) {
				dano *= (1.0 + (i * 0.25));
			}

			danoTotalEstimado += Math.max(0.0, dano);
		}

		return (int) Math.ceil(danoTotalEstimado);
	}

	// ========== RESOLUÇÃO DE DANO PADRÃO ==========

	public void resolverDanoPadrao(Personagem ator, Arma arma, int rolagemDadoAtributo, List<Personagem> alvos,
			double multiplicadorHabilidade, TipoAcao tipoAcaoDano, Habilidade habilidade,
			EstadoCombate estado, AcaoMestreInput input) {

		boolean isAtaqueBasico = habilidade == null;
		int ticksHabilidade = isAtaqueBasico ? 0 : habilidade.getTicksModificados(ator, input);
		List<Arma> armasDaAcao = resolverArmasDaAcao(ator, arma, habilidade, input);
		if (armasDaAcao.isEmpty()) {
			System.out.println(ator.getNome() + " esta desarmado!");
			return;
		}
		Arma armaPrincipal = armasDaAcao.get(0);
		// Espada de Mil Sóis também usa os ticks da arma, mas não seleciona um modo básico.
		ModoAtaqueArma modo = null;
		if (isAtaqueBasico) {
			modo = tipoAcaoDano == TipoAcao.ATAQUE_BASICO
					? armaPrincipal.getModoAtaque(input.getIdModoAtaque())
					: ModoAtaqueArma.legado(armaPrincipal, false);
		}
		boolean estavaEmStealth = processarStealthInicial(ator);
		boolean isTiroEspecial = processarTiroEspecial(ator);

		Map<Personagem, List<DamageEvent>> matrizDeDanos = new LinkedHashMap<>();

		List<Arma> armasDosTicksBasicos = isAtaqueBasico ? expandirArmasPorTicks(armasDaAcao) : List.of(armaPrincipal);
		int ticksBase = isAtaqueBasico ? armasDosTicksBasicos.size() : ticksHabilidade;
		double danoBaseHabilidade = (!isAtaqueBasico && armasDaAcao.size() >= 2)
				? armasDaAcao.stream().mapToDouble(Arma::getDanoBase).sum() * 0.70
				: -1.0;

		boolean isModoCoronhada = (input.getModoAtaque() == ModoAtaque.CORONHADA);

		int tirosExtrasSolicitados = input.getTirosExtras();
		Map<Arma, Integer> tirosExtrasPorArma = new HashMap<>();

		// Consumo de Munição (adiado até confirmação da janela de resolução)
		if (habilidade == null && !isModoCoronhada) {
			for (Arma armaSelecionada : armasDaAcao) {
				if (armaSelecionada.isRequerMunicao() && armaSelecionada.getMunicaoAtual() < 1) {
					System.out.println(">>> CLIQUE SECO! " + armaSelecionada.getNome() + " esta sem municao.");
					return;
				}
			}

			for (Arma armaObj : armasDaAcao) {
				int extras = 0;
				if (armaObj.isRequerMunicao() && (armaObj instanceof ArmaRanged || "Ranged".equalsIgnoreCase(armaObj.getTipo()))) {
					extras = Math.max(0, Math.min(tirosExtrasSolicitados, armaObj.getMunicaoAtual() - 1));
				}
				tirosExtrasPorArma.put(armaObj, extras);
			}

			final Map<Arma, Integer> tirosExtrasPorArmaFinal = new HashMap<>(tirosExtrasPorArma);
			final List<Arma> armasParaConsumir = new ArrayList<>(armasDaAcao);
			combatManager.setPendingMunicaoConsumption(() -> {
				int totalTirosAGastar = 0;
				for (Arma armaSelecionada : armasParaConsumir) {
					if (armaSelecionada.isRequerMunicao()) {
						armaSelecionada.gastarMunicao();
						totalTirosAGastar++;

						int extras = tirosExtrasPorArmaFinal.getOrDefault(armaSelecionada, 0);
						for (int k = 0; k < extras; k++) {
							armaSelecionada.gastarMunicao();
							totalTirosAGastar++;
						}
					}
				}
				if (totalTirosAGastar > 1) {
					System.out.println(">>> ARMA: Rajada/Descarga confirmada. " + totalTirosAGastar + " tiros gastos.");
				} else {
					System.out.println(">>> ARMA: Tiro único confirmado.");
				}
			});
		}

		double fatorSorte = 1.0 + ator.getSortePercentual();
		int rolagemNatural = (input != null) ? input.getResultadoDado("DADO_ATRIBUTO_NATURAL") : 0;

		// Geração de Eventos de Dano
		for (int indiceImpacto = 0; indiceImpacto < alvos.size(); indiceImpacto++) {
			Personagem alvo = alvos.get(indiceImpacto);
			if (!isAlvoValido(alvo))
				continue;
			List<DamageEvent> eventosDoAlvo = new ArrayList<>();
			String prefixoArea = obterPrefixoArea(input, indiceImpacto);
			double multiplicadorHabilidadeAlvo = habilidade != null
				? habilidade.getMultiplicadorModificado(ator, alvo, estado)
				: multiplicadorHabilidade;
			if (estavaEmStealth && habilidade instanceof br.com.dantesrpg.model.habilidades.classe.InvestidaTriunfante inv
					&& !inv.isEvoluida()) {
				multiplicadorHabilidadeAlvo = 3.0;
			}

			if (isAtaqueBasico) {
				double fatorArea = modo.areas().size() == 1
						? modo.areas().getFirst().multiplicador() : input.getMultiplicadorAlvo(alvo);
				double fatorAtaque = modo.multiplicador() * fatorArea;
				for (Arma armaDoTick : armasDaAcao) {
					ModoAtaqueArma modoDoTick = armaDoTick == armaPrincipal ? modo : null;
					int baseTicksDaArma = Math.max(1, armaDoTick.getTicksDeDano());
					for (int i = 0; i < baseTicksDaArma; i++) {
						double modModo = 1.0;
						if (input.getModoAtaque() == ModoAtaque.FRACO)
							modModo = 0.75;
						if (input.getModoAtaque() == ModoAtaque.FORTE)
							modModo = 1.25;
						double multiplicadorFinal = multiplicadorHabilidade * modModo * fatorAtaque;

						Boolean criticoManual = (input != null) ? input.getCriticoManual() : null;
						ResultadoCritico resultadoCritico = calcularModificadorCritico(ator, rolagemDadoAtributo,
								rolagemNatural, armaDoTick, i, estavaEmStealth, multiplicadorFinal,
								isTiroEspecial, criticoManual);
						double modCritico = resultadoCritico.multiplicador();
						boolean isCrit = resultadoCritico.critico();

						double danoBruto = calcularDanoFinalTick(ator, armaDoTick, rolagemDadoAtributo, alvo, estado, input,
								multiplicadorFinal, modCritico, fatorSorte, isTiroEspecial, danoBaseHabilidade);
						danoBruto = aplicarMitigacaoStealthV2(danoBruto, alvo, true,
								input != null && input.getModoAtaque() == ModoAtaque.FORTE, isCrit);
						double danoLiquido = aplicarReducaoArmadura(danoBruto, ator, alvo, estado, armaDoTick);

						String labelTick = (armasDaAcao.size() > 1 || baseTicksDaArma > 1)
								? "Hit - " + armaDoTick.getNome() + (baseTicksDaArma > 1 ? " (" + (i + 1) + ")" : "")
								: "Ataque";
						labelTick = prefixoArea + (modo.legado() ? "" : modo.nome() + " · ") + labelTick;

						eventosDoAlvo.add(criarEventoDano(danoLiquido, labelTick, isCrit, ator, alvo, armaDoTick, input, estado,
								isTiroEspecial, multiplicadorHabilidade, modoDoTick));

						// Eco (Combo)
						if (ator.getEfeitosAtivos().containsKey("Combo!") && !ComboUtils.isPermanente(ator)) {
							eventosDoAlvo.add(new DamageEvent(danoLiquido * 0.30, prefixoArea + "Eco", false, null));
						}
						// Cascata Marionette
						if (ator.getRaca() instanceof Marionette && isCrit) {
							simularCascataMarionette(ator, alvo, armaDoTick, rolagemDadoAtributo, input, estado, isTiroEspecial,
									eventosDoAlvo, danoLiquido);
						}
					}

					int extras = tirosExtrasPorArma.getOrDefault(armaDoTick, 0);
					if (extras > 0) {
						double danoBaseRajada = calcularDanoFinalTick(ator, armaDoTick, rolagemDadoAtributo, alvo, estado, input, fatorAtaque,
								1.0, fatorSorte, isTiroEspecial);
						double danoRajadaUnitario = danoBaseRajada * 0.25;

						for (int k = 0; k < extras; k++) {
							boolean isCritRajada = (Math.random() < ator.getTaxaCritica());
							double modCrit = isCritRajada ? (1.0 + ator.getDanoCritico()) : 1.0;

							double danoFinalRajada = danoRajadaUnitario * modCrit;
							danoFinalRajada *= LadinoUtils.getMultiplicadorDestruidorDeCampeoes(ator, alvo);
							danoFinalRajada = aplicarMitigacaoStealthV2(danoFinalRajada, alvo, true,
									input != null && input.getModoAtaque() == ModoAtaque.FORTE, isCritRajada);
							double danoLiquidoRajada = aplicarReducaoArmadura(danoFinalRajada, ator, alvo, estado, armaDoTick);

							String labelRajada = (armasDaAcao.size() > 1)
									? "Rajada - " + armaDoTick.getNome() + " (" + (k + 1) + ")"
									: "Rajada " + (k + 1);
							labelRajada = prefixoArea + labelRajada;

							eventosDoAlvo.add(criarEventoDano(danoLiquidoRajada, labelRajada, isCritRajada, ator, alvo,
									armaDoTick, input, estado, isTiroEspecial, multiplicadorHabilidade, modoDoTick));

							// Eco (Combo)
							if (ator.getEfeitosAtivos().containsKey("Combo!") && !ComboUtils.isPermanente(ator)) {
								eventosDoAlvo.add(new DamageEvent(danoLiquidoRajada * 0.30,
										prefixoArea + "Eco", false, null));
							}
						}
					}
				}
			} else {
				for (int i = 0; i < ticksBase; i++) {
					double modModo = 1.0;
					double multiplicadorFinal = multiplicadorHabilidadeAlvo * modModo;

					Boolean criticoManual = (input != null) ? input.getCriticoManual() : null;
					ResultadoCritico resultadoCritico = calcularModificadorCritico(ator, rolagemDadoAtributo,
							rolagemNatural, armaPrincipal, i, estavaEmStealth, multiplicadorFinal,
							isTiroEspecial, criticoManual);
					double modCritico = resultadoCritico.multiplicador();
					boolean isCrit = resultadoCritico.critico();

					double danoBruto = calcularDanoFinalTick(ator, armaPrincipal, rolagemDadoAtributo, alvo, estado, input,
							multiplicadorFinal, modCritico, fatorSorte, isTiroEspecial, danoBaseHabilidade);
					danoBruto = aplicarMitigacaoStealthV2(danoBruto, alvo, false, false, isCrit);
					double danoLiquido = aplicarReducaoArmadura(danoBruto, ator, alvo, estado, armaPrincipal);

					String labelTick = prefixoArea + ((ticksBase > 1) ? "Hit " + (i + 1) : "Ataque");
					eventosDoAlvo.add(criarEventoDano(danoLiquido, labelTick, isCrit, ator, alvo, armaPrincipal, input, estado,
							isTiroEspecial, multiplicadorHabilidadeAlvo, null));

					// Eco (Combo)
					if (ator.getEfeitosAtivos().containsKey("Combo!") && !ComboUtils.isPermanente(ator)) {
						eventosDoAlvo.add(new DamageEvent(danoLiquido * 0.30, prefixoArea + "Eco", false, null));
					}
				}
			}

			matrizDeDanos.computeIfAbsent(alvo, ignorado -> new ArrayList<>()).addAll(eventosDoAlvo);
		}

		finalizarAcao(ator, isTiroEspecial, alvos);

		if (!matrizDeDanos.isEmpty()) {
			ComboUtils.prepararEventos(ator, matrizDeDanos);
			if (getController() != null) {
				getController().abrirJanelaResolucao(ator, alvos, habilidade, matrizDeDanos);
			}
		}
	}

	public void resolverDeadEye(Personagem ator, Arma arma, int rolagemDadoAtributo, List<Personagem> alvos,
			Habilidade habilidade, EstadoCombate estado, AcaoMestreInput input) {
		if (ator == null || arma == null || alvos == null || alvos.isEmpty()) {
			return;
		}

		boolean estavaEmStealth = processarStealthInicial(ator);
		boolean isTiroEspecial = processarTiroEspecial(ator);
		double fatorSorte = 1.0 + ator.getSortePercentual();
		double bonusCriticoDeadEye = ator.getTaxaCritica() * 2.0;
		double modCritico = 1.0 + ator.getDanoCritico() + bonusCriticoDeadEye;
		Map<Personagem, List<DamageEvent>> matrizDeDanos = new LinkedHashMap<>();

		for (Personagem alvo : alvos) {
			if (!isAlvoValido(alvo)) {
				continue;
			}
			double danoBruto = calcularDanoFinalTick(ator, arma, rolagemDadoAtributo, alvo, estado, input,
					habilidade.getMultiplicadorDeDano(), modCritico, fatorSorte, isTiroEspecial);
			if (estavaEmStealth) {
				System.out.println(">>> Stealth consumido antes do DeadEye.");
			}
			danoBruto = aplicarMitigacaoStealthV2(danoBruto, alvo, false, false, true);
			double danoLiquido = aplicarReducaoArmadura(danoBruto, ator, alvo, estado, arma);
			List<DamageEvent> eventos = new ArrayList<>();
			eventos.add(criarEventoDano(danoLiquido, "DeadEye", true, ator, alvo, arma, input, estado,
					isTiroEspecial, habilidade.getMultiplicadorDeDano(), null));
					
			// Eco (Combo)
			if (ator.getEfeitosAtivos().containsKey("Combo!") && !ComboUtils.isPermanente(ator)) {
				eventos.add(new DamageEvent(danoLiquido * 0.30, "Eco", false, null));
			}
			
			matrizDeDanos.put(alvo, eventos);
		}

		finalizarAcao(ator, isTiroEspecial, alvos);
		if (!matrizDeDanos.isEmpty()) {
			System.out.println(">>> DeadEye: crítico garantido com bônus crítico adicional de +"
					+ String.format("%.1f", bonusCriticoDeadEye * 100) + "%.");
			ComboUtils.prepararEventos(ator, matrizDeDanos);
			getController().abrirJanelaResolucao(ator, alvos, habilidade, matrizDeDanos);
		}
	}

	// ========== SOCO SÉRIO ==========

	public int resolverSocoSerio(Personagem ator, List<Personagem> alvos, Habilidade habilidade,
			AcaoMestreInput input, EstadoCombate estado) {
		System.out.println(">>> " + ator.getNome() + " prepara SOCO SÉRIO!");
		int rolagemDadoAtributo = input.getResultadoDado("DADO_ATRIBUTO");
		Arma arma = ator.getArmaEquipada();

		int cursorX = input.getEpicentroX();
		int cursorY = input.getEpicentroY();
		br.com.dantesrpg.model.habilidades.classe.SocoSerio soco = habilidade instanceof
				br.com.dantesrpg.model.habilidades.classe.SocoSerio original ? original
				: new br.com.dantesrpg.model.habilidades.classe.SocoSerio(ComboUtils.isPermanente(ator));

		Map<Personagem, List<DamageEvent>> matrizDeDanos = new LinkedHashMap<>();

		for (Personagem alvo : alvos) {
			boolean estaNaLinhaCentral = soco.isEpicentro(ator, alvo, cursorX, cursorY);

			double danoCalculado = arma.getDanoBase() * (1 + (0.075 * rolagemDadoAtributo));
			danoCalculado *= Math.max(0.0, 1.0 + ator.getBonusDanoPercentual());
			danoCalculado *= getMultiplicadorDanoDominio(ator);
			danoCalculado *= getMultiplicadorBonusDanoComArma(ator, arma, alvo, estado, input);

			double multiplicador;
			boolean isCrit = false;

			if (estaNaLinhaCentral) {
				multiplicador = 5.0;
				if (Math.random() < ator.getTaxaCritica()) {
					multiplicador *= (1.0 + ator.getDanoCritico());
					isCrit = true;
				}
			} else {
				multiplicador = 3.0;
			}

			double danoBruto = danoCalculado * multiplicador;
			danoBruto *= LadinoUtils.getMultiplicadorDestruidorDeCampeoes(ator, alvo);
			danoBruto = aplicarMitigacaoStealthV2(danoBruto, alvo, false, false, isCrit);
			double danoPosArmadura = aplicarReducaoArmadura(danoBruto, ator, alvo, estado);

			List<DamageEvent> eventos = new ArrayList<>();
			eventos.add(new DamageEvent(danoPosArmadura, estaNaLinhaCentral ? "EPICENTRO" : "ONDA", isCrit, null));
			
			// Eco (Combo)
			if (ator.getEfeitosAtivos().containsKey("Combo!") && !ComboUtils.isPermanente(ator)) {
				eventos.add(new DamageEvent(danoPosArmadura * 0.30, "Eco", false, null));
			}
			
			matrizDeDanos.put(alvo, eventos);
		}

		if (!matrizDeDanos.isEmpty()) {
			ComboUtils.prepararEventos(ator, matrizDeDanos);
			if (getController() != null) {
				getController().abrirJanelaResolucao(ator, alvos, habilidade, matrizDeDanos);
			}
		}

		return 0;
	}

	// ========== CÁLCULO DE DANO POR TICK ==========

	private double calcularDanoFinalTick(Personagem ator, Arma arma, int rolagem, Personagem alvo,
			EstadoCombate estado, AcaoMestreInput input, double modHabilidade, double modCritico,
			double modSorte, boolean isTiroEspecial) {
		return calcularDanoFinalTick(ator, arma, rolagem, alvo, estado, input, modHabilidade, modCritico,
				modSorte, isTiroEspecial, -1.0);
	}

	private double calcularDanoFinalTick(Personagem ator, Arma arma, int rolagem, Personagem alvo,
			EstadoCombate estado, AcaoMestreInput input, double modHabilidade, double modCritico,
			double modSorte, boolean isTiroEspecial, double danoBaseOverride) {
		double danoBase = danoBaseOverride > 0 ? danoBaseOverride : arma.getDanoBase();
		double dano = danoBase * (1 + (0.075 * rolagem));

		dano *= modSorte;

		dano *= Math.max(0.0, 1.0 + ator.getBonusDanoPercentual());
		dano *= getMultiplicadorDanoDominio(ator);

		if (isTiroEspecial) {
			int sagacidade = ator.getAtributosFinais().getOrDefault(Atributo.SAGACIDADE, 0);
			double bonusPercent = sagacidade * 0.05;
			dano *= (1.0 + bonusPercent);
		}

		dano *= getMultiplicadorBonusDanoComArma(ator, arma, alvo, estado, input);
		dano *= modHabilidade;
		dano *= modCritico;
		dano *= LadinoUtils.getMultiplicadorDestruidorDeCampeoes(ator, alvo);
		if (GrandeRegente.temReservaAtiva(ator, input)) {
			dano *= 1.0 + 0.10 * GrandeRegente.obterMovimentoReservado(input);
		}

		return Math.max(0, dano);
	}

	// ========== MODIFICADOR CRÍTICO ==========

	private record ResultadoCritico(double multiplicador, boolean critico) {
	}

	private ResultadoCritico calcularModificadorCritico(Personagem ator, int rolagem, int rolagemNatural, Arma arma,
			int tickIndex, boolean stealth, double modHabilidade, boolean isTiroEspecial, Boolean criticoManual) {
		double mod = 1.0;
		boolean critico = false;

		if (tickIndex == 0) {
			int tipoDado = DiceRoller
					.getTipoDado(ator.getAtributosFinais().getOrDefault(arma.getAtributoMultiplicador(), 1));
			int checkRolagem = (rolagemNatural > 0 || rolagemNatural == HalfAngel.SEM_ROLAGEM_NATURAL_DA_ARMA)
					? rolagemNatural : rolagem;
			if (checkRolagem == tipoDado) {
				mod *= 1.25;
				System.out.println(">>> GOLPE PERFEITO!");
			}
		}

		if (criticoManual != null) {
			if (criticoManual) {
				mod *= (1 + ator.getDanoCritico());
				critico = true;
				System.out.println(">>> ACERTO CRÍTICO! (Manual)");
			}
		} else {
			double bonusCritRate = 0.0;
			if (isTiroEspecial) {
				int sag = ator.getAtributosFinais().getOrDefault(Atributo.SAGACIDADE, 0);
				bonusCritRate = sag * 0.01;
			}

			if (Math.random() < (ator.getTaxaCritica() + bonusCritRate)) {
				mod *= (1 + ator.getDanoCritico());
				critico = true;
				System.out.println(">>> ACERTO CRÍTICO!");
			}
		}

		if (tickIndex == 0 && stealth && modHabilidade == 1.0 && mod == 1.0) {
			mod = (1 + ator.getDanoCritico());
			critico = true;
			System.out.println(">>> Stealth: Crítico Garantido!");
		}

		return new ResultadoCritico(mod, critico);
	}

	// ========== REDUÇÃO DE ARMADURA ==========

	public double aplicarReducaoArmadura(double danoBruto, Personagem ator, Personagem alvo, EstadoCombate estado) {
		Arma arma = ator != null ? ator.getArmaEquipada() : null;
		return aplicarReducaoArmadura(danoBruto, ator, alvo, estado, arma);
	}

	public double aplicarReducaoArmadura(double danoBruto, Personagem ator, Personagem alvo, EstadoCombate estado,
			Arma arma) {
		double danoAjustado = aplicarReducaoDanoPreArmadura(danoBruto, ator, alvo, estado, arma);
		double penetracaoArmadura = 0.0;
		if (ator != null && arma != null) {
			penetracaoArmadura = arma.getPenetracaoArmaduraPercentual(ator, alvo, estado);
		}

		double armaduraEfetiva = ArmaduraUtils.calcularPontosAposPenetracao(
				alvo.getArmaduraTotal(), penetracaoArmadura);
		double reducaoArmadura = ArmaduraUtils.calcularReducaoPorPontos(armaduraEfetiva);
		double reducaoTotal = reducaoArmadura + alvo.getReducaoDanoTopor();
		double minimoReducao = Math.min(0.0, reducaoArmadura);
		reducaoTotal = Math.max(minimoReducao, Math.min(reducaoTotal, ArmaduraUtils.REDUCAO_MAXIMA));
		boolean protegeDefesa = alvo != null && alvo.getRaca() != null && alvo.getRaca().protegeReducaoDefesa(alvo);
		if (!protegeDefesa && alvo.getEfeitosAtivos().containsKey("Ruptura"))
			reducaoTotal = Math.max(minimoReducao, reducaoTotal - 0.25);
		return Math.max(0, danoAjustado * (1.0 - reducaoTotal));
	}

	public double aplicarReducaoDanoPreArmadura(double danoBruto, Personagem ator, Personagem alvo,
			EstadoCombate estado) {
		Arma arma = ator != null ? ator.getArmaEquipada() : null;
		return aplicarReducaoDanoPreArmadura(danoBruto, ator, alvo, estado, arma);
	}

	public double aplicarReducaoDanoPreArmadura(double danoBruto, Personagem ator, Personagem alvo,
			EstadoCombate estado, Arma arma) {
		if (danoBruto <= 0 || alvo == null || alvo.getRaca() == null) {
			return danoBruto;
		}
		double multiplicador = alvo.getRaca().getMultiplicadorDanoRecebidoPreArmadura(alvo, ator, estado, arma);
		return Math.max(0, danoBruto * Math.max(0.0, multiplicador));
	}

	// ========== MULTIPLICADORES ==========

	public double getMultiplicadorDanoDominio(Personagem ator) {
		double mult = 1.0;
		if (ator.getEfeitosAtivos().containsKey("Domínio: Idle Death Gamble")
				&& combatManager.getDomainManager().isPersonagemNoDominio(ator, "dominio_lyria")) {
			mult *= 0.50;
			System.out.println(">>> Idle Death Gamble: -50% dano (dentro do domínio).");
		}
		return mult;
	}

	public double getMultiplicadorBonusDanoComArma(Personagem ator, Arma arma, Personagem alvo,
			EstadoCombate estado, AcaoMestreInput input) {
		if (arma == null) {
			return 1.0;
		}
		double multiplicador = arma.getBonusDanoArma(ator, alvo, estado, input);
		if (ator != null && ator.getRaca() != null) {
			multiplicador *= ator.getRaca().getMultiplicadorBonusDanoArma(ator, arma, alvo, estado, input);
		}
		return multiplicador;
	}

	// ========== CASCATA MARIONETTE ==========

	private void simularCascataMarionette(Personagem ator, Personagem alvo, Arma arma, int rolagemOriginal,
			AcaoMestreInput input, EstadoCombate estado, boolean isTiroEspecial, List<DamageEvent> listaEventos,
			double danoBaseAnterior) {
		double danoParaCascata = arma.getDanoBase() * (1 + (0.075 * rolagemOriginal));
		danoParaCascata *= Math.max(0.0, 1.0 + ator.getBonusDanoPercentual());
		danoParaCascata *= getMultiplicadorDanoDominio(ator);
		danoParaCascata *= (1.0 + ator.getSortePercentual());
		danoParaCascata *= getMultiplicadorBonusDanoComArma(ator, arma, alvo, estado, input);

		double reducaoArmadura = alvo.getReducaoDanoArmadura() + alvo.getReducaoDanoTopor();
		boolean protegeDefesa = alvo.getRaca() != null && alvo.getRaca().protegeReducaoDefesa(alvo);
		if (!protegeDefesa && alvo.getEfeitosAtivos().containsKey("Ruptura"))
			reducaoArmadura -= 0.25;

		int nivel = 1;
		while (nivel <= 7) {
			double danoBrutoCascata = danoParaCascata * 0.50;
			if (danoBrutoCascata < 1.0)
				break;

			boolean cascataCrit = (Math.random() < ator.getTaxaCritica());
			double modCrit = cascataCrit ? (1.0 + ator.getDanoCritico()) : 1.0;

			double danoPosArmadura = aplicarReducaoArmadura(danoBrutoCascata * modCrit, ator, alvo, estado);

			listaEventos.add(new DamageEvent(danoPosArmadura, "Cascata " + nivel, cascataCrit, null));

			danoParaCascata = danoBrutoCascata;
			if (!cascataCrit)
				break;
			nivel++;
		}
	}

	public void executarRecursaoCascata(Personagem ator, Personagem alvo, double danoBaseAnterior, int nivel,
			EstadoCombate estado, TipoAcao tipoAcaoDano) {
		if (nivel > 7) {
			System.out.println(">>> CASCATA (Marionette): Limite de 7 golpes atingido.");
			return;
		}

		double danoAtual = danoBaseAnterior * 0.50;

		if (danoAtual < 1.0) {
			System.out.println(">>> CASCATA: Dano muito baixo, parando.");
			return;
		}

		boolean critico = (Math.random() < ator.getTaxaCritica());
		double modCritico = critico ? (1.0 + ator.getDanoCritico()) : 1.0;

		double danoFinal = danoAtual * modCritico;

		System.out.println(
				">>> CASCATA Nível " + nivel + " (Crítico: " + critico + "): " + String.format("%.1f", danoFinal));

		combatManager.getDamageApplicator().aplicarDanoAoAlvo(ator, alvo, danoFinal, false, tipoAcaoDano, estado);

		if (critico) {
			executarRecursaoCascata(ator, alvo, danoAtual, nivel + 1, estado, tipoAcaoDano);
		}
	}

	// ========== CRIAÇÃO DE EVENTO DE DANO ==========

	private DamageEvent criarEventoDano(double danoEstimado, String label, boolean isCritico, Personagem ator,
			Personagem alvo, Arma arma, AcaoMestreInput input, EstadoCombate estado, boolean isTiroEspecial,
			double modHab, ModoAtaqueArma modo) {
		java.util.function.Consumer<Double> onHit = (danoRealPosResolucao) -> {
			combatManager.getEffectProcessor().processarEfeitosOnHit(ator, alvo, arma, danoRealPosResolucao, estado,
					isTiroEspecial, modo);
			combatManager.getEffectProcessor().processarHooksDeSistema(ator, alvo, arma, input, danoRealPosResolucao,
					estado, modHab, isCritico);
			if (input != null && input.getHabilidade() != null) {
				input.getHabilidade().onAcerto(ator, alvo, estado, combatManager);
			}
		};

		return new DamageEvent(danoEstimado, label, isCritico, onHit);
	}

	// ========== ARREMESSO (PAREDE / SER VIVO) ==========

	/**
	 * Calcula o dano bruto de arremesso seguindo a fórmula de dano padrão do sistema,
	 * usando o HP do objeto arremessado como dano base da arma (dividido por 25 quando for ser vivo).
	 */
	public double calcularDanoArremessoBruto(Personagem ator, Personagem objetoArremessado,
			int rolagemForcaFinal, int rolagemForcaBruta, int tipoDadoForca, Personagem alvoImpacto) {
		if (ator == null || objetoArremessado == null) {
			return 0.0;
		}
		boolean ehObjetoOuParede = objetoArremessado instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
		double hpBase = Math.max(0.0, objetoArremessado.getVidaAtual());
		double danoBaseArmaEquivalente = ehObjetoOuParede ? hpBase : (hpBase / 25.0);

		double dano = danoBaseArmaEquivalente * (1.0 + (0.075 * Math.max(0, rolagemForcaFinal)));
		dano *= (1.0 + ator.getSortePercentual());
		dano *= Math.max(0.0, 1.0 + ator.getBonusDanoPercentual());
		dano *= getMultiplicadorDanoDominio(ator);

		if (tipoDadoForca > 0 && rolagemForcaBruta >= tipoDadoForca) {
			dano *= 1.25;
		}
		if (alvoImpacto != null) {
			dano *= LadinoUtils.getMultiplicadorDestruidorDeCampeoes(ator, alvoImpacto);
		}
		return Math.max(0.0, dano);
	}

	/** Calcula o dano líquido de arremesso contra um alvo específico após reduções de armadura/topor. */
	public double calcularDanoArremessoLiquido(Personagem ator, Personagem objetoArremessado,
			int rolagemForcaFinal, int rolagemForcaBruta, int tipoDadoForca,
			Personagem alvoImpacto, EstadoCombate estado) {
		double bruto = calcularDanoArremessoBruto(ator, objetoArremessado,
				rolagemForcaFinal, rolagemForcaBruta, tipoDadoForca, alvoImpacto);
		if (alvoImpacto == null) {
			return bruto;
		}
		return aplicarReducaoArmadura(bruto, ator, alvoImpacto, estado, null);
	}

	// ========== HELPERS ==========

	private List<Arma> resolverArmasDaAcao(Personagem ator, Arma armaFallback, Habilidade habilidade,
			AcaoMestreInput input) {
		List<Arma> armas = new ArrayList<>();
		if (habilidade == null && input != null) {
			armas.addAll(input.getArmasSelecionadas());
		} else if (ator != null) {
			armas.addAll(ator.getArmasEquipadas());
		}
		if (armas.isEmpty() && armaFallback != null) {
			armas.add(armaFallback);
		}
		armas.removeIf(arma -> arma == null);
		return armas;
	}

	private List<Arma> expandirArmasPorTicks(List<Arma> armas) {
		List<Arma> resultado = new ArrayList<>();
		for (Arma arma : armas) {
			for (int i = 0; i < Math.max(1, arma.getTicksDeDano()); i++) {
				resultado.add(arma);
			}
		}
		return resultado;
	}

	private boolean processarStealthInicial(Personagem ator) {
		if (ator.getEfeitosAtivos().containsKey(LadinoUtils.EFEITO_STEALTH)) {
			System.out.println(">>> " + ator.getNome() + " saiu do modo Stealth para atacar!");
			ator.removerEfeito(LadinoUtils.EFEITO_STEALTH);
			ator.recalcularAtributosEstatisticas();
			return true;
		}
		if (LadinoUtils.estaEmStealthV2(ator)) {
			System.out.println(">>> " + ator.getNome() + " ataca mantendo [Stealth V2]!");
			return true;
		}
		return false;
	}

	private double aplicarMitigacaoStealthV2(double danoBruto, Personagem alvo, boolean ataqueBasico,
			boolean golpePesado, boolean isCritico) {
		if (!LadinoUtils.estaEmStealthV2(alvo)) {
			return danoBruto;
		}
		boolean quebraComDano = (ataqueBasico && golpePesado) || (!ataqueBasico && isCritico);
		return quebraComDano ? danoBruto * 0.10 : 0.0;
	}

	// ========== RETALIAÇÃO (LADINO V2) ==========

	public void resolverRetaliacao(Personagem ator, List<Personagem> alvos, Habilidade habilidade,
			AcaoMestreInput input, EstadoCombate estado) {
		if (ator == null || alvos == null || alvos.isEmpty()) {
			return;
		}
		Personagem alvoPrincipal = alvos.get(0);
		if (!isAlvoValido(alvoPrincipal)) {
			return;
		}

		boolean estavaEmStealth = LadinoUtils.estaEmStealth(ator);
		processarStealthInicial(ator);

		double acumulado = LadinoUtils.obterAcumuladoRetaliacao(ator);
		double danoCalculado = acumulado * Math.max(0.0, 1.0 + ator.getBonusDanoPercentual())
				* getMultiplicadorDanoDominio(ator);
		if (estavaEmStealth) {
			danoCalculado *= 1.30;
		}

		Boolean criticoManual = input != null ? input.getCriticoManual() : null;
		boolean isCrit = criticoManual != null ? criticoManual : (Math.random() < ator.getTaxaCritica());
		if (isCrit) {
			danoCalculado *= (1.0 + ator.getDanoCritico());
		}

		danoCalculado *= LadinoUtils.getMultiplicadorDestruidorDeCampeoes(ator, alvoPrincipal);
		danoCalculado = aplicarMitigacaoStealthV2(danoCalculado, alvoPrincipal, false, false, isCrit);

		Arma armaPrincipal = ator.getArmaEquipada();
		double danoPrincipal = aplicarReducaoArmadura(danoCalculado, ator, alvoPrincipal, estado, armaPrincipal);
		double danoArea = Math.max(0.0, danoPrincipal * 0.25);

		Map<Personagem, List<DamageEvent>> matrizDeDanos = new LinkedHashMap<>();
		java.util.function.Consumer<Double> onHitPrincipal = (danoRealPosResolucao) -> {
			LadinoUtils.consumirRetaliacao(ator);
			LadinoUtils.empurrarAliadosNaEsfera(ator, alvoPrincipal, estado, combatManager);
			combatManager.getEffectProcessor().processarHooksDeSistema(ator, alvoPrincipal, armaPrincipal, input,
					danoRealPosResolucao, estado, 1.0, isCrit);
		};
		matrizDeDanos.put(alvoPrincipal,
				new ArrayList<>(List.of(new DamageEvent(danoPrincipal, "Retaliação", isCrit, onHitPrincipal))));

		for (Personagem vizinho : LadinoUtils.encontrarAlvosNaEsferaRetaliacao(ator, alvoPrincipal, estado, combatManager)) {
			boolean mesmoLado = ator.getFaccao() != null && ator.getFaccao().equals(vizinho.getFaccao());
			if (mesmoLado || !isAlvoValido(vizinho)) {
				continue;
			}
			double danoVizinho = aplicarMitigacaoStealthV2(danoArea, vizinho, false, false, false);
			matrizDeDanos.put(vizinho, new ArrayList<>(List.of(
					new DamageEvent(danoVizinho, "Onda Retaliação", false, null))));
		}

		if (getController() != null) {
			getController().abrirJanelaResolucao(ator, new ArrayList<>(matrizDeDanos.keySet()), habilidade, matrizDeDanos);
		} else {
			if (danoPrincipal > 0) {
				combatManager.getDamageApplicator().aplicarDanoAoAlvoResolvido(ator, alvoPrincipal, danoPrincipal,
						false, TipoAcao.HABILIDADE, estado, 0);
				onHitPrincipal.accept(danoPrincipal);
			} else {
				LadinoUtils.consumirRetaliacao(ator);
				LadinoUtils.empurrarAliadosNaEsfera(ator, alvoPrincipal, estado, combatManager);
			}
			for (Map.Entry<Personagem, List<DamageEvent>> entry : matrizDeDanos.entrySet()) {
				if (entry.getKey() == alvoPrincipal) {
					continue;
				}
				for (DamageEvent ev : entry.getValue()) {
					if (ev.getValorDano() > 0) {
						combatManager.getDamageApplicator().aplicarDanoAoAlvoResolvido(ator, entry.getKey(),
								ev.getValorDano(), false, TipoAcao.HABILIDADE, estado, 0);
					}
				}
			}
		}
	}

	private boolean processarTiroEspecial(Personagem ator) {
		if (ator.getEfeitosAtivos().containsKey("Tiro Especial")) {
			System.out.println(">>> ACERTO DE CONTAS (Tiro Especial) ATIVADO!");
			return true;
		}
		return false;
	}

	private String obterPrefixoArea(AcaoMestreInput input, int indiceImpacto) {
		if (input == null || input.getAreasSelecionadas().size() <= 1) {
			return "";
		}
		int numeroArea = input.getNumeroAreaDoImpacto(indiceImpacto);
		return numeroArea > 0 ? "Área " + numeroArea + " - " : "";
	}

	private void finalizarAcao(Personagem ator, boolean isTiroEspecial, List<Personagem> alvos) {
		if (isTiroEspecial) {
			System.out.println(">>> Tiro Especial consumido.");
			ator.removerEfeito("Tiro Especial");
			ator.recalcularAtributosEstatisticas();
		}
	}

	private boolean isAlvoValido(Personagem alvo) {
		if (alvo == null)
			return false;
		if (alvo.isAtivoNoCombate())
			return true;
		if (alvo instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel obj) {
			return obj.isIntacto();
		}
		if (alvo instanceof br.com.dantesrpg.model.elementos.BarreiraDominio barreira) {
			return barreira.isIntacta();
		}
		return false;
	}
}
