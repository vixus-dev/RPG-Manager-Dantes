package br.com.dantesrpg.model.classes;

import br.com.dantesrpg.model.Classe;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.habilidades.classe.BalancoTemerario;
import br.com.dantesrpg.model.habilidades.classe.GolpeDevastador;
import br.com.dantesrpg.model.habilidades.classe.GritoDeGuerra;
import br.com.dantesrpg.model.habilidades.classe.RaivaImparavel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Barbaro extends Classe {

	private final String nome = "Barbaro";
	private final String descricao = "Um combatente brutal que troca a própria vida por dano e pressão constante.";
	private final Map<Atributo, Integer> modificadores;
	private final List<Habilidade> habilidadesDaClasse;

	public Barbaro() {
		this.modificadores = new HashMap<>();
		modificadores.put(Atributo.FORCA, 2);
		modificadores.put(Atributo.ENDURANCE, -1);
		modificadores.put(Atributo.INTELIGENCIA, -1);

		this.habilidadesDaClasse = new ArrayList<>();
		this.habilidadesDaClasse.add(new RaivaImparavel());
		this.habilidadesDaClasse.add(new BalancoTemerario());
		this.habilidadesDaClasse.add(new GritoDeGuerra());
		this.habilidadesDaClasse.add(new GolpeDevastador());
	}

	@Override
	public String getNome() {
		return this.nome;
	}

	@Override
	public String getDescricao() {
		return this.descricao;
	}

	@Override
	public String getNomeV2() {
		return "Bárbaro V2";
	}

	@Override
	public String getDescricaoV2() {
		return "Raiva Indescritível (4 MP, 8 acúmulos / 40% contrato, teto 16/80%); "
				+ "Balanço Temerário (400 TU, 80% Choque / 20% espalha dano em 3×3); "
				+ "Grito de Guerra (+30% armadura atual e +20% dano por 300 TU); "
				+ "Golpe Devastador (3 MP, 120 TU).";
	}

	@Override
	public Map<Atributo, Integer> getModificadoresDeAtributo() {
		return this.modificadores;
	}

	@Override
	public List<Habilidade> getHabilidades(Personagem personagem) {
		List<Habilidade> habilidadesDesbloqueadas = new ArrayList<>();
		int nivelAtual = personagem != null ? personagem.getNivel() : 1;
		for (Habilidade hab : this.habilidadesDaClasse) {
			if (nivelAtual >= hab.getNivelNecessario()) {
				habilidadesDesbloqueadas.add(adaptarHabilidade(hab, nivelAtual));
			}
		}
		return habilidadesDesbloqueadas;
	}

	@Override
	public Habilidade adaptarHabilidade(Habilidade habilidade, int nivel) {
		boolean evoluida = nivel >= getNivelDesbloqueioV2();
		if (habilidade instanceof RaivaImparavel) return new RaivaImparavel(evoluida);
		if (habilidade instanceof BalancoTemerario) return new BalancoTemerario(evoluida);
		if (habilidade instanceof GritoDeGuerra) return new GritoDeGuerra(evoluida);
		if (habilidade instanceof GolpeDevastador) return new GolpeDevastador(evoluida);
		return habilidade;
	}
}
