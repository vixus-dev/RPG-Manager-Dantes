package br.com.dantesrpg.controller.editor;

import br.com.dantesrpg.model.Classe;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Inventario;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.Raridade;
import br.com.dantesrpg.controller.util.ItemVisualUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntFunction;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Fábrica de pequenos painéis do editor de jogadores (indicadores, efeitos ativos, resumos).
 * Mantém {@code EditorJogadorController} focado em coordenação; aqui só há construção de nós
 * a partir do estado do {@link Personagem}, sem efeitos colaterais.
 */
public final class EditorPaineis {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private EditorPaineis() {
    }

    // =============================================
    // === Indicadores do painel (KPIs)
    // =============================================

    public static List<Node> criarIndicadores(Personagem p) {
        List<Node> tiles = new ArrayList<>();
        tiles.add(indicadorComBarra("Vida", formatar(p.getVidaAtual()) + " / " + formatar(p.getVidaMaxima()),
            razao(p.getVidaAtual(), p.getVidaMaxima()), "kpi-vida"));
        tiles.add(indicadorComBarra("Mana", formatar(p.getManaAtual()) + " / " + formatar(p.getManaMaxima()),
            razao(p.getManaAtual(), p.getManaMaxima()), "kpi-mana"));

        double escudos = p.getEscudoNormalAtual() + p.getEscudoSangueAtual() + p.getEscudoDivinoAtual() + p.getEscudoInfernalAtual();
        Node escudo = indicador("Escudo", escudos > 0 ? formatar(escudos) : "—",
            escudos > 0 ? "protegido" : "sem escudo", "kpi-escudo");
        Tooltip.install(escudo, new Tooltip(String.format(PT_BR,
            "Normal %s\nSangue %s\nDivino %s\nInfernal %s",
            formatar(p.getEscudoNormalAtual()), formatar(p.getEscudoSangueAtual()),
            formatar(p.getEscudoDivinoAtual()), formatar(p.getEscudoInfernalAtual()))));
        tiles.add(escudo);

        tiles.add(indicador("Armadura", String.valueOf(p.getArmaduraTotal()),
            String.format(PT_BR, "reduz %.1f%%", p.getReducaoDanoArmadura() * 100), "kpi-armadura"));
        tiles.add(indicador("Movimento", String.valueOf(p.getMovimento()), "casas por turno", "kpi-movimento"));
        tiles.add(indicador("Crítico", String.format(PT_BR, "%.1f%%", p.getTaxaCritica() * 100),
            String.format(PT_BR, "dano +%.1f%%", p.getDanoCritico() * 100), "kpi-critico"));
        tiles.add(indicador("Bônus de dano", String.format(PT_BR, "%+.1f%%", p.getBonusDanoPercentual() * 100),
            String.format(PT_BR, "sorte %+.1f%%", p.getSortePercentual() * 100), "kpi-dano"));
        tiles.add(indicador("Vidas", String.valueOf(p.getVidas()), "pecado " + p.getPecado(), "kpi-vidas"));
        return tiles;
    }

    private static VBox indicador(String legenda, String valor, String detalhe, String variante) {
        Label lblLegenda = new Label(legenda.toUpperCase(PT_BR));
        lblLegenda.getStyleClass().add("kpi-legenda");
        Label lblValor = new Label(valor);
        lblValor.getStyleClass().add("kpi-valor");
        Label lblDetalhe = new Label(detalhe);
        lblDetalhe.getStyleClass().add("kpi-detalhe");
        VBox tile = new VBox(1, lblLegenda, lblValor, lblDetalhe);
        tile.getStyleClass().addAll("kpi-tile", variante);
        tile.setMinWidth(112);
        tile.setPrefWidth(122);
        return tile;
    }

    private static VBox indicadorComBarra(String legenda, String valor, double proporcao, String variante) {
        VBox tile = indicador(legenda, valor, "", variante);
        tile.getChildren().remove(2);
        StackPane trilho = new StackPane();
        trilho.getStyleClass().add("kpi-barra-trilho");
        trilho.setMinHeight(6);
        trilho.setPrefHeight(6);
        trilho.setMaxHeight(6);
        Region preenchimento = new Region();
        preenchimento.getStyleClass().add("kpi-barra-preenchimento");
        preenchimento.setMaxHeight(6);
        preenchimento.maxWidthProperty().bind(trilho.widthProperty().multiply(Math.max(0, Math.min(1, proporcao))));
        StackPane.setAlignment(preenchimento, Pos.CENTER_LEFT);
        trilho.getChildren().add(preenchimento);
        VBox.setMargin(trilho, new javafx.geometry.Insets(5, 0, 1, 0));
        tile.getChildren().add(trilho);
        return tile;
    }

    // =============================================
    // === Resumo de atributos
    // =============================================

    public static FlowPane criarResumoAtributos(Personagem p, IntFunction<String> rank) {
        FlowPane chips = new FlowPane(8, 8);
        chips.getStyleClass().add("resumo-chips");
        Map<Atributo, Integer> finais = p.getAtributosFinais();
        Atributo maior = null;
        Atributo menor = null;
        int soma = 0;
        for (Atributo atributo : Atributo.values()) {
            int valor = finais.getOrDefault(atributo, 1);
            soma += valor;
            if (maior == null || valor > finais.getOrDefault(maior, 1)) {
                maior = atributo;
            }
            if (menor == null || valor < finais.getOrDefault(menor, 1)) {
                menor = atributo;
            }
        }
        int media = Math.round((float) soma / Atributo.values().length);
        chips.getChildren().add(chipInfo("Total", String.valueOf(soma), "resumo-neutro"));
        if (maior != null) {
            chips.getChildren().add(chipInfo("Maior", rotuloAtributo(maior) + " " + finais.getOrDefault(maior, 1), "resumo-positivo"));
        }
        if (menor != null) {
            chips.getChildren().add(chipInfo("Menor", rotuloAtributo(menor) + " " + finais.getOrDefault(menor, 1), "resumo-negativo"));
        }
        chips.getChildren().add(chipInfo("Média", media + " (" + rank.apply(media) + ")", "resumo-neutro"));
        return chips;
    }

    public static HBox chipInfo(String legenda, String valor, String variante) {
        Label lblLegenda = new Label(legenda);
        lblLegenda.getStyleClass().add("chip-info-legenda");
        Label lblValor = new Label(valor);
        lblValor.getStyleClass().add("chip-info-valor");
        HBox chip = new HBox(6, lblLegenda, lblValor);
        chip.setAlignment(Pos.CENTER_LEFT);
        chip.getStyleClass().addAll("chip-info", variante);
        return chip;
    }

    private static String rotuloAtributo(Atributo atributo) {
        return atributo.name().substring(0, 3);
    }

    // =============================================
    // === Efeitos ativos
    // =============================================

    public static VBox criarListaEfeitos(Personagem p) {
        VBox raiz = new VBox(6);
        raiz.getStyleClass().add("efeitos-lista");
        List<Efeito> efeitos = new ArrayList<>();
        List<Efeito> recargas = new ArrayList<>();
        for (Efeito efeito : p.getEfeitosAtivos().values()) {
            if (efeito == null) {
                continue;
            }
            if (efeito.getNome() != null && efeito.getNome().startsWith("CD:")) {
                recargas.add(efeito);
            } else {
                efeitos.add(efeito);
            }
        }
        efeitos.sort(Comparator.comparing(Efeito::getNome, Comparator.nullsLast(String::compareToIgnoreCase)));
        recargas.sort(Comparator.comparingInt(Efeito::getDuracaoTURestante));

        if (efeitos.isEmpty()) {
            Label vazio = new Label("Nenhum efeito ativo no momento.");
            vazio.getStyleClass().add("rich-vazio");
            raiz.getChildren().add(vazio);
        }
        for (Efeito efeito : efeitos) {
            raiz.getChildren().add(criarLinhaEfeito(efeito));
        }
        if (!recargas.isEmpty()) {
            Label titulo = new Label("RECARGAS");
            titulo.getStyleClass().add("dossie-secao");
            VBox.setMargin(titulo, new javafx.geometry.Insets(6, 0, 0, 0));
            FlowPane chips = new FlowPane(6, 6);
            for (Efeito recarga : recargas) {
                String nome = recarga.getNome().substring(3).trim();
                chips.getChildren().add(chipInfo(nome, recarga.getDuracaoTURestante() + " TU", "resumo-neutro"));
            }
            raiz.getChildren().addAll(titulo, chips);
        }
        return raiz;
    }

    private static HBox criarLinhaEfeito(Efeito efeito) {
        String variante = switch (efeito.getTipo()) {
            case BUFF -> "efeito-buff";
            case DEBUFF -> "efeito-debuff";
            case DOT -> "efeito-dot";
        };
        String tipo = switch (efeito.getTipo()) {
            case BUFF -> "BUFF";
            case DEBUFF -> "DEBUFF";
            case DOT -> "DOT";
        };
        Label badge = new Label(tipo);
        badge.getStyleClass().addAll("efeito-badge", variante);
        badge.setMinWidth(Region.USE_PREF_SIZE);

        Label nome = new Label(efeito.getNome());
        nome.getStyleClass().add("efeito-nome");
        nome.setMinWidth(0);
        nome.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(nome, Priority.ALWAYS);

        HBox linha = new HBox(8, badge, nome);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().addAll("efeito-linha", variante);
        if (efeito.getStacks() > 1) {
            Label stacks = new Label("×" + efeito.getStacks());
            stacks.getStyleClass().add("efeito-stacks");
            linha.getChildren().add(stacks);
        }
        Label duracao = new Label(efeito.getDuracaoTURestante() > 0 ? efeito.getDuracaoTURestante() + " TU" : "∞");
        duracao.getStyleClass().add("efeito-duracao");
        duracao.setMinWidth(Region.USE_PREF_SIZE);
        linha.getChildren().add(duracao);

        StringBuilder dica = new StringBuilder(efeito.getNome());
        if (efeito.getModificadores() != null && !efeito.getModificadores().isEmpty()) {
            efeito.getModificadores().forEach((chave, valor) ->
                dica.append("\n").append(chave.replace('_', ' ')).append(": ").append(formatar(valor)));
        }
        if (efeito.getDanoPorTick() != 0) {
            dica.append("\nDano por tick: ").append(efeito.getDanoPorTick());
        }
        Tooltip.install(linha, new Tooltip(dica.toString()));
        return linha;
    }

    // =============================================
    // === Equipamento
    // =============================================

    /** Chips de itens equipados, com borda na cor da raridade. */
    public static FlowPane criarChipsEquipados(Personagem p) {
        FlowPane chips = new FlowPane(6, 6);
        chips.getStyleClass().add("avatar-chips");
        p.getArmasEquipadas().forEach(arma -> chips.getChildren().add(chipItem(arma)));
        if (p.getArmaduraEquipada() != null) {
            chips.getChildren().add(chipItem(p.getArmaduraEquipada()));
        }
        if (p.getAmuleto1() != null) {
            chips.getChildren().add(chipItem(p.getAmuleto1()));
        }
        if (p.getAmuleto2() != null) {
            chips.getChildren().add(chipItem(p.getAmuleto2()));
        }
        if (chips.getChildren().isEmpty()) {
            Label vazio = new Label("Sem equipamento");
            vazio.getStyleClass().add("rich-vazio");
            chips.getChildren().add(vazio);
        }
        return chips;
    }

    private static Label chipItem(Item item) {
        Label chip = new Label(item.getNomeComOverclock());
        chip.getStyleClass().add("avatar-chip");
        Raridade raridade = ItemVisualUtils.obterRaridade(item);
        if (raridade != null) {
            chip.getStyleClass().add("rarity-" + raridade.name().toLowerCase(Locale.ROOT));
        }
        chip.setMaxWidth(190);
        chip.setTooltip(new Tooltip(item.getNomeComOverclock()));
        return chip;
    }

    /** Faixa com empunhadura (pips), defesa, itens na mochila e moedas. */
    public static VBox criarResumoEquipamento(Personagem p) {
        VBox raiz = new VBox(8);
        raiz.getStyleClass().add("equip-resumo");

        int maximo = Math.max(0, p.getWieldingMaximo());
        int ocupado = Math.max(0, p.getWieldingOcupado());
        HBox pips = new HBox(4);
        pips.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < Math.min(maximo, 12); i++) {
            Region pip = new Region();
            pip.getStyleClass().addAll("wield-pip", i < ocupado ? "wield-pip-on" : "wield-pip-off");
            pips.getChildren().add(pip);
        }
        Label legenda = new Label("EMPUNHADURA");
        legenda.getStyleClass().add("kpi-legenda");
        Label contagem = new Label(ocupado + " / " + maximo);
        contagem.getStyleClass().add("chip-info-valor");
        HBox linhaPips = new HBox(10, legenda, pips, contagem);
        linhaPips.setAlignment(Pos.CENTER_LEFT);

        Inventario inventario = p.getInventario();
        int totalItens = 0;
        int distintos = 0;
        if (inventario != null) {
            for (int quantidade : inventario.getItensAgrupados().values()) {
                totalItens += quantidade;
                distintos++;
            }
        }
        FlowPane chips = new FlowPane(8, 8);
        chips.getChildren().add(chipInfo("Defesa", String.valueOf(p.getArmaduraTotal()), "resumo-neutro"));
        chips.getChildren().add(chipInfo("Mochila", totalItens + " itens (" + distintos + " tipos)", "resumo-neutro"));
        if (inventario != null) {
            chips.getChildren().add(chipInfo("Moedas", inventario.getMoedasOuro() + " ouro · "
                + inventario.getMoedasPrata() + " prata · " + inventario.getMoedasBronze() + " bronze", "resumo-neutro"));
        }
        raiz.getChildren().addAll(linhaPips, chips);
        return raiz;
    }

    // =============================================
    // === Habilidades
    // =============================================

    /** Lista todas as técnicas registradas para a classe, ordenadas por nível. */
    public static List<Habilidade> habilidadesDaClasse(Classe classe) {
        return habilidadesDaClasse(classe, 99);
    }

    /** Lista as técnicas da classe adaptadas para o nível informado. */
    public static List<Habilidade> habilidadesDaClasse(Classe classe, int nivel) {
        List<Habilidade> ordenadas = new ArrayList<>();
        if (classe == null) {
            return ordenadas;
        }
        // Um personagem de nível máximo serve apenas para listar todas as técnicas registradas.
        Personagem modelo = new Personagem("Dummy", null, classe, 99, new HashMap<>(), 100, 10);
        List<Habilidade> todas = classe.getHabilidades(modelo);
        if (todas != null) {
            todas.stream()
                .filter(Objects::nonNull)
                .map(hab -> classe.adaptarHabilidade(hab, nivel))
                .forEach(ordenadas::add);
        }
        ordenadas.sort(Comparator.comparingInt(Habilidade::getNivelNecessario));
        return ordenadas;
    }

    // =============================================
    // === Formatação
    // =============================================

    public static String formatar(double valor) {
        double arredondado = Math.round(valor * 10.0) / 10.0;
        if (arredondado == (long) arredondado) {
            return String.format(PT_BR, "%d", (long) arredondado);
        }
        return String.format(PT_BR, "%.1f", arredondado);
    }

    private static double razao(double atual, double maximo) {
        return maximo > 0 ? Math.max(0, Math.min(1, atual / maximo)) : 0;
    }
}
