package br.com.dantesrpg.model.habilidades.boss;
import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;
public class Whirlwind extends Habilidade {
 public Whirlwind(){super("Whirlwind","Golpe circular de 100% de dano que aplica Ruptura por 250 TU.",TipoHabilidade.ATIVA,2,120,1,TipoAlvo.CONE,3,1.0,1,Collections.emptyList());}
 public int getAnguloCone(){return 360;} public int getAlcanceMaximo(){return 3;} public boolean afetaAliados(){return false;}
 public void executar(Personagem c,List<Personagem> a,EstadoCombate e,CombatManager m){if(a==null||m==null)return;for(Personagem p:a)if(p!=null&&p.isAtivoNoCombate())m.getEffectProcessor().aplicarEfeito(p,br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito("Ruptura (Cura/Defesa Reduzida)",250,0));}
}
