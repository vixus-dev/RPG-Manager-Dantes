package br.com.dantesrpg.model.items.equipamentos;

import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.habilidades.HabilidadeFactory;
import java.util.List;

/** Cada slot contribui na ordem original, mesmo quando dois itens concedem a mesma habilidade. */
public final class HabilidadesEquipamento {
    private HabilidadesEquipamento() {}

    // Preserva IDs ainda sem implementação para que o mestre possa identificá-los na loja.
    public record Concessao(String id, Habilidade habilidade) {}

    public static List<String> nomes(Item item) {
        if (item == null) return List.of();
        if (item instanceof Grimorio livro) {
            return livro.getMagiasArmazenadas().stream().map(Habilidade::getIdCatalogo).toList();
        }
        return item.getHabilidadesConcedidasNomes();
    }

    public static List<Concessao> listar(Item item) {
        if (item instanceof Grimorio livro) {
            return livro.getMagiasArmazenadas().stream().map(h -> new Concessao(h.getIdCatalogo(), h)).toList();
        }
        return nomes(item).stream().map(id -> new Concessao(id, HabilidadeFactory.criarHabilidadePorNome(id))).toList();
    }

    public static void adicionar(List<Habilidade> destino, Item item) {
        if (item == null) return;
        for (Concessao concessao : listar(item)) {
            if (concessao.habilidade() != null) destino.add(concessao.habilidade());
        }
    }
}
