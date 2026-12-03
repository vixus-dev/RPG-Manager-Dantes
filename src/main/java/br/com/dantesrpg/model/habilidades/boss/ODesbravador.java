package br.com.dantesrpg.model.habilidades.boss;
import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;
public class ODesbravador extends Habilidade {
 public ODesbravador(){super("O desbravador","Recupera 3 de mana.",TipoHabilidade.ATIVA,0,30,1,TipoAlvo.SI_MESMO,0,0,0,Collections.emptyList());}
 public void executar(Personagem c,List<Personagem> a,EstadoCombate e,CombatManager m){if(c!=null)c.setManaAtual(c.getManaAtual()+3);}
}
