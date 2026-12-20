package br.com.dantesrpg.model;

import br.com.dantesrpg.model.items.equipamentos.Amuleto;
import br.com.dantesrpg.model.items.equipamentos.HabilidadesEquipamento;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.Armadura;
import br.com.dantesrpg.model.classes.Alquimista;
import br.com.dantesrpg.model.classes.Feiticeiro;
import br.com.dantesrpg.model.classes.Invocador;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.PesoEntidade;
import br.com.dantesrpg.model.habilidades.HabilidadeFactory;
import br.com.dantesrpg.model.personagem.PersonagemEffects;
import br.com.dantesrpg.model.personagem.PersonagemHealth;
import br.com.dantesrpg.model.racas.HalfAngel;
import br.com.dantesrpg.model.racas.HalfDemon;
import br.com.dantesrpg.model.racas.Humano;
import br.com.dantesrpg.model.racas.Marionette;
import br.com.dantesrpg.model.items.equipamentos.ArmaduraUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.LinkedList;
import java.util.Queue;

public class Personagem {
	private static final String PREFIXO_HABILIDADE_BLOQUEADA_CORAL = "HABILIDADE_BLOQUEADA_CORAL:";
	private static final double MULTIPLICADOR_VIDA_RADIANTE = 5.0;
	private static final double MULTIPLICADOR_DANO_RADIANTE = 1.5;
	private static final double REDUCAO_TU_RADIANTE = 0.15;

	// === IDENTIFICAÇÃO ===
	private String nome;
	private Raça raca;
	private Classe classe;

	private int nivel;
	private int experiencia;
	private int placarIniciativa;
	private int iniciativaBase;
	private double vidaMaximaBase;
	private int pontosParaDistribuir;

	private int xpReward = 0;
	private int xpAtual = 0;
	private int grau = 0;

	// === ATRIBUTOS S.P.E.C.I.A.L.I.S.T. ===
	private Map<Atributo, Integer> atributosBase;
	private Map<Atributo, Integer> atributosFinais;

	// === STATUS DE COMBATE PRINCIPAIS ===
	private double vidaAtual;
	private double vidaMaxima;
	private double manaAtual;
	private double manaMaxima;
	private int contadorTU;
	private double escudoNormalAtual;
	private double escudoNormalMaximo;
	private double escudoSangueAtual;
	private double escudoSangueMaximo;
	private double escudoDivinoAtual;
	private double escudoDivinoMaximo;
	private double escudoInfernalAtual = 0.0;
	private int armaduraNatural;
	private int armaduraTotal;
	private double reducaoDanoArmadura;

	// === ESTATÍSTICAS DERIVADAS ===
	private int movimento;
	private double taxaCritica;
	private double danoCritico;
	private double reducaoDanoTopor;
	private double reducaoDoTTopor;
	private double bonusDanoPercentual;
	private double multiplicadorDanoCausado = 1.0;
	private double poolRegeneracao = 0.0;
	private double reducaoCuraPercentual = 0.0;
	private double manaMaximaBase = 6.0;
	private int pecado = 0;
	private int vidas = 0;

	// === EQUIPAMENTO ===
	private Arma armaEquipada;
	private List<Arma> armasEquipadas = new ArrayList<>();
	private int wieldingMaximo = 2;
	private Armadura armaduraEquipada;
	private Amuleto amuleto1;
	private Amuleto amuleto2;

	// === HABILIDADES E MAGIAS ===
	private List<Habilidade> habilidadesDeClasse;
	private List<Habilidade> habilidadesExtras = new ArrayList<>();
	private Map<String, Habilidade> habilidadesNaturais = Map.of();
	private Set<String> tagsCriatura = Set.of();
	private Queue<DanoSofrido> historicoDano = new LinkedList<>();
	private FantasmaNobre fantasmaNobre;

	// === INVENTÁRIO E RECURSOS ===
	private Inventario inventario;

	// === GERENCIAMENTO DE EFEITOS ===
	private Map<String, Efeito> efeitosAtivos;

	// === COORDENADAS PARA O MAPA ===
	private int posX = 0;
	private int posY = 0;
	private int movimentoRestanteTurno;
	private int oxigenio = 100;
	private boolean fugiu = false;
	private String faccao;
	private String andar = "Não informado";
	private String jsonFileName;
	private String nomeBaseImagem;
	private String bestiarioId;
	private int segmentosVida = 0;
	private int tamanhoX = 1;
	private int tamanhoY = 1;
	private double altura = 0.0;
	private double direcaoMapa = 0.0;
	private boolean direcaoDefinida = false;

	// === CLONES/INVOCAÇÕES ===
	private Personagem mestreInvocador;
	private List<Personagem> clonesAtivos = new ArrayList<>();
	private boolean isClone = false;
	private Personagem criador = null;
	private Habilidade ultimaHabilidadeUsada = null;

	// === FLAGS DE COMBATE ===
	private boolean isProtagonista = false;
	private boolean isAusente = false;
	private boolean poderoso = false;
	private boolean radiante = false;
	private List<String> propriedades = new ArrayList<>();

	// === EMPUXO (KNOCKBACK) ===
	/** Peso da entidade, usado para resistir ao empuxo. Padrão: MEDIO_PADRAO. */
	private PesoEntidade pesoEntidade = PesoEntidade.MEDIO_PADRAO;

	// === CONTRATOS DE VIDA ===
	/** Lista FIFO de contratos de vida de qualquer fonte (racial, skill, boss). */
	private List<br.com.dantesrpg.model.util.ContratoDeVida> contratosDeVida = new ArrayList<>();

	// === MALDIÇÕES ===
	/** Lista de maldições ativas no personagem. */
	private List<br.com.dantesrpg.model.util.Maldicao> maldicoes = new ArrayList<>();

	// === SUBSISTEMAS (transient — não serializados pelo Gson) ===
	private transient PersonagemEffects effectsManager;
	private transient PersonagemHealth healthManager;

	public List<br.com.dantesrpg.model.util.ContratoDeVida> getContratosDeVida() {
		if (contratosDeVida == null) {
			contratosDeVida = new ArrayList<>();
		}
		return contratosDeVida;
	}

	public List<br.com.dantesrpg.model.util.Maldicao> getMaldicoes() {
		if (maldicoes == null) {
			maldicoes = new ArrayList<>();
		}
		return maldicoes;
	}

	// ========== CONSTRUTORES ==========

	public Personagem() {
		this.nome = "Dummy";
		this.atributosBase = new EnumMap<>(Atributo.class);
		for (br.com.dantesrpg.model.enums.Atributo a : br.com.dantesrpg.model.enums.Atributo.values()) {
			this.atributosBase.put(a, 10);
		}
		this.efeitosAtivos = new HashMap<>();
		this.habilidadesDeClasse = new ArrayList<>();
		this.inventario = new Inventario();
		this.escudoNormalAtual = 0.0;
		this.escudoNormalMaximo = 0.0;
		this.escudoSangueAtual = 0.0;
		this.escudoSangueMaximo = 0.0;
		this.escudoDivinoAtual = 0.0;
		this.escudoDivinoMaximo = 0.0;
		this.vidaMaximaBase = 100.0;
		this.iniciativaBase = 10;
		this.vidaMaxima = 100.0;
		this.vidaAtual = 100.0;
		this.manaMaximaBase = 10;
		this.manaMaxima = 10;
		this.manaAtual = 10;
	}

	public Personagem(String nome, Raça raca, Classe classe, int nivel, Map<Atributo, Integer> atributosBase,
			double vidaMaximaBase, int iniciativaBase) {
		this.nome = nome;
		this.raca = raca;
		this.classe = classe;
		this.nivel = nivel;
		this.experiencia = 0;
		this.atributosBase = atributosBase;
		this.efeitosAtivos = new HashMap<>();
		this.habilidadesDeClasse = new ArrayList<>();
		this.inventario = new Inventario();
		this.fantasmaNobre = null;
		this.escudoNormalAtual = 0.0;
		this.escudoNormalMaximo = 0.0;
		this.escudoSangueAtual = 0.0;
		this.escudoSangueMaximo = 0.0;
		this.escudoDivinoAtual = 0.0;
		this.escudoDivinoMaximo = 0.0;
		this.vidaMaximaBase = vidaMaximaBase;
		this.iniciativaBase = iniciativaBase;

		if (this.classe != null && this.classe.getHabilidades(this) != null) {
			this.habilidadesDeClasse.addAll(this.classe.getHabilidades(this));
		}

		if (this.raca != null && this.raca.getRacialAbilities(this) != null) {
			this.habilidadesDeClasse.addAll(this.raca.getRacialAbilities(this));
		}

		recalcularAtributosEstatisticas();
		this.vidaAtual = this.vidaMaxima;
		this.manaAtual = this.manaMaxima;
		this.contadorTU = 0;
	}

	// ========== GETTERS DOS SUBSISTEMAS (lazy init para compatibilidade Gson) ==========

	public PersonagemEffects getEffectsManager() {
		if (effectsManager == null) {
			effectsManager = new PersonagemEffects(this);
		}
		return effectsManager;
	}

	public PersonagemHealth getHealthManager() {
		if (healthManager == null) {
			healthManager = new PersonagemHealth(this);
		}
		return healthManager;
	}

	// ========== MÉTODOS DE ACESSO INTERNO (usados pelos subsistemas) ==========

	/** Retorna o mapa mutável de efeitos — uso interno dos subsistemas. */
	public Map<String, Efeito> getEfeitosAtivosMutavel() {
		if (efeitosAtivos == null) {
			efeitosAtivos = new HashMap<>();
		}
		return efeitosAtivos;
	}

	/** Seta vidaAtual diretamente sem hooks — uso interno do PersonagemHealth. */
	public void setVidaAtualInterno(double valor) {
		this.vidaAtual = valor;
	}

	/** Getter para fugiu — uso do PersonagemHealth. */
	public boolean isFugiu() {
		return fugiu;
	}

	/** Retorna a fila de histórico de dano — uso do PersonagemHealth. */
	public Queue<DanoSofrido> getHistoricoDano() {
		if (historicoDano == null) {
			historicoDano = new LinkedList<>();
		}
		return historicoDano;
	}

	// ========== RECÁLCULO DE ATRIBUTOS (decomposto) ==========

	public void recalcularAtributosEstatisticas() {
		resetarStats();
		aplicarModificadoresDeAtributo();
		calcularEstatisticasDerivadas();
		recalcularManaBase();
		aplicarModificadoresDeEquipamento();
		aplicarModificadoresDeEfeitos();
		aplicarBonusEspecificos();
		clampValoresFinais();

		int des = this.atributosFinais.getOrDefault(Atributo.DESTREZA, 1);
		this.placarIniciativa = this.iniciativaBase + des;
	}

	private void resetarStats() {
		this.bonusDanoPercentual = 0.0;
		this.armaduraTotal = Math.max(0, this.armaduraNatural);
		this.movimento = 0;
		this.reducaoDanoTopor = 0.0;
		this.reducaoDoTTopor = 0.0;
		this.reducaoCuraPercentual = 0.0;
		this.vidaMaxima = getHpBaseEfetivo();
		this.atributosFinais = new EnumMap<>(Atributo.class);
		if (this.atributosBase != null) this.atributosFinais.putAll(this.atributosBase);
	}

	private void aplicarModificadoresDeAtributo() {
		// Classe
		if (this.classe != null && this.classe.getModificadoresDeAtributo() != null) {
			this.classe.getModificadoresDeAtributo().forEach((atr, mod) -> this.atributosFinais.merge(atr, mod, Integer::sum));
		}

		// Raça (Permanente)
		if (this.raca != null) {
			Map<Atributo, Integer> modificadoresRacaPerm = this.raca.getAttributeModifiers(this);
			if (modificadoresRacaPerm != null) {
				modificadoresRacaPerm.forEach((atr, mod) -> this.atributosFinais.merge(atr, mod, Integer::sum));
			}
			this.bonusDanoPercentual += this.raca.getBonusDanoPercentual(this);
		}

		// Efeitos Ativos (Buffs/Debuffs de Atributo)
		if (this.efeitosAtivos != null) {
			for (Efeito efeito : this.efeitosAtivos.values()) {
				if (efeito != null && efeito.getModificadores() != null) {
					for (Map.Entry<String, Double> modEntry : efeito.getModificadores().entrySet()) {
						try {
							Atributo atr = Atributo.valueOf(modEntry.getKey().toUpperCase());
							int valorMod = modEntry.getValue().intValue();
							this.atributosFinais.merge(atr, valorMod, Integer::sum);
						} catch (IllegalArgumentException e) {
							// Não é atributo — será tratado em aplicarModificadoresStatus
						}
					}
				}
			}
		}

		// Raça (Temporário)
		if (this.raca != null) {
			Map<Atributo, Integer> modificadoresRacaTemp = this.raca.getTemporaryAttributeModifiers(this);
			if (modificadoresRacaTemp != null) {
				modificadoresRacaTemp.forEach((atr, mod) -> this.atributosFinais.merge(atr, mod, Integer::sum));
			}
		}

		// Equipamentos (Atributos: FOR, DES, etc.)
		for (Arma arma : getArmasEquipadas()) {
			if (arma.getModificadoresDeAtributo() != null) {
				arma.getModificadoresDeAtributo()
						.forEach((atr, mod) -> this.atributosFinais.merge(atr, mod, Integer::sum));
			}
		}
		if (this.armaduraEquipada != null && this.armaduraEquipada.getModificadoresDeAtributo() != null) {
			this.armaduraEquipada.getModificadoresDeAtributo()
					.forEach((atr, mod) -> this.atributosFinais.merge(atr, mod, Integer::sum));
		}
		if (this.amuleto1 != null && this.amuleto1.getModificadoresDeAtributo() != null) {
			this.amuleto1.getModificadoresDeAtributo()
					.forEach((atr, mod) -> this.atributosFinais.merge(atr, mod, Integer::sum));
		}
		if (this.amuleto2 != null && this.amuleto2.getModificadoresDeAtributo() != null) {
			this.amuleto2.getModificadoresDeAtributo()
					.forEach((atr, mod) -> this.atributosFinais.merge(atr, mod, Integer::sum));
		}

		// CLAMP (Mínimo 1)
		this.atributosFinais.replaceAll((atr, valor) -> Math.max(1, valor));
	}

	private void calcularEstatisticasDerivadas() {
		int sag = this.atributosFinais.getOrDefault(Atributo.SAGACIDADE, 1);
		int des = this.atributosFinais.getOrDefault(Atributo.DESTREZA, 1);
		int top = this.atributosFinais.getOrDefault(Atributo.TOPOR, 1);

		this.taxaCritica = 0.05 + (sag * 0.01);
		this.danoCritico = 0.50 + (sag * 0.025);
		this.movimento = 3 + (des / 2);
		this.reducaoDanoTopor = top * 0.01;
		this.reducaoDoTTopor = top * 0.025;
	}

	private void recalcularManaBase() {
		this.manaMaxima = this.manaMaximaBase + calcularBonusManaPorAtributo();
	}

	private int calcularBonusManaPorAtributo() {
		Atributo atrMana = (this.raca != null && this.raca.usaEnduranceParaMana())
				? Atributo.ENDURANCE
				: Atributo.INSPIRACAO;
		int valor = this.atributosFinais != null ? this.atributosFinais.getOrDefault(atrMana, 1) : 1;
		return Math.max(0, valor / 2);
	}

	private void aplicarModificadoresDeEquipamento() {
		for (Arma arma : getArmasEquipadas()) {
			aplicarModificadoresStatus(arma.getModificadoresStatus());
		}
		if (this.armaduraEquipada != null) {
			aplicarModificadoresStatus(this.armaduraEquipada.getModificadoresStatus());
			this.armaduraTotal += this.armaduraEquipada.getArmaduraBase();
		}
		if (this.amuleto1 != null) {
			aplicarModificadoresStatus(this.amuleto1.getModificadoresStatus());
			this.armaduraTotal += this.amuleto1.getArmaduraBonus();
		}
		if (this.amuleto2 != null) {
			aplicarModificadoresStatus(this.amuleto2.getModificadoresStatus());
			this.armaduraTotal += this.amuleto2.getArmaduraBonus();
		}
	}

	private void aplicarModificadoresDeEfeitos() {
		if (this.efeitosAtivos != null) {
			for (Efeito efeito : this.efeitosAtivos.values()) {
				if (efeito != null && efeito.getModificadores() != null) {
					aplicarModificadoresStatus(efeito.getModificadores());
				}
			}
		}
	}

	/** Consome o marcador genérico que bloqueia somente o próximo movimento. */
	public boolean consumirBloqueioMovimentoProximoTurno() {
		String nomeEfeito = getEfeitosAtivos().entrySet().stream()
				.filter(entry -> entry.getValue().getModificadores() != null)
				.filter(entry -> entry.getValue().getModificadores()
						.containsKey("BLOQUEAR_MOVIMENTO_PROXIMO_TURNO"))
				.map(Map.Entry::getKey)
				.findFirst()
				.orElse(null);
		if (nomeEfeito == null) {
			return false;
		}
		removerEfeito(nomeEfeito);
		return true;
	}

	private void aplicarBonusEspecificos() {
		// Bônus de Classe
		if (this.classe instanceof Feiticeiro)
			this.taxaCritica += 0.25;
		if (this.classe instanceof Invocador)
			this.manaMaxima -= 2;
		if (this.classe instanceof Alquimista)
			this.manaMaxima += 1;

		// Bônus de Raça
		if (this.raca instanceof Marionette || (this.raca != null && "Marionette".equalsIgnoreCase(this.raca.getNome())))
			this.taxaCritica += 0.25;
		if (this.raca instanceof HalfAngel || (this.raca != null && "Half-Angel".equalsIgnoreCase(this.raca.getNome())))
			this.taxaCritica += 0.25;
		if (this.raca instanceof HalfDemon || (this.raca != null && "Half-Demon".equalsIgnoreCase(this.raca.getNome())))
			this.taxaCritica += 0.25;

		// Ilusionista: bônus por clone ativo
		if (this.classe instanceof br.com.dantesrpg.model.classes.Ilusionista) {
			int numClones = this.clonesAtivos.size();
			if (numClones > 0) {
				this.danoCritico += (numClones * 0.30);
			}
		}

		// Raça: reduções, taxa crítica e bônus de armadura
		if (this.raca != null) {
			this.taxaCritica += this.raca.getBonusTaxaCritica(this);
			this.vidaMaxima -= this.raca.getReducaoHpMaximo(this);
			double bonusArmPct = this.raca.getBonusArmaduraPercentual(this);
			if (bonusArmPct > 0) {
				this.armaduraTotal += (int) (this.armaduraTotal * bonusArmPct);
			}
		}

		// Poção de Resistencia: aumenta a armadura em IS% do valor atual
		boolean protegeDefesa = protegeReducaoDefesa();
		if (this.efeitosAtivos != null) {
			double bonusArmaduraPercentualEfeito = 0.0;
			double bonusMovimentoPercentualEfeito = 0.0;
			for (Efeito e : this.efeitosAtivos.values()) {
				if (e.getModificadores() == null) {
					continue;
				}
				if (e.getModificadores().containsKey("BONUS_ARMADURA_PERCENTUAL")) {
					double bonusPct = e.getModificadores().get("BONUS_ARMADURA_PERCENTUAL");
					if (!protegeDefesa || bonusPct >= 0) {
						bonusArmaduraPercentualEfeito += bonusPct;
					}
				}
				if (e.getModificadores().containsKey("MOVIMENTO_PERCENTUAL")) {
					bonusMovimentoPercentualEfeito += e.getModificadores().get("MOVIMENTO_PERCENTUAL");
				}
			}
			if (bonusArmaduraPercentualEfeito != 0.0) {
				this.armaduraTotal += (int) (this.armaduraTotal * bonusArmaduraPercentualEfeito);
			}
			if (this.movimento > 0 && bonusMovimentoPercentualEfeito != 0.0) {
				double fatorMovimento = Math.max(0.0, 1.0 + bonusMovimentoPercentualEfeito);
				int movimentoAjustado = (int) Math.round(this.movimento * fatorMovimento);
				this.movimento = fatorMovimento > 0.0 ? Math.max(1, movimentoAjustado) : 0;
			}
		}

		// Contratos de Vida: reduzem teto de HP máximo
		this.vidaMaxima -= br.com.dantesrpg.model.util.ContratoDeVidaUtils.getReducaoHpMaximoTotal(this);

		// Maldições: reduzem teto de HP máximo por porcentagem
		this.vidaMaxima -= br.com.dantesrpg.model.util.MaldicaoUtils.getReducaoHpMaximoTotal(this);

		if (radiante) {
			this.vidaMaxima *= MULTIPLICADOR_VIDA_RADIANTE;
		}


	}

	private void clampValoresFinais() {
		this.taxaCritica = Math.max(0, Math.min(this.taxaCritica, 1.0));
		this.vidaMaxima = Math.max(1.0, this.vidaMaxima);
		this.vidaAtual = Math.min(this.vidaAtual, this.vidaMaxima);
		this.manaMaxima = Math.max(0.0, this.manaMaxima);
		this.manaAtual = Math.max(0.0, Math.min(this.manaAtual, this.manaMaxima));
		int reducaoCorrupcao = protegeReducaoDefesa() ? 0
				: br.com.dantesrpg.model.util.CorrupcaoUtils.getReducaoArmadura(
						br.com.dantesrpg.model.util.CorrupcaoUtils.getAcumulos(this));
		this.armaduraTotal = Math.max(0, this.armaduraTotal) - reducaoCorrupcao;

		this.reducaoDanoArmadura = ArmaduraUtils.calcularReducaoPorPontos(this.armaduraTotal);

		// Converte excesso de redução de dano (acima de 90%) em bônus de dano
		double reducaoTotal = this.reducaoDanoArmadura + this.reducaoDanoTopor;
		if (reducaoTotal > 0.90) {
			double excesso = reducaoTotal - 0.90;
			this.bonusDanoPercentual += excesso;
			System.out.println(">>> EXCESSO DE DEFESA: " + String.format("%.1f%%", excesso * 100)
					+ " convertido em bônus de dano para " + this.nome);
		}

		if (this.movimentoRestanteTurno > this.movimento) {
			this.movimentoRestanteTurno = this.movimento;
		}
	}

	private boolean protegeReducaoDefesa() {
		return this.raca != null && this.raca.protegeReducaoDefesa(this);
	}

	private void aplicarModificadoresStatus(Map<String, Double> mods) {
		if (mods == null)
			return;

		boolean protegeDefesa = protegeReducaoDefesa();
		for (Map.Entry<String, Double> entry : mods.entrySet()) {
			String chave = entry.getKey().toUpperCase();
			double valor = entry.getValue();

			switch (chave) {
			case "HP_MAXIMO":
				this.vidaMaxima += valor;
				break;
			case "MP_MAXIMO":
				this.manaMaxima += valor;
				break;
			case "DANO_BONUS_PERCENTUAL":
				this.bonusDanoPercentual += valor;
				break;
			case "TAXA_CRITICA":
				this.taxaCritica += valor;
				break;
			case "DANO_CRITICO":
				this.danoCritico += valor;
				break;
			case "MOVIMENTO":
				this.movimento += (int) valor;
				break;
			case "REDUCAO_DANO_MODIFICADOR":
				if (!protegeDefesa || valor >= 0) {
					this.reducaoDanoTopor += valor;
				}
				break;
			case "ARMADURA_TOTAL":
				if (!protegeDefesa || valor >= 0) {
					this.armaduraTotal += (int) valor;
				}
				break;
			case "RESISTENCIA_DOT":
				this.reducaoDoTTopor += valor;
				break;
			case "REDUCAO_CURA":
				this.reducaoCuraPercentual += valor;
				break;
			default:
				break;
			}
		}
	}

	// ========== DELEGAÇÃO: EFEITOS (wrappers de compatibilidade) ==========

	public void adicionarEfeito(Efeito efeito) {
		getEffectsManager().adicionarEfeito(efeito);
	}

	public void adicionarEfeito(Efeito efeito, EstadoCombate estado, CombatManager manager) {
		getEffectsManager().adicionarEfeito(efeito, estado, manager);
	}

	public Efeito removerEfeitoPeloMestre(String nomeEfeito) {
		return getEffectsManager().removerEfeitoPeloMestre(nomeEfeito);
	}

	public void restaurarCorrupcao(int acumulos) {
		getEffectsManager().restaurarCorrupcao(acumulos);
	}

	public int getBonusAlcanceAtaques() {
		return br.com.dantesrpg.model.util.CorrupcaoUtils.getBonusAlcance(this);
	}

	public Efeito removerEfeito(String nomeEfeito) {
		return getEffectsManager().removerEfeito(nomeEfeito);
	}

	public void reduzirDuracaoEfeitos(int tempoDecorrido) {
		getEffectsManager().reduzirDuracaoEfeitos(tempoDecorrido);
	}

	public Map<String, Efeito> getEfeitosAtivos() {
		return getEffectsManager().getEfeitosAtivos();
	}

	// ========== DELEGAÇÃO: SAÚDE (wrappers de compatibilidade) ==========

	public void setVidaAtual(double novaVida, EstadoCombate estado,
			br.com.dantesrpg.controller.CombatController controller) {
		getHealthManager().setVidaAtual(novaVida, estado, controller);
	}

	public void setVidaAtual(double novaVida) {
		setVidaAtual(novaVida, null, null);
	}

	public void curarIgnorandoBloqueios(double valor, EstadoCombate estado,
			br.com.dantesrpg.controller.CombatController controller) {
		getHealthManager().curarIgnorandoBloqueios(valor, estado, controller);
	}

	public void forcarCura(double valor) {
		getHealthManager().forcarCura(valor);
	}

	public void regenerarVidaFracionada(double quantidade, EstadoCombate estado,
			br.com.dantesrpg.controller.CombatController controller) {
		getHealthManager().regenerarVidaFracionada(quantidade, estado, controller);
	}

	public void registrarDanoSofrido(double valor, int tempoGlobalTU) {
		getHealthManager().registrarDanoSofrido(valor, tempoGlobalTU);
	}

	public double getDanoSofridoRecentemente(int duracaoTU, int tempoGlobalAtual) {
		return getHealthManager().getDanoSofridoRecentemente(duracaoTU, tempoGlobalAtual);
	}

	public boolean isAtivoNoCombate() {
		return getHealthManager().isAtivoNoCombate();
	}

	public boolean isVivo() {
		return getHealthManager().isVivo();
	}

	// ========== XP / LEVEL ==========

	public int getXpParaProximoNivel() {
		return 50 * (this.nivel * this.nivel);
	}

	public void ganharExperiencia(int quantidade) {
		this.xpAtual += quantidade;
		System.out.println(">>> " + this.nome + " ganhou " + quantidade + " XP. Total: " + this.xpAtual);

		while (this.xpAtual >= getXpParaProximoNivel()) {
			subirDeNivel();
		}
	}

	private void subirDeNivel() {
		int nivelAnterior = this.nivel;
		this.xpAtual -= getXpParaProximoNivel();
		this.nivel++;
		this.pontosParaDistribuir += 2;

		this.vidaAtual = this.vidaMaxima;
		this.manaAtual = this.manaMaxima;

		sincronizarHabilidadesDeClasse();
		System.out.println(">>> LEVEL UP! " + this.nome + " alcançou o nível " + this.nivel + "! (+2 Pontos)");
		if (classe != null && nivelAnterior < classe.getNivelDesbloqueioV2() && classe.isV2Desbloqueada(this)) {
			System.out.println(">>> CLASSE V2 DESBLOQUEADA: " + classe.getNomeV2() + "!");
		}
		recalcularAtributosEstatisticas();
	}

	private void sincronizarHabilidadesDeClasse() {
		if (classe == null || habilidadesDeClasse == null) {
			return;
		}
		List<Habilidade> desbloqueadas = classe.getHabilidades(this);
		if (desbloqueadas == null) {
			return;
		}
		for (Habilidade candidata : desbloqueadas) {
			if (candidata == null) {
				continue;
			}
			boolean jaPossui = habilidadesDeClasse.stream().anyMatch(
					existente -> existente != null && existente.getClass().equals(candidata.getClass()));
			if (!jaPossui) {
				habilidadesDeClasse.add(candidata);
			}
		}
	}

	public boolean aumentarAtributoBase(Atributo atr) {
		if (this.pontosParaDistribuir > 0) {
			this.pontosParaDistribuir--;
			int valorAtual = this.atributosBase.getOrDefault(atr, 1);
			this.atributosBase.put(atr, valorAtual + 1);
			recalcularAtributosEstatisticas();
			return true;
		}
		return false;
	}

	// ========== HABILIDADES ==========

	public boolean isClasseV2() {
		return classe != null && classe.isV2Desbloqueada(this);
	}

	public void setTagsCriatura(List<String> tags) {
		tagsCriatura = Set.copyOf(tags);
	}

	public boolean temTagCriatura(String tag) {
		return tagsCriatura.contains(tag);
	}

	// Perfil de dano separado do inventário. Não concede ataques básicos nem habilidades de equipamento.
	private transient Arma ataqueNatural;

	public void setAtaqueNatural(Arma ataque) {
		ataqueNatural = ataque;
	}

	public Arma getAtaqueNatural() {
		return ataqueNatural;
	}

	public Arma armaParaHabilidade(Habilidade habilidade) {
		Arma equipada = getArmaEquipada();
		if (equipada == null && habilidade != null && habilidadesNaturais.containsKey(habilidade.getIdCatalogo()))
			return ataqueNatural;
		return equipada;
	}

	public List<String> getIdsHabilidadesNaturais() {
		return List.copyOf(habilidadesNaturais.keySet());
	}

	public void setHabilidadesNaturais(List<String> ids) {
		Map<String, Habilidade> novas = new LinkedHashMap<>();
		for (String id : ids) {
			if (novas.containsKey(id)) continue;
			Habilidade habilidade = HabilidadeFactory.criarHabilidadePorNome(id);
			if (habilidade == null) {
				throw new IllegalArgumentException("Bestiário " + bestiarioId + ".habilidadesNaturais: ID inválido " + id);
			}
			novas.put(id, habilidade);
		}
		habilidadesNaturais = novas;
	}

	public List<Habilidade> getHabilidadesDeClasse() {
		List<Habilidade> combinadas = new ArrayList<>();
		if (habilidadesDeClasse != null) {
			if (classe != null) {
				combinadas.addAll(classe.resolverHabilidades(this, habilidadesDeClasse));
			} else {
				combinadas.addAll(habilidadesDeClasse);
			}
		}
		if (habilidadesExtras != null)
			combinadas.addAll(habilidadesExtras);
		if (fantasmaNobre != null)
			combinadas.addAll(fantasmaNobre.getHabilidadesConcedidas());

		for (Arma arma : getArmasEquipadas()) HabilidadesEquipamento.adicionar(combinadas, arma);
		HabilidadesEquipamento.adicionar(combinadas, armaduraEquipada);
		HabilidadesEquipamento.adicionar(combinadas, amuleto1);
		HabilidadesEquipamento.adicionar(combinadas, amuleto2);

		// O golpe natural prevalece pelo ID exato. As demais concessões mantêm a ordem e a multiplicidade por slot.
		if (!habilidadesNaturais.isEmpty()) {
			combinadas.removeIf(h -> habilidadesNaturais.containsKey(h.getIdCatalogo()));
			combinadas.addAll(habilidadesNaturais.values());
		}
		return combinadas;
	}

	public void adicionarHabilidadeExtra(Habilidade h) {
		this.habilidadesExtras.add(h);
	}

	public void limparHabilidadesExtras() {
		this.habilidadesExtras.clear();
	}

	public void removerHabilidadeExtraPorNome(String nome) {
		if (this.habilidadesExtras != null) {
			this.habilidadesExtras.removeIf(h -> h.getNome().equalsIgnoreCase(nome));
		}
	}

	public List<Habilidade> getHabilidadesExtras() {
		return habilidadesExtras;
	}

	public Habilidade getUltimaHabilidadeUsada() {
		return ultimaHabilidadeUsada;
	}

	public void setUltimaHabilidadeUsada(Habilidade h) {
		this.ultimaHabilidadeUsada = h;
	}

	public void bloquearHabilidadePorCoral(String nomeHabilidade) {
		limparHabilidadeBloqueadaPorCoral();
		if (nomeHabilidade != null && !nomeHabilidade.isBlank()) {
			adicionarPropriedade(PREFIXO_HABILIDADE_BLOQUEADA_CORAL + nomeHabilidade);
		}
	}

	public void limparHabilidadeBloqueadaPorCoral() {
		getPropriedades().removeIf(prop -> prop != null
				&& prop.startsWith(PREFIXO_HABILIDADE_BLOQUEADA_CORAL));
	}

	public String getHabilidadeBloqueadaPorCoral() {
		return getPropriedades().stream()
				.filter(prop -> prop != null && prop.startsWith(PREFIXO_HABILIDADE_BLOQUEADA_CORAL))
				.map(prop -> prop.substring(PREFIXO_HABILIDADE_BLOQUEADA_CORAL.length()))
				.findFirst()
				.orElse(null);
	}

	public boolean isHabilidadeBloqueadaPorCoral(String nomeHabilidade) {
		String bloqueada = getHabilidadeBloqueadaPorCoral();
		return bloqueada != null && nomeHabilidade != null && bloqueada.equalsIgnoreCase(nomeHabilidade);
	}

	// ========== CLONES / INVOCAÇÕES ==========

	public List<Personagem> getClonesAtivos() {
		return clonesAtivos;
	}

	public void registrarClone(Personagem clone) {
		if (clone == null || this.clonesAtivos.contains(clone))
			return;
		this.clonesAtivos.add(clone);
		clone.setCloneStatus(true, this);
	}

	public void removerCloneMorto(Personagem clone) {
		this.clonesAtivos.remove(clone);
	}

	public void setCloneStatus(boolean isClone, Personagem criador) {
		this.isClone = isClone;
		this.criador = criador;
	}

	public boolean isClone() {
		return isClone;
	}

	public Personagem getCriador() {
		return criador;
	}

	public Personagem getMestreInvocador() {
		return mestreInvocador;
	}

	public void setMestreInvocador(Personagem mestreInvocador) {
		this.mestreInvocador = mestreInvocador;
	}

	public void adicionarClone(Personagem clone) {
		this.clonesAtivos.add(clone);
		clone.setMestreInvocador(this);
	}

	public void removerClone(Personagem clone) {
		this.clonesAtivos.remove(clone);
	}

	public void limparClonesAtivos() {
		this.clonesAtivos.clear();
	}

	// ========== PROPRIEDADES / FLAGS ==========

	public List<String> getPropriedades() {
		if (propriedades == null) {
			propriedades = new ArrayList<>();
		}
		return propriedades;
	}

	public void setPropriedades(List<String> novasPropriedades) {
		this.propriedades = new ArrayList<>();
		if (novasPropriedades != null) {
			this.propriedades.addAll(novasPropriedades);
		}
	}

	public void adicionarPropriedade(String prop) {
		if (this.propriedades == null)
			this.propriedades = new ArrayList<>();
		if (!this.propriedades.contains(prop)) {
			this.propriedades.add(prop);
		}
	}

	public void removerPropriedade(String prop) {
		if (this.propriedades != null) {
			this.propriedades.remove(prop);
		}
	}

	public boolean isPoderoso() {
		return poderoso;
	}

	public void setPoderoso(boolean poderoso) {
		this.poderoso = poderoso;
	}

	public boolean isRadiante() {
		return radiante;
	}

	public void setRadiante(boolean radiante) {
		this.radiante = radiante;
	}

	public double aplicarMultiplicadorDanoRadiante(double dano) {
		return radiante ? dano * MULTIPLICADOR_DANO_RADIANTE : dano;
	}

	public double getReducaoTURadiante() {
		return radiante ? REDUCAO_TU_RADIANTE : 0.0;
	}

	// === EMPUXO (KNOCKBACK) ===

	public PesoEntidade getPesoEntidade() {
		if (pesoEntidade == null) pesoEntidade = PesoEntidade.MEDIO_PADRAO;
		return pesoEntidade;
	}

	public void setPesoEntidade(PesoEntidade pesoEntidade) {
		this.pesoEntidade = pesoEntidade;
	}

	public boolean temPropriedade(String prop) {
		return getPropriedades().contains(prop);
	}

	public int getValorPropriedade(String chave) {
		for (String prop : getPropriedades()) {
			if (prop.startsWith(chave + ":")) {
				try {
					return Integer.parseInt(prop.split(":")[1]);
				} catch (Exception e) {
					return 0;
				}
			}
			if (prop.equals(chave))
				return 1;
		}
		return 0;
	}

	// ========== POSIÇÃO / MOVIMENTO ==========

	public int getPosX() {
		return posX;
	}

	public void setPosX(int posX) {
		this.posX = posX;
	}

	public int getPosY() {
		return posY;
	}

	public void setPosY(int posY) {
		this.posY = posY;
	}

	public int getMovimentoRestanteTurno() {
		return movimentoRestanteTurno;
	}

	public void setMovimentoRestanteTurno(int movimento) {
		this.movimentoRestanteTurno = Math.max(0, movimento);
	}

	public int getTamanhoX() {
		return tamanhoX;
	}

	public void setTamanhoX(int x) {
		this.tamanhoX = x;
	}

	public int getTamanhoY() {
		return tamanhoY;
	}

	public void setTamanhoY(int y) {
		this.tamanhoY = y;
	}

	/** Altura configurada para o peão 3D (<= 0 usa escala automática 1:1 do tamanho). */
	public double getAltura() {
		return altura;
	}

	public void setAltura(double altura) {
		this.altura = (Double.isFinite(altura) && altura > 0.0) ? altura : 0.0;
	}

	/** Altura efetiva no mapa 3D: customizada quando positiva, ou 1:1 com o menor lado. */
	public double getAlturaEfetiva() {
		if (Double.isFinite(altura) && altura > 0.0) {
			return altura;
		}
		return Math.min(Math.max(1, tamanhoX), Math.max(1, tamanhoY));
	}

	/** Ângulo de orientação do peão no mapa (graus, eixo Y do mundo 3D). */
	public double getDirecaoMapa() {
		return direcaoMapa;
	}

	/** Define a orientação do peão no mapa (normalizada em [0, 360)). */
	public void setDirecaoMapa(double direcaoMapa) {
		double normalizado = Double.isFinite(direcaoMapa) ? ((direcaoMapa % 360.0) + 360.0) % 360.0 : 0.0;
		this.direcaoMapa = normalizado;
		this.direcaoDefinida = true;
	}

	public boolean isDirecaoDefinida() {
		return direcaoDefinida;
	}

	/**
	 * Calcula o ângulo de orientação no mapa (em graus [0, 360), onde 0° = Norte/-Y,
	 * 90° = Oeste/-X, 180° = Sul/+Y, 270° = Leste/+X) entre dois pontos no espaço de tiles.
	 * Retorna {@link Double#NaN} quando origem e destino coincidem.
	 */
	public static double calcularDirecaoMapa(double origemX, double origemY, double destinoX, double destinoY) {
		double dx = destinoX - origemX;
		double dy = destinoY - origemY;
		if (!Double.isFinite(dx) || !Double.isFinite(dy) || Math.hypot(dx, dy) < 1e-6) {
			return Double.NaN;
		}
		return ((Math.toDegrees(Math.atan2(-dx, -dy)) % 360.0) + 360.0) % 360.0;
	}

	/**
	 * Vira o personagem na direção do centro da célula {@code (alvoX, alvoY)}.
	 *
	 * @return {@code true} se a direção foi atualizada, {@code false} se o centro da célula coincide com o do personagem
	 */
	public boolean virarParaCelula(int alvoX, int alvoY) {
		double origemX = this.posX + Math.max(1, this.tamanhoX) / 2.0;
		double origemY = this.posY + Math.max(1, this.tamanhoY) / 2.0;
		double angulo = calcularDirecaoMapa(origemX, origemY, alvoX + 0.5, alvoY + 0.5);
		if (Double.isNaN(angulo)) {
			return false;
		}
		setDirecaoMapa(angulo);
		return true;
	}

	/**
	 * Vira o personagem na direção do centro de outro personagem/entidade.
	 *
	 * @return {@code true} se a direção foi atualizada, {@code false} caso contrário
	 */
	public boolean virarParaAlvo(Personagem alvo) {
		if (alvo == null || alvo == this) {
			return false;
		}
		double origemX = this.posX + Math.max(1, this.tamanhoX) / 2.0;
		double origemY = this.posY + Math.max(1, this.tamanhoY) / 2.0;
		double destinoX = alvo.getPosX() + Math.max(1, alvo.getTamanhoX()) / 2.0;
		double destinoY = alvo.getPosY() + Math.max(1, alvo.getTamanhoY()) / 2.0;
		double angulo = calcularDirecaoMapa(origemX, origemY, destinoX, destinoY);
		if (Double.isNaN(angulo)) {
			return false;
		}
		setDirecaoMapa(angulo);
		return true;
	}

	public boolean ocupa(int x, int y) {
		return x >= this.posX && x < (this.posX + tamanhoX) && y >= this.posY && y < (this.posY + tamanhoY);
	}

	// ========== GETTERS SIMPLES ==========

	public String getNome() {
		return nome;
	}

	public Raça getRaca() {
		return raca;
	}

	public void setRaca(Raça raca) {
		this.raca = raca;
	}

	public Classe getClasse() {
		return classe;
	}

	public int getNivel() {
		return nivel;
	}

	public int getExperiencia() {
		return experiencia;
	}

	public int getPlacarIniciativa() {
		return placarIniciativa;
	}

	public Map<Atributo, Integer> getAtributosFinais() {
		return atributosFinais != null ? new HashMap<>(atributosFinais) : new HashMap<>();
	}

	public Map<Atributo, Integer> getAtributosBase() {
		return atributosBase;
	}

	public int getContadorTU() {
		return contadorTU;
	}

	public int getMovimento() {
		return movimento;
	}

	public double getVidaAtual() {
		return vidaAtual;
	}

	public double getVidaMaxima() {
		return vidaMaxima;
	}

	public double getManaAtual() {
		return manaAtual;
	}

	public double getManaMaxima() {
		return manaMaxima;
	}

	/**
	 * Soma dos dois tipos de escudo (sangue + normal).
	 * Usado para exibição agregada e compatibilidade com chamadas legadas.
	 */
	public double getEscudoAtual() {
		return escudoNormalAtual + escudoSangueAtual + escudoDivinoAtual + escudoInfernalAtual;
	}

	public double getEscudoNormalAtual() {
		return escudoNormalAtual;
	}

	public double getEscudoNormalMaximo() {
		return escudoNormalMaximo;
	}

	public double getEscudoSangueAtual() {
		return escudoSangueAtual;
	}

	public double getEscudoSangueMaximo() {
		return escudoSangueMaximo;
	}

	public double getEscudoDivinoAtual() {
		return escudoDivinoAtual;
	}

	public double getEscudoDivinoMaximo() {
		return escudoDivinoMaximo;
	}

	public double getTaxaCritica() {
		return taxaCritica;
	}

	public double getDanoCritico() {
		return danoCritico;
	}

	public double getReducaoDanoTopor() {
		return reducaoDanoTopor;
	}

	public double getReducaoDoTTopor() {
		return reducaoDoTTopor;
	}

	public int getArmaduraTotal() {
		return armaduraTotal;
	}

	public int getArmaduraNatural() {
		return armaduraNatural;
	}

	public void setArmaduraNatural(int armaduraNatural) {
		this.armaduraNatural = Math.max(0, armaduraNatural);
		recalcularAtributosEstatisticas();
	}

	public double getReducaoDanoArmadura() {
		return reducaoDanoArmadura;
	}

	public double getBonusDanoPercentual() {
		return bonusDanoPercentual;
	}

	public double getMultiplicadorDanoCausado() {
		return multiplicadorDanoCausado;
	}

	public void setMultiplicadorDanoCausado(double multiplicadorDanoCausado) {
		this.multiplicadorDanoCausado = Math.max(0.0, multiplicadorDanoCausado);
	}

	public double aplicarMultiplicadorDanoCausado(double dano) {
		return Math.max(0.0, dano) * multiplicadorDanoCausado;
	}

	public double getReducaoCuraPercentual() {
		return reducaoCuraPercentual;
	}

	public double getSortePercentual() {
		int sorte = this.atributosFinais.getOrDefault(Atributo.SORTE, 1);
		return sorte * 0.01;
	}

	public double getVidaMaximaBase() {
		return vidaMaximaBase;
	}

	public double getHpBaseEfetivo() {
		double bonusRacial = this.raca != null ? this.raca.getBonusHpBase(this) : 0.0;
		return Math.max(0.0, this.vidaMaximaBase + bonusRacial);
	}

	public Arma getArmaEquipada() {
		List<Arma> armas = getArmasEquipadas();
		return armas.isEmpty() ? null : armas.get(0);
	}

	public List<Arma> getArmasEquipadas() {
		if (armasEquipadas == null) {
			armasEquipadas = new ArrayList<>();
		}
		armasEquipadas.removeIf(arma -> arma == null);
		if (armasEquipadas.isEmpty() && armaEquipada != null) {
			armasEquipadas.add(armaEquipada);
		}
		armaEquipada = armasEquipadas.isEmpty() ? null : armasEquipadas.get(0);
		return armasEquipadas;
	}

	public int getWieldingMaximo() {
		return wieldingMaximo > 0 ? wieldingMaximo : 2;
	}

	public int getWieldingOcupado() {
		return getArmasEquipadas().stream()
				.mapToInt(Arma::getWielding)
				.sum();
	}

	public int getWieldingDisponivel() {
		return Math.max(0, getWieldingMaximo() - getWieldingOcupado());
	}

	public boolean podeEquiparArma(Arma arma) {
		if (arma == null || arma.getWielding() > getWieldingDisponivel()) {
			return false;
		}
		return getArmasEquipadas().stream()
				.noneMatch(equipada -> equipada == arma);
	}

	public boolean equiparArma(Arma arma) {
		if (!podeEquiparArma(arma)) {
			return false;
		}
		getArmasEquipadas().add(arma);
		sincronizarArmaPrincipal();
		recalcularAtributosEstatisticas();
		return true;
	}

	public boolean desequiparArma(Arma arma) {
		if (arma == null) {
			return false;
		}
		boolean removeu = getArmasEquipadas().remove(arma);
		sincronizarArmaPrincipal();
		recalcularAtributosEstatisticas();
		return removeu;
	}

	public boolean possuiArmaEquipada(String nomeArma) {
		if (nomeArma == null) {
			return false;
		}
		return getArmasEquipadas().stream()
				.anyMatch(arma -> nomeArma.equals(arma.getNome()));
	}

	public Armadura getArmaduraEquipada() {
		return armaduraEquipada;
	}

	public Amuleto getAmuleto1() {
		return amuleto1;
	}

	public Amuleto getAmuleto2() {
		return amuleto2;
	}

	public FantasmaNobre getFantasmaNobre() {
		return fantasmaNobre;
	}

	public Inventario getInventario() {
		return inventario;
	}

	public String getFaccao() {
		return faccao;
	}

	public int getOxigenio() {
		return oxigenio;
	}

	public String getAndar() {
		return andar;
	}

	public boolean isProtagonista() {
		return isProtagonista;
	}

	public boolean isAusente() {
		return isAusente;
	}

	public boolean isEscudoDeSangue() {
		return escudoSangueAtual > 0;
	}

	public String getJsonFileName() {
		return jsonFileName;
	}

	public String getNomeBaseImagem() {
		return nomeBaseImagem;
	}

	public String getBestiarioId() {
		return bestiarioId;
	}

	public int getXpReward() {
		return xpReward;
	}

	public int getXpAtual() {
		return xpAtual;
	}

	public int getPontosParaDistribuir() {
		return pontosParaDistribuir;
	}

	public int getGrau() {
		return grau;
	}

	public int getSegmentosVida() {
		return segmentosVida;
	}

	public int getPecado() {
		return pecado;
	}

	public int getVidas() {
		return vidas;
	}

	// ========== SETTERS SIMPLES ==========

	public void setNome(String nome) {
		this.nome = nome;
	}

	public void setNivel(int nivel) {
		this.nivel = nivel;
		sincronizarHabilidadesDeClasse();
	}

	public void setExperiencia(int experiencia) {
		this.experiencia = experiencia;
	}

	public void setContadorTU(int contadorTU) {
		this.contadorTU = contadorTU;
	}

	public void setVidaMaxima(double vidaMaxima) {
		this.vidaMaxima = vidaMaxima;
	}

	public void setVidaMaximaBase(double vidaBase) {
		this.vidaMaximaBase = vidaBase;
	}

	public void setManaAtual(double manaAtual) {
		this.manaAtual = Math.max(0.0, Math.min(manaAtual, this.manaMaxima));
	}

	public void setManaAtual(int manaAtual) {
		this.manaAtual = Math.max(0, Math.min(manaAtual, this.manaMaxima));
	}

	public void setManaMaxima(double manaMaxima) {
		this.manaMaximaBase = manaMaxima;
		recalcularManaBase();
	}

	/**
	 * LEGADO — rota para o escudo NORMAL. Mantido para compatibilidade com
	 * GM tool (editor de combate) e carregamento de saves antigos.
	 * Código novo deve usar {@link #setEscudoNormalAtual}, {@link #setEscudoSangueAtual},
	 * {@link #adicionarEscudoNormal} ou {@link #adicionarEscudoSangue}.
	 */
	public void setEscudoAtual(double escudoAtual) {
		setEscudoNormalAtual(escudoAtual);
		if (this.escudoNormalAtual > this.escudoNormalMaximo) {
			this.escudoNormalMaximo = this.escudoNormalAtual;
		}
	}

	public void setEscudoNormalAtual(double v) {
		this.escudoNormalAtual = Math.max(0.0, v);
		if (this.escudoNormalAtual == 0.0) {
			this.escudoNormalMaximo = 0.0;
		}
	}

	public void setEscudoSangueAtual(double v) {
		this.escudoSangueAtual = Math.max(0.0, v);
		if (this.escudoSangueAtual == 0.0) {
			this.escudoSangueMaximo = 0.0;
		}
		recalcularSeBonusOvertimeDependeDoEscudo();
	}

	/**
	 * Adiciona escudo normal, elevando o "cap flexível" (máximo) se ultrapassado.
	 * O cap representa o pico já atingido e é usado apenas para renderização da barra.
	 */
	public void adicionarEscudoNormal(double v) {
		if (v <= 0) return;
		this.escudoNormalAtual += v;
		if (this.escudoNormalAtual > this.escudoNormalMaximo) {
			this.escudoNormalMaximo = this.escudoNormalAtual;
		}
	}

	/**
	 * Adiciona escudo de sangue (esponja de dano, ignora reduções).
	 * Eleva o "cap flexível" próprio, independente do escudo normal.
	 */
	public void adicionarEscudoSangue(double v) {
		if (v <= 0) return;
		this.escudoSangueAtual += v;
		if (this.escudoSangueAtual > this.escudoSangueMaximo) {
			this.escudoSangueMaximo = this.escudoSangueAtual;
		}
		recalcularSeBonusOvertimeDependeDoEscudo();
	}

	public void setEscudoNormalMaximo(double escudoMax) {
		this.escudoNormalMaximo = escudoMax;
		recalcularAtributosEstatisticas();
	}

	public void setEscudoSangueMaximo(double v) {
		this.escudoSangueMaximo = Math.max(0.0, v);
	}

	public double getEscudoInfernalAtual() {
		return escudoInfernalAtual;
	}

	public void setEscudoInfernalAtual(double escudoInfernalAtual) {
		this.escudoInfernalAtual = Math.max(0, escudoInfernalAtual);
		recalcularAtributosEstatisticas();
	}

	public void setEscudoDivinoAtual(double v) {
		this.escudoDivinoAtual = Math.max(0.0, v);
		if (this.escudoDivinoAtual == 0.0) {
			this.escudoDivinoMaximo = 0.0;
		}
	}

	public void setEscudoDivinoMaximo(double v) {
		this.escudoDivinoMaximo = Math.max(0.0, v);
	}

	public void adicionarEscudoDivino(double v) {
		if (v <= 0) return;
		this.escudoDivinoAtual += v;
		if (this.escudoDivinoAtual > this.escudoDivinoMaximo) {
			this.escudoDivinoMaximo = this.escudoDivinoAtual;
		}
	}

	private void recalcularSeBonusOvertimeDependeDoEscudo() {
		if (this.raca instanceof Humano && this.raca.isV2()) {
			recalcularAtributosEstatisticas();
		}
	}

	public void setArmaEquipada(Arma armaEquipada) {
		this.armaEquipada = armaEquipada;
		if (this.armasEquipadas == null) {
			this.armasEquipadas = new ArrayList<>();
		} else {
			this.armasEquipadas.clear();
		}
		if (armaEquipada != null) {
			this.armasEquipadas.add(armaEquipada);
		}
		recalcularAtributosEstatisticas();
	}

	public void setArmasEquipadas(List<Arma> armasEquipadas) {
		this.armasEquipadas = new ArrayList<>();
		if (armasEquipadas != null) {
			for (Arma arma : armasEquipadas) {
				if (arma != null && arma.getWielding() <= getWieldingMaximo() - getWieldingOcupado()
						&& this.armasEquipadas.stream().noneMatch(equipada -> equipada == arma)) {
					this.armasEquipadas.add(arma);
				}
			}
		}
		sincronizarArmaPrincipal();
		recalcularAtributosEstatisticas();
	}

	public void setWieldingMaximo(int wieldingMaximo) {
		this.wieldingMaximo = Math.max(1, wieldingMaximo);
		boolean removeu = false;
		while (getWieldingOcupado() > getWieldingMaximo() && !getArmasEquipadas().isEmpty()) {
			getArmasEquipadas().remove(getArmasEquipadas().size() - 1);
			removeu = true;
		}
		sincronizarArmaPrincipal();
		if (removeu) {
			recalcularAtributosEstatisticas();
		}
	}

	private void sincronizarArmaPrincipal() {
		if (this.armasEquipadas == null || this.armasEquipadas.isEmpty()) {
			this.armaEquipada = null;
		} else {
			this.armaEquipada = this.armasEquipadas.get(0);
		}
	}

	public void setArmaduraEquipada(Armadura armadura) {
		this.armaduraEquipada = armadura;
	}

	public void setAmuleto1(Amuleto amuleto) {
		this.amuleto1 = amuleto;
	}

	public void setAmuleto2(Amuleto amuleto) {
		this.amuleto2 = amuleto;
	}

	public void setFantasmaNobre(FantasmaNobre fantasmaNobre) {
		this.fantasmaNobre = fantasmaNobre;
	}

	public void setFaccao(String faccao) {
		this.faccao = faccao;
	}

	public void setOxigenio(int oxigenio) {
		this.oxigenio = Math.clamp(oxigenio, 0, 100);
	}

	public void setAndar(String andar) {
		this.andar = andar;
	}

	public void setProtagonista(boolean protagonista) {
		this.isProtagonista = protagonista;
	}

	public void setAusente(boolean ausente) {
		this.isAusente = ausente;
	}

	public void setFugiu(boolean fugiu) {
		this.fugiu = fugiu;
	}

	public void setBonusDanoPercentual(double bonusdeDano) {
		this.bonusDanoPercentual = bonusdeDano;
	}

	public void setPontosParaDistribuir(int pontos) {
		this.pontosParaDistribuir = pontos;
	}

	/**
	 * LEGADO — converte o escudo normal atual em escudo de sangue (se b=true),
	 * ou o escudo de sangue atual em normal (se b=false). Mantido apenas para o
	 * GM tool (checkbox do editor). Código novo deve adicionar direto ao tipo correto.
	 */
	public void setTemEscudoDeSangue(boolean b) {
		if (b) {
			if (this.escudoNormalAtual > 0) {
				this.escudoSangueAtual += this.escudoNormalAtual;
				if (this.escudoSangueAtual > this.escudoSangueMaximo) {
					this.escudoSangueMaximo = this.escudoSangueAtual;
				}
				this.escudoNormalAtual = 0;
				this.escudoNormalMaximo = 0;
			}
		} else {
			if (this.escudoSangueAtual > 0) {
				this.escudoNormalAtual += this.escudoSangueAtual;
				if (this.escudoNormalAtual > this.escudoNormalMaximo) {
					this.escudoNormalMaximo = this.escudoNormalAtual;
				}
				this.escudoSangueAtual = 0;
				this.escudoSangueMaximo = 0;
			}
		}
	}

	public void setJsonFileName(String jsonFileName) {
		this.jsonFileName = jsonFileName;
	}

	public void setNomeBaseImagem(String nomeBaseImagem) {
		this.nomeBaseImagem = nomeBaseImagem;
	}

	public void setBestiarioId(String bestiarioId) {
		this.bestiarioId = bestiarioId;
	}

	public void setXpReward(int xp) {
		this.xpReward = xp;
	}

	public void setXpAtual(int xp) {
		this.xpAtual = xp;
	}

	public void setGrau(int grau) {
		this.grau = grau;
	}

	public void setSegmentosVida(int segmentos) {
		this.segmentosVida = segmentos;
	}

	public void setPecado(int pecado) {
		this.pecado = Math.max(0, pecado);
	}

	public void setVidas(int vidas) {
		this.vidas = Math.max(0, Math.min(vidas, 3));
	}

	public void setIniciativaBase(int valor) {
		this.iniciativaBase = valor;
		recalcularAtributosEstatisticas();
	}

	public int getIniciativaBase() {
		return iniciativaBase;
	}

	public void setAtributoBase(Atributo atributo, int valor) {
		if (this.atributosBase == null) {
			this.atributosBase = new EnumMap<>(Atributo.class);
		}
		this.atributosBase.put(atributo, valor);
	}

	// ========== UTILIDADES ==========

	public double getMultiplicadorCustoTU() {
		double mult = 1.0;

		if (efeitosAtivos.containsKey("Lento")) {
			Efeito lento = efeitosAtivos.get("Lento");
			double pct = 0.30;
			if (lento != null && lento.getModificadores() != null && lento.getModificadores().containsKey("CUSTO_TU_PERCENTUAL")) {
				pct = lento.getModificadores().get("CUSTO_TU_PERCENTUAL");
			}
			mult += pct;
		}

		if (efeitosAtivos.containsKey("Muito Lento")) {
			mult += 0.50;
		}

		return mult;
	}

	// ========== CLASSE INTERNA ==========

	public static class DanoSofrido {
		public double valor;
		public int tempoGlobalTU;

		public DanoSofrido(double valor, int tempoGlobalTU) {
			this.valor = valor;
			this.tempoGlobalTU = tempoGlobalTU;
		}
	}
}
