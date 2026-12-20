package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.Personagem;
import javafx.scene.Group;
import javafx.scene.Node;
import java.util.List;
import java.util.Optional;

/**
 * Ponte pública para reutilizar as miniaturas 3D do mapa fora do pacote {@code controller.map},
 * por exemplo no editor de jogadores. Retorna vazio quando o personagem não possui modelo.
 */
public final class MiniaturaPersonagem3D {
    private static final FabricaMiniatura3D FABRICA = new FabricaMiniatura3D();

    private MiniaturaPersonagem3D() {
    }

    public static Optional<Group> construir(Personagem personagem) {
        if (personagem == null) {
            return Optional.empty();
        }
        return Modelo3DCatalogo.getInstance()
                .resolver(personagem)
                .map(modelo -> FABRICA.construirFigura(modelo, personagem));
    }

    public static Group construir(Modelo3DDef modelo) {
        return FABRICA.construirFigura(modelo, null);
    }

    public static Group construir(Modelo3DDef modelo, Personagem personagem) {
        return FABRICA.construirFigura(modelo, personagem);
    }

    public static List<Node> buscarNosPorTag(Node figura, String tag) {
        return FabricaMiniatura3D.buscarNosPorTag(figura, tag);
    }

    public static boolean isEmAscensao(Personagem personagem) {
        return FabricaMiniatura3D.isEmAscensao(personagem);
    }

    public static boolean isVigiliaEternaAtiva(Personagem personagem) {
        return FabricaMiniatura3D.isVigiliaEternaAtiva(personagem);
    }

    public static boolean isCuraPalidaVigiliaDisponivel(Personagem personagem) {
        return FabricaMiniatura3D.isCuraPalidaVigiliaDisponivel(personagem);
    }

    public static String assinaturaEstadoVisual(Personagem personagem) {
        return FabricaMiniatura3D.assinaturaEstadoVisual(personagem);
    }
}
