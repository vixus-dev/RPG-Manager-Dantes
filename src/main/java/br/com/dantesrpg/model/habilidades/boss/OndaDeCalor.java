package br.com.dantesrpg.model.habilidades.boss;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.map.Dominio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class OndaDeCalor extends Habilidade {

    public OndaDeCalor() {
        super("Onda de calor", "Ativa a aura do Inefavel Sol, aplicando Meio Dia e Queimadura Inefável ao redor por 100 TU.",
                TipoHabilidade.ATIVA, 0, 10000, 1, TipoAlvo.SI_MESMO, 15, 0, 0, new ArrayList<>());
    }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        
        // Aplica o efeito no próprio Sol
        Efeito efeitoAtivo = new Efeito("Onda de Calor (Ativa)", TipoEfeito.BUFF, 10000, new HashMap<>(), 0, 0);
        manager.aplicarEfeito(conjurador, efeitoAtivo);
        
        // Ativa o Domínio Irrestrito de Sobreposição de Chão (Onda de calor)
        if (manager.getDomainManager().hasMapPort()) {
            String dominioId = "heatWave_" + conjurador.getNome();
            int cx = conjurador.getPosX() + (conjurador.getTamanhoX() / 2);
            int cy = conjurador.getPosY() + (conjurador.getTamanhoY() / 2);
            
            Dominio heatWave = new Dominio(dominioId, "Onda de Calor (Ativa)", conjurador,
                    cx, cy, 15, "zona-heatwave");
            heatWave.setTipo(br.com.dantesrpg.model.enums.TipoDominio.DOMINIO_IRRESTRITO);
            heatWave.setCustoTUAtivacao(getCustoTU());
            heatWave.setTexturePath("/effects/sun.png"); // Efeito PNG de chão
            heatWave.setDisputavel(true); // Domínio Irrestrito (Grau 2) é disputável
            
            // Ativa o domínio no mapa (atualizando visual e resolvendo colisões)
            manager.getDomainManager().ativarDominioNoMapa(heatWave, conjurador, estado);
        }
        
        manager.atualizarAuras(estado);
    }
}
