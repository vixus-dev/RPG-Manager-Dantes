package br.com.dantesrpg.controller.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

/**
 * Renderiza descrições de habilidades, classes e raças com hierarquia visual: parágrafos curtos,
 * marcadores, linhas "Rótulo: texto" e destaque colorido para números, termos entre aspas/colchetes
 * e palavras-chave de dano, cura, mana, defesa, estados e tempo.
 *
 * <p>As cores vêm exclusivamente das classes CSS {@code rich-*} de {@code style.css}, de modo que
 * o resultado acompanha o tema de andar ativo.
 */
public final class TextoRico {
    private static final Pattern MARCADOR = Pattern.compile("^\\s*(?:[-•*·–]|\\d+[.)])\\s+(.*)$");
    private static final Pattern ROTULO = Pattern.compile("^([\\p{L}][\\p{L}0-9 ./()'’-]{1,28}):\\s+(.+)$");
    private static final Pattern FRASE = Pattern.compile("(?<=[.!?])\\s+(?=[\\p{Lu}\\d\\[\"“'«])");
    private static final int LIMITE_PARAGRAFO = 190;
    private static final int LIMITE_BLOCO = 170;

    private static final Pattern TOKENS = Pattern.compile(
        "(?<termo>\\[[^\\]]{1,60}\\]|\"[^\"]{1,60}\"|“[^”]{1,60}”|«[^»]{1,60}»)"
        + "|(?<num>\\b\\d*d\\d+\\b|[+\\-−]?\\d+(?:[.,]\\d+)?(?:\\s?(?:%|×|x\\b|TU\\b|MP\\b|HP\\b|PV\\b|metros?\\b|casas?\\b|turnos?\\b|ticks?\\b|hits?\\b|golpes?\\b|acertos?\\b|m\\b))?)"
        + "|(?<dano>\\b(?:dano|danos|crítico|críticos|crítica|críticas|ataque|ataques|golpe|golpes|perfura\\w*|penetra\\w*|execu\\w+|explos\\w+|rajada|investida)\\b)"
        + "|(?<cura>\\b(?:cura|curar|curas|regenera\\w*|vida|vidas|HP|PV|revive|ressuscita\\w*|vampirismo|drena\\w*)\\b)"
        + "|(?<mana>\\b(?:mana|MP)\\b)"
        + "|(?<defesa>\\b(?:escudo|escudos|armadura|armaduras|defesa|defesas|imune|imunidade|imunidades|resist\\w+|bloqueia\\w*|bloqueio|reduz\\w*|redução|proteç\\w+|barreira)\\b)"
        + "|(?<status>\\b(?:sangramento|veneno|queimadura|queimando|queima|atordoa\\w*|atordoado|stun|congel\\w+|maldi\\w+|marcado|debuff|buff|DoT|fraqueza|medo|lentidão|paralisia|choque|corrup\\w+|cego|cegueira|silêncio)\\b)"
        + "|(?<tempo>\\b(?:cooldown|recarga|duração|TU|turno|turnos|ticks?)\\b)",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);

    private static final String[] GRUPOS = {"termo", "num", "dano", "cura", "mana", "defesa", "status", "tempo"};

    private TextoRico() {
    }

    /** Cria o conteúdo; o primeiro parágrafo recebe destaque de resumo. */
    public static VBox criar(String texto) {
        VBox raiz = new VBox(8);
        raiz.getStyleClass().add("rich-text-box");
        raiz.setMinWidth(0);
        if (texto == null || texto.isBlank()) {
            Label vazio = new Label("Sem descrição registrada.");
            vazio.getStyleClass().add("rich-vazio");
            raiz.getChildren().add(vazio);
            return raiz;
        }

        boolean primeiro = true;
        for (String linhaBruta : texto.replace("\r", "").split("\n")) {
            String linha = linhaBruta.strip();
            if (linha.isEmpty()) {
                continue;
            }
            Matcher marcador = MARCADOR.matcher(linha);
            Matcher rotulo = ROTULO.matcher(linha);
            if (marcador.matches()) {
                raiz.getChildren().add(criarLinhaMarcador(marcador.group(1)));
            } else if (rotulo.matches()) {
                raiz.getChildren().add(criarLinhaRotulo(rotulo.group(1), rotulo.group(2)));
            } else {
                for (String bloco : agrupar(linha)) {
                    TextFlow fluxo = criarFluxo(bloco);
                    if (primeiro) {
                        fluxo.getStyleClass().add("rich-lead");
                    }
                    raiz.getChildren().add(fluxo);
                    primeiro = false;
                }
            }
            primeiro = false;
        }
        return raiz;
    }

    /** Divide parágrafos longos em blocos de uma ou duas frases para facilitar a leitura. */
    static List<String> agrupar(String paragrafo) {
        if (paragrafo.length() <= LIMITE_PARAGRAFO) {
            return List.of(paragrafo);
        }
        List<String> blocos = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        for (String frase : FRASE.split(paragrafo)) {
            if (atual.length() > 0 && atual.length() + frase.length() > LIMITE_BLOCO) {
                blocos.add(atual.toString());
                atual.setLength(0);
            }
            if (atual.length() > 0) {
                atual.append(' ');
            }
            atual.append(frase);
        }
        if (atual.length() > 0) {
            blocos.add(atual.toString());
        }
        return blocos;
    }

    private static HBox criarLinhaMarcador(String conteudo) {
        Region ponto = new Region();
        ponto.getStyleClass().add("rich-ponto");
        ponto.setMinSize(6, 6);
        ponto.setPrefSize(6, 6);
        ponto.setMaxSize(6, 6);
        HBox.setMargin(ponto, new Insets(7, 0, 0, 2));
        TextFlow fluxo = criarFluxo(conteudo);
        HBox.setHgrow(fluxo, Priority.ALWAYS);
        HBox linha = new HBox(8, ponto, fluxo);
        linha.setAlignment(Pos.TOP_LEFT);
        linha.setMinWidth(0);
        return linha;
    }

    private static HBox criarLinhaRotulo(String rotulo, String conteudo) {
        Label chip = new Label(rotulo);
        chip.getStyleClass().add("rich-rotulo");
        chip.setMinWidth(Region.USE_PREF_SIZE);
        TextFlow fluxo = criarFluxo(conteudo);
        HBox.setHgrow(fluxo, Priority.ALWAYS);
        HBox linha = new HBox(8, chip, fluxo);
        linha.setAlignment(Pos.TOP_LEFT);
        linha.setMinWidth(0);
        return linha;
    }

    /** Cria um fluxo de texto com destaques; também usado em linhas compactas de listas. */
    public static TextFlow criarFluxo(String conteudo) {
        TextFlow fluxo = new TextFlow();
        fluxo.setLineSpacing(3);
        fluxo.setMinWidth(0);
        fluxo.setMaxWidth(Double.MAX_VALUE);
        fluxo.getStyleClass().add("rich-flow");

        Matcher casamento = TOKENS.matcher(conteudo);
        int posicao = 0;
        while (casamento.find()) {
            if (casamento.start() > posicao) {
                fluxo.getChildren().add(criarTexto(conteudo.substring(posicao, casamento.start()), "rich-text"));
            }
            fluxo.getChildren().add(criarTexto(casamento.group(), "rich-text", "rich-" + grupoDe(casamento)));
            posicao = casamento.end();
        }
        if (posicao < conteudo.length()) {
            fluxo.getChildren().add(criarTexto(conteudo.substring(posicao), "rich-text"));
        }
        return fluxo;
    }

    private static String grupoDe(Matcher casamento) {
        for (String grupo : GRUPOS) {
            if (casamento.group(grupo) != null) {
                return grupo;
            }
        }
        return "text";
    }

    private static Text criarTexto(String valor, String... classes) {
        Text texto = new Text(valor);
        texto.getStyleClass().addAll(classes);
        return texto;
    }
}
