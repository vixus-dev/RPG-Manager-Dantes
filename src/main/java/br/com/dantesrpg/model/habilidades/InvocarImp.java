package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;

public class InvocarImp extends Habilidade {

	public InvocarImp() {
		super("Invocar Imp", "Invoca um Imp", TipoHabilidade.ATIVA, 1, 51, 1, TipoAlvo.AREA, 5, 0,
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
			estado.getCombatentes().add(criarDiabrete(conjurador, alvoX, alvoY));
			manager.getMainController().atualizarInterfaceTotal();
		}
	}

	static Personagem criarDiabrete(Personagem conjurador, int alvoX, int alvoY) {
		Map<Atributo, Integer> stats = new HashMap<>();
		for (Atributo a : Atributo.values())
			stats.put(a, 1);
		stats.put(Atributo.FORCA, 6); // Dano razoável

		Personagem diabrete = FabricaCriaturas.criar("Diabrete", new br.com.dantesrpg.model.racas.RaçaPlaceholder(),
				new br.com.dantesrpg.model.classes.ClassePlaceholder(), stats, 40, 5,
				conjurador.getFaccao(), alvoX, alvoY);

		br.com.dantesrpg.model.items.equipamentos.ArmaMelee chicote = new br.com.dantesrpg.model.items.equipamentos.ArmaMelee("Chicote de prazer", "chicote",
				"toma safada, pirocada de bandido", Raridade.COMUM, 0, 6, 1, Atributo.FORCA, 80, 2);
		chicote.setTipoAlvo(TipoAlvo.INDIVIDUAL);
		diabrete.setArmaEquipada(chicote);
		diabrete.setContadorTU(conjurador.getContadorTU() + 50);
		return diabrete;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		// TODO Auto-generated method stub

	}
}