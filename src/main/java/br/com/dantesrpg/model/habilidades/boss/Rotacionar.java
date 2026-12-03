package br.com.dantesrpg.model.habilidades.boss;
import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;
public class Rotacionar extends Habilidade {
 public Rotacionar(){super("Rotacionar","Cone 135°, alcance 8, 120% de dano e -20% de defesa por 250 TU.",TipoHabilidade.ATIVA,1,80,1,TipoAlvo.CONE,8,1.2,1,Collections.emptyList());}
 public int getAnguloCone(){return 135;} public int getAlcanceMaximo(){return 8;} public boolean afetaAliados(){return false;}
 public void executar(Personagem c,List<Personagem> a,EstadoCombate e,CombatManager m){if(a==null||m==null)return; for(Personagem p:a)if(p!=null&&p.isAtivoNoCombate())m.getEffectProcessor().aplicarEfeito(p,new Efeito("Rotacionar: defesa reduzida",TipoEfeito.DEBUFF,250,new HashMap<>(Map.of("REDUCAO_DANO_MODIFICADOR",-0.20)),0,0));}
}
