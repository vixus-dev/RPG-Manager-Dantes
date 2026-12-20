package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.controller.map.RenderizadorMapa;
import br.com.dantesrpg.model.map.persistence.TileRegistry;
import br.com.dantesrpg.controller.map.render3d.dominios.CenarioDominio3D;
import br.com.dantesrpg.controller.map.render3d.dominios.ContextoDominio3D;
import br.com.dantesrpg.controller.map.render3d.dominios.DominioVisualUtil;
import br.com.dantesrpg.controller.map.render3d.dominios.RegistroCenariosDominio3D;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.elementos.BarreiraDominio;
import br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
import br.com.dantesrpg.model.map.*;
import br.com.dantesrpg.model.resources.images.CharacterImageResolver;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.*;
import javafx.scene.shape.*;
import javafx.scene.transform.*;
import javafx.util.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Tabuleiro 3D incremental. O worker recebe apenas cópias dos dados de cada bloco. */
public final class RenderizadorMapa3D implements RenderizadorMapa {
    private final StackPane raiz = new StackPane();
    private final Pane legendas = new Pane();
    private final VBox controles = new VBox(4);
    private final FlowPane botoesCamera = new FlowPane(4,4);
    private final Set<KeyCode> teclas = EnumSet.noneOf(KeyCode.class);
    private boolean actorLock, rotacaoAtiva;
    private double velocidade = 8, velocidadeRotacao = -20;
    private long ultimoQuadro;
    private Personagem atorTravado;
    private Personagem atorTurnoVisual;
    private ToggleButton modoLivre;
    private final AnimationTimer movimentoCamera = new AnimationTimer() {
        @Override public void handle(long agora) {
            if (ultimoQuadro == 0) { ultimoQuadro = agora; return; }
            double dt = Math.min((agora - ultimoQuadro) / 1_000_000_000.0, .1);
            ultimoQuadro = agora;
            if (ativo && animar && !fechado) {
                double dtBruto = Math.min(dt, 0.05);
                avancarAnimacoesQuebra(dtBruto);
                int qtdMiniaturas = miniaturas.size();
                double intervaloAlvo = qtdMiniaturas <= 8 ? 0.0 : (qtdMiniaturas <= 18 ? (1.0 / 30.0) : (1.0 / 20.0));
                acumuladorAnimSegundos += dt;
                if (acumuladorAnimSegundos >= intervaloAlvo) {
                    double dtAnim = Math.min(acumuladorAnimSegundos, 0.08);
                    acumuladorAnimSegundos = 0.0;
                    if (motorAnimacoes.temAnimacoes()) {
                        motorAnimacoes.avancar(dtAnim);
                    }
                    avancarAnimacoesDominios(dtAnim);
                    avancarAnimacaoChamas3D(agora);
                }
            }
            if (actorLock) {
                if (atorTravado != null) centralizar(atorTravado);
                if (rotacaoAtiva && atorTravado != null) girar(velocidadeRotacao * dt, 0);
            } else {
                double x = (teclas.contains(KeyCode.D) ? 1 : 0) - (teclas.contains(KeyCode.A) ? 1 : 0);
                double z = (teclas.contains(KeyCode.W) ? 1 : 0) - (teclas.contains(KeyCode.S) ? 1 : 0);
                double magnitude = Math.hypot(x, z);
                if (magnitude > 0) deslocar(x / magnitude * velocidade * dt, z / magnitude * velocidade * dt);
            }
        }
    };
    private final Group mundo = new Group(), terreno = new Group(), terrenoInteriorDominio = new Group(),
            pisosDominios3D = new Group(), pecas = new Group(), preview = new Group(),
            cenariosDominios3D = new Group(), dominios3D = new Group(), efeitosQuebraDominio3D = new Group();
    private List<Dominio> dominiosGrau1 = List.of();
    private List<Dominio> dominiosIrrestritos = List.of();
    private final List<CenarioAtivo> cenariosAtivos = new ArrayList<>();
    private final List<QuebraBarreiraAnim> quebrasAtivas = new ArrayList<>();
    private final Set<String> barreirasDestacadas = new HashSet<>();
    private final Set<Long> celulasParedesConvertidas = new HashSet<>();
    private final Map<Long, Set<String>> cssDominioOcultoPorCelula = new HashMap<>();
    private Dominio dominioFocoInterior;
    private String assinaturaDominios3D = "";
    private boolean interiorDominioSujo;
    private boolean cenariosDominioSujo;
    private final Group cameraRig = new Group();
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final SubScene cena;
    private final Translate centro = new Translate();
    private final Rotate giro = new Rotate(0, Rotate.Y_AXIS), inclinacao = new Rotate(-45, Rotate.X_AXIS);
    private final Map<CoordenadaMapa, Group> blocos = new HashMap<>();
    private final Set<CoordenadaMapa> sujos = new LinkedHashSet<>();
    private final Map<Personagem, Miniatura> miniaturas = new IdentityHashMap<>();
    private final Map<String, PhongMaterial> materiais = new HashMap<>();
    private final FabricaMiniatura3D fabricaMiniaturas = new FabricaMiniatura3D();
    private final MotorAnimacao3D motorAnimacoes = new MotorAnimacao3D();
    private final Set<Personagem> alvos = Collections.newSetFromMap(new IdentityHashMap<>());
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "malhas-tabuleiro"); t.setDaemon(true); return t;
    });
    private final Map<CoordenadaMapa, Future<?>> pendentes = new HashMap<>();
    private final Map<CoordenadaMapa, Long> revisoes = new HashMap<>();
    private final BiConsumer<CoordenadaMapa, MouseEvent> clique;
    private final Consumer<CoordenadaMapa> hover;
    private final Predicate<Personagem> jogador;
    private final Supplier<Personagem> ator;
    private final Label mensagem = new Label("Selecione uma arena para começar.");
    private final Rectangle amostraFundo = new Rectangle(), amostraChao = new Rectangle();
    private EstadoMapa estado;
    private List<Personagem> combatentes = List.of();
    private long geracao;
    private boolean ativo, fechado, agendado, paredesBaixas, animar = true;
    private double acumuladorAnimSegundos;
    private double distancia = 30, ancoraX, ancoraY;
    private boolean arrastou;
    private CoordenadaMapa ultimoHover;
    private BooleanSupplier modoArremessoAtivo = () -> false;
    private BiConsumer<Integer, Integer> arremessoDragPreview;
    private BiConsumer<Integer, Integer> arremessoDragConfirm;
    private boolean arrastandoArremesso3D;
    private double ancoraArremessoX, ancoraArremessoY;
    private Runnable aoReposicionarLegendas;
    private final AnimationTimer legendasAnimadas = new AnimationTimer() {
        @Override public void handle(long now) {
            posicionarLegendas();
            if (miniaturas.values().stream().noneMatch(m -> m.movimento != null
                    && m.movimento.getStatus() == Animation.Status.RUNNING)) stop();
        }
    };

    public RenderizadorMapa3D(BiConsumer<CoordenadaMapa, MouseEvent> clique,
            Consumer<CoordenadaMapa> hover, Predicate<Personagem> jogador, Supplier<Personagem> ator) {
        this.clique=clique; this.hover=hover; this.jogador=jogador; this.ator=ator;
        raiz.getStyleClass().add("mapa3d-raiz"); raiz.setUserData(this);
        raiz.setMinSize(0,0);
        mundo.getChildren().addAll(terreno, terrenoInteriorDominio, pisosDominios3D, pecas, preview,
                cenariosDominios3D, dominios3D, efeitosQuebraDominio3D);
        terrenoInteriorDominio.setVisible(false);
        pisosDominios3D.setMouseTransparent(true);
        cenariosDominios3D.setMouseTransparent(true);
        efeitosQuebraDominio3D.setMouseTransparent(true);
        camera.setNearClip(.1); camera.setFarClip(4000); camera.setFieldOfView(40);
        camera.setTranslateZ(-distancia);
        cameraRig.getTransforms().addAll(centro, giro, inclinacao);
        cameraRig.getChildren().add(camera);
        PointLight luz = new PointLight(Color.color(.48,.48,.48));
        luz.setTranslateY(-100); luz.setTranslateZ(-50);
        Group cenaRaiz = new Group(mundo, cameraRig, new AmbientLight(Color.color(.55,.55,.55)), luz);
        cena = new SubScene(cenaRaiz, 800, 600, true, SceneAntialiasing.DISABLED);
        cena.setCamera(camera);
        cena.widthProperty().bind(raiz.widthProperty()); cena.heightProperty().bind(raiz.heightProperty());
        cena.widthProperty().addListener(o -> posicionarLegendas());
        cena.heightProperty().addListener(o -> posicionarLegendas());
        legendas.setPickOnBounds(false);
        Rectangle recorteTokens=new Rectangle();
        recorteTokens.widthProperty().bind(legendas.widthProperty());
        recorteTokens.heightProperty().bind(legendas.heightProperty()); legendas.setClip(recorteTokens);
        legendas.addEventHandler(MouseEvent.MOUSE_PRESSED,e -> cena.fireEvent(e.copyFor(cena,cena)));
        legendas.addEventHandler(MouseEvent.MOUSE_DRAGGED,e -> cena.fireEvent(e.copyFor(cena,cena)));
        legendas.addEventHandler(MouseEvent.MOUSE_RELEASED,e -> cena.fireEvent(e.copyFor(cena,cena)));
        legendas.setOnScroll(e -> { cena.fireEvent(e.copyFor(cena,cena)); e.consume(); });
        preview.setMouseTransparent(true);
        controles.visibleProperty().bind(raiz.visibleProperty());
        controles.managedProperty().bind(controles.visibleProperty());
        controles.getStyleClass().add("mapa3d-controles");
        controles.setMinWidth(0);
        controles.setMaxHeight(Region.USE_PREF_SIZE);
        controles.setAlignment(Pos.TOP_CENTER);
        controles.setPickOnBounds(false);
        ToggleButton expandir = new ToggleButton("Câmera");
        controles.maxWidthProperty().bind(javafx.beans.binding.Bindings.when(expandir.selectedProperty())
                .then(javafx.beans.binding.Bindings.min(420,
                        javafx.beans.binding.Bindings.max(260, raiz.widthProperty().subtract(640))))
                .otherwise(Region.USE_PREF_SIZE));
        SVGPath seta = new SVGPath();
        seta.setContent("M 1 2 L 6 7 L 11 2");
        seta.getStyleClass().add("mapa3d-seta");
        expandir.setGraphic(seta);
        expandir.getStyleClass().add("mapa3d-retrair");
        expandir.setAccessibleText("Mostrar ou ocultar controles da câmera");
        expandir.setTooltip(new Tooltip("Mostrar ou ocultar controles da câmera"));
        botoesCamera.setAlignment(Pos.CENTER);
        botoesCamera.setMinWidth(0);
        botoesCamera.setPickOnBounds(false);
        botoesCamera.visibleProperty().bind(expandir.selectedProperty());
        botoesCamera.managedProperty().bind(botoesCamera.visibleProperty());
        ToggleGroup modos = new ToggleGroup();
        ToggleButton livre = new ToggleButton("Free roam"), lock = new ToggleButton("Actor lock");
        modoLivre = livre;
        livre.setToggleGroup(modos); lock.setToggleGroup(modos); livre.setSelected(true);
        ToggleButton rotacao = new ToggleButton("Iniciar rotação");
        rotacao.setOnAction(e -> { rotacaoAtiva = rotacao.isSelected();
            rotacao.setText(rotacaoAtiva ? "Pausar rotação" : "Iniciar rotação"); });
        Slider ajusteRotacao = new Slider(-45, 45, velocidadeRotacao);
        ajusteRotacao.setPrefWidth(130); ajusteRotacao.setAccessibleText("Direção e velocidade de rotação");
        ajusteRotacao.setTooltip(new Tooltip("Esquerda ou direita; centro interrompe a rotação"));
        ajusteRotacao.valueProperty().addListener((o, a, v) -> velocidadeRotacao = v.doubleValue());
        FlowPane controlesRotacao = new FlowPane(8, 4, rotacao, new Label("Esquerda"), ajusteRotacao, new Label("Direita"));
        controlesRotacao.setMinWidth(0);
        controlesRotacao.prefWrapLengthProperty().bind(javafx.beans.binding.Bindings.max(180, botoesCamera.widthProperty().subtract(8)));
        controlesRotacao.setAlignment(Pos.CENTER);
        controlesRotacao.visibleProperty().bind(lock.selectedProperty());
        controlesRotacao.managedProperty().bind(controlesRotacao.visibleProperty());
        modos.selectedToggleProperty().addListener((o, anterior, selecionado) -> {
            if (selecionado == null) { anterior.setSelected(true); return; }
            actorLock = selecionado == lock; teclas.clear();
            if (actorLock) { if (atorTravado == null) atorTravado = ator.get(); focarAtor(); }
        });
        botoesCamera.getChildren().addAll(livre, lock, controlesRotacao,
                botao("Restaurar", this::restaurar));
        ToggleButton baixas = new ToggleButton("Paredes baixas");
        baixas.setOnAction(e -> { paredesBaixas=baixas.isSelected(); ajustarParedes(); });
        ToggleButton movimento = new ToggleButton("Animações"); movimento.setSelected(true);
        movimento.setOnAction(e -> { animar=movimento.isSelected(); if (!animar) finalizarMovimentos(); });
        botoesCamera.getChildren().addAll(baixas,movimento);
        controles.getChildren().addAll(expandir,botoesCamera);
        StackPane.setAlignment(controles,Pos.TOP_CENTER); StackPane.setMargin(controles,new Insets(8));
        mensagem.getStyleClass().add("mapa3d-mensagem"); mensagem.setMouseTransparent(true);
        StackPane.setAlignment(mensagem,Pos.BOTTOM_LEFT); StackPane.setMargin(mensagem,new Insets(8));
        amostraFundo.getStyleClass().add("mapa3d-amostra-fundo");
        amostraChao.getStyleClass().add("mapa3d-amostra-chao");
        for (Rectangle r : List.of(amostraFundo, amostraChao)) { r.setManaged(false); r.setVisible(false); }
        amostraFundo.fillProperty().addListener(o -> atualizarFundoCena());
        amostraChao.fillProperty().addListener(o -> atualizarPaleta());
        raiz.getChildren().addAll(cena,legendas,controles,mensagem,amostraFundo,amostraChao);
        configurarMouse();
        configurarTeclado();
        raiz.sceneProperty().addListener((o,a,b) -> { if(b==null) finalizarMovimentos(); });
    }

    private Button botao(String texto, Runnable acao) {
        Button b=new Button(texto); b.setOnAction(e -> acao.run()); b.setAccessibleText(texto);
        b.setTooltip(new Tooltip(texto)); return b;
    }
    public Node getNode() { return raiz; }
    public Node getControles() { return controles; }
    public SubScene getSubScene() { return cena; }
    public int getQuantidadeMiniaturas() { return miniaturas.size(); }
    public boolean isCarregando() { return !pendentes.isEmpty() || !sujos.isEmpty() || agendado; }
    public boolean isEmModoInteriorDominio() { return dominioFocoInterior != null; }
    public int getQuantidadeEsferasDominio() { return dominios3D.getChildren().size(); }
    public int getQuantidadeCenariosDominio() { return cenariosAtivos.size(); }
    public Group getGrupoCenariosDominios3D() { return cenariosDominios3D; }

    /** Posição atual da câmera no espaço de mundo do tabuleiro (X, Y, Z). */
    public Point3D getPosicaoCameraMundo() {
        return cameraRig.localToParent(camera.getTranslateX(), camera.getTranslateY(), camera.getTranslateZ());
    }

    public boolean isAnimar() { return animar; }
    public void setAnimar(boolean valor) {
        this.animar = valor;
        if (!valor) {
            finalizarMovimentos();
        }
    }

    /** Avança as animações contínuas dos cenários 3D de domínios ativos. */
    public void avancarAnimacoesDominios(double dt) {
        if (fechado || !animar || cenariosAtivos.isEmpty() || !Double.isFinite(dt) || dt <= 0.0) {
            return;
        }
        double passo = Math.min(dt, 0.05);
        for (CenarioAtivo ativoCenario : cenariosAtivos) {
            ativoCenario.cenario().atualizar(passo);
        }
    }

    /** Posiciona a câmera diretamente em um foco/distância/rotação específicos (útil para enquadramentos e QA). */
    public void posicionarCamera(double focoX, double focoZ, double novaDistancia,
                                 double anguloGiro, double anguloInclinacao) {
        centro.setX(focoX);
        centro.setZ(focoZ);
        giro.setAngle(anguloGiro);
        inclinacao.setAngle(anguloInclinacao);
        distancia = Math.max(4, Math.min(1500, novaDistancia));
        camera.setTranslateZ(-distancia);
        atualizarFundoCena();
        posicionarLegendas();
    }

    public void carregar(EstadoMapa novo) {
        geracao++; cancelarPendentes(); estado=novo;
        blocos.clear(); terreno.getChildren().clear(); terrenoInteriorDominio.getChildren().clear();
        limparCenariosDominioAtivos();
        limparAnimacoesQuebra();
        sujos.clear(); revisoes.clear(); preview.getChildren().clear();
        for(int x=0;x<estado.getLargura();x+=16) for(int y=0;y<estado.getAltura();y+=16)
            sujos.add(new CoordenadaMapa(x/16,y/16));
        assinaturaDominios3D="";
        aplicarEstadoDominios(false);
        restaurar(); agendar();
    }
    public void atualizarCelula(CoordenadaMapa c) {
        if (estado==null || c==null) return;
        for(CoordenadaMapa p : List.of(c,new CoordenadaMapa(c.x()-1,c.y()),new CoordenadaMapa(c.x()+1,c.y()),
                new CoordenadaMapa(c.x(),c.y()-1),new CoordenadaMapa(c.x(),c.y()+1))) {
            if(estado.contem(p.x(),p.y())) {
                CoordenadaMapa bloco = new CoordenadaMapa(p.x()/16,p.y()/16);
                sujos.add(bloco); revisoes.merge(bloco,1L,Long::sum);
            }
        }
        if (dominioFocoInterior != null && !interiorDominioSujo) {
            interiorDominioSujo = true;
            Platform.runLater(() -> {
                interiorDominioSujo = false;
                if (!fechado && dominioFocoInterior != null) {
                    reconstruirTerrenoInteriorDominio();
                    reconstruirPisosDominios();
                }
            });
        }
        if (!cenariosAtivos.isEmpty() && !cenariosDominioSujo && celulaAfetaPilaresDeCenario(c)) {
            cenariosDominioSujo = true;
            Platform.runLater(() -> {
                cenariosDominioSujo = false;
                if (!fechado && estado != null) {
                    assinaturaDominios3D = "";
                    aplicarEstadoDominios(false);
                }
            });
        }
        agendar();
    }
    private boolean celulaAfetaPilaresDeCenario(CoordenadaMapa c) {
        for (CenarioAtivo ca : cenariosAtivos) {
            if (ca.cenario().converterParedesEmPilares() && ca.contexto().contemCelula(c.x(), c.y())) {
                return true;
            }
        }
        return false;
    }
    private void agendar() {
        if(!ativo || fechado || agendado || sujos.isEmpty()) return;
        agendado=true;
        Platform.runLater(() -> { agendado=false; if(ativo && !fechado) construirPendentes(); });
    }
    private void construirPendentes() {
        long versao=geracao;
        for(CoordenadaMapa bloco : List.copyOf(sujos)) {
            sujos.remove(bloco);
            Future<?> anterior=pendentes.remove(bloco); if(anterior!=null) anterior.cancel(true);
            List<GeometriaTabuleiro.Celula> copia=new ArrayList<>();
            for(int x=bloco.x()*16;x<Math.min(estado.getLargura(),bloco.x()*16+16);x++)
                for(int y=bloco.y()*16;y<Math.min(estado.getAltura(),bloco.y()*16+16);y++) {
                    if (estado.semSuperficie(x,y)) continue;
                    List<String> marcas=new ArrayList<>(estado.getMarcas(x,y));
                    marcas.addAll(resolverMarcasEfeitoSolo(x, y));
                    Set<String> cssOcultos = cssDominioOcultoPorCelula.get(Dominio.coordKey(x, y));
                    marcas.removeIf(m -> !(m.contains("alcance") || m.startsWith("zona-") || m.startsWith("efeito:")
                            || m.equals("tempestade-agua-overlay") || m.startsWith("arremesso-") || m.equals("alvo-parede-destacada"))
                            || (cssOcultos != null && cssOcultos.contains(m)));
                    boolean parede=paredeVisual(x,y);
                    copia.add(new GeometriaTabuleiro.Celula(x,y,estado.getTile(x,y).getId(),parede,
                            new boolean[]{paredeVisual(x,y-1),paredeVisual(x,y+1),paredeVisual(x-1,y),paredeVisual(x+1,y)},List.copyOf(marcas)));
                }
            long revisao=revisoes.getOrDefault(bloco,0L);
            pendentes.put(bloco,executor.submit(() -> {
                try {
                    var dados=GeometriaTabuleiro.construir(copia);
                    if(Thread.currentThread().isInterrupted()) return;
                    Platform.runLater(() -> {
                        if(fechado || geracao!=versao || revisoes.getOrDefault(bloco,0L)!=revisao) return;
                        pendentes.remove(bloco);
                        Group grupo=blocos.computeIfAbsent(bloco,k -> { Group g=new Group(); terreno.getChildren().add(g); return g; });
                        grupo.getChildren().setAll(dados.stream().map(this::criarMalha).toList());
                        ajustarParedes(); mensagem.setVisible(!pendentes.isEmpty());
                    });
                } catch (RuntimeException erro) {
                    System.err.println("MAPA 3D: Falha no bloco "+bloco+": "+erro.getMessage());
                    Platform.runLater(() -> { if(geracao==versao && !fechado) {
                        pendentes.remove(bloco); mensagem.setText("Falha ao preparar cenário. Use a vista 2D."); mensagem.setVisible(true);
                    }});
                }
            }));
        }
        mensagem.setText("Preparando tabuleiro…"); mensagem.setVisible(!pendentes.isEmpty());
    }
    private List<String> resolverMarcasEfeitoSolo(int x, int y) {
        List<String> marcasEfeito = new ArrayList<>();
        if (estado.isCarvaoAceso(x, y)) {
            marcasEfeito.add("efeito:CARVAO_FOGO");
        }
        for (var ef : estado.getEfeitosBase(x, y)) {
            if (ef != null && ef.getTipo() == TerrainData.TipoEfeitoSolo.FOGO
                    && ef.isPermanente()
                    && estado.getTerreno(x, y) == TerrainData.TipoTerreno.CARVAO) {
                if (!marcasEfeito.contains("efeito:CARVAO_FOGO")) {
                    marcasEfeito.add("efeito:CARVAO_FOGO");
                }
            }
        }
        for (var ef : estado.getSobreposicoes(x, y)) {
            if (ef != null) {
                String marca = "efeito:" + ef.getTipo().name();
                if (!marcasEfeito.contains(marca)) {
                    marcasEfeito.add(marca);
                }
            }
        }
        if (marcasEfeito.isEmpty()) {
            var legado = estado.getEfeito(x, y);
            if (legado != null) {
                if (legado.getTipo() == TerrainData.TipoEfeitoSolo.FOGO
                        && legado.isPermanente()
                        && estado.getTerreno(x, y) == TerrainData.TipoTerreno.CARVAO) {
                    marcasEfeito.add("efeito:CARVAO_FOGO");
                } else {
                    marcasEfeito.add("efeito:" + legado.getTipo().name());
                }
            }
        }
        return marcasEfeito;
    }

    private boolean paredeVisual(int x,int y) {
        return estado.contem(x,y) && !estado.semSuperficie(x,y) && estado.isParede(x,y)
                && !celulasParedesConvertidas.contains(Dominio.coordKey(x, y));
    }
    private MeshView criarMalha(GeometriaTabuleiro.Dados d) {
        TriangleMesh mesh=new TriangleMesh();
        mesh.getPoints().setAll(d.pontos()); mesh.getTexCoords().setAll(0,0,1,0,1,1,0,1); mesh.getFaces().setAll(d.faces());
        MeshView view=new MeshView(mesh); view.setMaterial(material(d.material())); view.setUserData(d);
        if(d.material().startsWith("marca:") || d.material().startsWith("preview:")) {
            view.setMouseTransparent(true);
            double opacidade = (d.material().contains("movimento") || d.material().contains("ataque-alcance")
                    || d.material().startsWith("marca:zona-aura-"))
                    ? 0.99
                    : cor(d.material()).getOpacity();
            view.setOpacity(opacidade);
            if(d.material().startsWith("preview:mascara-")) view.setCullFace(CullFace.NONE);
        }
        if(d.parede()) view.setScaleY(paredesBaixas?.18:1);
        return view;
    }
    private PhongMaterial material(String chave) {
        return materiais.computeIfAbsent(chave,k -> {
            Color cor=cor(k);
            PhongMaterial m=new PhongMaterial(Color.color(cor.getRed(),cor.getGreen(),cor.getBlue()));
            if (k.equals("marca:efeito:CARVAO_FOGO") || k.equals("marca:efeito:FOGO")) {
                var imagem = br.com.dantesrpg.model.resources.images.ImageCache.get("/effects/fire_ground_overlay.png", 128, 128);
                if (imagem != null) {
                    m.setDiffuseMap(imagem);
                    m.setDiffuseColor(Color.WHITE);
                }
                m.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(
                        k.equals("marca:efeito:CARVAO_FOGO") ? Color.rgb(255, 110, 24) : Color.rgb(255, 90, 18)));
                m.setSpecularColor(Color.rgb(255, 190, 90));
                m.setSpecularPower(16.0);
            } else if (k.equals("marca:efeito:FOGO_AMALDICOADO")) {
                var imagem = br.com.dantesrpg.model.resources.images.ImageCache.get("/effects/cusedFireOverlay.png", 128, 128);
                if (imagem != null) {
                    m.setDiffuseMap(imagem);
                    m.setDiffuseColor(Color.WHITE);
                }
                m.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(Color.rgb(165, 55, 255)));
            } else if (k.equals("marca:efeito:ACIDO")) {
                var imagem = br.com.dantesrpg.model.resources.images.ImageCache.get("/effects/acid_pool.png", 128, 128);
                if (imagem != null) { m.setDiffuseMap(imagem); m.setDiffuseColor(Color.WHITE); }
            } else if (k.equals("marca:efeito:GAS")) {
                var imagem = br.com.dantesrpg.model.resources.images.ImageCache.get("/effects/gas_cloud.png", 128, 128);
                if (imagem != null) { m.setDiffuseMap(imagem); m.setDiffuseColor(Color.WHITE); }
            } else if (k.equals("marca:efeito:PORTAL")) {
                var imagem = br.com.dantesrpg.model.resources.images.ImageCache.get("/effects/portal_vergil.png", 128, 128);
                if (imagem != null) { m.setDiffuseMap(imagem); m.setDiffuseColor(Color.WHITE); }
            } else if (k.equals("marca:efeito:VENENO")) {
                var imagem = br.com.dantesrpg.model.resources.images.ImageCache.get("/effects/veneno.png", 128, 128);
                if (imagem != null) { m.setDiffuseMap(imagem); m.setDiffuseColor(Color.WHITE); }
            } else if (k.equals("marca:efeito:NEVE")) {
                var imagem = br.com.dantesrpg.model.resources.images.ImageCache.get("/effects/neve_overlay.png", 128, 128);
                if (imagem != null) { m.setDiffuseMap(imagem); m.setDiffuseColor(Color.WHITE); }
            } else if (k.startsWith("marca:movimento")) {
                m.setDiffuseMap(criarTexturaTileBordaSolida(
                        Color.rgb(52, 188, 255, 1.0), Color.rgb(18, 132, 255, 0.22), 7));
                m.setDiffuseColor(Color.WHITE);
            } else if (k.contains("ataque-alcance-ranged")) {
                m.setDiffuseMap(criarTexturaTileBordaSolida(
                        Color.rgb(255, 118, 42, 1.0), Color.rgb(255, 96, 24, 0.22), 7));
                m.setDiffuseColor(Color.WHITE);
            } else if (k.contains("ataque-alcance-aoe")) {
                m.setDiffuseMap(criarTexturaTileBordaSolida(
                        Color.rgb(245, 72, 255, 1.0), Color.rgb(232, 36, 255, 0.22), 7));
                m.setDiffuseColor(Color.WHITE);
            } else if (k.contains("ataque-alcance")) {
                m.setDiffuseMap(criarTexturaTileBordaSolida(
                        Color.rgb(255, 54, 54, 1.0), Color.rgb(255, 34, 34, 0.22), 7));
                m.setDiffuseColor(Color.WHITE);
            } else if (k.startsWith("marca:zona-aura-")) {
                Color c = cor(k);
                Color borda = Color.color(c.getRed(), c.getGreen(), c.getBlue(), 0.94);
                Color miolo = Color.color(c.getRed(), c.getGreen(), c.getBlue(), 0.30);
                m.setDiffuseMap(criarTexturaTileBordaSolida(borda, miolo, 7));
                m.setDiffuseColor(Color.WHITE);
            } else if(!k.startsWith("marca:") && !k.startsWith("preview:")) {
                var tile=TileRegistry.getInstance().getById(k.startsWith("parede:")?k.substring(7):k);
                if(tile!=null && tile.getTexturePath()!=null && !tile.getTexturePath().isBlank()) {
                    String caminho=tile.getTexturePath();
                    if(!caminho.startsWith("/")) caminho="/br/com/dantesrpg/textures/"+caminho;
                    var imagem=br.com.dantesrpg.model.resources.images.ImageCache.get(caminho,128,128);
                    if(imagem!=null) {
                        m.setDiffuseMap(imagem);
                        m.setDiffuseColor(Color.WHITE);
                    }
                }
            }
            return m;
        });
    }
    private Color cor(String chave) {
        if(chave.startsWith("marca:") || chave.startsWith("preview:")) {
            if(chave.equals("preview:mascara-contorno")) return Color.color(.88,.7,1,.92);
            if(chave.contains("movimento")) return Color.color(.12,.68,1,.99);
            if(chave.contains("ataque-alcance-ranged")) return Color.color(1,.46,.16,.99);
            if(chave.contains("ataque-alcance-aoe")) return Color.color(.94,.28,1,.99);
            if(chave.contains("ataque-alcance")) return Color.color(1,.20,.20,.99);
            if(chave.contains("zona-aura-darrell")) return Color.color(0,1,.4,.42);
            if(chave.contains("zona-aura-rock-do-sol")) return Color.color(1,.1,.1,.42);
            if(chave.contains("zona-aura-zero")) return Color.color(.4,0,.8,.44);
            if(chave.contains("zona-aura-bad-omen")) return Color.color(.55,0,0,.44);
            if(chave.contains("zona-aura-sangue")) return Color.color(.55,.08,.35,.44);
            if(chave.contains("zona-aura-master-call-crash")) return Color.color(.65,0,0,.46);
            if(chave.contains("zona-aura-master-call")) return Color.color(.18,.86,.42,.42);
            if(chave.contains("colisao")) return Color.color(1,.18,.15,.8);
            if(chave.contains("arremesso-selecionado")) return Color.color(1,.78,.1,.88);
            if(chave.contains("arremesso-adjacente")) return Color.color(1,.58,.15,.52);
            if(chave.contains("arremesso")) return Color.color(1,.7,.15,.72);
            if(chave.contains("alvo-parede-destacada")) return Color.color(1,.15,.15,.78);
            if(chave.contains("empuxo") || chave.contains("epicentro")) return Color.color(1,.68,.15,.8);
            if(chave.contains("CARVAO_FOGO")) return Color.color(1,.28,.04,.72);
            if(chave.contains("FOGO_AMALDICOADO")) return Color.color(.62,.22,.95,.68);
            if(chave.contains("FOGO")) return Color.color(1,.32,.08,.65);
            if(chave.contains("PORTAL")) return Color.color(.1,.85,.95,.68);
            if(chave.contains("VENENO")) return Color.color(.55,.2,.85,.62);
            if(chave.contains("NEVE")) return Color.color(.88,.96,1,.74);
            if(chave.contains("hougou")) return Color.color(.48,.22,.85,.42);
            if(chave.contains("AGUA") || chave.contains("agua")) return Color.color(.1,.55,1,.45);
            if(chave.contains("ACIDO") || chave.contains("GAS")) return Color.color(.65,1,.15,.5);
            return Color.color(.65,.35,1,.5);
        }
        boolean parede=chave.startsWith("parede:");
        var tile=TileRegistry.getInstance().getById(parede?chave.substring(7):chave);
        Color base=amostraChao.getFill() instanceof Color c?c:Color.web("#303a45");
        if(tile!=null) base=switch(TerrainData.TipoTerreno.valueOf(tile.getTerrainType())) {
            case LAVA -> Color.web("#a53b19"); case AGUA -> Color.web("#246d94");
            case SANGUE -> Color.web("#8d293e"); case ACIDO -> Color.web("#6b8426");
            case CARVAO -> Color.web("#343037"); case SAIDA -> Color.web("#30946c");
            case OBJETO -> Color.web("#795536"); default -> base;
        };
        if(base.getBrightness()>.75)base=base.interpolate(Color.web("#65746e"),.3);
        return parede?base.deriveColor(0,.75,base.getBrightness()>.65?.9:1.5,1):base;
    }
    private static javafx.scene.image.WritableImage criarTexturaTileBordaSolida(
            Color corBorda, Color corInterna, int espessuraBorda) {
        return DominioVisualUtil.criarTexturaProcedural(128, 128, (px, py, w, h) -> {
            boolean borda = px < espessuraBorda || px >= w - espessuraBorda
                    || py < espessuraBorda || py >= h - espessuraBorda;
            return borda ? corBorda : corInterna;
        });
    }

    private void atualizarPaleta() {
        materiais.forEach((chave,material) -> {
            if(!chave.startsWith("peca-")) {
                Color cor=cor(chave);
                material.setDiffuseColor(material.getDiffuseMap()!=null?Color.WHITE:Color.color(cor.getRed(),cor.getGreen(),cor.getBlue()));
            }
        });
    }
    private void ajustarParedes() {
        for(Group bloco:blocos.values()) for(Node n:bloco.getChildren())
            if(n.getUserData() instanceof GeometriaTabuleiro.Dados d && d.parede()) n.setScaleY(paredesBaixas?.18:1);
        for(Node n:terrenoInteriorDominio.getChildren())
            if(n.getUserData() instanceof GeometriaTabuleiro.Dados d && d.parede()) n.setScaleY(paredesBaixas?.18:1);
    }

    /** Atualiza esferas 3D, cenários customizados (Grau 1 e Grau 2 Irrestrito), terreno e miniaturas. */
    public void atualizarDominios(Collection<Dominio> dominios, Dominio focoInterior) {
        List<Dominio> filtradosGrau1 = dominios == null ? List.of()
                : dominios.stream().filter(d -> d != null && d.isGrau1()).toList();
        List<Dominio> filtradosIrrestritos = dominios == null ? List.of()
                : dominios.stream().filter(d -> d != null && d.isIrrestrito()).toList();
        Dominio focoValido = (focoInterior != null && focoInterior.isGrau1()) ? focoInterior : null;
        Dominio focoAnterior = this.dominioFocoInterior;
        this.dominiosGrau1 = filtradosGrau1;
        this.dominiosIrrestritos = filtradosIrrestritos;
        this.dominioFocoInterior = focoValido;
        boolean entrouNoInterior = focoValido != null
                && (focoAnterior == null || !Objects.equals(focoAnterior.getId(), focoValido.getId()));
        aplicarEstadoDominios(entrouNoInterior);
    }

    /** Compatibilidade retroativa: delega para {@link #atualizarDominios(Collection, Dominio)}. */
    public void atualizarDominiosGrau1(Collection<Dominio> dominios, Dominio focoInterior) {
        atualizarDominios(dominios, focoInterior);
    }

    private void atualizarFundoCena() {
        Paint destino;
        if (dominioFocoInterior != null) {
            Color corCenario = null;
            for (CenarioAtivo ca : cenariosAtivos) {
                Optional<Color> opt = ca.cenario().getCorFundoCeu(true);
                if (opt.isPresent()) {
                    corCenario = opt.get();
                    break;
                }
            }
            destino = corCenario != null ? corCenario : Color.BLACK;
        } else {
            Color corDentro = null;
            Color corGlobal = null;
            if (!cenariosAtivos.isEmpty()) {
                Point3D eye = getPosicaoCameraMundo();
                for (CenarioAtivo ca : cenariosAtivos) {
                    boolean cameraDentro = ca.contexto().contemPontoMundo(eye.getX(), eye.getZ());
                    if (cameraDentro) {
                        Optional<Color> opt = ca.cenario().getCorFundoCeu(true);
                        if (opt.isPresent()) {
                            corDentro = opt.get();
                            break;
                        }
                    } else if (corGlobal == null) {
                        Optional<Color> opt = ca.cenario().getCorFundoCeu(false);
                        if (opt.isPresent()) {
                            corGlobal = opt.get();
                        }
                    }
                }
            }
            destino = corDentro != null ? corDentro : (corGlobal != null ? corGlobal : amostraFundo.getFill());
        }
        if (!Objects.equals(cena.getFill(), destino)) {
            cena.setFill(destino);
        }
    }

    private String calcularAssinaturaDominios() {
        StringBuilder sb = new StringBuilder();
        sb.append(estado != null ? estado.getLargura() + "x" + estado.getAltura() : "0x0").append('|');
        sb.append(dominioFocoInterior != null ? dominioFocoInterior.getId() : "EXT").append('#');
        for (Dominio d : dominiosGrau1) {
            sb.append("G1:").append(d.getId()).append(':').append(d.getCentroX()).append(',')
                    .append(d.getCentroY()).append(',').append(d.getArea()).append(',')
                    .append(d.getCssClass()).append(',')
                    .append(d.getEstadoRachaduraBarreira()).append(',')
                    .append(barreirasDestacadas.contains(d.getId())).append(';');
        }
        for (Dominio d : dominiosIrrestritos) {
            sb.append("G2:").append(d.getId()).append(':').append(d.getCentroX()).append(',')
                    .append(d.getCentroY()).append(',').append(d.getArea()).append(',')
                    .append(d.getCssClass()).append(';');
        }
        return sb.toString();
    }

    private void limparCenariosDominioAtivos() {
        for (CenarioAtivo ca : cenariosAtivos) {
            try {
                ca.cenario().descartar();
            } catch (RuntimeException ex) {
                System.err.println("MAPA 3D: Falha ao descartar cenário " + ca.dominio().getId() + ": " + ex.getMessage());
            }
        }
        cenariosAtivos.clear();
        cenariosDominios3D.getChildren().clear();
        pisosDominios3D.getChildren().clear();
        celulasParedesConvertidas.clear();
        cssDominioOcultoPorCelula.clear();
    }

    private void registrarCenarioAtivo(Dominio dominio, ContextoDominio3D ctx, CenarioDominio3D cenario) {
        cenariosAtivos.add(new CenarioAtivo(dominio, ctx, cenario));
        Group raizCenario = cenario.getRaiz();
        if (raizCenario != null) {
            DominioVisualUtil.marcarDecorativo(raizCenario);
            cenariosDominios3D.getChildren().add(raizCenario);
        }
        if (cenario.ocultarMarcaDominioNoChao() && dominio.getCssClass() != null && !dominio.getCssClass().isBlank()) {
            String css = dominio.getCssClass();
            for (CoordenadaMapa c : ctx.celulas()) {
                cssDominioOcultoPorCelula
                        .computeIfAbsent(Dominio.coordKey(c.x(), c.y()), k -> new HashSet<>())
                        .add(css);
            }
        }
    }

    private void registrarSupressaoParedesOriginaisDoDominio(Dominio dominio) {
        if (dominio == null) {
            return;
        }
        for (long key : dominio.getCoordenadas()) {
            int tx = (int) (key >> 32);
            int ty = (int) key;
            if (estado == null || estado.contem(tx, ty)) {
                celulasParedesConvertidas.add(key);
            }
        }
    }

    private void aplicarEstadoDominios(boolean enquadrarInterior) {
        String novaAssinatura = calcularAssinaturaDominios();
        if (!novaAssinatura.equals(assinaturaDominios3D)) {
            Set<Long> paredesAntes = new HashSet<>(celulasParedesConvertidas);
            Set<Long> marcasAntes = new HashSet<>(cssDominioOcultoPorCelula.keySet());
            assinaturaDominios3D = novaAssinatura;
            dominios3D.getChildren().clear();
            limparCenariosDominioAtivos();
            if (dominioFocoInterior != null) {
                terreno.setVisible(false);
                terrenoInteriorDominio.setVisible(true);
                registrarSupressaoParedesOriginaisDoDominio(dominioFocoInterior);
                EsferaDominio3D.Esfera esfera = EsferaDominio3D.calcularEnvolvente(dominioFocoInterior);
                ContextoDominio3D ctx = new ContextoDominio3D(dominioFocoInterior, estado, esfera);
                Optional<CenarioDominio3D> optCenario = RegistroCenariosDominio3D.criar(ctx);
                Color corEsfera = optCenario.flatMap(CenarioDominio3D::getCorEsferaInterior).orElse(null);
                double fatorRaio = optCenario.map(CenarioDominio3D::getFatorRaioEsferaInterior).orElse(1.0);
                MeshView esferaInterior = EsferaDominio3D.criarMalhaEsfera(esfera, true, corEsfera, fatorRaio);
                if (optCenario.map(CenarioDominio3D::ocultarEsferaInterior).orElse(false)) {
                    esferaInterior.setVisible(false);
                }
                dominios3D.getChildren().add(esferaInterior);
                optCenario.ifPresent(cenario -> registrarCenarioAtivo(dominioFocoInterior, ctx, cenario));
                reconstruirTerrenoInteriorDominio();
                reconstruirPisosDominios();
                if (enquadrarInterior && !actorLock) {
                    centro.setX(esfera.centroX());
                    centro.setZ(esfera.centroZ());
                    double distIdeal = Math.max(10.0, esfera.raio() * 3.45);
                    if (distancia > distIdeal * 1.35 || distancia < distIdeal * 0.65) {
                        distancia = distIdeal;
                    }
                    zoom(1);
                }
            } else {
                terreno.setVisible(true);
                terrenoInteriorDominio.setVisible(false);
                terrenoInteriorDominio.getChildren().clear();
                for (Dominio dom : dominiosGrau1) {
                    registrarSupressaoParedesOriginaisDoDominio(dom);
                    EsferaDominio3D.Esfera esfera = EsferaDominio3D.calcular(dom);
                    boolean destacada = barreirasDestacadas.contains(dom.getId());
                    dominios3D.getChildren().add(EsferaDominio3D.criarMalhaEsfera(
                            esfera, false, null, 1.0, dom.getEstadoRachaduraBarreira(), destacada));
                }
                for (Dominio dom : dominiosIrrestritos) {
                    registrarSupressaoParedesOriginaisDoDominio(dom);
                    EsferaDominio3D.Esfera esfera = EsferaDominio3D.calcular(dom);
                    ContextoDominio3D ctx = new ContextoDominio3D(dom, estado, esfera);
                    RegistroCenariosDominio3D.criar(ctx).ifPresent(cenario -> registrarCenarioAtivo(dom, ctx, cenario));
                }
                reconstruirPisosDominios();
            }

            Set<Long> celulasAlteradas = new HashSet<>(paredesAntes);
            celulasAlteradas.addAll(celulasParedesConvertidas);
            Set<Long> marcasDiff = new HashSet<>(marcasAntes);
            marcasDiff.addAll(cssDominioOcultoPorCelula.keySet());
            celulasAlteradas.addAll(marcasDiff);
            if (estado != null && !celulasAlteradas.isEmpty()) {
                marcarBlocosPorChaves(celulasAlteradas);
                agendar();
            }
            atualizarFundoCena();
        }
        atualizarVisibilidadeMiniaturasDominio();
        posicionarLegendas();
    }

    private void marcarBlocosPorChaves(Set<Long> chaves) {
        if (estado == null || chaves.isEmpty()) {
            return;
        }
        Set<CoordenadaMapa> blocosSujos = new HashSet<>();
        for (long key : chaves) {
            int cx = (int) (key >> 32);
            int cy = (int) key;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int nx = cx + dx;
                    int ny = cy + dy;
                    if (estado.contem(nx, ny)) {
                        blocosSujos.add(new CoordenadaMapa(nx / 16, ny / 16));
                    }
                }
            }
        }
        for (CoordenadaMapa bloco : blocosSujos) {
            sujos.add(bloco);
            revisoes.merge(bloco, 1L, Long::sum);
        }
    }

    private void reconstruirPisosDominios() {
        pisosDominios3D.getChildren().clear();
        if (estado == null || cenariosAtivos.isEmpty()) {
            return;
        }
        int indice = 0;
        for (CenarioAtivo ca : cenariosAtivos) {
            Map<PhongMaterial, List<CoordenadaMapa>> lotes = new IdentityHashMap<>();
            for (CoordenadaMapa c : ca.contexto().celulas()) {
                int tx = c.x();
                int ty = c.y();
                if (!estado.contem(tx, ty)) {
                    continue;
                }
                if (paredeVisual(tx, ty)) {
                    continue;
                }
                TileDefinition tile = estado.getTile(tx, ty);
                PhongMaterial mat = ca.cenario().resolverMaterialChao(tx, ty, tile);
                if (mat != null) {
                    lotes.computeIfAbsent(mat, k -> new ArrayList<>()).add(c);
                }
            }
            float alturaY = -0.005f - 0.0006f * indice++;
            for (var entry : lotes.entrySet()) {
                MeshView pisoMalha = criarMalhaPisoDominio(entry.getValue(), entry.getKey(), alturaY, ca.dominio().getId());
                if (pisoMalha != null) {
                    pisosDominios3D.getChildren().add(pisoMalha);
                }
            }
        }
    }

    private MeshView criarMalhaPisoDominio(List<CoordenadaMapa> celulas, PhongMaterial material,
                                           float alturaY, String dominioId) {
        if (celulas == null || celulas.isEmpty()) {
            return null;
        }
        float[] pontos = new float[celulas.size() * 12];
        int[] faces = new int[celulas.size() * 12];
        int pIdx = 0;
        int fIdx = 0;
        int vBase = 0;
        for (CoordenadaMapa c : celulas) {
            float x = c.x();
            float z = c.y();
            pontos[pIdx++] = x;     pontos[pIdx++] = alturaY; pontos[pIdx++] = z;
            pontos[pIdx++] = x + 1; pontos[pIdx++] = alturaY; pontos[pIdx++] = z;
            pontos[pIdx++] = x + 1; pontos[pIdx++] = alturaY; pontos[pIdx++] = z + 1;
            pontos[pIdx++] = x;     pontos[pIdx++] = alturaY; pontos[pIdx++] = z + 1;

            faces[fIdx++] = vBase;     faces[fIdx++] = 0;
            faces[fIdx++] = vBase + 1; faces[fIdx++] = 1;
            faces[fIdx++] = vBase + 2; faces[fIdx++] = 2;
            faces[fIdx++] = vBase;     faces[fIdx++] = 0;
            faces[fIdx++] = vBase + 2; faces[fIdx++] = 2;
            faces[fIdx++] = vBase + 3; faces[fIdx++] = 3;
            vBase += 4;
        }
        TriangleMesh mesh = new TriangleMesh();
        mesh.getPoints().setAll(pontos);
        mesh.getTexCoords().setAll(0, 0, 1, 0, 1, 1, 0, 1);
        mesh.getFaces().setAll(faces);
        MeshView view = new MeshView(mesh);
        view.setMaterial(material);
        view.setMouseTransparent(true);
        view.setUserData("dominio-piso:" + dominioId);
        return view;
    }

    private void reconstruirTerrenoInteriorDominio() {
        terrenoInteriorDominio.getChildren().clear();
        if (estado == null || dominioFocoInterior == null) {
            return;
        }
        List<GeometriaTabuleiro.Celula> celulasInterior = new ArrayList<>();
        for (long key : dominioFocoInterior.getCoordenadas()) {
            int x = (int) (key >> 32);
            int y = (int) key;
            if (!estado.contem(x, y)) {
                continue;
            }
            if (estado.semSuperficie(x,y)) continue;
            List<String> marcas = new ArrayList<>(estado.getMarcas(x, y));
            marcas.addAll(resolverMarcasEfeitoSolo(x, y));
            Set<String> cssOcultos = cssDominioOcultoPorCelula.get(key);
            marcas.removeIf(m -> !(m.contains("alcance") || m.startsWith("zona-") || m.startsWith("efeito:")
                    || m.equals("tempestade-agua-overlay") || m.startsWith("arremesso-") || m.equals("alvo-parede-destacada"))
                    || (cssOcultos != null && cssOcultos.contains(m)));
            boolean parede = paredeVisual(x, y);
            celulasInterior.add(new GeometriaTabuleiro.Celula(x, y, estado.getTile(x, y).getId(), parede,
                    new boolean[] {
                            paredeVisualNoDominio(x, y - 1),
                            paredeVisualNoDominio(x, y + 1),
                            paredeVisualNoDominio(x - 1, y),
                            paredeVisualNoDominio(x + 1, y)
                    }, List.copyOf(marcas)));
        }
        if (!celulasInterior.isEmpty()) {
            var dados = GeometriaTabuleiro.construir(celulasInterior);
            terrenoInteriorDominio.getChildren().setAll(dados.stream().map(this::criarMalha).toList());
            ajustarParedes();
        }
    }

    private boolean paredeVisualNoDominio(int x, int y) {
        return dominioFocoInterior != null && dominioFocoInterior.contemCoordenada(x, y) && paredeVisual(x, y);
    }

    private boolean miniaturaVisivelNoDominio(Personagem p) {
        if (p == null) {
            return false;
        }
        // Objetos destrutíveis do mapa original não são levados para dentro de domínios ativos
        if (p instanceof ObjetoDestrutivel) {
            if (dominioFocoInterior != null) {
                return false;
            }
            for (Dominio dom : dominiosGrau1) {
                if (dom.contemPersonagem(p)) {
                    return false;
                }
            }
            for (Dominio dom : dominiosIrrestritos) {
                if (dom.contemPersonagem(p)) {
                    return false;
                }
            }
            return true;
        }
        if (br.com.dantesrpg.model.util.LadinoUtils.deveOcultarNoTabuleiro(p, atorTurnoVisual)) {
            return false;
        }
        if (dominioFocoInterior != null) {
            return dominioFocoInterior.contemPersonagem(p);
        }
        if (!dominiosGrau1.isEmpty()) {
            for (Dominio dom : dominiosGrau1) {
                if (dom.contemPersonagem(p)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void atualizarVisibilidadeMiniaturasDominio() {
        for (var entry : miniaturas.entrySet()) {
            boolean visivel = miniaturaVisivelNoDominio(entry.getKey());
            Miniatura m = entry.getValue();
            m.raiz.setVisible(visivel);
            if (!visivel) {
                m.token.setVisible(false);
            }
        }
    }

    public void atualizarCombatentes(List<Personagem> lista) {
        combatentes=lista.stream().filter(Objects::nonNull).toList();
        Set<Personagem> vivos=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Personagem p:combatentes) {
            if (p instanceof ObjetoDestrutivel o) {
                if (!o.isIntacto()) continue;
                boolean ehParedeDeMapa = estado != null && estado.contem(o.getPosX(), o.getPosY())
                        && estado.isParede(o.getPosX(), o.getPosY());
                if (ehParedeDeMapa) continue;
            } else if (!p.isAtivoNoCombate()) {
                continue;
            }
            vivos.add(p);
            String chaveVisual = chaveVisualMiniatura(p);
            Miniatura existente = miniaturas.get(p);
            if (existente != null && !Objects.equals(existente.modeloChave, chaveVisual)) {
                if (existente.movimento != null) existente.movimento.stop();
                if (existente.animacaoRotacao != null) existente.animacaoRotacao.stop();
                motorAnimacoes.remover(existente.figura);
                pecas.getChildren().remove(existente.raiz);
                legendas.getChildren().remove(existente.token);
                miniaturas.remove(p);
            }
            Miniatura m=miniaturas.computeIfAbsent(p,this::criarMiniatura);
            double x=p.getPosX()+p.getTamanhoX()/2.0, z=p.getPosY()+p.getTamanhoY()/2.0;
            if(m.movimento!=null) m.movimento.stop();
            if(ativo && animar && m.inicializada && (m.raiz.getTranslateX()!=x || m.raiz.getTranslateZ()!=z)) {
                m.movimento=new Timeline(new KeyFrame(Duration.millis(180),
                        new KeyValue(m.raiz.translateXProperty(),x,Interpolator.EASE_OUT),
                        new KeyValue(m.raiz.translateZProperty(),z,Interpolator.EASE_OUT)));
                m.movimento.play(); legendasAnimadas.start();
            } else { m.raiz.setTranslateX(x); m.raiz.setTranslateZ(z); }
            atualizarRotacaoMiniatura(p, m);
            m.inicializada=true;
            int tx=Math.max(1,p.getTamanhoX()), ty=Math.max(1,p.getTamanhoY());
            double escalaBaseXZ = Math.min(tx, ty);
            m.raiz.setScaleX(tx); m.raiz.setScaleZ(ty);
            m.compensacaoRaiz.setX(1.0 / tx); m.compensacaoRaiz.setZ(1.0 / ty);
            m.escalaAltura.setX(escalaBaseXZ);
            m.escalaAltura.setY(escalaAltura(p));
            m.escalaAltura.setZ(escalaBaseXZ);
            String novoNome = p.getNome();
            if (!Objects.equals(m.ultimoTextoNome, novoNome)) {
                m.ultimoTextoNome = novoNome;
                m.nome.setText(novoNome);
                m.token.setAccessibleText(novoNome);
                m.larguraNomeCache = -1.0;
                m.alturaTokenCache = -1.0;
                m.limitesNomeNoTokenCache = null;
            }
            atualizarRetrato(p, m);
            atualizarMaterialMiniatura(p, m);
        }
        for(Personagem p:List.copyOf(miniaturas.keySet())) if(!vivos.contains(p)) {
            Miniatura m=miniaturas.remove(p); if(m.movimento!=null)m.movimento.stop();
            if(m.animacaoRotacao!=null)m.animacaoRotacao.stop();
            motorAnimacoes.remover(m.figura);
            pecas.getChildren().remove(m.raiz); legendas.getChildren().remove(m.token);
        }
        atualizarVisibilidadeMiniaturasDominio();
        posicionarLegendas();
    }
    private PhongMaterial materialPeca(Personagem p,boolean alvo) {
        if (p == ator.get()) return materiais.computeIfAbsent("peca-ator", k -> new PhongMaterial(Color.YELLOW));
        String chave=alvo?"peca-alvo":p instanceof ObjetoDestrutivel?"peca-objeto":jogador.test(p)?"peca-jogador":"peca-inimigo";
        return materiais.computeIfAbsent(chave,k -> new PhongMaterial(alvo?Color.GOLD:
                p instanceof ObjetoDestrutivel?Color.SIENNA:jogador.test(p)?Color.TURQUOISE:Color.SALMON));
    }
    /** Escala padrão 1:1 de altura no mapa 3D baseada no menor lado ocupado no grid. */
    public static double escalaAltura(int tamanhoX, int tamanhoY) {
        return Math.min(Math.max(1, tamanhoX), Math.max(1, tamanhoY));
    }

    /** Escala de altura no mapa 3D respeitando altura customizada positiva, ou fallback 1:1. */
    public static double escalaAltura(int tamanhoX, int tamanhoY, double alturaConfigurada) {
        if (Double.isFinite(alturaConfigurada) && alturaConfigurada > 0.0) {
            return alturaConfigurada;
        }
        return escalaAltura(tamanhoX, tamanhoY);
    }

    public static double escalaAltura(Personagem p) {
        if (p == null) {
            return 1.0;
        }
        return escalaAltura(p.getTamanhoX(), p.getTamanhoY(), p.getAltura());
    }

    /** Crescimento suavizado (raiz quadrada) para o retrato/card 2D acompanhando o porte do peão. */
    public static double fatorTamanhoCard(int tamanhoX, int tamanhoY, double alturaConfigurada) {
        double baseTamanho = escalaAltura(tamanhoX, tamanhoY);
        double altura = escalaAltura(tamanhoX, tamanhoY, alturaConfigurada);
        double referencia = Math.max(1.0, Math.max(baseTamanho, altura));
        return Math.sqrt(referencia);
    }

    private void atualizarMaterialMiniatura(Personagem p, Miniatura miniatura) {
        miniatura.token.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("selected"), alvos.contains(p));
        miniatura.token.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("actor"), p == ator.get());
        if (!miniatura.modeloPadrao) {
            miniatura.base.setMaterial(materialPeca(p, alvos.contains(p)));
            return;
        }
        miniatura.base.setMaterial(materialPeca(p, alvos.contains(p)));
        // Atualiza apenas as primitivas diretas do peão genérico; armas montadas ficam em Group próprio.
        for (Node parte : miniatura.corpo.getChildren()) {
            if (parte instanceof Shape3D forma) {
                boolean cabeca = parte instanceof Sphere && p != ator.get();
                forma.setMaterial(cabeca ? materiais.computeIfAbsent("peca-pele", k -> new PhongMaterial(Color.BISQUE))
                        : materialPeca(p, false));
            }
        }
    }
    private String chaveVisualMiniatura(Personagem p) {
        if (p instanceof ObjetoDestrutivel) {
            return "objeto";
        }
        String chaveModelo = Modelo3DCatalogo.getInstance().resolverChaveModelo(p);
        return chaveModelo
                + (p.isRadiante() ? "|radiante" : "")
                + (jogador.test(p) ? "|jog" : "|inim")
                + FabricaMiniatura3D.assinaturaEstadoVisual(p);
    }
    private Miniatura criarMiniatura(Personagem p) {
        Group g=new Group();
        boolean ehJogador=jogador.test(p);
        Shape3D base=ehJogador?new Cylinder(.44,.10,12):new Box(.86,.10,.86);
        base.setTranslateY(-.06); base.setMaterial(materialPeca(p,false)); g.getChildren().add(base);
        Shape3D aroRadiante=null;
        Group corpoGrupo=new Group();
        Scale compensacaoRaiz=new Scale(1,1,1,0,0,0);
        Rotate rotacaoDirecao=new Rotate(p.getDirecaoMapa(), Rotate.Y_AXIS);
        Scale escalaAltura=new Scale(1,1,1,0,-.10,0);
        corpoGrupo.getTransforms().addAll(compensacaoRaiz, rotacaoDirecao, escalaAltura);
        boolean modeloPadrao=false;
        Group figura=null;
        double alturaLegenda=Modelo3DDef.ALTURA_LEGENDA_PADRAO;
        if(p instanceof ObjetoDestrutivel) {
            Box caixa=new Box(.7,.55,.7); caixa.setTranslateY(-.36); caixa.setMaterial(materialPeca(p,false)); corpoGrupo.getChildren().add(caixa);
            alturaLegenda=-0.72;
        } else {
            if(p.isRadiante()) {
                aroRadiante=fabricaMiniaturas.criarAroRadiante(ehJogador);
                aroRadiante.setMouseTransparent(true);
                g.getChildren().add(aroRadiante);
            }
            Optional<Modelo3DDef> modelo=Modelo3DCatalogo.getInstance().resolver(p);
            if(modelo.isPresent()) {
                alturaLegenda=modelo.get().getAlturaLegenda();
                figura=fabricaMiniaturas.construirFigura(modelo.get(), p);
                corpoGrupo.getChildren().add(figura);
                motorAnimacoes.registrar(figura, MotorAnimacao3D.sementePorInstancia(p));
            } else {
                modeloPadrao=true;
                Cylinder corpo=new Cylinder(.20,.62,6); corpo.setTranslateY(-.42);
                Sphere cabeca=new Sphere(.19,8); cabeca.setTranslateY(-.91);
                Box braco=new Box(.60,.12,.16); braco.setTranslateY(-.6);
                corpoGrupo.getChildren().addAll(corpo,cabeca,braco);
                Group complementos = fabricaMiniaturas.construirComplementosPeaoGenerico(p);
                if (complementos != null) {
                    figura = complementos;
                    corpoGrupo.getChildren().add(figura);
                    motorAnimacoes.registrar(figura, MotorAnimacao3D.sementePorInstancia(p));
                }
            }
        }
        g.getChildren().add(corpoGrupo);
        FabricaMiniatura3D.aplicarUserDataRecursivo(g,p);
        Label nome=new Label(); nome.getStyleClass().add("mapa3d-token-nome");
        nome.setAlignment(Pos.CENTER); nome.setWrapText(true); nome.setMaxWidth(96);
        Pane retrato=new Pane(); retrato.setMinSize(0,0);
        Pane arte=new Pane(); arte.setPrefSize(90,90); arte.resize(90,90); arte.setManaged(false);
        arte.setCache(true); arte.setCacheHint(CacheHint.SCALE);
        Scale escalaArte = new Scale(1.0, 1.0, 0.0, 0.0);
        arte.getTransforms().add(escalaArte);
        retrato.getChildren().add(arte);
        retrato.setVisible(!(p instanceof ObjetoDestrutivel)); retrato.setManaged(retrato.isVisible());
        VBox token=new VBox(2,retrato,nome); token.setAlignment(Pos.TOP_CENTER);
        token.setManaged(false); token.setPickOnBounds(false); token.setUserData(p);
        token.setOnMouseClicked(e -> {
            if(!arrastou && (modoArremessoAtivo.getAsBoolean() || !e.isAltDown())
                    && !e.isControlDown() && e.getButton()!=MouseButton.MIDDLE) {
                CoordenadaMapa coord = resolverCoordenadaPersonagem(p);
                if (coord != null) clique.accept(coord, e);
            }
            e.consume();
        });
        token.setOnMouseEntered(e -> {
            ultimoHover=resolverCoordenadaPersonagem(p); hover.accept(ultimoHover);
        });
        token.getStyleClass().add("mapa3d-token");
        pecas.getChildren().add(g); legendas.getChildren().add(token);
        return new Miniatura(g,corpoGrupo,figura,compensacaoRaiz,rotacaoDirecao,escalaAltura,escalaArte,base,aroRadiante,modeloPadrao,nome,token,retrato,arte,chaveVisualMiniatura(p),alturaLegenda);
    }

    private void atualizarRetrato(Personagem p, Miniatura m) {
        if (p instanceof ObjetoDestrutivel) return;
        String raca=p.getRaca()==null?"":p.getRaca().getNome();
        boolean corte=!jogador.test(p) && "Corte Infernal".equals(raca);
        String assinatura=p.getNome()+"|"+p.getNomeBaseImagem()+"|"+corte+"|"+p.isRadiante();
        if(assinatura.equals(m.assinaturaRetrato))return;
        m.assinaturaRetrato=assinatura;
        Pane arte=m.arte; arte.getChildren().clear();
        arte.getStyleClass().setAll("player-card");
        if(corte)arte.getStyleClass().add("infernal-court-card");
        if(corte) {
            arte.getChildren().add(caminho("M 45 1 L 52 11 L 48 10 L 52 18 Q 60 24 66 21 Q 64 29 73 35 L 76 29 Q 87 38 84 48 Q 81 58 68 60 Q 60 65 58 72 L 64 70 Q 61 79 51 80 L 45 89 L 39 80 Q 29 79 26 70 L 32 72 Q 30 65 22 60 Q 9 58 6 48 Q 3 38 14 29 L 17 35 Q 26 29 24 21 Q 30 24 38 18 L 42 10 L 38 11 Z", "court-portrait-crest"));
        }
        Circle fundo=new Circle(45,45,32); fundo.getStyleClass().add("mapa3d-token-fundo");
        arte.getChildren().add(fundo);
        Image imagem=CharacterImageResolver.getToken(p,96,96);
        if(imagem==null || imagem.isError())imagem=CharacterImageResolver.getPortrait(p,96,96);
        if(imagem!=null && !imagem.isError()) {
            ImageView view=new ImageView(imagem); view.setFitWidth(68); view.setFitHeight(68);
            view.relocate(11,11); view.setSmooth(true);
            view.setClip(corte?new Polygon(34,0,68,34,34,68,0,34):new Circle(34,34,32));
            arte.getChildren().add(view);
        } else {
            Label inicial=new Label(p.getNome()==null || p.getNome().isBlank()?"?":p.getNome().substring(0,1));
            inicial.getStyleClass().add("mapa3d-token-inicial"); inicial.setAlignment(Pos.CENTER);
            inicial.resizeRelocate(11,11,68,68); inicial.setManaged(false); arte.getChildren().add(inicial);
        }
        if(p.isRadiante()) {
            Rectangle filtro=new Rectangle(68,68); filtro.relocate(11,11); filtro.getStyleClass().add("portrait-radiante-overlay");
            filtro.setOpacity(.42);
            filtro.setClip(corte?new Polygon(34,0,68,34,34,68,0,34):new Circle(34,34,32));
            arte.getChildren().add(filtro);
        }
        if(corte) {
            arte.getChildren().addAll(caminho("M 45 10 L 80 45 L 45 80 L 10 45 Z","court-portrait-rim"),
                    caminho("M 45 13 L 77 45 L 45 77 L 13 45 Z","court-portrait-inlay"),
                    caminho("M 45 77 L 50 82 L 45 87 L 40 82 Z","court-portrait-gem"));
        } else {
            Circle aro=new Circle(45,45,33); aro.getStyleClass().add("gothic-portrait-ring");
            arte.getChildren().addAll(aro,
                    caminho("M 16 16 H 74 V 74 H 16 Z M 20 20 H 70 V 70 H 20 Z M 45 8 L 82 45 L 45 82 L 8 45 Z","gothic-portrait-inlay"),
                    caminho("M 45 3 L 48 8 L 45 12 L 42 8 Z M 45 78 L 48 82 L 45 87 L 42 82 Z","gothic-portrait-seal"));
        }
        arte.getChildren().add(caminho("M 45 3 L 87 45 L 45 87 L 3 45 Z","mapa3d-token-destaque"));
    }
    private SVGPath caminho(String dados,String classe) {
        SVGPath forma=new SVGPath(); forma.setContent(dados); forma.getStyleClass().add(classe); return forma;
    }
    public void destacar(Collection<Personagem> lista) {
        alvos.clear();
        Set<String> novasBarreiras = new HashSet<>();
        if (lista != null) {
            for (Personagem p : lista) {
                if (p instanceof BarreiraDominio barreira && barreira.getDominio() != null) {
                    novasBarreiras.add(barreira.getDominio().getId());
                } else if (p != null) {
                    alvos.add(p);
                }
            }
        }
        miniaturas.forEach(this::atualizarMaterialMiniatura);
        if (!novasBarreiras.equals(barreirasDestacadas)) {
            barreirasDestacadas.clear();
            barreirasDestacadas.addAll(novasBarreiras);
            aplicarEstadoDominios(false);
        }
    }
    public void apresentarPreview(Collection<CoordenadaMapa> coords, String tipo, Collection<CoordenadaMapa> epicentros) {
        apresentarPreview(coords, tipo, List.of(), epicentros);
    }
    public void apresentarPreview(Collection<CoordenadaMapa> coords, String tipo,
            Collection<CoordenadaMapa> areasConfirmadas, Collection<CoordenadaMapa> epicentros) {
        preview.getChildren().clear();
        if(!areasConfirmadas.isEmpty()) {
            MeshView confirmadas=criarMalha(GeometriaTabuleiro.marcacao(areasConfirmadas,"preview:aoe-confirmada"));
            confirmadas.setTranslateY(.004); preview.getChildren().add(confirmadas);
        }
        if(!coords.isEmpty()) preview.getChildren().add(criarMalha(GeometriaTabuleiro.marcacao(coords,"preview:"+tipo)));
        if(!epicentros.isEmpty()) {
            MeshView marcas=criarMalha(GeometriaTabuleiro.marcacao(epicentros,"preview:epicentro"));
            marcas.setTranslateY(-.01); preview.getChildren().add(marcas);
        }
    }
    public void apresentarMascaras(Collection<GeometriaTabuleiro.Mascara> mascaras) {
        if (estado==null || mascaras.isEmpty()) return;
        for (GeometriaTabuleiro.Dados dados : GeometriaTabuleiro.mascaras(mascaras, estado.getLargura(), estado.getAltura())) {
            if (dados.faces().length>0) preview.getChildren().add(criarMalha(dados));
        }
    }
    /** Calcula a coordenada Y local do topo da legenda considerando a escala de altura do peão. */
    public static double calcularTopoLegenda(double alturaLegendaBase, double escalaAltura) {
        double escala = (Double.isFinite(escalaAltura) && escalaAltura > 0.0) ? escalaAltura : 1.0;
        return -0.10 + (alturaLegendaBase + 0.10) * escala;
    }

    /** Direção unitária no plano XZ do mundo correspondente a "para cima" na tela. */
    public static double[] direcaoTelaCimaXZ(double giroGraus, double inclinacaoGraus) {
        double radGiro = Math.toRadians(giroGraus);
        double radInc = Math.toRadians(inclinacaoGraus);
        double sinInc = Math.sin(radInc);
        double upX = -Math.sin(radGiro) * sinInc;
        double upZ = -Math.cos(radGiro) * sinInc;
        double mag = Math.hypot(upX, upZ);
        if (mag < 1e-5) {
            return new double[] { Math.sin(radGiro), Math.cos(radGiro) };
        }
        return new double[] { upX / mag, upZ / mag };
    }

    private Point2D projetarPontoEmLegendas(Miniatura m, double localX, double localY, double localZ) {
        Point3D pontoMundo = m.raiz.localToScene(localX, localY, localZ, false);
        if (pontoMundo == null) {
            return null;
        }
        Point3D pontoNoRig = cameraRig.parentToLocal(pontoMundo);
        Point3D pontoNaCamera = camera.parentToLocal(pontoNoRig);
        if (pontoNaCamera == null
                || !Double.isFinite(pontoNaCamera.getZ())
                || pontoNaCamera.getZ() <= camera.getNearClip()
                || pontoNaCamera.getZ() >= camera.getFarClip()) {
            return null;
        }
        Point3D cena3D = m.raiz.localToScene(localX, localY, localZ, true);
        if (cena3D == null || !Double.isFinite(cena3D.getX()) || !Double.isFinite(cena3D.getY())) {
            return null;
        }
        return legendas.sceneToLocal(cena3D.getX(), cena3D.getY());
    }

    private Point2D projetarAncoraLegenda(Personagem p, Miniatura m) {
        double topoY = calcularTopoLegenda(m.alturaLegenda, escalaAltura(p));
        int tx = Math.max(1, p.getTamanhoX());
        int ty = Math.max(1, p.getTamanhoY());
        double[] upXZ = direcaoTelaCimaXZ(giro.getAngle(), inclinacao.getAngle());
        double ux = tx * upXZ[0];
        double uz = ty * upXZ[1];
        double uNorm = Math.hypot(ux, uz);
        double bx = uNorm > 1e-6 ? 0.46 * ux / uNorm : 0.0;
        double bz = uNorm > 1e-6 ? 0.46 * uz / uNorm : 0.0;

        Point2D topo = projetarPontoEmLegendas(m, 0.0, topoY, 0.0);
        Point2D base = projetarPontoEmLegendas(m, 0.0, -0.05, 0.0);
        if (topo == null && base == null) {
            return null;
        }
        Point2D melhor = topo != null ? topo : base;
        if (base != null && base.getY() < melhor.getY()) {
            melhor = base;
        }
        Point2D bordaSup = projetarPontoEmLegendas(m, bx, -0.10, bz);
        if (bordaSup != null && bordaSup.getY() < melhor.getY()) {
            melhor = bordaSup;
        }
        Point2D bordaInf = projetarPontoEmLegendas(m, -bx, -0.10, -bz);
        if (bordaInf != null && bordaInf.getY() < melhor.getY()) {
            melhor = bordaInf;
        }
        return melhor;
    }

    private void posicionarLegendas() {
        if(!ativo || raiz.getScene()==null)return;
        List<Rectangle2D> nomesOcupados=new ArrayList<>();
        List<Map.Entry<Personagem,Miniatura>> ordem=new ArrayList<>(miniaturas.entrySet());
        ordem.sort(Comparator.comparingInt((Map.Entry<Personagem,Miniatura> e) -> prioridadeLegenda(e.getKey())).reversed()
                .thenComparing(e -> e.getKey().getNome()));
        int indiceOrdem = 0;
        for(var entrada:ordem) {
            Miniatura m=entrada.getValue();Personagem p=entrada.getKey();
            if(!m.raiz.isVisible() || !miniaturaVisivelNoDominio(p)) {
                m.token.setVisible(false);
                m.centroImagemLocal=null;
                indiceOrdem++;
                continue;
            }
            Point2D local=projetarAncoraLegenda(p, m);
            if(local==null){
                m.token.setVisible(false);
                m.centroImagemLocal=null;
                indiceOrdem++;
                continue;
            }
            double tamanho=Math.max(28,Math.min(80,raiz.getHeight()/distancia*1.8*fatorTamanhoCard(p.getTamanhoX(),p.getTamanhoY(),p.getAltura())));
            if (Math.abs(tamanho - m.ultimoTamanhoCard) > 0.05) {
                m.ultimoTamanhoCard = tamanho;
                m.retrato.setPrefSize(tamanho, tamanho);
                m.retrato.setMaxSize(tamanho, tamanho);
                double fatorArte = tamanho / 90.0;
                m.escalaArte.setX(fatorArte);
                m.escalaArte.setY(fatorArte);
                m.alturaTokenCache = -1.0;
                m.limitesNomeNoTokenCache = null;
            }
            if (m.larguraNomeCache < 0.0) {
                m.larguraNomeCache = m.nome.prefWidth(-1);
            }
            double largura=Math.max(tamanho,Math.min(96,m.larguraNomeCache));
            if (m.alturaTokenCache < 0.0) {
                m.alturaTokenCache = m.token.prefHeight(largura);
            }
            double altura=m.alturaTokenCache;
            double x=local.getX()-largura/2,y=local.getY()-altura-8;
            m.token.setVisible(x+largura>=0 && y+altura>=0 && x<=raiz.getWidth() && y<=raiz.getHeight());
            m.token.resizeRelocate(x,y,largura,altura);
            if (m.limitesNomeNoTokenCache == null || m.nome.getLayoutBounds().isEmpty()) {
                m.token.layout();
                Bounds boundsNome = m.nome.getLayoutBounds();
                if (!boundsNome.isEmpty()) {
                    m.limitesNomeNoTokenCache = m.nome.localToParent(boundsNome);
                }
            }
            m.nome.setTranslateY(0);
            double layoutYFinal=y;
            if(m.token.isVisible()) {
                Bounds limites = m.limitesNomeNoTokenCache != null
                        ? m.limitesNomeNoTokenCache
                        : m.nome.localToParent(m.nome.getLayoutBounds());
                double nomeY=y+limites.getMinY();
                Rectangle2D caixa=new Rectangle2D(x+limites.getMinX(),nomeY,limites.getWidth()+4,limites.getHeight()+4);
                for(int tentativa=0;tentativa<8 && nomesOcupados.stream().anyMatch(caixa::intersects);tentativa++)
                    caixa=new Rectangle2D(caixa.getMinX(),caixa.getMinY()-14,caixa.getWidth(),caixa.getHeight());
                layoutYFinal=y+caixa.getMinY()-nomeY;
                m.token.setLayoutY(layoutYFinal); nomesOcupados.add(caixa);
            }
            double centroY=m.retrato.isVisible() ? layoutYFinal+tamanho/2.0 : layoutYFinal+altura/2.0;
            m.centroImagemLocal=new Point2D(x+largura/2.0, centroY);
            double viewOrder = -indiceOrdem;
            if (m.token.getViewOrder() != viewOrder) {
                m.token.setViewOrder(viewOrder);
            }
            indiceOrdem++;
        }
        if (aoReposicionarLegendas != null) {
            aoReposicionarLegendas.run();
        }
    }
    private int prioridadeLegenda(Personagem p) {
        if(p==ator.get())return 0;
        if(ultimoHover!=null && p.ocupa(ultimoHover.x(),ultimoHover.y()))return 1;
        return alvos.contains(p)?2:3;
    }
    public void configurarArremesso(BooleanSupplier ativo, BiConsumer<Integer, Integer> dragPreview,
            BiConsumer<Integer, Integer> dragConfirm) {
        this.modoArremessoAtivo = ativo != null ? ativo : () -> false;
        this.arremessoDragPreview = dragPreview;
        this.arremessoDragConfirm = dragConfirm;
    }

    private void avancarAnimacaoChamas3D(long agoraNanos) {
        double t = agoraNanos / 1_000_000_000.0;
        double pulso = 0.72 + 0.28 * (0.5 + 0.5 * Math.sin(t * 7.5)) * (0.85 + 0.15 * Math.sin(t * 17.0));
        PhongMaterial matFogo = materiais.get("marca:efeito:FOGO");
        if (matFogo != null) {
            matFogo.setDiffuseColor(Color.color(1.0, 0.35 + 0.20 * pulso, 0.12 * pulso));
        }
        PhongMaterial matCarvao = materiais.get("marca:efeito:CARVAO_FOGO");
        if (matCarvao != null) {
            matCarvao.setDiffuseColor(Color.color(1.0, 0.30 + 0.28 * pulso, 0.08 * pulso));
        }
        PhongMaterial matAmald = materiais.get("marca:efeito:FOGO_AMALDICOADO");
        if (matAmald != null) {
            matAmald.setDiffuseColor(Color.color(0.55 + 0.25 * pulso, 0.20, 0.90 + 0.10 * pulso));
        }
    }

    private int[] converterDragTelaParaDirecao8(double dx, double dy) {
        double a = Math.toRadians(giro.getAngle());
        double right = dx;
        double forward = -dy;
        double worldDx = right * Math.cos(a) + forward * Math.sin(a);
        double worldDz = -right * Math.sin(a) + forward * Math.cos(a);
        double ang = Math.atan2(worldDz, worldDx);
        int setor = (int) Math.round(ang / (Math.PI / 4.0));
        int dirX = (int) Math.round(Math.cos(setor * Math.PI / 4.0));
        int dirY = (int) Math.round(Math.sin(setor * Math.PI / 4.0));
        return new int[] { dirX, dirY };
    }

    private void configurarMouse() {
        cena.setOnMousePressed(e -> {
            raiz.requestFocus();
            ancoraX=e.getSceneX(); ancoraY=e.getSceneY(); arrastou=false;
            if (modoArremessoAtivo.getAsBoolean() && e.isAltDown() && e.getButton() == MouseButton.PRIMARY) {
                ancoraArremessoX = e.getSceneX();
                ancoraArremessoY = e.getSceneY();
                arrastandoArremesso3D = false;
            }
        });
        cena.setOnMouseDragged(e -> {
            if (modoArremessoAtivo.getAsBoolean() && e.isAltDown() && e.isPrimaryButtonDown()) {
                double dx = e.getSceneX() - ancoraArremessoX;
                double dy = e.getSceneY() - ancoraArremessoY;
                if (Math.hypot(dx, dy) > 12) {
                    arrastandoArremesso3D = true;
                    arrastou = true;
                    int[] dir = converterDragTelaParaDirecao8(dx, dy);
                    if (arremessoDragPreview != null && (dir[0] != 0 || dir[1] != 0)) {
                        arremessoDragPreview.accept(dir[0], dir[1]);
                    }
                    e.consume();
                }
                return;
            }
            double dx=e.getSceneX()-ancoraX,dy=e.getSceneY()-ancoraY;
            if(e.isMiddleButtonDown() && !actorLock || e.isPrimaryButtonDown()) {
                if (!arrastou && Math.hypot(dx, dy) <= 3) return;
                arrastou=true;
                if(e.isMiddleButtonDown()) deslocar(dx*distancia/700,dy*distancia/700);
                else girar(dx*.4,(actorLock ? dy : -dy)*.3);
                ancoraX=e.getSceneX(); ancoraY=e.getSceneY(); e.consume();
            }
        });
        cena.setOnMouseReleased(e -> {
            if (arrastandoArremesso3D) {
                arrastandoArremesso3D = false;
                double dx = e.getSceneX() - ancoraArremessoX;
                double dy = e.getSceneY() - ancoraArremessoY;
                int[] dir = converterDragTelaParaDirecao8(dx, dy);
                if (arremessoDragConfirm != null && (dir[0] != 0 || dir[1] != 0)) {
                    arremessoDragConfirm.accept(dir[0], dir[1]);
                }
                e.consume();
            }
        });
        cena.setOnMouseClicked(e -> {
            if(!arrastou && (modoArremessoAtivo.getAsBoolean() || !e.isAltDown())
                    && !e.isControlDown() && e.getButton()!=MouseButton.MIDDLE) {
                clique.accept(coordenada(e),e);
            }
            e.consume();
        });
        cena.setOnMouseMoved(e -> { CoordenadaMapa c=coordenada(e);
            if(!Objects.equals(c,ultimoHover)) {
                CoordenadaMapa anteriorHover = ultimoHover;
                ultimoHover=c; hover.accept(c);
                if (algumPersonagemOcupa(anteriorHover) || algumPersonagemOcupa(c)) {
                    posicionarLegendas();
                }
            } });
        cena.setOnMouseExited(e -> { ultimoHover=null; hover.accept(null); });
        cena.setOnScroll(e -> { if(e.getDeltaY()!=0) { zoom(e.getDeltaY()>0?.9:1.1);e.consume(); } });
    }
    private void configurarTeclado() {
        raiz.setFocusTraversable(true);
        raiz.focusedProperty().addListener((o, a, focado) -> { if (!focado) teclas.clear(); });
        raiz.setOnKeyPressed(e -> {
            if (!ativo) return;
            KeyCode codigo = e.getCode();
            if (e.isControlDown() && codigo == KeyCode.R) { restaurar(); e.consume(); return; }
            if (e.isControlDown() || e.isAltDown() || e.isMetaDown()) return;
            if (!actorLock && (codigo == KeyCode.W || codigo == KeyCode.A || codigo == KeyCode.S || codigo == KeyCode.D)) {
                teclas.add(codigo); e.consume();
            } else if (codigo == KeyCode.PLUS || codigo == KeyCode.ADD || codigo == KeyCode.EQUALS) {
                velocidade = Math.min(100, velocidade * 1.25); e.consume();
            } else if (codigo == KeyCode.MINUS || codigo == KeyCode.SUBTRACT) {
                velocidade = Math.max(1, velocidade / 1.25); e.consume();
            }
        });
        raiz.setOnKeyReleased(e -> teclas.remove(e.getCode()));
    }
    public void iniciarTurno(Personagem personagem) {
        atorTravado = personagem;
        atorTurnoVisual = personagem;
        miniaturas.forEach(this::atualizarMaterialMiniatura);
        atualizarVisibilidadeMiniaturasDominio();
        posicionarLegendas();
        if (actorLock && personagem != null) focarAtor();
    }

    public void encerrarTurnoVisual() {
        atorTurnoVisual = null;
        atualizarVisibilidadeMiniaturasDominio();
        posicionarLegendas();
    }
    private void focarAtor() {
        if (atorTravado == null) return;
        centralizar(atorTravado);
        distancia = Math.max(6, Math.max(atorTravado.getTamanhoX(), atorTravado.getTamanhoY()) * 4.0);
        zoom(1);
    }
    private boolean algumPersonagemOcupa(CoordenadaMapa c) {
        if (c == null) return false;
        for (Personagem p : miniaturas.keySet()) {
            if (p.ocupa(c.x(), c.y())) {
                return true;
            }
        }
        return false;
    }

    private void centralizar(Personagem p) {
        double alvoX = p.getPosX() + p.getTamanhoX() / 2.0;
        double alvoZ = p.getPosY() + p.getTamanhoY() / 2.0;
        if (Math.abs(centro.getX() - alvoX) < 1e-5 && Math.abs(centro.getZ() - alvoZ) < 1e-5) {
            return;
        }
        centro.setX(alvoX);
        centro.setZ(alvoZ);
        atualizarFundoCena();
        posicionarLegendas();
    }
    public CoordenadaMapa coordenada(MouseEvent evento) {
        PickResult r=evento.getPickResult(); if(r==null || r.getIntersectedNode()==null)return null;
        Object objeto=r.getIntersectedNode().getUserData();
        if(objeto instanceof Personagem p)return resolverCoordenadaPersonagem(p, r);
        if(objeto instanceof String s && s.startsWith("dominio-esfera-exterior:")) {
            String domId = s.substring("dominio-esfera-exterior:".length());
            Dominio dom = buscarDominioGrau1PorId(domId);
            if (dom != null) {
                return resolverCoordenadaNaEsfera(dom, r);
            }
        }
        if(objeto instanceof GeometriaTabuleiro.Dados d && r.getIntersectedFace()>=0
                && r.getIntersectedFace()<d.coordenadasFaces().size()) return d.coordenadasFaces().get(r.getIntersectedFace());
        return null;
    }

    private CoordenadaMapa resolverCoordenadaPersonagem(Personagem p, PickResult r) {
        if (p == null) {
            return null;
        }
        int minX = p.getPosX();
        int minY = p.getPosY();
        int maxX = minX + Math.max(1, p.getTamanhoX()) - 1;
        int maxY = minY + Math.max(1, p.getTamanhoY()) - 1;

        if (r != null) {
            Point3D ptPecas = converterParaEspacoPecas(r.getIntersectedNode(), r.getIntersectedPoint());
            if (ptPecas != null && Double.isFinite(ptPecas.getX()) && Double.isFinite(ptPecas.getZ())) {
                int cx = Math.max(minX, Math.min(maxX, (int) Math.floor(ptPecas.getX())));
                int cy = Math.max(minY, Math.min(maxY, (int) Math.floor(ptPecas.getZ())));
                if (dominioFocoInterior == null || dominioFocoInterior.contemCoordenada(cx, cy)) {
                    return new CoordenadaMapa(cx, cy);
                }
                return resolverCoordenadaPersonagemNoDominio(p, dominioFocoInterior, cx, cy);
            }
        }
        return resolverCoordenadaPersonagem(p);
    }

    private CoordenadaMapa resolverCoordenadaPersonagem(Personagem p) {
        if (p == null) {
            return null;
        }
        if (dominioFocoInterior != null) {
            Personagem ativo = ator != null ? ator.get() : null;
            double refX = (ativo != null && dominioFocoInterior.contemPersonagem(ativo))
                    ? ativo.getPosX() + (Math.max(1, ativo.getTamanhoX()) - 1) / 2.0
                    : dominioFocoInterior.getCentroX();
            double refY = (ativo != null && dominioFocoInterior.contemPersonagem(ativo))
                    ? ativo.getPosY() + (Math.max(1, ativo.getTamanhoY()) - 1) / 2.0
                    : dominioFocoInterior.getCentroY();
            return resolverCoordenadaPersonagemNoDominio(p, dominioFocoInterior, refX, refY);
        }
        return new CoordenadaMapa(p.getPosX(), p.getPosY());
    }

    private CoordenadaMapa resolverCoordenadaPersonagemNoDominio(Personagem p, Dominio dom, double refX, double refY) {
        int minX = p.getPosX();
        int minY = p.getPosY();
        int maxX = minX + Math.max(1, p.getTamanhoX()) - 1;
        int maxY = minY + Math.max(1, p.getTamanhoY()) - 1;
        CoordenadaMapa melhor = null;
        double menorDist2 = Double.POSITIVE_INFINITY;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                if (!dom.contemCoordenada(x, y)) {
                    continue;
                }
                double dx = x - refX;
                double dy = y - refY;
                double dist2 = dx * dx + dy * dy;
                if (dist2 < menorDist2) {
                    menorDist2 = dist2;
                    melhor = new CoordenadaMapa(x, y);
                }
            }
        }
        return melhor != null ? melhor : new CoordenadaMapa(minX, minY);
    }

    private Point3D converterParaEspacoPecas(Node node, Point3D pt) {
        if (node == null || pt == null) {
            return null;
        }
        Point3D atual = pt;
        Node cursor = node;
        while (cursor != null && cursor != pecas) {
            atual = cursor.localToParent(atual);
            cursor = cursor.getParent();
        }
        return cursor == pecas ? atual : null;
    }

    private Dominio buscarDominioGrau1PorId(String id) {
        if (id == null) {
            return null;
        }
        for (Dominio d : dominiosGrau1) {
            if (d != null && id.equals(d.getId())) {
                return d;
            }
        }
        return null;
    }

    private CoordenadaMapa resolverCoordenadaNaEsfera(Dominio dom, PickResult r) {
        Node node = r.getIntersectedNode();
        Point3D pt = r.getIntersectedPoint();
        if (dom == null || dom.getCoordenadas().isEmpty()) {
            return null;
        }
        if (node == null || pt == null) {
            return new CoordenadaMapa(dom.getCentroX(), dom.getCentroY());
        }
        double worldX = node.getTranslateX() + pt.getX();
        double worldZ = node.getTranslateZ() + pt.getZ();

        CoordenadaMapa melhorPerimetro = null;
        double menorDistPerimetro = Double.POSITIVE_INFINITY;
        CoordenadaMapa melhorGeral = null;
        double menorDistGeral = Double.POSITIVE_INFINITY;

        for (long key : dom.getCoordenadas()) {
            int cx = (int) (key >> 32);
            int cy = (int) key;
            double dist2 = (cx + 0.5 - worldX) * (cx + 0.5 - worldX)
                    + (cy + 0.5 - worldZ) * (cy + 0.5 - worldZ);
            if (dist2 < menorDistGeral) {
                menorDistGeral = dist2;
                melhorGeral = new CoordenadaMapa(cx, cy);
            }
            if (dom.isCelulaPerimetroInterno(cx, cy) && dist2 < menorDistPerimetro) {
                menorDistPerimetro = dist2;
                melhorPerimetro = new CoordenadaMapa(cx, cy);
            }
        }
        return melhorPerimetro != null ? melhorPerimetro : melhorGeral;
    }

    /** Inicia animação 3D de estilhaçamento tipo vidro quando a barreira do domínio é quebrada. */
    public void animarQuebraBarreira(Dominio dom) {
        if (dom == null || fechado || !ativo || !animar) {
            return;
        }
        EsferaDominio3D.Esfera esfera = EsferaDominio3D.calcular(dom);
        Group grupo = new Group();
        grupo.setMouseTransparent(true);

        PhongMaterial matEscuro = new PhongMaterial(Color.rgb(16, 20, 32));
        matEscuro.setSpecularColor(Color.rgb(210, 236, 255));
        matEscuro.setSpecularPower(64.0);

        PhongMaterial matBrilhante = new PhongMaterial(Color.rgb(120, 175, 225));
        matBrilhante.setSpecularColor(Color.WHITE);
        matBrilhante.setSpecularPower(72.0);

        PhongMaterial matOnda = new PhongMaterial(Color.rgb(195, 232, 255, 0.55));
        matOnda.setSpecularColor(Color.WHITE);
        MeshView onda = EsferaDominio3D.criarAnelOndaVidro3D(esfera.raio(), matOnda);
        onda.setTranslateX(esfera.centroX());
        onda.setTranslateY(-0.12);
        onda.setTranslateZ(esfera.centroZ());
        grupo.getChildren().add(onda);

        Random rng = new Random(System.nanoTime());
        int totalEstilhacos = 76;
        List<Estilhaco3D> estilhacos = new ArrayList<>(totalEstilhacos);
        double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));

        for (int i = 0; i < totalEstilhacos; i++) {
            double t = (i + 0.5) / totalEstilhacos;
            double phi = Math.acos(1.0 - t * 0.94);
            double theta = i * goldenAngle + (rng.nextDouble() - 0.5) * 0.25;
            double nx = Math.sin(phi) * Math.cos(theta);
            double ny = -Math.cos(phi);
            double nz = Math.sin(phi) * Math.sin(theta);

            double escalaBase = Math.max(0.24, esfera.raio() * (0.14 + rng.nextDouble() * 0.14));
            MeshView mesh = EsferaDominio3D.criarMalhaEstilhacoVidro(
                    escalaBase, escalaBase * (1.1 + rng.nextDouble() * 0.55),
                    (i % 4 == 0) ? matBrilhante : matEscuro);

            double px = esfera.centroX() + nx * esfera.raio();
            double py = ny * esfera.raio();
            double pz = esfera.centroZ() + nz * esfera.raio();
            mesh.setTranslateX(px);
            mesh.setTranslateY(py);
            mesh.setTranslateZ(pz);

            Rotate rx = new Rotate(rng.nextDouble() * 360.0, Rotate.X_AXIS);
            Rotate ry = new Rotate(rng.nextDouble() * 360.0, Rotate.Y_AXIS);
            Rotate rz = new Rotate(rng.nextDouble() * 360.0, Rotate.Z_AXIS);
            mesh.getTransforms().addAll(rx, ry, rz);
            grupo.getChildren().add(mesh);

            double vel = 2.6 + rng.nextDouble() * 4.4;
            estilhacos.add(new Estilhaco3D(
                    mesh, rx, ry, rz,
                    px, py, pz,
                    nx * vel + (rng.nextDouble() - 0.5) * 1.1,
                    ny * vel - (0.9 + rng.nextDouble() * 1.5),
                    nz * vel + (rng.nextDouble() - 0.5) * 1.1,
                    (rng.nextDouble() - 0.5) * 540.0,
                    (rng.nextDouble() - 0.5) * 540.0,
                    (rng.nextDouble() - 0.5) * 540.0
            ));
        }

        efeitosQuebraDominio3D.getChildren().add(grupo);
        quebrasAtivas.add(new QuebraBarreiraAnim(grupo, onda, estilhacos, 0.95));
    }

    private void avancarAnimacoesQuebra(double dt) {
        if (quebrasAtivas.isEmpty()) {
            return;
        }
        Iterator<QuebraBarreiraAnim> it = quebrasAtivas.iterator();
        while (it.hasNext()) {
            QuebraBarreiraAnim anim = it.next();
            anim.decorrido += dt;
            double progresso = Math.min(1.0, anim.decorrido / anim.duracao);

            if (anim.onda != null) {
                if (progresso < 0.28) {
                    double pOnda = progresso / 0.28;
                    double s = 1.0 + pOnda * 0.45;
                    anim.onda.setScaleX(s);
                    anim.onda.setScaleZ(s);
                    anim.onda.setScaleY(Math.max(0.05, 1.0 - pOnda));
                } else {
                    anim.onda.setVisible(false);
                }
            }

            double escala = progresso < 0.55 ? 1.0 : Math.max(0.0, 1.0 - (progresso - 0.55) / 0.45);
            for (Estilhaco3D e : anim.estilhacos) {
                e.vy += 11.5 * dt;
                e.x += e.vx * dt;
                e.y += e.vy * dt;
                e.z += e.vz * dt;
                if (e.y > -0.04) {
                    e.y = -0.04;
                    if (e.vy > 0) {
                        e.vy = -e.vy * 0.25;
                        e.vx *= 0.72;
                        e.vz *= 0.72;
                    }
                }
                e.mesh.setTranslateX(e.x);
                e.mesh.setTranslateY(e.y);
                e.mesh.setTranslateZ(e.z);
                e.rx.setAngle(e.rx.getAngle() + e.vrx * dt);
                e.ry.setAngle(e.ry.getAngle() + e.vry * dt);
                e.rz.setAngle(e.rz.getAngle() + e.vrz * dt);
                e.mesh.setScaleX(escala);
                e.mesh.setScaleY(escala);
                e.mesh.setScaleZ(escala);
            }

            if (anim.decorrido >= anim.duracao) {
                efeitosQuebraDominio3D.getChildren().remove(anim.grupo);
                it.remove();
            }
        }
    }

    private void limparAnimacoesQuebra() {
        quebrasAtivas.clear();
        efeitosQuebraDominio3D.getChildren().clear();
    }
    public void girar(double horizontal,double vertical) {
        giro.setAngle(giro.getAngle()+horizontal);
        double novaInclinacao=inclinacao.getAngle()+vertical;
        inclinacao.setAngle(actorLock ? Math.max(-80,Math.min(-30,novaInclinacao)) : novaInclinacao);
        atualizarFundoCena();
        posicionarLegendas();
    }
    public void deslocar(double x,double z) {
        double a=Math.toRadians(giro.getAngle()); centro.setX(centro.getX()+x*Math.cos(a)+z*Math.sin(a));
        centro.setZ(centro.getZ()-x*Math.sin(a)+z*Math.cos(a)); atualizarFundoCena(); posicionarLegendas();
    }
    public void zoom(double fator) { distancia=Math.max(4,Math.min(1500,distancia*fator));camera.setTranslateZ(-distancia);atualizarFundoCena();posicionarLegendas(); }
    public void restaurar() {
        if (modoLivre != null) modoLivre.setSelected(true);
        if (dominioFocoInterior != null) {
            EsferaDominio3D.Esfera esfera = EsferaDominio3D.calcularEnvolvente(dominioFocoInterior);
            centro.setX(esfera.centroX());
            centro.setZ(esfera.centroZ());
            distancia = Math.max(10.0, esfera.raio() * 3.45);
        } else if(estado!=null) { centro.setX(estado.getLargura()/2.0);centro.setZ(estado.getAltura()/2.0);
            distancia=Math.max(12,Math.max(estado.getLargura(),estado.getAltura())*1.65); }
        giro.setAngle(0); inclinacao.setAngle(-45); zoom(1);
    }
    public void centralizarAtor() { Personagem p=atorTravado != null ? atorTravado : ator.get(); if(p!=null) centralizar(p); }
    public void ativar(boolean valor) {
        ativo=valor;raiz.setVisible(valor);raiz.setManaged(valor);
        acumuladorAnimSegundos = 0.0;
        if(valor) { ultimoQuadro=0; movimentoCamera.start(); agendar(); atualizarCombatentes(combatentes);Platform.runLater(this::posicionarLegendas); }
        else { movimentoCamera.stop(); ultimoQuadro=0; teclas.clear(); geracao++; finalizarMovimentos(); sujos.addAll(pendentes.keySet()); cancelarPendentes(); }
    }
    public double getGiroCamera() {
        return giro.getAngle();
    }

    public double getInclinacaoCamera() {
        return inclinacao.getAngle();
    }

    public boolean isCameraInvertidaNoPlanoXZ() {
        return Math.sin(Math.toRadians(inclinacao.getAngle())) > 1e-6;
    }

    public void setAoReposicionarLegendas(Runnable callback) {
        this.aoReposicionarLegendas = callback;
    }

    /** Retorna o centro da imagem (retrato) do personagem em coordenadas de Scene, se visível à câmera. */
    public Optional<Point2D> getCentroImagemPersonagemEmScene(Personagem p) {
        if (!ativo || p == null || raiz.getScene() == null) {
            return Optional.empty();
        }
        Miniatura m = miniaturas.get(p);
        if (m == null || !m.raiz.isVisible() || !miniaturaVisivelNoDominio(p)) {
            return Optional.empty();
        }
        if (m.centroImagemLocal == null) {
            posicionarLegendas();
        }
        if (m.token.isVisible() && m.retrato.isVisible() && m.retrato.getWidth() > 0 && m.retrato.getHeight() > 0) {
            return Optional.ofNullable(m.retrato.localToScene(m.retrato.getWidth() / 2.0, m.retrato.getHeight() / 2.0));
        }
        if (m.centroImagemLocal != null) {
            return Optional.ofNullable(legendas.localToScene(m.centroImagemLocal));
        }
        return Optional.empty();
    }

    private void atualizarRotacaoMiniatura(Personagem p, Miniatura m) {
        double alvo = p.getDirecaoMapa();
        double atual = m.rotacaoDirecao.getAngle();
        double delta = ((alvo - atual) % 360.0 + 540.0) % 360.0 - 180.0;
        if (Math.abs(delta) < 0.1) {
            if (m.animacaoRotacao != null) m.animacaoRotacao.stop();
            m.rotacaoDirecao.setAngle(alvo);
            return;
        }
        if (m.animacaoRotacao != null) m.animacaoRotacao.stop();
        if (ativo && animar && m.inicializada) {
            m.animacaoRotacao = new Timeline(new KeyFrame(Duration.millis(180),
                    new KeyValue(m.rotacaoDirecao.angleProperty(), atual + delta, Interpolator.EASE_OUT)));
            m.animacaoRotacao.setOnFinished(ev -> m.rotacaoDirecao.setAngle(alvo));
            m.animacaoRotacao.play();
        } else {
            m.rotacaoDirecao.setAngle(alvo);
        }
    }

    private void finalizarMovimentos() {
        legendasAnimadas.stop();
        motorAnimacoes.resetar();
        limparAnimacoesQuebra();
        miniaturas.forEach((p,m)->{if(m.movimento!=null)m.movimento.stop();
            if(m.animacaoRotacao!=null)m.animacaoRotacao.stop();
            m.rotacaoDirecao.setAngle(p.getDirecaoMapa());
            m.raiz.setTranslateX(p.getPosX()+p.getTamanhoX()/2.0);m.raiz.setTranslateZ(p.getPosY()+p.getTamanhoY()/2.0);});
    }
    private void cancelarPendentes() { pendentes.values().forEach(f->f.cancel(true));pendentes.clear(); }
    public void close() { movimentoCamera.stop(); teclas.clear(); fechado=true;geracao++;finalizarMovimentos();motorAnimacoes.limpar();cancelarPendentes();executor.shutdownNow();
        limparCenariosDominioAtivos();
        limparAnimacoesQuebra();
        miniaturas.clear();materiais.clear();fabricaMiniaturas.limpar();blocos.clear();sujos.clear();terrenoInteriorDominio.getChildren().clear();dominios3D.getChildren().clear();efeitosQuebraDominio3D.getChildren().clear();legendas.getChildren().clear();pecas.getChildren().clear();raiz.getChildren().clear(); }
    private record CenarioAtivo(Dominio dominio, ContextoDominio3D contexto, CenarioDominio3D cenario) { }
    private static final class Estilhaco3D {
        final MeshView mesh;
        final Rotate rx, ry, rz;
        double x, y, z, vx, vy, vz;
        final double vrx, vry, vrz;
        Estilhaco3D(MeshView mesh, Rotate rx, Rotate ry, Rotate rz,
                double x, double y, double z, double vx, double vy, double vz,
                double vrx, double vry, double vrz) {
            this.mesh = mesh; this.rx = rx; this.ry = ry; this.rz = rz;
            this.x = x; this.y = y; this.z = z; this.vx = vx; this.vy = vy; this.vz = vz;
            this.vrx = vrx; this.vry = vry; this.vrz = vrz;
        }
    }
    private static final class QuebraBarreiraAnim {
        final Group grupo;
        final Node onda;
        final List<Estilhaco3D> estilhacos;
        final double duracao;
        double decorrido;
        QuebraBarreiraAnim(Group grupo, Node onda, List<Estilhaco3D> estilhacos, double duracao) {
            this.grupo = grupo; this.onda = onda; this.estilhacos = estilhacos; this.duracao = duracao;
        }
    }
    private static final class Miniatura {
        final Group raiz,corpo; final Node figura; final Scale compensacaoRaiz; final Rotate rotacaoDirecao; final Scale escalaAltura; final Scale escalaArte; final Shape3D base,aroRadiante; final boolean modeloPadrao; final Label nome; final VBox token; final Pane retrato,arte; final String modeloChave; final double alturaLegenda;
        Timeline movimento, animacaoRotacao; boolean inicializada; String assinaturaRetrato; Point2D centroImagemLocal;
        double ultimoTamanhoCard = -1.0; double larguraNomeCache = -1.0; double alturaTokenCache = -1.0; Bounds limitesNomeNoTokenCache; String ultimoTextoNome;
        Miniatura(Group raiz,Group corpo,Node figura,Scale compensacaoRaiz,Rotate rotacaoDirecao,Scale escalaAltura,Scale escalaArte,Shape3D base,Shape3D aroRadiante,boolean modeloPadrao,Label nome,VBox token,Pane retrato,Pane arte,String modeloChave,double alturaLegenda){
            this.raiz=raiz;this.corpo=corpo;this.figura=figura;this.compensacaoRaiz=compensacaoRaiz;this.rotacaoDirecao=rotacaoDirecao;this.escalaAltura=escalaAltura;this.escalaArte=escalaArte;this.base=base;this.aroRadiante=aroRadiante;this.modeloPadrao=modeloPadrao;this.nome=nome;this.token=token;this.retrato=retrato;this.arte=arte;this.modeloChave=modeloChave;this.alturaLegenda=alturaLegenda;
        }
    }
}
