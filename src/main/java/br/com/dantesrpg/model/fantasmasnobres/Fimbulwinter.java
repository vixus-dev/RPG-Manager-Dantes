package br.com.dantesrpg.model.fantasmasnobres;

import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.FantasmaNobre;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.habilidades.RagnarokDoNorte;

import java.util.List;
import java.util.Map;

/**
 * Fantasma Nobre de Brunhilda — "Fimbulwinter".
 *
 * Custo: 2 mana, 50 TU. Cooldown: 1000 TU.
 *
 * Ao ativar, começa a preparar para que no próximo turno abra um domínio 7x7 por 600 TU.
 * Aliados no domínio: +50 de armadura, +25% de bônus de dano.
 * Inimigos no domínio: +20 TU após cada ação de Brunhilda, -20% de cura e 1 stack de Congelamento a cada 100 TU.
 * Quando faltarem 100 ou menos TU para o domínio acabar, Brunhilda ganha a habilidade temporária Ragnarok do Norte.
 */
public class Fimbulwinter extends FantasmaNobre {

	public static final String ID_DOMINIO = "fimbulwinter_brunhilda";
	public static final String EFEITO_FIMBULWINTER = "Fimbulwinter";
	public static final String EFEITO_CONGELAMENTO = "Congelamento";
	public static final String EFEITO_CONGELANDO = "Congelando";
	public static final String EFEITO_CONGELADO = "Congelado";
	public static final String PROP_NEVE_TU = "NEVE_FIMBULWINTER_TU";
	public static final int NIVEL_EVOLUCAO = 10;
	public static final int TAMANHO_BASE = 7;
	public static final int TAMANHO_EVOLUIDO = 11;
	public static final int INTERVALO_NEVE_CONGELANDO_TU = 50;
	public static final int TU_POR_STACK_EXISTENTE_CONGELANDO = 2;
	public static final double REDUCAO_MOVIMENTO_CONGELANDO = -0.20;

	private boolean evoluido;

	public static boolean isEvoluido(Personagem conjurador) {
		return conjurador != null && conjurador.getNivel() >= NIVEL_EVOLUCAO;
	}

	public static int getTamanhoArea(Personagem conjurador) {
		return isEvoluido(conjurador) ? TAMANHO_EVOLUIDO : TAMANHO_BASE;
	}

	@Override
	public String getNome() {
		return "Fimbulwinter";
	}

	@Override
	public String getDescricao() {
		if (evoluido) {
			return "Prepara por 1 turno. Abre um domínio irrestrito 11x11 aplicando sobreposição de neve em todas as tiles por 600 TU. "
					+ "Aliados no domínio ganham +50 armadura e +25% bônus de dano. "
					+ "Inimigos ganham +20 TU após cada ação do usuário, recebem -20% de cura e 1 stack de Congelando a cada 50 TU na neve. "
					+ "Blocos de gelo arremessados aplicam Congelamento nos alvos acertados. "
					+ "Quando restarem <=100 TU, concede Ragnarok do Norte (Evoluída).";
		}
		return "Prepara por 1 turno. Abre um domínio 7x7 de gelo por 600 TU. "
				+ "Aliados no domínio ganham +50 armadura e +25% bônus de dano. "
				+ "Inimigos ganham +20 TU após cada ação do usuário, recebem -20% de cura e 1 stack de Congelamento a cada 100 TU. "
				+ "Quando restarem <=100 TU, concede a habilidade temporária Ragnarok do Norte.";
	}

	@Override
	public int getCustoMana() {
		return 2;
	}

	@Override
	public int getCustoTU() {
		return 50;
	}

	@Override
	public int getCooldownTU() {
		return 1000;
	}

	@Override
	public TipoAlvo getTipoAlvo() {
		return TipoAlvo.SI_MESMO;
	}

	@Override
	public int getTamanhoArea() {
		return evoluido ? TAMANHO_EVOLUIDO : TAMANHO_BASE;
	}

	@Override
	public int getNumeroDeAlvos() {
		return 0;
	}

	@Override
	public void onCombatStart(Personagem conjurador, EstadoCombate estado, CombatManager manager) {
		this.evoluido = isEvoluido(conjurador);
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado,
			AcaoMestreInput input, CombatManager manager) {
		this.evoluido = isEvoluido(conjurador);
		System.out.println(">>> " + conjurador.getNome() + " prepara o FANTASMA NOBRE: FIMBULWINTER"
				+ (this.evoluido ? " (EVOLUÍDO - 11x11 IRRESTRITO)!" : "!"));

		Efeito preparando = new Efeito("Fimbulwinter (Preparando)", TipoEfeito.BUFF, 9999, Map.of(), 0, 0);
		conjurador.adicionarEfeito(preparando);
		conjurador.recalcularAtributosEstatisticas();
	}

	@Override
	public void onTurnStart(Personagem conjurador, EstadoCombate estado, CombatManager manager) {
		this.evoluido = isEvoluido(conjurador);
		Efeito fimbul = conjurador.getEfeitosAtivos().get("Fimbulwinter");
		if (fimbul != null) {
			int tuRestante = fimbul.getDuracaoTURestante();
			if (tuRestante <= 100) {
				boolean jaTem = conjurador.getHabilidadesExtras().stream()
						.anyMatch(h -> h.getNome().equalsIgnoreCase("Ragnarok do Norte"));
				if (!jaTem) {
					conjurador.adicionarHabilidadeExtra(new RagnarokDoNorte(this.evoluido));
					System.out.println(">>> Ragnarok do Norte: Brunhilda recebe a habilidade temporária (" + tuRestante + " TU restantes de domínio).");
					if (manager != null && manager.getMainController() != null) {
						manager.getMainController().atualizarInterfaceTotal();
					}
				}
			}
		}
	}

	@Override
	public void onCriticalHit(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {
		if (isEvoluido(conjurador)) {
			return;
		}
		if (conjurador != null && conjurador.getUltimaHabilidadeUsada() != null
				&& "Ragnarok do Norte".equalsIgnoreCase(conjurador.getUltimaHabilidadeUsada().getNome())) {
			Efeito hemorragia = br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito("Hemorragia", 0, 0);
			if (manager != null) {
				manager.getEffectProcessor().aplicarEfeito(alvo, hemorragia);
			} else {
				alvo.adicionarEfeito(hemorragia);
			}
			System.out.println(">>> Ragnarok do Norte: Dano Crítico! Hemorragia aplicada em " + alvo.getNome());
		}
	}

	public static void reverterFimbulwinter(Personagem p) {
		System.out.println(">>> Fimbulwinter: O domínio se dissipou.");
		p.removerHabilidadeExtraPorNome("Ragnarok do Norte");
		p.removerEfeito("Fimbulwinter");
		p.recalcularAtributosEstatisticas();
	}

	public static void aplicarCongelamento(Personagem alvo, CombatManager manager, int quantidade) {
		if (alvo == null) return;
		if (alvo.getEfeitosAtivos().containsKey("Congelado")) {
			return;
		}

		Efeito congelamento = alvo.getEfeitosAtivos().get("Congelamento");
		int stacks = quantidade;
		if (congelamento != null) {
			stacks = congelamento.getStacks() + quantidade;
		}

		// "cada stack aumenta o TU do alvo em +5 e reseta a duração"
		alvo.setContadorTU(alvo.getContadorTU() + (5 * quantidade));
		System.out.println(">>> Congelamento em " + alvo.getNome() + ": +" + (5 * quantidade) + " TU. Stacks atuais: " + stacks);

		if (stacks >= 5) {
			alvo.removerEfeito("Congelamento");
			Efeito congelado = br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito("Congelado", 600, 0);
			if (manager != null && manager.getEffectProcessor() != null) {
				manager.getEffectProcessor().aplicarEfeito(alvo, congelado);
			} else {
				alvo.adicionarEfeito(congelado);
			}
			System.out.println(">>> " + alvo.getNome() + " fica CONGELADO por 600 TU!");
		} else {
			if (congelamento == null) {
				congelamento = br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito("Congelamento", 1000, 0);
				congelamento.setStacks(stacks);
				if (manager != null && manager.getEffectProcessor() != null) {
					manager.getEffectProcessor().aplicarEfeito(alvo, congelamento);
				} else {
					alvo.adicionarEfeito(congelamento);
				}
			} else {
				congelamento.setStacks(stacks);
				congelamento.setDuracaoTURestante(1000); // Reseta a duração
			}
		}
		alvo.recalcularAtributosEstatisticas();
	}

	/**
	 * Aplica acúmulos de "Congelando" (melhoria de Congelamento do Fimbulwinter nível 10):
	 * - Ao adicionar cada stack, soma +2 TU por stack existente (ex.: 8 stacks -> ao receber o 9º, +16 TU).
	 * - Ao atingir 5 stacks pela primeira vez, aplica "Congelado" (600 TU), mas "Congelando" permanece e continua acumulando.
	 * - Enquanto "Congelando" estiver ativo, reduz a movimentação em 20% (fixo).
	 */
	public static void aplicarCongelando(Personagem alvo, CombatManager manager, int quantidade) {
		if (alvo == null || quantidade <= 0) {
			return;
		}
		if (alvo.isProtagonista()) {
			System.out.println(">>> PROTAGONISTA: " + alvo.getNome() + " ignorou o efeito ruim " + EFEITO_CONGELANDO);
			return;
		}

		Efeito congelando = alvo.getEfeitosAtivos().get(EFEITO_CONGELANDO);
		int stacksAntes = (congelando != null) ? Math.max(0, congelando.getStacks()) : 0;

		int tuAdicional = 0;
		for (int i = 0; i < quantidade; i++) {
			int stacksExistentes = stacksAntes + i;
			tuAdicional += TU_POR_STACK_EXISTENTE_CONGELANDO * stacksExistentes;
		}
		int novosStacks = stacksAntes + quantidade;

		if (tuAdicional > 0) {
			alvo.setContadorTU(alvo.getContadorTU() + tuAdicional);
		}
		System.out.println(">>> Congelando em " + alvo.getNome() + ": +" + tuAdicional
				+ " TU. Stacks atuais: " + novosStacks);

		if (congelando == null) {
			congelando = br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito(EFEITO_CONGELANDO, 1000, 0);
			congelando.setStacks(novosStacks);
			if (manager != null && manager.getEffectProcessor() != null) {
				manager.getEffectProcessor().aplicarEfeito(alvo, congelando);
			} else {
				alvo.adicionarEfeito(congelando);
			}
		} else {
			congelando.setStacks(novosStacks);
			congelando.setDuracaoTURestante(1000);
			if (congelando.getModificadores() == null) {
				congelando.setModificadores(new java.util.HashMap<>());
			}
			congelando.getModificadores().put("MOVIMENTO_PERCENTUAL", REDUCAO_MOVIMENTO_CONGELANDO);
		}

		if (stacksAntes < 5 && novosStacks >= 5) {
			Efeito congelado = br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito(EFEITO_CONGELADO, 600, 0);
			if (manager != null && manager.getEffectProcessor() != null) {
				manager.getEffectProcessor().aplicarEfeito(alvo, congelado);
			} else {
				alvo.adicionarEfeito(congelado);
			}
			System.out.println(">>> " + alvo.getNome() + " fica CONGELADO por 600 TU!");
		}

		alvo.recalcularAtributosEstatisticas();
	}
}
