package br.com.dantesrpg.model;

import br.com.dantesrpg.model.combat.AreaAtaque;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.List;

public abstract class Habilidade {
	// --- Metadados Essenciais ---
	private String nome;
	private transient String idCatalogo;
	private String descricao;
	private TipoHabilidade tipo;
	private int custoMana;
	private int custoTU;
	private int nivelNecessario;

	// --- Parâmetros de Efeito ---
	private TipoAlvo alvo;
	private int tamanhoArea;
	private double multiplicadorDeDano;
	private int ticksDeDano;
	private List<Efeito> efeitosAplicados;

	// --- Empuxo (Knockback) ---
	/** Força bruta de empuxo. 0 = sem knockback. Calculado vs. PesoEntidade do alvo. */
	private int forcaEmpuxo = 0;

	public Habilidade(String nome, String descricao, TipoHabilidade tipo, int custoMana, int custoTU,
			int nivelNecessario, TipoAlvo alvo, int tamanhoArea, double multiplicadorDeDano, int ticksDeDano,
			List<Efeito> efeitosAplicados) {
		this.nome = nome;
		this.descricao = descricao;
		this.tipo = tipo;
		this.custoMana = custoMana;
		this.custoTU = custoTU;
		this.nivelNecessario = nivelNecessario;
		this.alvo = alvo;
		this.tamanhoArea = tamanhoArea;
		this.multiplicadorDeDano = multiplicadorDeDano;
		this.ticksDeDano = ticksDeDano;
		this.efeitosAplicados = efeitosAplicados;
	}

	// construtor antigo para manter compatibilidade
	public Habilidade(String nome, String descricao, TipoHabilidade tipo, int custoMana, int custoTU,
			int nivelNecessario, TipoAlvo alvo, double multiplicadorDeDano, int ticksDeDano,
			List<Efeito> efeitosAplicados) {
		this.nome = nome;
		this.descricao = descricao;
		this.tipo = tipo;
		this.custoMana = custoMana;
		this.custoTU = custoTU;
		this.nivelNecessario = nivelNecessario;
		this.alvo = alvo;
		this.multiplicadorDeDano = multiplicadorDeDano;
		this.ticksDeDano = ticksDeDano;
		this.efeitosAplicados = efeitosAplicados;
	}

	// --- Getters ---
	public String getNome() {
		return nome;
	}

	/** Construções diretas mantêm o nome legado. A fábrica preserva a chave exata, inclusive aliases. */
	public final String getIdCatalogo() {
		return idCatalogo != null ? idCatalogo : getNome();
	}

	public final Habilidade vincularIdCatalogo(String id) {
		if (idCatalogo != null) throw new IllegalStateException("Habilidade já vinculada a " + idCatalogo);
		if (id == null || id.isBlank()) throw new IllegalArgumentException("ID de habilidade vazio");
		idCatalogo = id;
		return this;
	}

	public String getDescricao() {
		return descricao;
	}

	public void setDescricao(String descricao) {
		this.descricao = descricao;
	}

	public TipoHabilidade getTipo() {
		return tipo;
	}

	public int getCustoMana() {
		return custoMana;
	}

	public int getCustoTU() {
		return custoTU;
	}

	/** Permite ajustar o custo fixo conforme o personagem que usa a habilidade. */
	public int getCustoTUModificado(Personagem conjurador) {
		return getCustoTU();
	}

	public int getNivelNecessario() {
		return nivelNecessario;
	}

	public int getTamanhoArea() {
		return tamanhoArea;
	}

	public TipoAlvo getTipoAlvo() {
		return alvo;
	}

	/**
	 * Formato de cada área quando o tipo principal é {@link TipoAlvo#MULTI_AOE}.
	 */
	public TipoAlvo getSubtipoArea() {
		return TipoAlvo.AREA_CIRCULAR;
	}

	public TipoAlvo getTipoAlvoEfetivo() {
		if (alvo != TipoAlvo.MULTI_AOE) {
			return alvo;
		}
		TipoAlvo subtipo = getSubtipoArea();
		if (subtipo == null || !subtipo.isFormatoAreaComEpicentro()) {
			throw new IllegalStateException("Subtipo de MULTI_AOE inválido em [" + nome + "]: " + subtipo);
		}
		return subtipo;
	}

	public double getMultiplicadorDeDano() {
		return multiplicadorDeDano;
	}

	public int getTicksDeDano() {
		return ticksDeDano;
	}

	public List<Efeito> getEfeitosAplicados() {
		return efeitosAplicados;
	}

	public boolean ignoraParedes() {
		return false;
	}

	public List<Integer> getAngulosDesvio() {
		return java.util.Collections.singletonList(0);
	}

	/** Formas simultâneas de um único ataque, distintas dos epicentros independentes de MULTI_AOE. */
	public List<AreaAtaque> getAreasAtaque() {
		return List.of();
	}

	public List<String> getOpcoesSelection() {
		return null;
	}

	/** Validação contextual antes de consumir custos; {@code null} permite a execução. */
	public String getMotivoBloqueio(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado) {
		return null;
	}

	public boolean afetaInimigos() {
		return true; // Padrão: Habilidades de AoE são ofensivas
	}

	public boolean afetaAliados() {
		return true; // Padrão: Habilidades de AoE causam fogo amigo
	}

	public boolean afetaSiMesmo() {
		return false; // Padrão: Habilidades de AoE não atingem o centro
	}

	public double getMultiplicadorModificado(Personagem ator, Personagem alvo, EstadoCombate estado) {
		return this.getMultiplicadorDeDano();
	}

	public int getTicksModificados(Personagem ator, AcaoMestreInput input) {
		return this.getTicksDeDano(); // Retorna o valor base (ex: 1, 3, etc.)
	}

	public int getCooldownTU() {
		return 0; // Padrão: Sem cooldown
	}

	public int getNumeroDeAlvos() {
		return 1; // Padrão
	}

	public boolean permiteRepetirAlvo() {
		return true;
	}

	/**
	 * Quantidade de áreas selecionáveis de uma habilidade
	 * {@link TipoAlvo#MULTI_AOE}.
	 */
	public int getNumeroDeAreas() {
		return 1;
	}

	/** Alcance para seleção e geometria; bônus de Corrupção apenas em ataques ofensivos. */
	public int getAlcanceEfetivo(Personagem ator) {
		int base = getAlcanceMaximo();
		if (ator == null) return base;
		if (base < 0) base = ator.getArmaEquipada() != null ? ator.getArmaEquipada().getAlcance() : 1;
		return base + getBonusAlcance(ator);
	}

	public int getBonusAlcance(Personagem ator) {
		boolean ataque = getMultiplicadorDeDano() > 0 || "Ataque Basico".equals(getNome());
		return ator != null && ataque ? ator.getBonusAlcanceAtaques() : 0;
	}

	public int getAlcanceMaximo() {
		return -1;
	}

	// --- Empuxo (Knockback) ---

	/** Retorna a força de empuxo desta habilidade. 0 = sem knockback. */
	public int getForcaEmpuxo() {
		return forcaEmpuxo;
	}

	/**
	 * Define a força de empuxo. Chamar em subclasses construtoras ou via setter
	 * para habilidades que possuem knockback.
	 */
	public void setForcaEmpuxo(int forcaEmpuxo) {
		this.forcaEmpuxo = Math.max(0, forcaEmpuxo);
	}

	public int getAnguloCone() {
		return 30; // Padrão de 30°
	}

	/** Chamado para cada golpe confirmado que causou dano. */
	public void onAcerto(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {}

	public abstract void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado,
			CombatManager manager);

	public void executar(Personagem conjurador, int alvoX, int alvoY, List<Personagem> alvos, EstadoCombate estado,
			CombatManager manager) {
		executar(conjurador, alvos, estado, manager);
	}

	public void executar(Personagem conjurador, List<AcaoMestreInput.AreaSelecionada> areas,
			List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (areas != null && !areas.isEmpty()) {
			AcaoMestreInput.AreaSelecionada primeiraArea = areas.get(0);
			executar(conjurador, primeiraArea.epicentro().x(), primeiraArea.epicentro().y(), alvos, estado, manager);
			return;
		}
		executar(conjurador, -1, -1, alvos, estado, manager);
	}
}
