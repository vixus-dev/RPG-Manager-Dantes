package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.combat.AreaAtaque;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Ataque ativo simples. A seleção dos alvos e o dano continuam no fluxo normal de combate. */
final class HabilidadeConfiguravel extends Habilidade {
    enum Gatilho { USO, ACERTO }

    record EfeitoConfigurado(Gatilho gatilho, String nome, TipoEfeito tipo, int duracaoTU,
                             Map<String, Double> modificadores) {
        Efeito criar() {
            return new Efeito(nome, tipo, duracaoTU, new HashMap<>(modificadores), 0, 0);
        }
    }

    record Definicao(String id, String nome, String descricao, int custoMana, int custoTU, int nivelNecessario,
                     double multiplicadorDeDano, int ticksDeDano, boolean afetaAliados,
                     AreaAtaque area, String mensagem, List<EfeitoConfigurado> efeitos) implements Supplier<Habilidade> {
        @Override public Habilidade get() {
            return new HabilidadeConfiguravel(this).vincularIdCatalogo(id);
        }
    }

    private final Definicao definicao;

    private HabilidadeConfiguravel(Definicao d) {
        super(d.nome(), d.descricao(), TipoHabilidade.ATIVA, d.custoMana(), d.custoTU(), d.nivelNecessario(),
                d.area().tipoAlvo(), d.area().tamanhoArea(), d.multiplicadorDeDano(), d.ticksDeDano(), List.of());
        definicao = d;
    }

    @Override public int getAlcanceMaximo() { return definicao.area().alcance(); }
    @Override public int getAnguloCone() { return definicao.area().anguloGraus(); }
    @Override public List<Integer> getAngulosDesvio() { return definicao.area().angulosDesvio(); }
    @Override public boolean afetaAliados() { return definicao.afetaAliados(); }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        if (definicao.mensagem() != null && conjurador != null) {
            System.out.println(definicao.mensagem().replace("{conjurador}", String.valueOf(conjurador.getNome())));
        }
        if (alvos != null && !definicao.efeitos().isEmpty()) {
            for (Personagem alvo : alvos) aplicar(Gatilho.USO, alvo, manager);
        }
    }

    @Override
    public void onAcerto(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {
        aplicar(Gatilho.ACERTO, alvo, manager);
    }

    private void aplicar(Gatilho gatilho, Personagem alvo, CombatManager manager) {
        if (manager == null || alvo == null || !alvo.isAtivoNoCombate()) return;
        for (var efeito : definicao.efeitos()) {
            if (efeito.gatilho() == gatilho) manager.getEffectProcessor().aplicarEfeito(alvo, efeito.criar());
        }
    }
}
