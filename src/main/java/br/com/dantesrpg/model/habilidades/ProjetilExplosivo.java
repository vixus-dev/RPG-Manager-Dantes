package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import br.com.dantesrpg.model.map.TerrainData;
import java.util.*;

public class ProjetilExplosivo extends Habilidade {

	public ProjetilExplosivo() {
		super("Projetil Explosivo", "Joga uma granada explosiva", TipoHabilidade.ATIVA, 2, 110, 1,
				TipoAlvo.AREA_QUADRADA, 3, // Tamanho 3x3
				1, // Multiplicador de Dano (Alto)
				1, Collections.emptyList());
	}

	@Override
	public void executar(Personagem conjurador, int alvoX, int alvoY, List<Personagem> alvos, EstadoCombate estado,
			CombatManager manager) {

		// Dano já é tratado por resolverDanoPadrao() via janela de resolução.
		// Aqui só aplica o efeito secundário (fogo no chão).

		Arma arma = conjurador.getArmaEquipada();
		double danoArma = (arma != null) ? arma.getDanoBase() : 10;
		if (arma != null && conjurador.getRaca() != null) {
			Personagem alvoReferencia = alvos.isEmpty() ? null : alvos.get(0);
			danoArma *= conjurador.getRaca().getMultiplicadorBonusDanoArma(conjurador, arma, alvoReferencia, estado,
					null);
		}

		br.com.dantesrpg.controller.CombatController main = manager.getMainController();

		if (main != null && main.getMapController() != null) {

			// Dano do fogo no chão = 30% do dano da arma
			int danoFogo = (int) Math.max(1, danoArma * 0.3);

			int raio = (getTamanhoArea() - 1) / 2; // Raio 1 para area 3x3

			for (int y = alvoY - raio; y <= alvoY + raio; y++) {
				for (int x = alvoX - raio; x <= alvoX + raio; x++) {

					// Cria uma nova instância de efeito para cada célula
					TerrainData.EfeitoInstance efeitoFogo = new TerrainData.EfeitoInstance(
							TerrainData.TipoEfeitoSolo.FOGO, 200, // Duração: 200 TU
							danoFogo, conjurador);

					// O MapController decide se vira permanente (Carvão) ou normal
					main.getMapController().aplicarEfeitoNoSolo(x, y, efeitoFogo);
				}
			}
		}
	}

	// Sobrescreve o antigo apenas para evitar bugs, mas redireciona erro se chamado
	// sem X,Y
	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		executar(conjurador, 0, 0, alvos, estado, manager);
	}
}
