package br.com.dantesrpg.model.enums;

/**
 * Classificação hierárquica dos domínios de combate.
 * <ul>
 *   <li>{@link #DOMINIO}: Grau 1 — bloqueia movimento e ataques/alvos entre dentro e fora.</li>
 *   <li>{@link #DOMINIO_IRRESTRITO}: Grau 2 — trânsito e ataques livres; disputável conforme área.</li>
 *   <li>{@link #HOUGOU}: Grau 3 — tabuleiro alternativo isolado; prevalece sobre Graus 1 e 2.</li>
 * </ul>
 */
public enum TipoDominio {
	DOMINIO("Domínio"),
	DOMINIO_IRRESTRITO("Domínio Irrestrito"),
	HOUGOU("Hougou");

	private final String nomeExibicao;

	TipoDominio(String nomeExibicao) {
		this.nomeExibicao = nomeExibicao;
	}

	public String getNomeExibicao() {
		return nomeExibicao;
	}
}
