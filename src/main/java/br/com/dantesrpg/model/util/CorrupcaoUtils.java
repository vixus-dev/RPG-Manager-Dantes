package br.com.dantesrpg.model.util;

import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.TipoEfeito;

import java.util.HashMap;
import java.util.Map;

/** Regras da Corrupção. Consultas e recálculos nunca repetem consequências dos marcos. */
public final class CorrupcaoUtils {
    public static final String NOME = "Corrupção";

    private CorrupcaoUtils() { }

    public static Efeito criarEfeito(int acumulos) {
        Efeito efeito = new Efeito(NOME, TipoEfeito.DEBUFF, -1, null, 0, 0);
        efeito.setStacks(Math.max(1, acumulos));
        sincronizarModificadores(efeito);
        return efeito;
    }

    public static int getAcumulos(Personagem p) {
        Efeito efeito = p == null ? null : p.getEfeitosAtivos().get(NOME);
        return efeito == null ? 0 : Math.max(0, efeito.getStacks());
    }

    public static int getReducaoMana(Personagem p) {
        return getAcumulos(p) / 20;
    }

    public static int getReducaoArmadura(int acumulos) {
        return (Math.max(0, acumulos) / 20) * 50;
    }

    public static int getBonusAlcance(Personagem p) {
        return getAcumulos(p) >= 40 ? 1 : 0;
    }

    public static int getPenalidadeAtributos(int acumulos) {
        if (acumulos >= 90) return 8;
        if (acumulos >= 80) return 5;
        if (acumulos >= 70) return 3;
        if (acumulos >= 60) return 2;
        return acumulos >= 50 ? 1 : 0;
    }

    public static void sincronizarModificadores(Efeito efeito) {
        int acumulos = Math.max(0, efeito.getStacks());
        Map<String, Double> mods = new HashMap<>();
        if (acumulos >= 20) {
            mods.put("DANO_BONUS_PERCENTUAL", (acumulos / 20) * 0.30);
            mods.put("MP_MAXIMO", -(double) (acumulos / 20));
        }
        if (acumulos >= 40) mods.put("MOVIMENTO", -1.0);
        int penalidade = getPenalidadeAtributos(acumulos);
        if (penalidade > 0) for (Atributo atributo : Atributo.values()) {
            mods.put(atributo.name(), -(double) penalidade);
        }
        efeito.setModificadores(mods);
        efeito.setDuracaoTUInicial(-1);
        efeito.setDuracaoTURestante(-1);
        efeito.setDanoPorTick(0);
        efeito.setIntervaloTickTU(0);
    }

    /** Os modificadores acompanham os acúmulos; apenas a perda de vida em 100 é um evento. */
    public static void acumular(Personagem p, Efeito ativo, int quantidade) {
        if (quantidade <= 0) return;
        int restantes = quantidade;
        while (restantes > 0) {
            int atuais = ativo.getStacks();
            int passo = Math.min(restantes, 100 - atuais);
            ativo.setStacks(atuais + passo);
            restantes -= passo;
            if (ativo.getStacks() == 100) {
                p.setVidas(Math.max(0, p.getVidas() - 1));
                ativo.setStacks(50);
                System.out.println(">>> CORRUPÇÃO: " + p.getNome() + " perdeu uma vida e voltou a 50 acúmulos.");
            }
        }
        sincronizarModificadores(ativo);
        p.recalcularAtributosEstatisticas();
    }
}
