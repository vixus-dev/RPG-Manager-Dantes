package br.com.dantesrpg.model;

import br.com.dantesrpg.model.enums.TipoEfeito;
import java.util.Map;

public class Efeito {
	private String nome;
	private TipoEfeito tipo;

	private int duracaoTUInicial;
	private int duracaoTURestante;

	// Armazena os modificadores. Ex: {"FORCA": 2.0}, {"TAXA_CRITICA": -0.10}
	private Map<String, Double> modificadores;

	// Lógica para Efeitos de Dano Contínuo (DoT)
	private int danoPorTick;
	private int intervaloTickTU;
	private int stacks = 0;
	private double escudoSangueOutorgado = 0.0;

	// CONSTRUTOR COMPLETO
	public Efeito(String nome, TipoEfeito tipo, int duracaoTUInicial, Map<String, Double> modificadores,
			int danoPorTick, int intervaloTickTU) {
		this.nome = nome;
		this.tipo = tipo;
		this.duracaoTUInicial = duracaoTUInicial;
		this.duracaoTURestante = this.duracaoTUInicial;
		this.modificadores = modificadores;
		this.danoPorTick = danoPorTick;
		this.intervaloTickTU = intervaloTickTU;
		this.stacks = 0;
		this.escudoSangueOutorgado = 0.0;
	}

	public double getEscudoSangueOutorgado() {
		return escudoSangueOutorgado;
	}

	public void setEscudoSangueOutorgado(double escudoSangueOutorgado) {
		this.escudoSangueOutorgado = escudoSangueOutorgado;
	}


	// --- GETTERS ---
	public String getNome() {
		return nome;
	}

	public TipoEfeito getTipo() {
		return tipo;
	}

	public int getDuracaoTUInicial() {
		return duracaoTUInicial;
	}

	public int getDuracaoTURestante() {
		return duracaoTURestante;
	}

	public Map<String, Double> getModificadores() {
		return modificadores;
	}

	public int getDanoPorTick() {
		return danoPorTick;
	}

	public int getIntervaloTickTU() {
		return intervaloTickTU;
	}

	public void reduzirDuracao(int tempo) {
		if (br.com.dantesrpg.model.util.CorrupcaoUtils.NOME.equals(nome)) return;
		this.duracaoTURestante -= tempo;
	}

	public boolean expirou() {
		if (br.com.dantesrpg.model.util.CorrupcaoUtils.NOME.equals(nome)) return false;
		return this.duracaoTURestante <= 0;
	}

	public boolean isRemovivelAutomaticamente() {
		return !br.com.dantesrpg.model.util.CorrupcaoUtils.NOME.equals(nome);
	}

	public int getStacks() {
		return stacks;
	}

	public void setStacks(int stacks) {
		this.stacks = stacks;
	}

	public void setDuracaoTURestante(int duracao) {
		this.duracaoTURestante = duracao;
	}

	public void setDanoPorTick(int danoPorTick) {
		this.danoPorTick = danoPorTick;
	}

	public void setIntervaloTickTU(int intervaloTickTU) {
		this.intervaloTickTU = intervaloTickTU;
	}

	public void setModificadores(Map<String, Double> modificadores) {
		this.modificadores = modificadores;
	}

	public void setDuracaoTUInicial(int duracaoTUInicial) {
		this.duracaoTUInicial = duracaoTUInicial;
	}

}
