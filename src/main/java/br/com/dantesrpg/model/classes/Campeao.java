package br.com.dantesrpg.model.classes;

import br.com.dantesrpg.model.Classe;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.habilidades.classe.AutoGuarda;
import br.com.dantesrpg.model.habilidades.classe.BashStrike;
import br.com.dantesrpg.model.habilidades.classe.DrenagemDeEfeitos;
import br.com.dantesrpg.model.habilidades.classe.ImpactoVingativo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Campeao extends Classe {

	private final String nome = "Campeão";
	private final String descricao = "Um combatente resiliente que absorve dano e revida com força proporcional ao sofrimento.";
	private final Map<Atributo, Integer> modificadores;
	private final List<Habilidade> habilidadesDaClasse;

	public Campeao() {
		this.modificadores = new HashMap<>();
		modificadores.put(Atributo.FORCA, 2);

		this.habilidadesDaClasse = new ArrayList<>();
		this.habilidadesDaClasse.add(new BashStrike());         // Nível 1
		this.habilidadesDaClasse.add(new AutoGuarda());         // Nível 3
		this.habilidadesDaClasse.add(new ImpactoVingativo());   // Nível 5
		this.habilidadesDaClasse.add(new DrenagemDeEfeitos());  // Nível 8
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
		return "Campeão V2";
	}

	@Override
	public String getDescricaoV2() {
		return "Bash Strike (200% dano, retorno de 10% atribuído ao alvo); "
				+ "Auto-Guarda (Guardião II: +50 armadura, +15% crítico, +20% dano); "
				+ "Impacto Vingativo (1 MP, 100 TU, cura 10% HP máx); "
				+ "Drenagem de Efeitos (2 MP).";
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
		if (habilidade instanceof BashStrike) return new BashStrike(evoluida);
		if (habilidade instanceof AutoGuarda) return new AutoGuarda(evoluida);
		if (habilidade instanceof ImpactoVingativo) return new ImpactoVingativo(evoluida);
		if (habilidade instanceof DrenagemDeEfeitos) return new DrenagemDeEfeitos(evoluida);
		return habilidade;
	}
}
