package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;

public class ChamarReforços extends Habilidade {

	public ChamarReforços() {
		super("Chamar Reforços", "Invoca um drone MK2", TipoHabilidade.ATIVA, 1, 51, 1, TipoAlvo.AREA, 5, 0,
				Collections.emptyList());
	}

	@Override
	public int getAlcanceMaximo() {
		return 8;
	} // Onde pode spawnar

	@Override
	public void executar(Personagem conjurador, int alvoX, int alvoY, List<Personagem> alvos, EstadoCombate estado,
			CombatManager manager) {

		var mapa = manager.getMainController().getMapController();
		if (mapa != null && mapa.getEfeitoNoSolo(alvoX, alvoY) == null) {
			estado.getCombatentes().add(criarDrone(conjurador, alvoX, alvoY));
			manager.getMainController().atualizarInterfaceTotal();
		}
	}

	static Personagem criarDrone(Personagem conjurador, int alvoX, int alvoY) {
		Map<Atributo, Integer> stats = new HashMap<>();
		for (Atributo a : Atributo.values())
			stats.put(a, 1);
		stats.put(Atributo.FORCA, 5);

		Personagem drone = FabricaCriaturas.criar("Drone II", new br.com.dantesrpg.model.racas.RaçaPlaceholder(),
				new br.com.dantesrpg.model.classes.ClassePlaceholder(), stats, 50, 5,
				conjurador.getFaccao(), alvoX, alvoY);

		br.com.dantesrpg.model.items.equipamentos.ArmaMelee metralhadora = new br.com.dantesrpg.model.items.equipamentos.ArmaMelee("Metralhadora Drone",
				"Metralhadora", "tararararara", Raridade.COMUM, 0, 10, 1, Atributo.FORCA, 80, 2);
		metralhadora.setTipoAlvo(TipoAlvo.INDIVIDUAL);
		metralhadora.addHabilidadeConcedida("Rajada de Drone II");
		drone.setArmaEquipada(metralhadora);
		drone.setContadorTU(conjurador.getContadorTU() + 50);
		return drone;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {

	}
}