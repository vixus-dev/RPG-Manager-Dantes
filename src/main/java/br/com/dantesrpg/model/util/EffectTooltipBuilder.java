package br.com.dantesrpg.model.util;

import br.com.dantesrpg.model.Efeito;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Centraliza a construção de tooltips detalhados para todos os efeitos do jogo.
 */
public class EffectTooltipBuilder {

	private static final Map<String, String> DESCRICOES = new LinkedHashMap<>();
	private static final Map<String, String> NOMES_MODIFICADORES = new LinkedHashMap<>();

	static {
		// ===================== DESCRICOES DOS EFEITOS =====================

		// --- DoTs ---
		DESCRICOES.put("Toxina", "Veneno rápido que causa 50% do dano como dano contínuo a cada 50 TU.");
		DESCRICOES.put("Sangramento", "Ferida aberta que causa 25% do dano como dano contínuo a cada 100 TU.");
		DESCRICOES.put("Veneno", "Toxina persistente que causa 20% do dano como dano contínuo a cada 100 TU.");
		DESCRICOES.put("Queimação", "Chamas que causam 30% do dano como dano contínuo a cada 100 TU.");
		DESCRICOES.put("HellFire",
				"Fogo infernal devastador. Causa 15% do dano por tick e reduz a cura em +2% a cada tick (acumula).");
		DESCRICOES.put("Hemorragia",
				"Hemorragia grave que causa 2% da vida máxima por tick e reduz cura recebida em 30%.");
		DESCRICOES.put("Chama Divina",
				"Chamas divinas que causam 50% do dano contínuo por tick. Cada tick reduz a armadura em 20% e a cura em 50%.");

		// --- Debuffs CC ---
		DESCRICOES.put("Choque", "Sobrecarga elétrica que adiciona +20 TU ao alvo no momento da aplicação.");
		DESCRICOES.put("Pesadelo",
				"Só pode ser aplicado em alvos dormindo. Acorda o alvo e aumenta o dano recebido em 60%.");
		DESCRICOES.put("Sono",
				"Acumula sonolência. 5 acúmulos = Dormindo (300 TU). O alvo acorda após receber 2 ticks de dano.");
		DESCRICOES.put("STUN", "Atordoa o alvo, fazendo-o perder o próximo turno.");
		DESCRICOES.put("Imobilizado", "O alvo não pode se mover durante a duração do efeito.");
		DESCRICOES.put("Paleta Amarela", "A tinta amarela permanece por 100 TU e causa dano ao desaparecer.");
		DESCRICOES.put("Descolorido", "Recebe dano equivalente a 40% do golpe original a cada 50 TU.");
		DESCRICOES.put("Lento", "Retarda o alvo, aumentando o custo em TU de todas as habilidades em +30%.");
		DESCRICOES.put("Charm",
				"Acúmulos baseados em Carisma do atacante. Ao atingir 100 acúmulos, o alvo entra em transe por 100 TU.");

		// --- Debuffs de Redução de Cura ---
		DESCRICOES.put("Ruptura", "Reduz a cura recebida em 50% e enfraquece a defesa.");
		DESCRICOES.put("Dilaceramento", "Ferida profunda que reduz a cura recebida em 25%.");
		DESCRICOES.put("Corta Cura", "Reduz a cura recebida pelo alvo em 25%.");
		DESCRICOES.put("Corta Cura+", "Versão potente. Reduz a cura recebida pelo alvo em 40%.");
		DESCRICOES.put("Paleta Vermelha", "Reduz a cura recebida em 30% e a armadura bruta em duas vezes o dado de Inspiração.");

		// --- Outros Debuffs ---
		DESCRICOES.put("Marca do Deserto", "Marca mística que enfraquece o alvo.");
		DESCRICOES.put("Armadura Quebrada", "A armadura do alvo foi comprometida, reduzindo sua redução de dano em 30%.");
		DESCRICOES.put("Congelamento", "Acumula frio no alvo (+5 TU por aplicação). Ao atingir 5 acúmulos, congela o alvo.");
		DESCRICOES.put("Congelando", "Reduz a movimentação em 20% (fixo) e adiciona +2 TU por stack existente a cada novo acúmulo. Com 5 stacks congela o alvo (Congelado) e continua acumulando.");
		DESCRICOES.put("Congelado", "Alvo congelado: reduz armadura em 30% e dano causado em 20%.");
		DESCRICOES.put("Ljósstígur", "Reduz a armadura em 5% e a cura recebida em 5% por acúmulo. Com 5+ acúmulos, queima o alvo a cada 25 TU com 20% do dano da arma.");
		DESCRICOES.put("Bifrost (ativa)", "Bifröst canalizada: +20% de dano e +1 de alcance na arma, aplica Ljósstígur e libera habilidades da Bifröst.");
		DESCRICOES.put("Presságio",
				"Reduz a armadura em 5 pontos (máx. 100) e aumenta a cura recebida em 0,5% (máx. +50%) por acúmulo. Golpes do Vampiro V2 contra alvos com Sangramento curam 3% do dano por acúmulo.");
		DESCRICOES.put("Forma de Cobra",
				"Transformação vampírica ativa. Reduz o dano causado e concede efeitos ao acertar ataques.");
		DESCRICOES.put("Maldição de Coral",
				"Um coral infernal bloqueia uma habilidade ativa aleatória. Um novo acerto renova a duração e sorteia novamente.");
		DESCRICOES.put("Peso dos Pecados",
				"Reduz a redução de dano do jogador em uma porcentagem igual ao seu Pecado enquanto o efeito de Heresia estiver ativo.");

		// --- Buffs de Status ---
		DESCRICOES.put("Força Ampliada (+20% Dano)", "Amplia a força, concedendo +20% de dano em todos os ataques.");
		DESCRICOES.put("Força Ampliada V2 (+40% Dano)",
				"Amplia enormemente a força, concedendo +40% de dano em todos os ataques.");
		DESCRICOES.put("Escudo Divino (+Armadura)", "Proteção divina que aumenta a armadura total.");
		DESCRICOES.put("Shield",
				"Reduz 99% do dano recebido (atravessado por penetração de armadura e DoTs), protege contra reduções de defesa e impede morte enquanto ativo. Removido por golpe crítico.");
		DESCRICOES.put("Velocidade (+Movimento)", "Aumenta a velocidade de movimento em +2 casas.");

		// --- Buffs de Classe ---
		DESCRICOES.put("Stealth",
				"O personagem está invisível. Não pode ser alvo de ataques diretos. Quebra ao atacar.");
		DESCRICOES.put("Stealth V2",
				"Invisível no tabuleiro até o seu turno. Só desaparece após ser atingido por um golpe. Ignora golpes comuns; recebe 10% do dano em golpes pesados ou críticos de habilidade (mitigado por armadura).");
		DESCRICOES.put("Dor Compartilhada",
				"Durante 300 TU, todos os ticks de golpes causam 10% do dano de volta ao usuário. Ao encerrar, concede [Retaliação].");
		DESCRICOES.put("Retaliação",
				"Permite usar a habilidade Retaliação com o acumulado de Dor Compartilhada. Bloqueia Dor Compartilhada até sair.");
		DESCRICOES.put("Bênção da Vigília", "Bênção sagrada que concede +20 de armadura total.");
		DESCRICOES.put("Tiro Especial", "Prepara um tiro potencializado com efeito especial no próximo ataque.");
		DESCRICOES.put("Combo!", "Cada golpe original gera uma cópia de 30% de dano.");
		DESCRICOES.put("Overpunch", "Cada tick original que acerta concede um acúmulo. Somente o primeiro tick que causa dano na ação gera uma cópia de 30% por acúmulo, mesmo com múltiplos alvos. Dura 400 TU.");
		DESCRICOES.put("Restrição Celestial",
				"Selo celestial que restringe o alvo, impedindo ações específicas.");
		DESCRICOES.put("Guardião",
				"Postura defensiva. O personagem protege aliados adjacentes, interceptando ataques.");
		DESCRICOES.put("Escudo do Campeão", "Escudo heróico que concede +20 de armadura total.");

		// --- Efeitos de Combate (CombatManager) ---
		DESCRICOES.put("Vento Congelante", "Rajada congelante que retarda o alvo.");
		DESCRICOES.put("Controle Mental", "O alvo está sob controle mental e age contra seus aliados.");
		DESCRICOES.put("Bênção da Justiça", "Aura de justiça que fortalece aliados próximos com bônus de dano e defesa.");
		DESCRICOES.put("O Vazio", "Aura opressora que enfraquece todos próximos, reduzindo seus atributos.");
		DESCRICOES.put("Ringue da Vontade",
				"Campo de combate 7x7 fechado (400 TU). Ninguém entra ou sai. Passivas do Punho Infinito amplificadas dentro da área.");
		DESCRICOES.put("Cerca Elétrica",
				"Campo de contenção 5x5 ativo por 500 TU. Aliados recuperam 10% de HP máximo e 1 MP a cada 100 TU; inimigos recebem Choque de +5 TU.");
		DESCRICOES.put("Restauração da Cerca Elétrica",
				"O personagem está dentro da Cerca Elétrica e receberá 10% de HP máximo e 1 MP a cada 100 TU.");
		DESCRICOES.put("Supressão da Cerca Elétrica",
				"Dentro da Cerca Elétrica, o dano causado é reduzido em 25%.");
		DESCRICOES.put("Modo Engaged", "Modo de combate engajado. Modificadores aumentados pela arma.");
		DESCRICOES.put("Dormindo", "O alvo está dormindo. Ações bloqueadas por 300 TU. Acorda após 2 ticks de dano.");

		// --- Efeitos de Fantasmas Nobres ---
		DESCRICOES.put("Domínio: Idle Death Gamble (Preparando)",
				"Preparando o domínio. Apostas estão sendo calculadas...");
		DESCRICOES.put("Domínio: Idle Death Gamble",
				"Domínio 7x7 ativo (300 TU). -50% dano e -25% custo TU dentro da área. Cada ação rola 3 dados — trinca ou 6+ estrelas = JACKPOT!");
		DESCRICOES.put("JACKPOT!", "JACKPOT! Bônus massivo temporário após uma aposta vitoriosa.");
		DESCRICOES.put("Estrelas da Sorte", "Estrelas da sorte acumuladas. 6+ estrelas garantem JACKPOT na próxima aposta.");
		DESCRICOES.put("Modo Justiça",
				"Modo Justiça ativado! Aura que fortalece aliados e enfraquece inimigos próximos.");
		DESCRICOES.put("Vigília (Foco)", "Foco concentrado da Vigília. Bônus especial para o portador.");
		DESCRICOES.put("Ringue (Preparando)", "Preparando o Ringue da Vontade. O campo será selado em breve.");
		DESCRICOES.put("Despertar Divino", "Transformação ativa de Sarvant. Yaweh tem alcance 1, custo 120, escala com Inspiração, possui ataque alternativo em cone (100°, 1.2x dano, alcance 2), e chance de Chama Divina sobe para 40% contra qualquer inimigo.");
		DESCRICOES.put("Manto Divino", "Postura defensiva. O próximo teste de bloqueio é fortalecido em +2. Consumido após o uso.");

		// --- Efeitos Raciais ---
		DESCRICOES.put("Τέλεια αρμονία",
				"Harmonia Perfeita (Anjo Caído). Estado transcendente com bônus massivos a todos os atributos. Concede voo.");
		DESCRICOES.put("Voo", "O personagem está voando. Ignora terreno e obstáculos terrestres.");
		DESCRICOES.put("Estado Dourado", "Estado Dourado (Elfo). Momento de poder concentrado.");
		DESCRICOES.put("Ascensão", "Ascensão (Meio Anjo). Forma angelical com atributos amplificados.");
		DESCRICOES.put("Sobrecarga Demoníaca",
				"Explosão momentânea de poder demoníaco. Bônus temporário de atributos.");
		DESCRICOES.put("Forma Demoníaca",
				"Transformação demoníaca completa. Atributos massivamente amplificados enquanto durar.");
		DESCRICOES.put("Empréstimo", "Empréstimo de vida (Humano). Vida negativa temporária que precisa ser paga.");
		DESCRICOES.put("Contrato de Vida",
				"Contrato de Vida (Humano). Parte da vida máxima está comprometida pela dívida.");
		DESCRICOES.put("Forma Lupina",
				"Transformação em lobo. Atributos físicos amplificados, instintos aguçados.");
		DESCRICOES.put("Furia do Orc",
				"Concede +2,5% de Dano Crítico por acúmulo até o fim do combate. A cada 5 acúmulos, causa 20% do dano total em todas as tiles adjacentes (+20% a cada 5 acúmulos), ignorando aliados.");

		// --- Efeitos de Habilidades de Classe ---
		DESCRICOES.put("Poder das Sombras", "Sombra invocada recebe bônus de poder temporário.");
		DESCRICOES.put("Monarca das Sombras", "O invocador é fortalecido por suas sombras. Bônus enquanto elas existirem.");
		DESCRICOES.put("Maldição Umbraum", "Maldição sombria que causa dano contínuo ao alvo.");
		DESCRICOES.put("Angry Again", "Fúria renovada! Bônus de dano temporário após receber dano.");
		DESCRICOES.put("Ouvidos Sangrando", "O alvo está atordoado pelo som. Atributos reduzidos.");
		DESCRICOES.put("Grito de Guerra", "Grito inspirador que concede bônus de dano a aliados próximos.");
		DESCRICOES.put("Tecnica de Amplificação", "Amplificação mágica. Bônus temporário de poder.");
		DESCRICOES.put("Campo De Força", "Barreira mágica que absorve dano como escudo.");
		DESCRICOES.put("Barreira de Mana", "Escudo de mana que absorve dano.");
		DESCRICOES.put("Marca do Deserto", "Marca mística do deserto. Enfraquece o alvo marcado.");
		DESCRICOES.put("Sussurro Sombrio", "Concede 25% de chance de agir novamente após o turno.");
		DESCRICOES.put("Seek and Destroy", "Alvo localizado! Bônus de dano contra o inimigo marcado.");
		DESCRICOES.put("Adaptando", "Adaptação em progresso. Modificadores sendo ajustados continuamente.");
		DESCRICOES.put("Enfraquecido (-30%)", "O alvo foi enfraquecido. Redução de dano em 30%.");
		DESCRICOES.put("ruptura+", "Ruptura severa. Redução de armadura e cura do alvo.");
		DESCRICOES.put("Drenagem de Efeitos", "Efeitos drenados do inimigo convertidos em bônus para o usuário.");
		DESCRICOES.put("Aura do Zero", "Aura opressora do Zero. Enfraquece todos ao redor.");

		// ===================== NOMES LEGÍVEIS DOS MODIFICADORES =====================
		NOMES_MODIFICADORES.put("DANO_BONUS_PERCENTUAL", "Dano Bônus");
		NOMES_MODIFICADORES.put("ARMADURA_TOTAL", "Armadura");
		NOMES_MODIFICADORES.put("BONUS_ARMADURA_PERCENTUAL", "Bônus de Armadura");
		NOMES_MODIFICADORES.put("MOVIMENTO", "Movimento");
		NOMES_MODIFICADORES.put("MOVIMENTO_PERCENTUAL", "Movimento (%)");
		NOMES_MODIFICADORES.put("REDUCAO_CURA", "Redução de Cura");
		NOMES_MODIFICADORES.put("REDUCAO_DANO_MODIFICADOR", "Redução de Dano");
		NOMES_MODIFICADORES.put("PERCENTUAL_HP_MAX", "% Vida Máx/tick");
		NOMES_MODIFICADORES.put("CUSTO_TU_PERCENTUAL", "Custo de TU Extra");
		NOMES_MODIFICADORES.put("FORCA", "Força");
		NOMES_MODIFICADORES.put("DESTREZA", "Destreza");
		NOMES_MODIFICADORES.put("INTELIGENCIA", "Inteligência");
		NOMES_MODIFICADORES.put("CONSTITUICAO", "Constituição");
		NOMES_MODIFICADORES.put("CARISMA", "Carisma");
		NOMES_MODIFICADORES.put("TAXA_CRITICA", "Taxa Crítica");
		NOMES_MODIFICADORES.put("DANO_CRITICO", "Dano Crítico");
	}

	/**
	 * Constrói um tooltip completo e detalhado para um efeito.
	 */
	public static String buildTooltip(Efeito efeito) {
		if (efeito == null)
			return "";

		StringBuilder sb = new StringBuilder();

		// === NOME + TIPO ===
		String tipoLabel;
		switch (efeito.getTipo()) {
		case BUFF:
			tipoLabel = "BUFF";
			break;
		case DEBUFF:
			tipoLabel = "DEBUFF";
			break;
		case DOT:
			tipoLabel = "DANO CONTÍNUO";
			break;
		default:
			tipoLabel = "EFEITO";
		}
		sb.append("【").append(efeito.getNome()).append("】 — ").append(tipoLabel).append("\n");

		// === DESCRIÇÃO ===
		String descricao = getDescricao(efeito.getNome());
		if (descricao != null) {
			sb.append(descricao).append("\n");
		}

		sb.append("─────────────────────\n");

		// === DURAÇÃO ===
		if (CorrupcaoUtils.NOME.equals(efeito.getNome())) {
			sb.append("Raro • Duração indeterminada; persiste após combate. Só o mestre remove.\n")
					.append("Cada 20: -50 pontos de armadura (pode ficar negativa), +30% dano e -1 MP máximo.\n")
					.append("Armadura comprometida: -").append(CorrupcaoUtils.getReducaoArmadura(efeito.getStacks())).append(" pontos.\n")
					.append("40+: +1 alcance de ataques e -1 movimento.\n")
					.append("Atributos (mín. 1): 50: -1; 60: -2; 70: -3; 80: -5; 90: -8.\n")
					.append("100: perde uma vida e volta a 50; bônus e penalidades são recalculados.\n");
		} else if (efeito.getDuracaoTUInicial() >= 99999) {
			sb.append("Duração: Permanente (por acúmulo)\n");
		} else {
			sb.append("Duração: ").append(efeito.getDuracaoTURestante()).append(" / ")
					.append(efeito.getDuracaoTUInicial()).append(" TU\n");
		}

		// === STACKS ===
		if (efeito.getStacks() > 0) {
			sb.append("Acúmulos: ").append(efeito.getStacks()).append("\n");
		}

		// === DANO POR TICK ===
		if (efeito.getDanoPorTick() > 0) {
			sb.append("Dano/Tick: ").append(efeito.getDanoPorTick());
			if (efeito.getIntervaloTickTU() > 0) {
				sb.append(" a cada ").append(efeito.getIntervaloTickTU()).append(" TU");
			}
			sb.append("\n");

			// Ticks restantes
			if (efeito.getIntervaloTickTU() > 0) {
				int ticksRestantes = efeito.getDuracaoTURestante() / efeito.getIntervaloTickTU();
				int danoTotalRestante = ticksRestantes * efeito.getDanoPorTick();
				sb.append("Ticks restantes: ").append(ticksRestantes);
				sb.append(" (≈").append(danoTotalRestante).append(" dano total)\n");
			}
		}

		// === MODIFICADORES ===
		if (efeito.getModificadores() != null && !efeito.getModificadores().isEmpty()) {
			for (Map.Entry<String, Double> mod : efeito.getModificadores().entrySet()) {
				String nomeModificador = NOMES_MODIFICADORES.getOrDefault(mod.getKey(), mod.getKey());
				double valor = mod.getValue();

				sb.append("• ").append(nomeModificador).append(": ");

				// Formatação inteligente
				if (mod.getKey().contains("PERCENTUAL") || mod.getKey().contains("REDUCAO")
						|| mod.getKey().contains("TAXA") || mod.getKey().contains("BONUS_PERCENTUAL")
						|| mod.getKey().equals("DANO_CRITICO")) {
					// Valores percentuais
					double pct = valor * 100.0;
					if (Math.abs(pct - Math.round(pct)) > 0.01) {
						sb.append(String.format(java.util.Locale.US, "%+.1f%%", pct));
					} else {
						int pctInt = (int) Math.round(pct);
						sb.append(pctInt > 0 ? "+" : "").append(pctInt).append("%");
					}
				} else {
					// Valores absolutos
					int intVal = (int) valor;
					sb.append(intVal > 0 ? "+" : "").append(intVal);
				}
				sb.append("\n");
			}
		}

		return sb.toString().trim();
	}

	/**
	 * Busca a descrição do efeito pelo nome, com fallback para nomes parciais.
	 */
	private static String getDescricao(String nomeEfeito) {
		if (nomeEfeito == null)
			return null;

		// Busca direta
		if (DESCRICOES.containsKey(nomeEfeito))
			return DESCRICOES.get(nomeEfeito);

		// Busca parcial (para efeitos com prefixo como "CD:NomeHabilidade")
		if (nomeEfeito.startsWith("CD:")) {
			return "Cooldown da habilidade " + nomeEfeito.substring(3).trim() + ".";
		}

		// Busca por substring
		for (Map.Entry<String, String> entry : DESCRICOES.entrySet()) {
			if (nomeEfeito.contains(entry.getKey()) || entry.getKey().contains(nomeEfeito)) {
				return entry.getValue();
			}
		}

		return null;
	}
}
