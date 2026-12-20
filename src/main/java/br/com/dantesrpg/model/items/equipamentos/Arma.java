package br.com.dantesrpg.model.items.equipamentos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.combat.ModoAtaqueArma;
import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.Raridade;
import br.com.dantesrpg.model.enums.TipoAlvo;

public abstract class Arma extends Item {
	private List<ModoAtaqueArma> ataquesConfigurados = List.of();
	private String categoria;
	private Raridade raridade;

	private int danoBase;
	private int ticksDeDano;

	private Atributo atributoMultiplicador;
	private int custoTU;
	private int alcance;
	private int bonusAlcanceTemporario;
	private int wielding = 1;
	private double penetracaoArmadura;

	protected String tipo;
	protected int municaoMaxima;
	protected int municaoAtual;
	protected boolean requerMunicao;

	private String nomeEfeitoOnHit; // Ex: "Sangramento", "Veneno"
	private double chanceEfeitoOnHit;
	private List<EfeitoOnHit> efeitosOnHit = new ArrayList<>();

	private Map<Atributo, Integer> modificadoresDeAtributo;
	private Map<String, Double> modificadoresStatus = new HashMap<>();

	private Habilidade habilidadeDaArma;

	private TipoAlvo tipoAlvo = TipoAlvo.INDIVIDUAL;
	private int tamanhoArea = 0;

	// --- Ataque Especial (configurável via JSON) ---
	private boolean hasSpecialAttack = false;
	private String specialAttackName;
	private double specialAttackDmg = 1.0;
	private double specialAttackCd = 1.0;
	private String specialAttackType = "INDIVIDUAL";
	private int specialAttackSize = 0;
	private int specialAttackRange = 1;
	private String specialAttackEffect;
	private double specialAttackEffectChance;

	// Construtor principal
	public Arma(String nome, String categoria, String descricao, Raridade raridade, int valorMoedas, int danoBase,
			int ticksDeDano, Atributo atributo, int custoTU, int alcance, Habilidade habilidadeDaArma, String tipo,
			int municaoMaxima) {
		super(nome, descricao, valorMoedas, false);
		this.categoria = categoria;
		this.raridade = raridade;
		this.danoBase = danoBase;
		this.ticksDeDano = ticksDeDano;
		this.atributoMultiplicador = atributo;
		this.custoTU = custoTU;
		this.alcance = alcance;
		this.habilidadeDaArma = habilidadeDaArma;
		this.tipo = tipo;
		this.municaoMaxima = municaoMaxima;
		this.municaoAtual = municaoMaxima;
		this.requerMunicao = (municaoMaxima > 0);
	}

	// Construtor Simplificado
	public Arma(String nome, String categoria, String descricao, Raridade raridade, int valorMoedas, int danoBase,
			int ticksDeDano, Atributo atributo, int custoTU, int alcance, String tipo, int municaoMaxima) {
		this(nome, categoria, descricao, raridade, valorMoedas, danoBase, ticksDeDano, atributo, custoTU, alcance, null,
				tipo, municaoMaxima);
	}

	// --- Getters ---
	public void configurarAtaques(Map<String, ?> armaData) {
		if (!armaData.containsKey("ataque")) return;
		var modos = LeitorAtaquesArma.ler(this, armaData.get("ataque"));
		var principal = modos.getFirst();
		var area = principal.areas().getFirst();
		setTipoAlvo(area.tipoAlvo());
		setTamanhoArea(area.tipoAlvo() == TipoAlvo.CONE ? area.anguloGraus() : area.tamanhoArea());
		// O ataque básico legado acompanha mudanças nos atributos da arma durante o combate.
		ataquesConfigurados = principal.legado() ? modos.subList(1, modos.size()) : modos;
	}

	public void copiarAtaquesDe(Arma origem) {
		ataquesConfigurados = origem.ataquesConfigurados;
	}

	public List<ModoAtaqueArma> getModosAtaque() {
		List<ModoAtaqueArma> modos = new ArrayList<>(ataquesConfigurados);
		if (modos.isEmpty() || !"principal".equals(modos.getFirst().id()))
			modos.addFirst(ModoAtaqueArma.legado(this, false));
		if (hasAtaqueAlternativoBasico()) modos.add(ModoAtaqueArma.legado(this, true));
		return List.copyOf(modos);
	}

	public ModoAtaqueArma getModoAtaque(String id) {
		for (ModoAtaqueArma modo : ataquesConfigurados) {
			if (modo.id().equals(id)) return modo;
		}
		if ("principal".equals(id)) return ModoAtaqueArma.legado(this, false);
		if ("alternativo".equals(id) && hasAtaqueAlternativoBasico()) return ModoAtaqueArma.legado(this, true);
		throw new IllegalArgumentException("Modo [" + id + "] ausente na arma " + getChaveCatalogo());
	}

	public String getCategoria() {
		return categoria;
	}

	public Raridade getRaridade() {
		return raridade;
	}

	public int getDanoBase() {
		return (int) Math.round(danoBase * getMultiplicadorOverclock());
	}

	public int getDanoBaseOriginal() {
		return danoBase;
	}

	public int getTicksDeDano() {
		return ticksDeDano;
	}

	public Atributo getAtributoMultiplicador() {
		return atributoMultiplicador;
	}

	public int getCustoTU() {
		return custoTU;
	}

	public Habilidade getHabilidadeDaArma() {
		return habilidadeDaArma;
	}

	@Override
	public String getTipo() {
		return getChaveCatalogo();
	}

	public int getAlcance() {
		return Math.max(1, alcance + bonusAlcanceTemporario);
	}

	public void setBonusAlcanceTemporario(int bonusAlcanceTemporario) {
		this.bonusAlcanceTemporario = Math.max(0, bonusAlcanceTemporario);
	}

	public int getMunicaoAtual() {
		return municaoAtual;
	}

	public int getMunicaoMaxima() {
		return municaoMaxima;
	}

	public boolean isRequerMunicao() {
		return requerMunicao;
	}

	public TipoAlvo getTipoAlvo() {
		return tipoAlvo;
	}

	public void setTipoAlvo(TipoAlvo tipoAlvo) {
		this.tipoAlvo = tipoAlvo;
	}

	public int getTamanhoArea() {
		return tamanhoArea;
	}

	public void setTamanhoArea(int tamanhoArea) {
		this.tamanhoArea = tamanhoArea;
	}

	public boolean isDuasMaos() {
		return this.wielding >= 2;
	}

	public int getWielding() {
		return Math.max(1, Math.min(2, wielding));
	}

	public void setWielding(int wielding) {
		this.wielding = Math.max(1, Math.min(2, wielding));
	}

	public boolean gastarMunicao() {
		if (municaoAtual > 0) {
			municaoAtual--;
			return true;
		}
		return false;
	}

	public String getNomeEfeitoOnHit() {
		return nomeEfeitoOnHit;
	}

	public void setNomeEfeitoOnHit(String nome) {
		this.nomeEfeitoOnHit = nome;
		sincronizarListaEfeitoLegado();
	}

	public double getChanceEfeitoOnHit() {
		return chanceEfeitoOnHit;
	}

	public void setChanceEfeitoOnHit(double chance) {
		this.chanceEfeitoOnHit = chance;
		sincronizarListaEfeitoLegado();
	}

	public List<EfeitoOnHit> getEfeitosOnHit() {
		if (efeitosOnHit == null) {
			efeitosOnHit = new ArrayList<>();
			sincronizarListaEfeitoLegado();
		}
		return Collections.unmodifiableList(efeitosOnHit);
	}

	public void setEfeitosOnHit(List<EfeitoOnHit> efeitosOnHit) {
		this.efeitosOnHit = new ArrayList<>();
		if (efeitosOnHit != null) {
			for (EfeitoOnHit efeito : efeitosOnHit) {
				if (efeito != null && efeito.isValido()) {
					this.efeitosOnHit.add(efeito);
				}
			}
		}
		sincronizarCamposLegados();
	}

	public void adicionarEfeitoOnHit(EfeitoOnHit efeito) {
		if (efeitosOnHit == null) {
			efeitosOnHit = new ArrayList<>();
		}
		if (efeito != null && efeito.isValido()) {
			efeitosOnHit.add(efeito);
			sincronizarCamposLegados();
		}
	}

	private void sincronizarListaEfeitoLegado() {
		if (efeitosOnHit == null) {
			efeitosOnHit = new ArrayList<>();
		}
		efeitosOnHit.clear();
		if (nomeEfeitoOnHit != null && !nomeEfeitoOnHit.isBlank() && chanceEfeitoOnHit > 0.0) {
			efeitosOnHit.add(new EfeitoOnHit(nomeEfeitoOnHit, chanceEfeitoOnHit));
		}
	}

	private void sincronizarCamposLegados() {
		if (efeitosOnHit == null || efeitosOnHit.isEmpty()) {
			this.nomeEfeitoOnHit = null;
			this.chanceEfeitoOnHit = 0.0;
			return;
		}
		EfeitoOnHit primeiroEfeito = efeitosOnHit.get(0);
		this.nomeEfeitoOnHit = primeiroEfeito.getNome();
		this.chanceEfeitoOnHit = primeiroEfeito.getChance();
	}

	public void setModificadoresDeAtributo(Map<Atributo, Integer> mods) {
		this.modificadoresDeAtributo = mods;
	}

	public Map<Atributo, Integer> getModificadoresDeAtributo() {
		if (modificadoresDeAtributo == null || getGrauOverclock() == 0) return modificadoresDeAtributo;
		Map<Atributo, Integer> resultado = new HashMap<>();
		double mult = getMultiplicadorOverclock();
		for (Map.Entry<Atributo, Integer> e : modificadoresDeAtributo.entrySet()) {
			resultado.put(e.getKey(), (int) Math.round(e.getValue() * mult));
		}
		return resultado;
	}

	public Map<Atributo, Integer> getModificadoresDeAtributoOriginais() {
		return modificadoresDeAtributo;
	}

	public Map<String, Double> getModificadoresStatus() {
		if (modificadoresStatus == null || getGrauOverclock() == 0) return modificadoresStatus;
		Map<String, Double> resultado = new HashMap<>();
		double mult = getMultiplicadorOverclock();
		for (Map.Entry<String, Double> e : modificadoresStatus.entrySet()) {
			resultado.put(e.getKey(), e.getValue() * mult);
		}
		return resultado;
	}

	public Map<String, Double> getModificadoresStatusOriginais() {
		return modificadoresStatus;
	}

	public void setModificadoresStatus(Map<String, Double> modificadoresStatus) {
		this.modificadoresStatus = modificadoresStatus;
	}

	public void recarregar() {
		this.municaoAtual = this.municaoMaxima;
	}

	/**
	 * Penetracao configurada na arma, em formato decimal (0.15 = 15%).
	 */
	public double getPenetracaoArmadura() {
		return Math.max(0.0, Math.min(penetracaoArmadura, 1.0));
	}

	public void setPenetracaoArmadura(double penetracaoArmadura) {
		this.penetracaoArmadura = Math.max(0.0, Math.min(penetracaoArmadura, 1.0));
	}

	/**
	 * Combina a penetracao declarada no JSON com passivas especificas da arma.
	 */
	public double getPenetracaoArmaduraPercentual(Personagem ator, Personagem alvo, EstadoCombate estado) {
		double penetracaoTotal = getPenetracaoArmadura() + getIgnorarDefesaPercentual(ator, alvo, estado);
		return Math.max(0.0, Math.min(penetracaoTotal, 1.0));
	}

	/**
	 * Hook legado para armas unicas que possuem penetracao dinamica.
	 */
	public double getIgnorarDefesaPercentual(Personagem ator, Personagem alvo, EstadoCombate estado) {
		return 0.0; // Padrão
	}

	public void setMunicaoAtual(int municao) {
		this.municaoAtual = Math.max(0, Math.min(municao, this.municaoMaxima));
	}

	public void onCombatStart(Personagem ator, EstadoCombate estado) {
		// Padrão: não faz nada
	}

	public double getBonusDanoArma(Personagem ator, Personagem alvo, EstadoCombate estado, AcaoMestreInput input) {
		return 1.0; // Padrão
	}

	public void onRollSuccess(Personagem ator, Personagem alvo, int rolagem, int dadoMax, double danoDoTick,
			EstadoCombate estado) {
		// Padrão: não faz nada
	}

	public void setCustoTU(int custoTU) {
		this.custoTU = custoTU;
	}

	public br.com.dantesrpg.model.Habilidade getHabilidadeInstancia(String nomeHab) {
		return null;
	}

	public boolean isDanoHibrido(Personagem ator) {
		return false; // Padrão
	}

	public void onAttackHit(Personagem ator, Personagem alvo, double danoCausado, EstadoCombate estado) {
		// Padrão: não faz nada
	}

	/**
	 * Hook de impacto com acesso ao pipeline de combate. Mantém a sobrecarga
	 * legada para armas já existentes e permite que uma arma aplique efeitos
	 * respeitando imunidades pelo EffectProcessor.
	 */
	public void onAttackHit(Personagem ator, Personagem alvo, double danoCausado, EstadoCombate estado,
			CombatManager manager) {
		onAttackHit(ator, alvo, danoCausado, estado);
	}

	public void onDamageTaken(Personagem ator, double danoRecebido, EstadoCombate estado, CombatController controller) {

	}

	public int getAnguloCone() {
		return tamanhoArea;
	}

	public boolean hasAtaqueAlternativoBasico() {
		if (hasSpecialAttack) return true;
		return isRequerMunicao();
	}

	public String getNomeAtaqueAlternativoBasico() {
		if (hasSpecialAttack && specialAttackName != null && !specialAttackName.isEmpty()) {
			return specialAttackName;
		}
		return "Coronhada";
	}

	public String getDescricaoAtaqueAlternativoBasico() {
		if (hasSpecialAttack) {
			String desc = String.format("%.2fx Dano, %.1fx TU", specialAttackDmg, specialAttackCd);
			if (!"INDIVIDUAL".equalsIgnoreCase(specialAttackType)) {
				desc += ", " + specialAttackType;
				if (specialAttackSize > 0) desc += " " + specialAttackSize;
			}
			return desc;
		}
		return "0.5x Dano, alcance 1";
	}

	public double getMultiplicadorAtaqueAlternativoBasico() {
		if (hasSpecialAttack) return specialAttackDmg;
		return 0.50;
	}

	public int getAlcanceAtaqueAlternativoBasico() {
		if (hasSpecialAttack) return specialAttackRange;
		return 1;
	}

	public TipoAlvo getTipoAlvoAtaqueAlternativoBasico() {
		if (hasSpecialAttack && specialAttackType != null) {
			try {
				return TipoAlvo.valueOf(specialAttackType.toUpperCase());
			} catch (IllegalArgumentException e) {
				// Tipo customizado (ex: "90º"), trata como AREA_QUADRADA
				return TipoAlvo.AREA_QUADRADA;
			}
		}
		return TipoAlvo.INDIVIDUAL;
	}

	public int getAnguloAtaqueAlternativoBasico() {
		if (hasSpecialAttack && "CONE".equalsIgnoreCase(specialAttackType)) {
			return specialAttackSize > 0 ? specialAttackSize : getAnguloCone();
		}
		return getAnguloCone();
	}

	public int getTamanhoAreaAtaqueAlternativoBasico() {
		if (hasSpecialAttack) return specialAttackSize;
		return 0;
	}

	public int getNumeroAlvosAtaqueAlternativoBasico() {
		if (hasSpecialAttack && getTipoAlvoAtaqueAlternativoBasico() == TipoAlvo.MULTIPLOS && specialAttackSize > 0) {
			return specialAttackSize;
		}
		return 1;
	}

	public boolean isAtaqueAlternativoPermiteRepetirAlvo() {
		return true;
	}

	public double getCustoTUMultiplierAtaqueAlternativo() {
		if (hasSpecialAttack) return specialAttackCd;
		return 1.0;
	}

	/**
	 * Retorna a quantidade de mana ganha ao acertar com o ataque alternativo.
	 * -1 = usa a regra normal (Ranged=1, Melee=2).
	 */
	public double getManaGainAtaqueAlternativo() {
		return -1;
	}

	// --- Getters / Setters do Ataque Especial ---

	public boolean isHasSpecialAttack() {
		return hasSpecialAttack;
	}

	public void setHasSpecialAttack(boolean hasSpecialAttack) {
		this.hasSpecialAttack = hasSpecialAttack;
	}

	public String getSpecialAttackName() {
		return specialAttackName;
	}

	public void setSpecialAttackName(String specialAttackName) {
		this.specialAttackName = specialAttackName;
	}

	public double getSpecialAttackDmg() {
		return specialAttackDmg;
	}

	public void setSpecialAttackDmg(double specialAttackDmg) {
		this.specialAttackDmg = specialAttackDmg;
	}

	public double getSpecialAttackCd() {
		return specialAttackCd;
	}

	public void setSpecialAttackCd(double specialAttackCd) {
		this.specialAttackCd = specialAttackCd;
	}

	public String getSpecialAttackType() {
		return specialAttackType;
	}

	public void setSpecialAttackType(String specialAttackType) {
		this.specialAttackType = specialAttackType;
	}

	public int getSpecialAttackSize() {
		return specialAttackSize;
	}

	public void setSpecialAttackSize(int specialAttackSize) {
		this.specialAttackSize = specialAttackSize;
	}

	public int getSpecialAttackRange() {
		return specialAttackRange;
	}

	public void setSpecialAttackRange(int specialAttackRange) {
		this.specialAttackRange = Math.max(1, specialAttackRange);
	}

	public String getSpecialAttackEffect() {
		return specialAttackEffect;
	}

	public void setSpecialAttackEffect(String specialAttackEffect) {
		this.specialAttackEffect = specialAttackEffect;
	}

	public double getSpecialAttackEffectChance() {
		return specialAttackEffectChance;
	}

	public void setSpecialAttackEffectChance(double specialAttackEffectChance) {
		this.specialAttackEffectChance = Math.max(0.0, Math.min(1.0, specialAttackEffectChance));
	}

}
