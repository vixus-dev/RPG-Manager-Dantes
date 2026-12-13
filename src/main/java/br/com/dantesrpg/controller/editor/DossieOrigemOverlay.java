package br.com.dantesrpg.controller.editor;

import br.com.dantesrpg.model.Classe;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.Raça;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.List;
import java.util.Map;
import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Pop-up em camada (overlay) que apresenta o dossiê de Classe ou Raça do personagem.
 *
 * <p>Por viver dentro da mesma cena do editor, herda automaticamente o tema do andar ativo.
 * Fecha ao clicar fora do cartão, no botão de fechar ou com ESC.
 */
public final class DossieOrigemOverlay extends StackPane {
    private final Label rotuloTipo = new Label();
    private final Label titulo = new Label();
    private final Label subtitulo = new Label();
    private final VBox corpo = new VBox(16);
    private final ScrollPane rolagem = new ScrollPane(corpo);
    private final VBox cartao = new VBox();
    private final Button botaoFechar = new Button("×");

    public DossieOrigemOverlay() {
        getStyleClass().add("dossie-overlay");
        setVisible(false);
        setManaged(false);
        setFocusTraversable(true);

        Region cortina = new Region();
        cortina.getStyleClass().add("dossie-cortina");
        cortina.setOnMouseClicked(evento -> fechar());

        rotuloTipo.getStyleClass().add("dossie-eyebrow");
        titulo.getStyleClass().add("dossie-titulo");
        titulo.setWrapText(true);
        subtitulo.getStyleClass().add("dossie-subtitulo");
        subtitulo.setWrapText(true);
        VBox cabecalhoTexto = new VBox(2, rotuloTipo, titulo, subtitulo);
        HBox.setHgrow(cabecalhoTexto, Priority.ALWAYS);
        cabecalhoTexto.setMinWidth(0);

        botaoFechar.getStyleClass().add("dossie-fechar");
        botaoFechar.setAccessibleText("Fechar dossiê");
        botaoFechar.setTooltip(new Tooltip("Fechar (Esc)"));
        botaoFechar.setOnAction(evento -> fechar());

        HBox cabecalho = new HBox(12, cabecalhoTexto, botaoFechar);
        cabecalho.setAlignment(Pos.TOP_LEFT);
        cabecalho.getStyleClass().add("dossie-cabecalho");

        corpo.getStyleClass().add("dossie-corpo");
        corpo.setMinWidth(0);
        rolagem.setFitToWidth(true);
        rolagem.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rolagem.getStyleClass().add("dossie-rolagem");
        VBox.setVgrow(rolagem, Priority.ALWAYS);

        cartao.getStyleClass().add("dossie-card");
        cartao.getChildren().addAll(cabecalho, rolagem);
        cartao.setMaxWidth(780);
        cartao.setMinSize(0, 0);
        cartao.maxHeightProperty().bind(heightProperty().subtract(56));
        StackPane.setAlignment(cartao, Pos.CENTER);
        StackPane.setMargin(cartao, new Insets(28));

        getChildren().addAll(cortina, cartao);
        setOnKeyPressed(evento -> {
            if (evento.getCode() == KeyCode.ESCAPE) {
                fechar();
                evento.consume();
            }
        });
    }

    public void fechar() {
        setVisible(false);
        setManaged(false);
    }

    public boolean isAberto() {
        return isVisible();
    }

    // =============================================
    // === Classe
    // =============================================

    public void mostrarClasse(Personagem personagem) {
        Classe classe = personagem == null ? null : personagem.getClasse();
        corpo.getChildren().clear();
        rotuloTipo.setText("CLASSE");
        if (classe == null) {
            titulo.setText("Classe indisponível");
            subtitulo.setText("");
            corpo.getChildren().add(TextoRico.criar("Este personagem não possui uma classe definida."));
            abrir();
            return;
        }

        List<Habilidade> todas = EditorPaineis.habilidadesDaClasse(classe, personagem.getNivel());
        long desbloqueadas = todas.stream().filter(h -> personagem.getNivel() >= h.getNivelNecessario()).count();
        boolean v2Ativa = classe.isV2Desbloqueada(personagem);
        titulo.setText(classe.getNomeExibicao(personagem));
        String resumoNivel = "Nível " + personagem.getNivel() + "  •  " + desbloqueadas + " de " + todas.size()
            + " habilidades desbloqueadas";
        if (classe.possuiV2()) {
            resumoNivel += "  •  " + (v2Ativa
                ? "V2 ativa: " + classe.getNomeV2()
                : "V2 no Nv. " + classe.getNivelDesbloqueioV2() + ": " + classe.getNomeV2());
        }
        subtitulo.setText(resumoNivel);

        corpo.getChildren().add(TextoRico.criar(classe.getDescricao()));
        corpo.getChildren().add(secao("Modificadores de atributo", criarChipsDeAtributo(classe.getModificadoresDeAtributo(), null)));

        if (classe.possuiV2()) {
            VBox bloco = new VBox(8);
            bloco.getStyleClass().addAll("dossie-destaque", v2Ativa ? "dossie-destaque-ativo" : "dossie-destaque-bloqueado");
            Label estado = new Label(v2Ativa ? "DESBLOQUEADO" : "NV. " + classe.getNivelDesbloqueioV2());
            estado.getStyleClass().addAll("dossie-tag", v2Ativa ? "dossie-tag-ativo" : "dossie-tag-bloqueio");
            Label nome = new Label(classe.getNomeV2());
            nome.getStyleClass().add("dossie-skill-nome");
            Region espaco = new Region();
            HBox.setHgrow(espaco, Priority.ALWAYS);
            HBox topo = new HBox(8, nome, espaco, estado);
            topo.setAlignment(Pos.CENTER_LEFT);
            bloco.getChildren().add(topo);
            String descV2 = classe.getDescricaoV2();
            bloco.getChildren().add(TextoRico.criar(descV2 != null && !descV2.isBlank()
                ? descV2
                : "Evolução automática desbloqueada ao atingir o nível " + classe.getNivelDesbloqueioV2() + "."));
            corpo.getChildren().add(secao("Classe V2 (Nv. " + classe.getNivelDesbloqueioV2() + ")", bloco));
        }

        VBox lista = new VBox(8);
        if (todas.isEmpty()) {
            lista.getChildren().add(TextoRico.criar("Nenhuma habilidade listada."));
        }
        for (Habilidade habilidade : todas) {
            lista.getChildren().add(criarLinhaHabilidade(habilidade, personagem.getNivel()));
        }
        corpo.getChildren().add(secao("Habilidades da classe", lista));
        abrir();
    }

    // =============================================
    // === Raça
    // =============================================

    public void mostrarRaca(Personagem personagem) {
        Raça raca = personagem == null ? null : personagem.getRaca();
        corpo.getChildren().clear();
        rotuloTipo.setText("RAÇA");
        if (raca == null) {
            titulo.setText("Raça indisponível");
            subtitulo.setText("");
            corpo.getChildren().add(TextoRico.criar("Este personagem não possui uma raça definida."));
            abrir();
            return;
        }

        titulo.setText(raca.getNome());
        String nomeV2 = raca.getNomeV2();
        subtitulo.setText(nomeV2 == null ? "Herança racial"
            : raca.isV2() ? "Despertar ativo: " + nomeV2 : "Despertar disponível: " + nomeV2);

        corpo.getChildren().add(secao("Efeito racial", TextoRico.criar(raca.getDescricaoPassiva())));

        Map<Atributo, Integer> permanentes = raca.getAttributeModifiers(personagem);
        Map<Atributo, Integer> temporarios = raca.getTemporaryAttributeModifiers(personagem);
        corpo.getChildren().add(secao("Modificadores de atributo", criarChipsDeAtributo(permanentes, temporarios)));

        if (nomeV2 != null) {
            boolean desbloqueado = raca.isV2();
            VBox bloco = new VBox(8);
            bloco.getStyleClass().addAll("dossie-destaque", desbloqueado ? "dossie-destaque-ativo" : "dossie-destaque-bloqueado");
            Label estado = new Label(desbloqueado ? "DESBLOQUEADO" : "BLOQUEADO");
            estado.getStyleClass().addAll("dossie-tag", desbloqueado ? "dossie-tag-ativo" : "dossie-tag-bloqueio");
            Label nome = new Label(nomeV2);
            nome.getStyleClass().add("dossie-skill-nome");
            Region espaco = new Region();
            HBox.setHgrow(espaco, Priority.ALWAYS);
            HBox topo = new HBox(8, nome, espaco, estado);
            topo.setAlignment(Pos.CENTER_LEFT);
            bloco.getChildren().add(topo);
            bloco.getChildren().add(TextoRico.criar(desbloqueado
                ? raca.getDescricaoPassiva()
                : "Descrição oculta. Requer o desbloqueio da raça V2."));
            corpo.getChildren().add(secao("Despertar racial (V2)", bloco));
        }

        VBox habilidades = new VBox(8);
        List<Habilidade> raciais = raca.getRacialAbilities(personagem);
        if (raciais == null || raciais.isEmpty()) {
            habilidades.getChildren().add(TextoRico.criar("Nenhuma técnica racial ativa."));
        } else {
            for (Habilidade habilidade : raciais) {
                if (habilidade != null) {
                    habilidades.getChildren().add(criarLinhaHabilidade(habilidade, Integer.MAX_VALUE));
                }
            }
        }
        corpo.getChildren().add(secao("Habilidades raciais", habilidades));
        abrir();
    }

    // =============================================
    // === Blocos reutilizáveis
    // =============================================

    private VBox secao(String nome, javafx.scene.Node conteudo) {
        Label cabecalho = new Label(nome.toUpperCase(java.util.Locale.forLanguageTag("pt-BR")));
        cabecalho.getStyleClass().add("dossie-secao");
        VBox secao = new VBox(8, cabecalho, conteudo);
        secao.setMinWidth(0);
        return secao;
    }

    private FlowPane criarChipsDeAtributo(Map<Atributo, Integer> permanentes, Map<Atributo, Integer> temporarios) {
        FlowPane chips = new FlowPane(8, 8);
        boolean algum = false;
        for (Atributo atributo : Atributo.values()) {
            int base = permanentes == null ? 0 : permanentes.getOrDefault(atributo, 0);
            int temporario = temporarios == null ? 0 : temporarios.getOrDefault(atributo, 0);
            if (base != 0) {
                chips.getChildren().add(criarChip(atributo, base, false));
                algum = true;
            }
            if (temporario != 0) {
                chips.getChildren().add(criarChip(atributo, temporario, true));
                algum = true;
            }
        }
        if (!algum) {
            Label vazio = new Label("Nenhum modificador de atributo.");
            vazio.getStyleClass().add("rich-vazio");
            chips.getChildren().add(vazio);
        }
        return chips;
    }

    private Label criarChip(Atributo atributo, int valor, boolean temporario) {
        String sinal = valor > 0 ? "+" + valor : String.valueOf(valor);
        Label chip = new Label(atributo.name().substring(0, 3) + "  " + sinal + (temporario ? "  (temp.)" : ""));
        chip.getStyleClass().addAll("dossie-chip", valor > 0 ? "dossie-chip-positivo" : "dossie-chip-negativo");
        chip.setTooltip(new Tooltip(atributo.name() + (temporario ? " — bônus temporário" : "")));
        return chip;
    }

    private VBox criarLinhaHabilidade(Habilidade habilidade, int nivelDoPersonagem) {
        boolean desbloqueada = nivelDoPersonagem >= habilidade.getNivelNecessario();
        VBox cartaoHabilidade = new VBox(6);
        cartaoHabilidade.getStyleClass().add("dossie-skill");
        if (!desbloqueada) {
            cartaoHabilidade.getStyleClass().add("dossie-skill-bloqueada");
        }

        HBox topo = new HBox(8);
        topo.setAlignment(Pos.CENTER_LEFT);
        if (habilidade.getNivelNecessario() > 0 && nivelDoPersonagem != Integer.MAX_VALUE) {
            Label nivel = new Label("Nv. " + habilidade.getNivelNecessario());
            nivel.getStyleClass().add("dossie-nivel");
            topo.getChildren().add(nivel);
        }
        Label nome = new Label(habilidade.getNome());
        nome.getStyleClass().add("dossie-skill-nome");
        nome.setMinWidth(0);
        nome.setWrapText(true);
        HBox.setHgrow(nome, Priority.ALWAYS);
        nome.setMaxWidth(Double.MAX_VALUE);
        topo.getChildren().add(nome);

        boolean ativa = habilidade.getTipo() == TipoHabilidade.ATIVA;
        Label tipo = new Label(ativa ? "ATIVA" : "PASSIVA");
        tipo.getStyleClass().addAll("dossie-tag", ativa ? "dossie-tag-ativa" : "dossie-tag-passiva");
        topo.getChildren().add(tipo);
        if (habilidade.getCustoTU() > 0) {
            Label tu = new Label(habilidade.getCustoTU() + " TU");
            tu.getStyleClass().addAll("dossie-custo", "dossie-custo-tu");
            topo.getChildren().add(tu);
        }
        if (habilidade.getCustoMana() > 0) {
            Label mp = new Label(habilidade.getCustoMana() + " MP");
            mp.getStyleClass().addAll("dossie-custo", "dossie-custo-mp");
            topo.getChildren().add(mp);
        }
        if (!desbloqueada) {
            Label bloqueio = new Label("Requer Nv. " + habilidade.getNivelNecessario());
            bloqueio.getStyleClass().addAll("dossie-tag", "dossie-tag-bloqueio");
            topo.getChildren().add(bloqueio);
        }

        cartaoHabilidade.getChildren().addAll(topo, TextoRico.criar(habilidade.getDescricao()));
        return cartaoHabilidade;
    }

    private void abrir() {
        rolagem.setVvalue(0);
        setVisible(true);
        setManaged(true);
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            setOpacity(0);
            FadeTransition entrada = new FadeTransition(Duration.millis(160), this);
            entrada.setToValue(1);
            entrada.play();
        } else {
            setOpacity(1);
        }
        requestFocus();
    }
}
