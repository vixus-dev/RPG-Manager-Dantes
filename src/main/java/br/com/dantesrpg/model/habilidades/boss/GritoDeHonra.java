package br.com.dantesrpg.model.habilidades.boss;
import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;
public class GritoDeHonra extends Habilidade {
 public GritoDeHonra(){super("Grito de Honra","Purifica aliados e concede 30% de redução de dano e 20% de redução de TU de habilidades por 300 TU.",TipoHabilidade.ATIVA,0,100,1,TipoAlvo.EQUIPE,99,0,0,Collections.emptyList());}
 public boolean afetaInimigos(){return false;} public boolean afetaAliados(){return true;} public boolean afetaSiMesmo(){return true;}
 public void executar(Personagem c,List<Personagem> a,EstadoCombate e,CombatManager m){if(c==null||m==null)return;for(Personagem p:e==null?List.of(c):e.getCombatentes()){if(p==null||!p.isAtivoNoCombate()||!Objects.equals(c.getFaccao(),p.getFaccao()))continue;var negativos=p.getEfeitosAtivos().values().stream().filter(x->x.getTipo()==TipoEfeito.DEBUFF||x.getTipo()==TipoEfeito.DOT).map(Efeito::getNome).toList();negativos.forEach(p::removerEfeito);br.com.dantesrpg.model.util.MaldicaoUtils.purificarMaldicoes(p);m.getEffectProcessor().aplicarEfeito(p,new Efeito(getNome(),TipoEfeito.BUFF,300,new HashMap<>(Map.of("REDUCAO_DANO_MODIFICADOR",0.30,"REDUCAO_TU_HABILIDADES",0.20)),0,0));p.recalcularAtributosEstatisticas();}}
}
