package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.armas.unicas.PalidaVigilia;
import br.com.dantesrpg.model.racas.HalfAngel;
import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Shape3D;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Affine;
import javafx.scene.transform.NonInvertibleTransformException;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Transform;

import br.com.dantesrpg.controller.editor.ModelosEquipamento3D;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Constrói nós JavaFX 3D leves a partir de {@link Modelo3DDef}, com cache de materiais. */
public final class FabricaMiniatura3D {
    static final String CHAVE_NOS_POR_TAG = "dantesrpg.modelo3d.nosPorTag";
    static final String CHAVE_FORMAS_BRILHANTES = "dantesrpg.modelo3d.formasBrilhantes";
    private static final String COR_PADRAO = "#9aa3ad";
    private static final Map<String, PhongMaterial> CACHE_MATERIAIS = new ConcurrentHashMap<>();
    private static final Map<String, TriangleMesh> CACHE_MALHAS = new ConcurrentHashMap<>();

    public Group construirFigura(Modelo3DDef modelo) {
        return construirFigura(modelo, null);
    }

    public Group construirFigura(Modelo3DDef modelo, Personagem personagem) {
        return construirBase(modelo, personagem, true);
    }

    /** Constrói uma miniatura 3D de equipamento/arma a partir de {@link Modelo3DDef}, sem estados visuais de personagem. */
    public Group construirEquipamento(Modelo3DDef modelo) {
        return construirBase(modelo, null, false);
    }

    private Group construirBase(Modelo3DDef modelo, Personagem personagem, boolean aplicarEstadoPersonagem) {
        Group figura = new Group();
        if (modelo == null) {
            return figura;
        }
        ContextoConstrucao contexto = new ContextoConstrucao();
        popularFilhosGrupo(figura, modelo.getPecas(), modelo, "raiz", contexto, aplicarEstadoPersonagem);
        if (aplicarEstadoPersonagem) {
            montarArmasEquipadas(figura, personagem, contexto);
            aplicarEstadosVisuaisPersonagem(figura, personagem, contexto);
        }
        double escala = modelo.getEscala();
        if (Math.abs(escala - 1.0) > 1e-4) {
            figura.setScaleX(escala);
            figura.setScaleY(escala);
            figura.setScaleZ(escala);
        }
        registrarAnimacoes(figura, modelo, contexto);
        if (!contexto.formasBrilhantes.isEmpty()) {
            Set<Shape3D> setBrilho = Collections.newSetFromMap(new IdentityHashMap<>());
            setBrilho.addAll(contexto.formasBrilhantes);
            figura.getProperties().put(CHAVE_FORMAS_BRILHANTES, Collections.unmodifiableSet(setBrilho));
        }
        Map<String, List<Node>> mapaTags = new HashMap<>();
        for (var entry : contexto.nosPorTag.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                mapaTags.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
        }
        figura.getProperties().put(CHAVE_NOS_POR_TAG, Collections.unmodifiableMap(mapaTags));
        return figura;
    }

    /**
     * Constrói armas equipadas (e aura de Vigília Eterna, se ativa) para o peão genérico do mapa 3D.
     * Retorna {@code null} quando não há nenhum complemento visível a anexar.
     */
    public Group construirComplementosPeaoGenerico(Personagem personagem) {
        if (personagem == null) {
            return null;
        }
        Group raiz = new Group();
        ContextoConstrucao contexto = new ContextoConstrucao();
        montarArmasEmOffsets(raiz, personagem, contexto, 0.30, -0.60, -0.08, -0.30, -0.60, -0.08);
        if (isEmAscensao(personagem)) {
            recolorirFormasBrilhantesArmasMontadas(contexto);
        }
        if (isVigiliaEternaAtiva(personagem)) {
            escalarArmasVigiliaEterna(contexto);
            raiz.getChildren().add(construirGrupoAuraVigiliaEterna(contexto));
        }
        if (raiz.getChildren().isEmpty()) {
            return null;
        }
        List<MotorAnimacao3D.Canal> canais = new ArrayList<>(contexto.canaisExtras);
        for (AnimacaoPendente pendente : contexto.pendentes) {
            List<Node> alvos = resolverAlvos(pendente.def().getAlvo(), pendente.noPadrao(), raiz, contexto);
            adicionarCanais(alvos, pendente.def(), contexto, canais);
        }
        if (!canais.isEmpty()) {
            raiz.getProperties().put(MotorAnimacao3D.CHAVE_CANAIS, List.copyOf(canais));
        }
        Map<String, List<Node>> mapaTags = new HashMap<>();
        for (var entry : contexto.nosPorTag.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                mapaTags.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
        }
        raiz.getProperties().put(CHAVE_NOS_POR_TAG, Collections.unmodifiableMap(mapaTags));
        return raiz;
    }

    /** Monta as armas equipadas na figura humanoide genérica usada no {@code Visualizador3D} do editor. */
    public void montarArmasEmFiguraGenerica(Group figuraGenerica, Personagem personagem) {
        if (figuraGenerica == null || personagem == null) {
            return;
        }
        ContextoConstrucao contexto = new ContextoConstrucao();
        montarArmasEmOffsets(figuraGenerica, personagem, contexto, 0.24, -0.56, -0.06, -0.24, -0.56, -0.06);
        if (isEmAscensao(personagem)) {
            recolorirFormasBrilhantesArmasMontadas(contexto);
        }
        if (isVigiliaEternaAtiva(personagem)) {
            escalarArmasVigiliaEterna(contexto);
        }
        if (!contexto.canaisExtras.isEmpty()) {
            anexarCanaisNaFigura(figuraGenerica, contexto.canaisExtras);
        }
    }

    Group construirAuraAvulsaVigiliaEterna() {
        Group raiz = new Group();
        ContextoConstrucao contexto = new ContextoConstrucao();
        Group aura = construirGrupoAuraVigiliaEterna(contexto);
        raiz.getChildren().add(aura);
        List<MotorAnimacao3D.Canal> canais = new ArrayList<>();
        for (AnimacaoPendente pendente : contexto.pendentes) {
            List<Node> alvos = resolverAlvos(pendente.def().getAlvo(), pendente.noPadrao(), raiz, contexto);
            adicionarCanais(alvos, pendente.def(), contexto, canais);
        }
        if (!canais.isEmpty()) {
            raiz.getProperties().put(MotorAnimacao3D.CHAVE_CANAIS, List.copyOf(canais));
        }
        Map<String, List<Node>> mapaTags = new HashMap<>();
        for (var entry : contexto.nosPorTag.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                mapaTags.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
        }
        raiz.getProperties().put(CHAVE_NOS_POR_TAG, Collections.unmodifiableMap(mapaTags));
        return raiz;
    }

    @SuppressWarnings("unchecked")
    static List<Node> buscarNosPorTag(Node figura, String tag) {
        if (figura == null || tag == null || tag.isBlank()) {
            return List.of();
        }
        Object prop = figura.getProperties().get(CHAVE_NOS_POR_TAG);
        if (prop instanceof Map<?, ?> mapa) {
            Object lista = mapa.get(Modelo3DDef.Peca.normalizarTag(tag));
            if (lista instanceof List<?> l) {
                return (List<Node>) l;
            }
        }
        return List.of();
    }

    static boolean isEmAscensao(Personagem p) {
        if (p == null) {
            return false;
        }
        if (verificarAscensaoDireta(p)) {
            return true;
        }
        return p.isClone() && p.getCriador() != null && verificarAscensaoDireta(p.getCriador());
    }

    private static boolean verificarAscensaoDireta(Personagem p) {
        if (p.getEfeitosAtivos() != null && p.getEfeitosAtivos().containsKey("Ascensão")) {
            return true;
        }
        return p.getRaca() instanceof HalfAngel anjo && anjo.isTransformed();
    }

    static boolean isVigiliaEternaAtiva(Personagem p) {
        if (p == null || p.getEfeitosAtivos() == null) {
            return false;
        }
        return p.getEfeitosAtivos().containsKey("Bênção da Vigília")
                || p.getEfeitosAtivos().containsKey("Vigília");
    }

    static boolean isCuraPalidaVigiliaDisponivel(Personagem p) {
        if (p == null) {
            return false;
        }
        if (p.getEfeitosAtivos() != null && p.getEfeitosAtivos().containsKey("CD: Pálida Vigília")) {
            return false;
        }
        List<Arma> armas = p.getArmasEquipadas();
        if (armas != null && !armas.isEmpty()) {
            for (Arma arma : armas) {
                if (arma instanceof PalidaVigilia
                        || (arma != null && "Pálida Vigília".equalsIgnoreCase(arma.getNome()))) {
                    return true;
                }
            }
            return false;
        }
        return "eidan".equals(Modelo3DCatalogo.getInstance().resolverChaveModelo(p));
    }

    public static String assinaturaEstadoVisual(Personagem p) {
        if (p == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (isEmAscensao(p)) {
            sb.append("|asc");
        }
        if (isVigiliaEternaAtiva(p)) {
            sb.append("|vig");
        }
        if (isCuraPalidaVigiliaDisponivel(p)) {
            sb.append("|curaPv");
        }
        List<Arma> armas = coletarArmasEquipadas(p);
        if (!armas.isEmpty()) {
            sb.append("|armas:");
            for (int i = 0; i < armas.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                Arma arma = armas.get(i);
                String chave = arma.getChaveCatalogo();
                if (chave != null && !chave.isBlank()) {
                    sb.append(chave.trim());
                } else if (arma.getNome() != null) {
                    sb.append(arma.getNome().trim());
                }
            }
        }
        return sb.toString();
    }

    private void aplicarEstadosVisuaisPersonagem(Group figura, Personagem personagem, ContextoConstrucao contexto) {
        boolean emAscensao = isEmAscensao(personagem);
        boolean vigiliaAtiva = isVigiliaEternaAtiva(personagem);
        boolean curaDisponivel = isCuraPalidaVigiliaDisponivel(personagem);

        if (emAscensao) {
            for (Node corpo : contexto.obterNos("corpo_eidan")) {
                corpo.setTranslateY(corpo.getTranslateY() - 0.16);
                contexto.pendentes.add(new AnimacaoPendente(
                        corpo,
                        AnimacaoDef.criar(AnimacaoDef.Tipo.FLUTUAR, null, "Y", 0.055, 0.65, 0.0, 0.0, false)));
            }
            for (Node perna : contexto.obterNos("perna_esq")) {
                perna.getTransforms().add(new Rotate(8.0, 0.0, -0.45, 0.0, Rotate.X_AXIS));
            }
            for (Node perna : contexto.obterNos("perna_dir")) {
                perna.getTransforms().add(new Rotate(12.0, 0.0, -0.45, 0.0, Rotate.X_AXIS));
            }
            recolorirSubarvore(contexto.obterNos("aureola_principal"), "#ffffff", true, contexto);
            recolorirSubarvore(contexto.obterNos("lamina_foice"), "#ffffff", true, contexto);
            recolorirFormasBrilhantesArmasMontadas(contexto);
        } else {
            removerNosPorTag(contexto, "asas_luz", "asa_luz_esq", "asa_luz_dir");
        }

        if (!curaDisponivel) {
            removerNosPorTag(contexto, "aureola_verde");
        }

        if (vigiliaAtiva) {
            escalarArmasVigiliaEterna(contexto);
            for (Node cabecaFoice : contexto.obterNos("cabeca_foice")) {
                cabecaFoice.getTransforms().add(new Scale(1.25, 1.25, 1.25, 0.0, -0.62, 0.0));
            }
            Group auraAzul = construirGrupoAuraVigiliaEterna(contexto);
            figura.getChildren().add(auraAzul);
        }
    }

    private void escalarArmasVigiliaEterna(ContextoConstrucao contexto) {
        for (Node arma : contexto.obterNos("arma")) {
            if (contexto.armasMontadas.contains(arma)) {
                // Pivot no punho (0,0,0) evita deslocar a arma para fora do socket da mão.
                arma.getTransforms().add(new Scale(1.30, 1.30, 1.30, 0.0, 0.0, 0.0));
            } else {
                arma.setTranslateY(arma.getTranslateY() - 0.14);
                arma.getTransforms().add(new Scale(1.30, 1.30, 1.30, 0.0, 0.28, 0.0));
            }
        }
    }

    private void recolorirFormasBrilhantesArmasMontadas(ContextoConstrucao contexto) {
        if (contexto.formasBrilhantesArmasMontadas.isEmpty()) {
            return;
        }
        PhongMaterial branco = material("#ffffff", true);
        for (Shape3D forma : contexto.formasBrilhantesArmasMontadas) {
            forma.setMaterial(branco);
            contexto.formasBrilhantes.add(forma);
        }
    }

    private void montarArmasEquipadas(Group figura, Personagem personagem, ContextoConstrucao contexto) {
        HandMount maoDir = resolverAlvoMao(figura, contexto, true);
        HandMount maoEsq = resolverAlvoMao(figura, contexto, false);
        montarListaArmas(figura, personagem, maoDir, maoEsq, contexto);
    }

    private void montarArmasEmOffsets(Group raiz, Personagem personagem, ContextoConstrucao contexto,
            double dirX, double dirY, double dirZ, double esqX, double esqY, double esqZ) {
        HandMount maoDir = new HandMount(raiz, dirX, dirY, dirZ);
        HandMount maoEsq = new HandMount(raiz, esqX, esqY, esqZ);
        montarListaArmas(raiz, personagem, maoDir, maoEsq, contexto);
    }

    private void montarListaArmas(Group figuraRaiz, Personagem personagem, HandMount maoDir, HandMount maoEsq,
            ContextoConstrucao contexto) {
        List<Arma> armas = coletarArmasEquipadas(personagem);
        if (armas.isEmpty()) {
            return;
        }

        if (armas.size() == 1) {
            Arma unica = armas.getFirst();
            Node armaNode = ModelosEquipamento3D.arma(unica);
            if (!isArmaVisivel(armaNode)) {
                return;
            }
            Set<Shape3D> brilhantes = coletarFormasBrilhantesDaArma(armaNode);
            List<MotorAnimacao3D.Canal> canais = extrairCanais(armaNode);
            ParMetadesArmas par = tentarSepararMetadesSimetricas(unica, armaNode);
            if (par != null) {
                montarNoSocket(par.direita(), unica, maoDir, "arma", true, true, brilhantes, figuraRaiz, contexto);
                montarNoSocket(par.esquerda(), unica, maoEsq, "arma_esq", true, false, brilhantes, figuraRaiz, contexto);
                for (Group extra : par.decorativosCentrais()) {
                    figuraRaiz.getChildren().add(extra);
                }
            } else {
                boolean usarMaoEsquerda = EmpunhaduraArma3D.deveMontarNaMaoEsquerda(unica, armaNode);
                HandMount destino = usarMaoEsquerda ? maoEsq : maoDir;
                montarNoSocket(armaNode, unica, destino, "arma", false, !usarMaoEsquerda, brilhantes, figuraRaiz, contexto);
            }
            contexto.canaisExtras.addAll(canais);
            return;
        }

        Arma primaria = armas.get(0);
        Node noPrimaria = ModelosEquipamento3D.arma(primaria);
        if (isArmaVisivel(noPrimaria)) {
            Set<Shape3D> brilhantes = coletarFormasBrilhantesDaArma(noPrimaria);
            contexto.canaisExtras.addAll(extrairCanais(noPrimaria));
            montarNoSocket(noPrimaria, primaria, maoDir, "arma", false, true, brilhantes, figuraRaiz, contexto);
        }

        Arma secundaria = armas.get(1);
        Node noSecundaria = ModelosEquipamento3D.arma(secundaria);
        if (isArmaVisivel(noSecundaria)) {
            Set<Shape3D> brilhantes = coletarFormasBrilhantesDaArma(noSecundaria);
            contexto.canaisExtras.addAll(extrairCanais(noSecundaria));
            montarNoSocket(noSecundaria, secundaria, maoEsq, "arma_esq", false, false, brilhantes, figuraRaiz, contexto);
        }
    }

    private void montarNoSocket(Node armaNode, Arma arma, HandMount alvo, String tagPrincipal, boolean dualSplit,
            boolean maoDireita, Set<Shape3D> brilhantesDaArma, Group figuraRaiz, ContextoConstrucao contexto) {
        Group alinhado = new Group(armaNode);
        Group montagem = new Group(alinhado);
        EmpunhaduraArma3D.ConfiguracaoMontagem config = EmpunhaduraArma3D.prepararMontagem(
                arma, alinhado, montagem, armaNode, dualSplit, maoDireita);
        if (config == null) {
            return;
        }

        alinhado.setTranslateX(-config.gripX());
        alinhado.setTranslateY(-config.gripY());
        alinhado.setTranslateZ(-config.gripZ());

        montagem.getTransforms().add(new Scale(config.escala(), config.escala(), config.escala(), 0.0, 0.0, 0.0));

        Group suporteSocket = new Group(montagem);
        if (Math.abs(alvo.x()) > 1e-5 || Math.abs(alvo.y()) > 1e-5 || Math.abs(alvo.z()) > 1e-5) {
            suporteSocket.setTranslateX(alvo.x());
            suporteSocket.setTranslateY(alvo.y());
            suporteSocket.setTranslateZ(alvo.z());
        }

        Transform compensacaoSocket = calcularInversoRotacaoAcumulada(alvo.pai(), figuraRaiz);
        if (compensacaoSocket != null) {
            suporteSocket.getTransforms().add(compensacaoSocket);
        }
        if (Math.abs(config.poseRotacaoY()) > 1e-4) {
            suporteSocket.getTransforms().add(new Rotate(config.poseRotacaoY(), Rotate.Y_AXIS));
        }
        if (Math.abs(config.poseRotacaoX()) > 1e-4) {
            suporteSocket.getTransforms().add(new Rotate(config.poseRotacaoX(), Rotate.X_AXIS));
        }
        if (Math.abs(config.poseRotacaoZ()) > 1e-4) {
            suporteSocket.getTransforms().add(new Rotate(config.poseRotacaoZ(), Rotate.Z_AXIS));
        }

        alvo.pai().getChildren().add(suporteSocket);

        contexto.registrarTagManual(tagPrincipal, montagem);
        contexto.registrarTagManual("arma_montada", montagem);
        contexto.armasMontadas.add(montagem);

        List<Shape3D> formasArma = new ArrayList<>();
        coletarFormas(armaNode, formasArma);
        boolean ehPalidaVigilia = isPalidaVigilia(arma);
        boolean registrarLaminaFoice = ehPalidaVigilia && contexto.obterNos("lamina_foice").isEmpty();
        for (Shape3D forma : formasArma) {
            if (brilhantesDaArma.contains(forma)) {
                contexto.formasBrilhantesArmasMontadas.add(forma);
                if (registrarLaminaFoice) {
                    contexto.registrarTagManual("lamina_foice", forma);
                }
            }
        }
        if (registrarLaminaFoice && contexto.obterNos("lamina_foice").isEmpty() && !formasArma.isEmpty()) {
            contexto.registrarTagManual("lamina_foice", formasArma.getLast());
        }
    }

    private static Transform calcularInversoRotacaoAcumulada(Group alvoPai, Group figuraRaiz) {
        if (alvoPai == null || figuraRaiz == null || alvoPai == figuraRaiz) {
            return null;
        }
        Transform acumulado = null;
        Node atual = alvoPai;
        while (atual != null && atual != figuraRaiz) {
            Transform localToParent = atual.getLocalToParentTransform();
            if (localToParent != null && !localToParent.isIdentity()) {
                acumulado = (acumulado == null)
                        ? localToParent
                        : localToParent.createConcatenation(acumulado);
            }
            atual = atual.getParent();
        }
        if (acumulado == null) {
            return null;
        }
        Affine linear = new Affine(
                acumulado.getMxx(), acumulado.getMxy(), acumulado.getMxz(), 0.0,
                acumulado.getMyx(), acumulado.getMyy(), acumulado.getMyz(), 0.0,
                acumulado.getMzx(), acumulado.getMzy(), acumulado.getMzz(), 0.0);
        if (linear.isIdentity()) {
            return null;
        }
        try {
            return linear.createInverse();
        } catch (NonInvertibleTransformException e) {
            return null;
        }
    }

    private static List<Arma> coletarArmasEquipadas(Personagem p) {
        if (p == null) {
            return List.of();
        }
        List<Arma> lista = p.getArmasEquipadas();
        if (lista != null && !lista.isEmpty()) {
            List<Arma> filtradas = new ArrayList<>(lista.size());
            for (Arma a : lista) {
                if (a != null) {
                    filtradas.add(a);
                }
            }
            if (!filtradas.isEmpty()) {
                return filtradas;
            }
        }
        Arma unica = p.getArmaEquipada();
        return unica != null ? List.of(unica) : List.of();
    }

    private static HandMount resolverAlvoMao(Group figura, ContextoConstrucao contexto, boolean direita) {
        String tagMao = direita ? "mao_dir" : "mao_esq";
        List<Node> maos = contexto.obterNos(tagMao);
        if (!maos.isEmpty() && maos.getFirst() instanceof Group grupoMao) {
            return new HandMount(grupoMao, 0.0, 0.0, 0.0);
        }
        String tagBraco = direita ? "braco_dir" : "braco_esq";
        List<Node> bracos = contexto.obterNos(tagBraco);
        if (!bracos.isEmpty() && bracos.getFirst() instanceof Group grupoBraco) {
            Bounds b = grupoBraco.getBoundsInLocal();
            double hx = b.isEmpty() ? 0.0 : (b.getMinX() + b.getMaxX()) / 2.0;
            double hy = b.isEmpty() ? 0.25 : b.getMaxY() - 0.03;
            double hz = b.isEmpty() ? -0.05 : b.getMinZ() + 0.04;
            return new HandMount(grupoBraco, hx, hy, hz);
        }
        return new HandMount(figura, direita ? 0.26 : -0.26, -0.52, -0.10);
    }

    private static boolean isArmaVisivel(Node armaNode) {
        if (armaNode == null) {
            return false;
        }
        List<Shape3D> formas = new ArrayList<>();
        coletarFormas(armaNode, formas);
        if (formas.isEmpty()) {
            return false;
        }
        Bounds bounds = armaNode.getBoundsInParent();
        if (bounds == null || bounds.isEmpty()) {
            return false;
        }
        return Math.max(bounds.getWidth(), Math.max(bounds.getHeight(), bounds.getDepth())) >= 1e-4;
    }

    private static boolean isPalidaVigilia(Arma arma) {
        return arma instanceof PalidaVigilia
                || (arma != null && "palida vigilia".equals(normalizarTexto(arma.getNome())));
    }

    private static ParMetadesArmas tentarSepararMetadesSimetricas(Arma arma, Node armaNode) {
        if (!(armaNode instanceof Group raiz) || raiz.getChildren().size() < 2) {
            return null;
        }
        Group esquerda = null;
        Group direita = null;
        Bounds bEsq = null;
        Bounds bDir = null;
        List<Group> decorativos = new ArrayList<>();

        for (Node filho : List.copyOf(raiz.getChildren())) {
            if (filho instanceof Group gFilho && isArmaVisivel(gFilho)) {
                Bounds b = gFilho.getBoundsInParent();
                double cx = (b.getMinX() + b.getMaxX()) / 2.0;
                if (cx < -0.09) {
                    if (esquerda == null || volume(b) > volume(bEsq)) {
                        esquerda = gFilho;
                        bEsq = b;
                    }
                } else if (cx > 0.09) {
                    if (direita == null || volume(b) > volume(bDir)) {
                        direita = gFilho;
                        bDir = b;
                    }
                } else if (ehDecorativoCentral(gFilho)) {
                    decorativos.add(gFilho);
                }
            }
        }

        if (esquerda == null || direita == null) {
            return null;
        }
        double cxEsq = (bEsq.getMinX() + bEsq.getMaxX()) / 2.0;
        double cxDir = (bDir.getMinX() + bDir.getMaxX()) / 2.0;
        if (Math.abs(cxEsq + cxDir) > 0.14) {
            return null;
        }

        // Garante que não há haste/lâmina central alta (ex: espada_selada tem ornamentos laterais + espada no centro)
        for (Node filho : raiz.getChildren()) {
            if (filho == esquerda || filho == direita || decorativos.contains(filho)) {
                continue;
            }
            Bounds bf = filho.getBoundsInParent();
            if (bf != null && !bf.isEmpty()) {
                double cx = (bf.getMinX() + bf.getMaxX()) / 2.0;
                if (Math.abs(cx) <= 0.10 && bf.getHeight() > 0.35) {
                    return null;
                }
            }
        }

        raiz.getChildren().remove(esquerda);
        raiz.getChildren().remove(direita);
        for (Group dec : decorativos) {
            raiz.getChildren().remove(dec);
        }
        return new ParMetadesArmas(direita, esquerda, List.copyOf(decorativos));
    }

    private static boolean ehDecorativoCentral(Group g) {
        Object canais = g.getProperties().get(MotorAnimacao3D.CHAVE_CANAIS);
        if (canais != null) {
            return true;
        }
        // Pequenos anéis ou auréolas que acompanham luvas/lâminas duplas (runas_infinito, aureola_arcanjo)
        Bounds b = g.getBoundsInParent();
        return b != null && !b.isEmpty() && (b.getHeight() <= 0.08 || b.getMinZ() > 0.04);
    }

    private static double volume(Bounds b) {
        return Math.max(0.001, b.getWidth()) * Math.max(0.001, b.getHeight()) * Math.max(0.001, b.getDepth());
    }

    @SuppressWarnings("unchecked")
    private static Set<Shape3D> coletarFormasBrilhantesDaArma(Node armaNode) {
        Set<Shape3D> resultado = Collections.newSetFromMap(new IdentityHashMap<>());
        if (armaNode != null) {
            Object prop = armaNode.getProperties().get(CHAVE_FORMAS_BRILHANTES);
            if (prop instanceof Set<?> set) {
                for (Object item : set) {
                    if (item instanceof Shape3D s) {
                        resultado.add(s);
                    }
                }
            }
        }
        List<Shape3D> todas = new ArrayList<>();
        coletarFormas(armaNode, todas);
        for (Shape3D forma : todas) {
            if (forma.getMaterial() instanceof PhongMaterial pm && pm.getSpecularPower() <= 8.0) {
                resultado.add(forma);
            }
        }
        return resultado;
    }

    @SuppressWarnings("unchecked")
    private static List<MotorAnimacao3D.Canal> extrairCanais(Node node) {
        if (node == null) {
            return List.of();
        }
        Object valor = node.getProperties().get(MotorAnimacao3D.CHAVE_CANAIS);
        if (!(valor instanceof List<?> lista) || lista.isEmpty()) {
            return List.of();
        }
        List<MotorAnimacao3D.Canal> canais = new ArrayList<>(lista.size());
        for (Object item : lista) {
            if (item instanceof MotorAnimacao3D.Canal canal) {
                canais.add(canal);
            }
        }
        return canais;
    }

    @SuppressWarnings("unchecked")
    private static void anexarCanaisNaFigura(Node figura, List<MotorAnimacao3D.Canal> extras) {
        if (figura == null || extras == null || extras.isEmpty()) {
            return;
        }
        List<MotorAnimacao3D.Canal> combinados = new ArrayList<>(extrairCanais(figura));
        combinados.addAll(extras);
        figura.getProperties().put(MotorAnimacao3D.CHAVE_CANAIS, List.copyOf(combinados));
    }

    private static String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private record HandMount(Group pai, double x, double y, double z) {
    }

    private record ParMetadesArmas(Group direita, Group esquerda, List<Group> decorativosCentrais) {
    }

    private void recolorirSubarvore(List<Node> raizes, String corHex, boolean brilho, ContextoConstrucao contexto) {
        if (raizes == null || raizes.isEmpty()) {
            return;
        }
        PhongMaterial novoMaterial = material(corHex, brilho);
        List<Shape3D> formas = new ArrayList<>();
        for (Node raiz : raizes) {
            coletarFormas(raiz, formas);
        }
        for (Shape3D forma : formas) {
            forma.setMaterial(novoMaterial);
            if (brilho) {
                contexto.formasBrilhantes.add(forma);
            }
        }
    }

    private static void removerNosPorTag(ContextoConstrucao contexto, String... tags) {
        Set<Node> removidos = Collections.newSetFromMap(new IdentityHashMap<>());
        for (String tag : tags) {
            String chave = Modelo3DDef.Peca.normalizarTag(tag);
            List<Node> nos = contexto.nosPorTag.remove(chave);
            if (nos != null) {
                for (Node no : nos) {
                    coletarSubarvore(no, removidos);
                    if (no.getParent() instanceof Group pai) {
                        pai.getChildren().remove(no);
                    }
                }
            }
        }
        if (!removidos.isEmpty()) {
            contexto.pendentes.removeIf(p -> p.noPadrao() != null && removidos.contains(p.noPadrao()));
            for (List<Node> lista : contexto.nosPorTag.values()) {
                lista.removeAll(removidos);
            }
            for (Node n : removidos) {
                if (n instanceof Shape3D f) {
                    contexto.formasBrilhantes.remove(f);
                    contexto.slotsBrilhoPorForma.remove(f);
                }
            }
        }
    }

    private static void coletarSubarvore(Node node, Set<Node> destino) {
        if (node == null || !destino.add(node)) {
            return;
        }
        if (node instanceof Parent parent) {
            for (Node filho : parent.getChildrenUnmodifiable()) {
                coletarSubarvore(filho, destino);
            }
        }
    }

    private Group construirGrupoAuraVigiliaEterna(ContextoConstrucao contexto) {
        Group auraRaiz = new Group();
        auraRaiz.setMouseTransparent(true);
        contexto.registrarTagManual("aura_vigilia_eterna", auraRaiz);

        Group anelBase = new Group();
        anelBase.setTranslateY(-0.118);
        contexto.registrarTagManual("anel_base_vigilia", anelBase);
        for (int i = 0; i < 12; i++) {
            double angGraus = i * 30.0;
            double rad = Math.toRadians(angGraus);
            Box seg = new Box(0.135, 0.024, 0.028);
            seg.setTranslateX(0.425 * Math.sin(rad));
            seg.setTranslateZ(0.425 * Math.cos(rad));
            seg.getTransforms().add(new Rotate(angGraus, Rotate.Y_AXIS));
            seg.setMaterial(material("#29a3ff", true));
            contexto.formasBrilhantes.add(seg);
            anelBase.getChildren().add(seg);
        }
        for (int i = 0; i < 4; i++) {
            double angGraus = i * 90.0;
            double rad = Math.toRadians(angGraus);
            Box runa = new Box(0.052, 0.048, 0.052);
            runa.setTranslateX(0.44 * Math.sin(rad));
            runa.setTranslateZ(0.44 * Math.cos(rad));
            runa.getTransforms().addAll(
                    new Rotate(angGraus + 45.0, Rotate.Y_AXIS),
                    new Rotate(45.0, Rotate.Z_AXIS));
            runa.setMaterial(material("#8ce8ff", true));
            contexto.formasBrilhantes.add(runa);
            anelBase.getChildren().add(runa);
        }
        contexto.pendentes.add(new AnimacaoPendente(
                anelBase,
                AnimacaoDef.criar(AnimacaoDef.Tipo.GIRAR, null, "Y", 0.0, 36.0, 0.0, 0.0, false)));

        Group filamentos = new Group();
        filamentos.setTranslateY(-0.46);
        contexto.registrarTagManual("filamentos_vigilia", filamentos);
        for (int i = 0; i < 8; i++) {
            double angGraus = i * 45.0;
            double rad = Math.toRadians(angGraus);
            boolean par = (i % 2 == 0);
            double h = par ? 0.30 : 0.22;
            double yOff = par ? -0.05 : 0.04;
            Box wisp = new Box(0.026, h, 0.026);
            wisp.setTranslateX(0.405 * Math.sin(rad));
            wisp.setTranslateY(yOff);
            wisp.setTranslateZ(0.405 * Math.cos(rad));
            wisp.getTransforms().add(new Rotate(angGraus, Rotate.Y_AXIS));
            wisp.setMaterial(material(par ? "#38b6ff" : "#7ce0ff", true));
            contexto.formasBrilhantes.add(wisp);
            filamentos.getChildren().add(wisp);

            if (par) {
                Box nucleo = new Box(0.018, h * 0.65, 0.018);
                nucleo.setTranslateX(0.385 * Math.sin(rad));
                nucleo.setTranslateY(yOff - 0.03);
                nucleo.setTranslateZ(0.385 * Math.cos(rad));
                nucleo.getTransforms().add(new Rotate(angGraus, Rotate.Y_AXIS));
                nucleo.setMaterial(material("#c2f5ff", true));
                contexto.formasBrilhantes.add(nucleo);
                filamentos.getChildren().add(nucleo);
            }
        }
        contexto.pendentes.add(new AnimacaoPendente(
                filamentos,
                AnimacaoDef.criar(AnimacaoDef.Tipo.GIRAR, null, "Y", 0.0, 48.0, 0.0, 0.0, true)));
        contexto.pendentes.add(new AnimacaoPendente(
                filamentos,
                AnimacaoDef.criar(AnimacaoDef.Tipo.FLUTUAR, null, "Y", 0.042, 0.85, 0.0, 0.0, false)));

        Group anelSuperior = new Group();
        anelSuperior.setTranslateY(-0.68);
        contexto.registrarTagManual("anel_superior_vigilia", anelSuperior);
        for (int i = 0; i < 8; i++) {
            double angGraus = i * 45.0 + 22.5;
            double rad = Math.toRadians(angGraus);
            Box mote = new Box(0.068, 0.022, 0.022);
            mote.setTranslateX(0.375 * Math.sin(rad));
            mote.setTranslateZ(0.375 * Math.cos(rad));
            mote.getTransforms().add(new Rotate(angGraus, Rotate.Y_AXIS));
            mote.setMaterial(material("#66d4ff", true));
            contexto.formasBrilhantes.add(mote);
            anelSuperior.getChildren().add(mote);
        }
        contexto.pendentes.add(new AnimacaoPendente(
                anelSuperior,
                AnimacaoDef.criar(AnimacaoDef.Tipo.GIRAR, null, "Y", 0.0, 54.0, 0.0, 0.0, false)));
        contexto.pendentes.add(new AnimacaoPendente(
                anelSuperior,
                AnimacaoDef.criar(AnimacaoDef.Tipo.FLUTUAR, null, "Y", 0.03, 1.05, 90.0, 0.0, false)));

        auraRaiz.getChildren().addAll(anelBase, filamentos, anelSuperior);
        contexto.pendentes.add(new AnimacaoPendente(
                auraRaiz,
                AnimacaoDef.criar(AnimacaoDef.Tipo.PULSAR_BRILHO, null, "XYZ", 0.65, 0.9, 0.0, 0.0, false)));
        return auraRaiz;
    }

    Shape3D criarAroRadiante(boolean jogador) {
        Shape3D aro = jogador ? new Cylinder(0.47, 0.032, 14) : new Box(0.91, 0.032, 0.91);
        aro.setTranslateY(-0.025);
        aro.setMaterial(material("#ffd24a", true));
        return aro;
    }

    static void aplicarUserDataRecursivo(Node node, Object userData) {
        if (node == null) {
            return;
        }
        node.setUserData(userData);
        if (node instanceof Parent parent) {
            for (Node filho : parent.getChildrenUnmodifiable()) {
                aplicarUserDataRecursivo(filho, userData);
            }
        }
    }

    void limpar() {
        CACHE_MATERIAIS.clear();
        CACHE_MALHAS.clear();
        AssadorMalhaModelo3D.limparCache();
    }

    private void popularFilhosGrupo(Group destino, List<Modelo3DDef.Peca> filhos, Modelo3DDef modeloRaiz,
            Object chaveGrupo, ContextoConstrucao contexto, boolean assarEstaticas) {
        if (filhos == null || filhos.isEmpty()) {
            return;
        }
        if (!assarEstaticas) {
            for (Modelo3DDef.Peca filho : filhos) {
                Node noFilho = construirPeca(filho, modeloRaiz, contexto, false);
                if (noFilho != null) {
                    destino.getChildren().add(noFilho);
                }
            }
            return;
        }

        List<Modelo3DDef.Peca> estaticas = new ArrayList<>();
        List<Modelo3DDef.Peca> dinamicas = new ArrayList<>();
        for (Modelo3DDef.Peca filho : filhos) {
            if (AssadorMalhaModelo3D.ehSubarvoreEstatica(filho)) {
                estaticas.add(filho);
            } else {
                dinamicas.add(filho);
            }
        }

        if (!estaticas.isEmpty()) {
            if (AssadorMalhaModelo3D.contarPrimitivasFolha(estaticas) >= 2) {
                List<AssadorMalhaModelo3D.MalhaAssada> assadas = AssadorMalhaModelo3D.obterOuAssar(
                        modeloRaiz, chaveGrupo, estaticas, this::material);
                for (AssadorMalhaModelo3D.MalhaAssada ma : assadas) {
                    MeshView mv = new MeshView(ma.malha());
                    mv.setMaterial(ma.material());
                    if (ma.brilho()) {
                        contexto.formasBrilhantes.add(mv);
                    }
                    destino.getChildren().add(mv);
                }
            } else {
                for (Modelo3DDef.Peca est : estaticas) {
                    Node no = construirPeca(est, modeloRaiz, contexto, false);
                    if (no != null) {
                        destino.getChildren().add(no);
                    }
                }
            }
        }

        for (Modelo3DDef.Peca din : dinamicas) {
            Node no = construirPeca(din, modeloRaiz, contexto, true);
            if (no != null) {
                destino.getChildren().add(no);
            }
        }
    }

    private Node construirPeca(Modelo3DDef.Peca peca, Modelo3DDef modeloRaiz, ContextoConstrucao contexto,
            boolean assarEstaticas) {
        if (peca == null || peca.getTipo() == null) {
            return null;
        }
        String tipo = peca.getTipo().trim().toLowerCase(Locale.ROOT);
        Node no;
        switch (tipo) {
            case "grupo" -> {
                Group grupo = new Group();
                popularFilhosGrupo(grupo, peca.getFilhos(), modeloRaiz, peca, contexto, assarEstaticas);
                no = grupo;
            }
            case "box" -> {
                Box b = new Box(Math.max(0.005, peca.getW()), Math.max(0.005, peca.getH()), Math.max(0.005, peca.getD()));
                b.setMaterial(material(peca.getCor(), peca.isBrilho(), peca.isGelo()));
                no = b;
            }
            case "cylinder" -> {
                Cylinder c = new Cylinder(Math.max(0.005, peca.getR()), Math.max(0.005, peca.getH()), peca.getDiv());
                c.setMaterial(material(peca.getCor(), peca.isBrilho(), peca.isGelo()));
                no = c;
            }
            case "sphere" -> {
                Sphere s = new Sphere(Math.max(0.005, peca.getR()), peca.getDiv());
                s.setMaterial(material(peca.getCor(), peca.isBrilho(), peca.isGelo()));
                no = s;
            }
            case "cone" -> {
                MeshView mv = new MeshView(malhaCone(
                        Math.max(0.004, peca.getR()),
                        peca.getRTopo(),
                        Math.max(0.005, peca.getH()),
                        Math.max(3, peca.getDiv()),
                        peca.getTopoX(),
                        peca.getTopoZ()));
                mv.setMaterial(material(peca.getCor(), peca.isBrilho(), peca.isGelo()));
                no = mv;
            }
            case "blade" -> {
                MeshView mv = new MeshView(malhaBlade(
                        Math.max(0.004, peca.getW()),
                        Math.max(0.005, peca.getH()),
                        Math.max(0.005, peca.getD()),
                        peca.getTopoX(),
                        peca.getTopoZ()));
                mv.setMaterial(material(peca.getCor(), peca.isBrilho(), peca.isGelo()));
                no = mv;
            }
            default -> {
                return null;
            }
        }
        no.setTranslateX(peca.getX());
        no.setTranslateY(peca.getY());
        no.setTranslateZ(peca.getZ());
        aplicarRotacoes(no, peca);
        aplicarEscalaLocal(no, peca);
        contexto.registrarNo(peca, no);
        return no;
    }

    private void aplicarEscalaLocal(Node no, Modelo3DDef.Peca peca) {
        double sx = peca.getSx();
        double sy = peca.getSy();
        double sz = peca.getSz();
        if (Math.abs(sx - 1.0) > 1e-4 || Math.abs(sy - 1.0) > 1e-4 || Math.abs(sz - 1.0) > 1e-4) {
            no.getTransforms().add(new Scale(sx, sy, sz, 0.0, 0.0, 0.0));
        }
    }

    private TriangleMesh malhaCone(double rBase, double rTopo, double altura, int div, double topoX, double topoZ) {
        String chave = String.format(Locale.ROOT, "cone:%.4f:%.4f:%.4f:%d:%.4f:%.4f",
                rBase, rTopo, altura, div, topoX, topoZ);
        return CACHE_MALHAS.computeIfAbsent(chave, k -> construirMalhaCone(rBase, rTopo, altura, div, topoX, topoZ));
    }

    private static TriangleMesh construirMalhaCone(double rBase, double rTopo, double altura, int div,
            double topoX, double topoZ) {
        TriangleMesh mesh = new TriangleMesh();
        mesh.getTexCoords().addAll(0f, 0f);
        float yBase = (float) (altura * 0.5);
        float yTopo = (float) (-altura * 0.5);
        boolean pontiagudo = rTopo < 1e-4;

        // Índices: 0..div-1 anel base; se pontiagudo: div = ápice, div+1 = centro base
        // se frustum: div..2*div-1 = anel topo, 2*div = centro base, 2*div+1 = centro topo
        int numPontos = pontiagudo ? (div + 2) : (div * 2 + 2);
        float[] pontos = new float[numPontos * 3];
        for (int i = 0; i < div; i++) {
            double ang = (2.0 * Math.PI * i) / div;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            pontos[i * 3] = (float) (rBase * cos);
            pontos[i * 3 + 1] = yBase;
            pontos[i * 3 + 2] = (float) (rBase * sin);
            if (!pontiagudo) {
                int ti = div + i;
                pontos[ti * 3] = (float) (topoX + rTopo * cos);
                pontos[ti * 3 + 1] = yTopo;
                pontos[ti * 3 + 2] = (float) (topoZ + rTopo * sin);
            }
        }
        int idxCentroBase;
        if (pontiagudo) {
            int idxApice = div;
            pontos[idxApice * 3] = (float) topoX;
            pontos[idxApice * 3 + 1] = yTopo;
            pontos[idxApice * 3 + 2] = (float) topoZ;
            idxCentroBase = div + 1;
            pontos[idxCentroBase * 3] = 0f;
            pontos[idxCentroBase * 3 + 1] = yBase;
            pontos[idxCentroBase * 3 + 2] = 0f;
        } else {
            idxCentroBase = div * 2;
            pontos[idxCentroBase * 3] = 0f;
            pontos[idxCentroBase * 3 + 1] = yBase;
            pontos[idxCentroBase * 3 + 2] = 0f;
            int idxCentroTopo = div * 2 + 1;
            pontos[idxCentroTopo * 3] = (float) topoX;
            pontos[idxCentroTopo * 3 + 1] = yTopo;
            pontos[idxCentroTopo * 3 + 2] = (float) topoZ;
        }
        mesh.getPoints().addAll(pontos);

        int numFaces = pontiagudo ? (div * 2) : (div * 4);
        int[] faces = new int[numFaces * 6];
        int[] smooth = new int[numFaces];
        int grupoLateral = div >= 8 ? 1 : 0;
        int f = 0;
        for (int i = 0; i < div; i++) {
            int prox = (i + 1) % div;
            if (pontiagudo) {
                f = escreverFace(faces, smooth, f, i, prox, div, grupoLateral);
                f = escreverFace(faces, smooth, f, idxCentroBase, prox, i, 2);
            } else {
                int ti = div + i;
                int tProx = div + prox;
                f = escreverFace(faces, smooth, f, i, prox, ti, grupoLateral);
                f = escreverFace(faces, smooth, f, prox, tProx, ti, grupoLateral);
                f = escreverFace(faces, smooth, f, idxCentroBase, prox, i, 2);
                f = escreverFace(faces, smooth, f, idxCentroBase + 1, ti, tProx, 4);
            }
        }
        mesh.getFaces().addAll(faces);
        mesh.getFaceSmoothingGroups().addAll(smooth);
        return mesh;
    }

    private TriangleMesh malhaBlade(double largura, double altura, double profundidade, double topoX, double topoZ) {
        String chave = String.format(Locale.ROOT, "blade:%.4f:%.4f:%.4f:%.4f:%.4f",
                largura, altura, profundidade, topoX, topoZ);
        return CACHE_MALHAS.computeIfAbsent(chave, k -> construirMalhaBlade(largura, altura, profundidade, topoX, topoZ));
    }

    private static TriangleMesh construirMalhaBlade(double largura, double altura, double profundidade,
            double topoX, double topoZ) {
        TriangleMesh mesh = new TriangleMesh();
        mesh.getTexCoords().addAll(0f, 0f);
        float hw = (float) (largura * 0.5);
        float hh = (float) (altura * 0.5);
        float hd = (float) (profundidade * 0.5);
        float tx = (float) topoX;
        float tz = (float) topoZ;
        // 0: topo, 1: base, 2: frente(-Z), 3: tras(+Z), 4: esquerda(-X), 5: direita(+X)
        mesh.getPoints().addAll(
                tx, -hh, tz,
                0f, hh, 0f,
                0f, 0f, -hd,
                0f, 0f, hd,
                -hw, 0f, 0f,
                hw, 0f, 0f
        );
        int[] faces = new int[8 * 6];
        int[] smooth = new int[8];
        int f = 0;
        f = escreverFace(faces, smooth, f, 0, 2, 5, 0);
        f = escreverFace(faces, smooth, f, 0, 5, 3, 0);
        f = escreverFace(faces, smooth, f, 0, 3, 4, 0);
        f = escreverFace(faces, smooth, f, 0, 4, 2, 0);
        f = escreverFace(faces, smooth, f, 1, 5, 2, 0);
        f = escreverFace(faces, smooth, f, 1, 3, 5, 0);
        f = escreverFace(faces, smooth, f, 1, 4, 3, 0);
        escreverFace(faces, smooth, f, 1, 2, 4, 0);
        mesh.getFaces().addAll(faces);
        mesh.getFaceSmoothingGroups().addAll(smooth);
        return mesh;
    }

    private static int escreverFace(int[] faces, int[] smooth, int idxFace, int v0, int v1, int v2, int grupoSmooth) {
        int base = idxFace * 6;
        faces[base] = v0;
        faces[base + 1] = 0;
        faces[base + 2] = v1;
        faces[base + 3] = 0;
        faces[base + 4] = v2;
        faces[base + 5] = 0;
        smooth[idxFace] = grupoSmooth;
        return idxFace + 1;
    }

    private void registrarAnimacoes(Group figura, Modelo3DDef modelo, ContextoConstrucao contexto) {
        List<MotorAnimacao3D.Canal> canais = new ArrayList<>(contexto.canaisExtras);
        for (AnimacaoPendente pendente : contexto.pendentes) {
            List<Node> alvos = resolverAlvos(pendente.def().getAlvo(), pendente.noPadrao(), figura, contexto);
            adicionarCanais(alvos, pendente.def(), contexto, canais);
        }
        for (AnimacaoDef def : modelo.getAnimacoes()) {
            List<Node> alvos = resolverAlvos(def.getAlvo(), figura, figura, contexto);
            adicionarCanais(alvos, def, contexto, canais);
        }
        if (!canais.isEmpty()) {
            figura.getProperties().put(MotorAnimacao3D.CHAVE_CANAIS, List.copyOf(canais));
        }
    }

    private List<Node> resolverAlvos(String alvoBruto, Node padrao, Group figura, ContextoConstrucao contexto) {
        if (alvoBruto == null || alvoBruto.isBlank()) {
            return padrao == null ? List.of() : List.of(padrao);
        }
        String chave = Modelo3DDef.Peca.normalizarTag(alvoBruto);
        if ("raiz".equals(chave)) {
            return List.of(figura);
        }
        List<Node> encontrados = contexto.nosPorTag.get(chave);
        return encontrados == null ? List.of() : encontrados;
    }

    private void adicionarCanais(List<Node> alvos, AnimacaoDef def, ContextoConstrucao contexto,
            List<MotorAnimacao3D.Canal> canais) {
        if (def == null || alvos.isEmpty()) {
            return;
        }
        AnimacaoDef.Tipo tipo = def.getTipoResolvido().orElse(null);
        if (tipo == null) {
            return;
        }
        if (tipo == AnimacaoDef.Tipo.PULSAR_BRILHO) {
            for (Node alvo : alvos) {
                List<MotorAnimacao3D.SlotMaterialBrilho> slots = coletarSlotsBrilho(alvo, contexto);
                MotorAnimacao3D.Canal canal = MotorAnimacao3D.criarCanal(alvo, def, slots);
                if (canal != null) {
                    canais.add(canal);
                }
            }
            return;
        }
        for (Node alvo : alvos) {
            MotorAnimacao3D.Canal canal = MotorAnimacao3D.criarCanal(alvo, def, List.of());
            if (canal != null) {
                canais.add(canal);
            }
        }
    }

    private List<MotorAnimacao3D.SlotMaterialBrilho> coletarSlotsBrilho(Node alvo, ContextoConstrucao contexto) {
        List<Shape3D> todas = new ArrayList<>();
        coletarFormas(alvo, todas);
        if (todas.isEmpty()) {
            return List.of();
        }
        List<Shape3D> brilhantes = new ArrayList<>();
        for (Shape3D forma : todas) {
            if (contexto.formasBrilhantes.contains(forma)) {
                brilhantes.add(forma);
            }
        }
        List<Shape3D> escolhidas = brilhantes.isEmpty() ? todas : brilhantes;
        Map<PhongMaterial, MotorAnimacao3D.SlotMaterialBrilho> compartilhadosNesteCanal = new IdentityHashMap<>();
        List<MotorAnimacao3D.SlotMaterialBrilho> slotsUnicos = new ArrayList<>();
        for (Shape3D forma : escolhidas) {
            MotorAnimacao3D.SlotMaterialBrilho existente = contexto.slotsBrilhoPorForma.get(forma);
            if (existente != null) {
                if (!slotsUnicos.contains(existente)) {
                    slotsUnicos.add(existente);
                }
                continue;
            }
            PhongMaterial matBase = forma.getMaterial() instanceof PhongMaterial pm
                    ? pm
                    : material(COR_PADRAO, true);
            MotorAnimacao3D.SlotMaterialBrilho slot = compartilhadosNesteCanal.computeIfAbsent(matBase, m -> {
                MotorAnimacao3D.SlotMaterialBrilho novo = new MotorAnimacao3D.SlotMaterialBrilho(m);
                slotsUnicos.add(novo);
                return novo;
            });
            forma.setMaterial(slot.getMaterial());
            contexto.slotsBrilhoPorForma.put(forma, slot);
        }
        return slotsUnicos;
    }

    private static void coletarFormas(Node node, List<Shape3D> destino) {
        if (node instanceof Shape3D forma) {
            destino.add(forma);
        } else if (node instanceof Parent parent) {
            for (Node filho : parent.getChildrenUnmodifiable()) {
                coletarFormas(filho, destino);
            }
        }
    }

    private record AnimacaoPendente(Node noPadrao, AnimacaoDef def) {
    }

    private static final class ContextoConstrucao {
        final Map<String, List<Node>> nosPorTag = new HashMap<>();
        final Set<Shape3D> formasBrilhantes = Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Shape3D> formasBrilhantesArmasMontadas = Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Node> armasMontadas = Collections.newSetFromMap(new IdentityHashMap<>());
        final Map<Shape3D, MotorAnimacao3D.SlotMaterialBrilho> slotsBrilhoPorForma = new IdentityHashMap<>();
        final List<AnimacaoPendente> pendentes = new ArrayList<>();
        final List<MotorAnimacao3D.Canal> canaisExtras = new ArrayList<>();

        void registrarNo(Modelo3DDef.Peca peca, Node no) {
            if (peca.isBrilho() && no instanceof Shape3D forma) {
                formasBrilhantes.add(forma);
            }
            registrarTag(peca.getTag(), no);
            for (String tag : peca.getTags()) {
                registrarTag(tag, no);
            }
            for (AnimacaoDef def : peca.getAnimacoes()) {
                if (def != null) {
                    pendentes.add(new AnimacaoPendente(no, def));
                }
            }
        }

        private void registrarTag(String tag, Node no) {
            String chave = Modelo3DDef.Peca.normalizarTag(tag);
            if (chave.isEmpty()) {
                return;
            }
            List<Node> lista = nosPorTag.computeIfAbsent(chave, k -> new ArrayList<>());
            if (!lista.contains(no)) {
                lista.add(no);
            }
        }

        void registrarTagManual(String tag, Node no) {
            registrarTag(tag, no);
        }

        List<Node> obterNos(String tag) {
            List<Node> lista = nosPorTag.get(Modelo3DDef.Peca.normalizarTag(tag));
            return lista == null ? List.of() : lista;
        }
    }

    private void aplicarRotacoes(Node no, Modelo3DDef.Peca peca) {
        String ordem = peca.getOrdemRotacao().toUpperCase(Locale.ROOT);
        for (int i = 0; i < ordem.length(); i++) {
            char eixo = ordem.charAt(i);
            if (eixo == 'X' && peca.getRx() != 0.0) {
                no.getTransforms().add(new Rotate(peca.getRx(), Rotate.X_AXIS));
            } else if (eixo == 'Y' && peca.getRy() != 0.0) {
                no.getTransforms().add(new Rotate(peca.getRy(), Rotate.Y_AXIS));
            } else if (eixo == 'Z' && peca.getRz() != 0.0) {
                no.getTransforms().add(new Rotate(peca.getRz(), Rotate.Z_AXIS));
            }
        }
    }

    private PhongMaterial material(String corHex, boolean brilho) {
        return material(corHex, brilho, false);
    }

    private PhongMaterial material(String corHex, boolean brilho, boolean gelo) {
        String corNormalizada = (corHex == null || corHex.isBlank()) ? COR_PADRAO : corHex.trim();
        String prefixo = brilho ? "glow:" : (gelo ? "ice:" : "std:");
        String chave = prefixo + corNormalizada.toLowerCase(Locale.ROOT);
        return CACHE_MATERIAIS.computeIfAbsent(chave, k -> {
            Color c;
            try {
                c = Color.web(corNormalizada);
            } catch (IllegalArgumentException e) {
                c = Color.web(COR_PADRAO);
            }
            PhongMaterial m = new PhongMaterial(c);
            if (brilho) {
                m.setSpecularColor(c.interpolate(Color.WHITE, 0.55));
                m.setSpecularPower(4);
            } else if (gelo) {
                m.setSpecularColor(Color.web("#c8f4ff").interpolate(c, 0.25));
                m.setSpecularPower(7);
            } else {
                m.setSpecularColor(Color.color(0.22, 0.22, 0.22));
                m.setSpecularPower(16);
            }
            return m;
        });
    }
}
