package br.com.dantesrpg.model.habilidades.boss;
import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;
public class Baforada extends Habilidade {
 public Baforada(){super("Baforada","Linha de largura 3 e alcance 10: sete golpes de 20% de dano, com Congelamento.",TipoHabilidade.ATIVA,2,90,1,TipoAlvo.LINHA,3,0.2,7,Collections.emptyList());}
 public int getAlcanceMaximo(){return 10;} public boolean afetaAliados(){return false;}
 public void onAcerto(Personagem c, Personagem alvo, EstadoCombate e, CombatManager m) {
  if (alvo != null && alvo.isAtivoNoCombate() && !alvo.isProtagonista() && alvo.getValorPropriedade("IMUNIDADE_CONTROLE") == 0)
   br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.aplicarCongelamento(alvo, m, 1);
 }
 public void executar(Personagem c, List<Personagem> alvos, EstadoCombate e, CombatManager m) { }
}
