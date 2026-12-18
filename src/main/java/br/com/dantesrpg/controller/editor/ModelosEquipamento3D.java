package br.com.dantesrpg.controller.editor;

import br.com.dantesrpg.controller.map.render3d.FabricaMiniatura3D;
import br.com.dantesrpg.controller.map.render3d.Modelo3DDef;
import br.com.dantesrpg.controller.map.render3d.ModeloAmuleto3DCatalogo;
import br.com.dantesrpg.controller.map.render3d.ModeloArma3DCatalogo;
import br.com.dantesrpg.controller.map.render3d.ModeloArmadura3DCatalogo;
import br.com.dantesrpg.controller.util.ItemVisualUtils;
import br.com.dantesrpg.model.items.equipamentos.Amuleto;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.Armadura;
import br.com.dantesrpg.model.items.equipamentos.Grimorio;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.Personagem;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

/**
 * Miniaturas 3D procedurais (low-poly) de armas, armaduras, amuletos e de uma figura genérica
 * para personagens sem modelo no catálogo. Todas ficam em pé, com o eixo Y apontando para baixo
 * (convenção do JavaFX): os modelos são construídos com "altura para cima" e convertidos aqui.
 */
public final class ModelosEquipamento3D {
    private static final Map<String, PhongMaterial> MATERIAIS = new HashMap<>();
    private static final FabricaMiniatura3D FABRICA_3D = new FabricaMiniatura3D();

    private ModelosEquipamento3D() {
    }

    // =============================================
    // === API pública
    // =============================================

    public static Node paraItem(Item item) {
        if (item instanceof Arma arma) {
            return arma(arma);
        }
        if (item instanceof Armadura armadura) {
            return armadura(armadura);
        }
        if (item instanceof Amuleto amuleto) {
            return amuleto(amuleto);
        }
        return cristal(Color.web("#7fd0ff"));
    }

    /** Cor de destaque (raridade) de um item, também usada para iluminar o visualizador. */
    public static Color corDestaque(Item item) {
        try {
            return Color.web(ItemVisualUtils.obterCorRaridade(item));
        } catch (IllegalArgumentException e) {
            return Color.WHITE;
        }
    }

    public static Node arma(Arma arma) {
        return arma(arma, ModeloArma3DCatalogo.getInstance());
    }

    /**
     * Constrói a miniatura 3D de uma arma usando um catálogo específico, ou cai no fallback procedural
     * caso não haja modelo dedicado no catálogo.
     */
    public static Node arma(Arma arma, ModeloArma3DCatalogo catalogo) {
        if (arma == null) {
            return cristal(Color.WHITE);
        }
        if (catalogo != null) {
            Optional<Modelo3DDef> modelo = catalogo.resolver(arma);
            if (modelo.isPresent()) {
                return FABRICA_3D.construirEquipamento(modelo.get());
            }
        }
        Color destaque = corDestaque(arma);
        String chave = normalizar(arma instanceof Grimorio ? "livro" : arma.getCategoria() + " " + arma.getNome());
        String categoria = normalizar(arma.getCategoria());

        if (arma instanceof Grimorio || contem(categoria, "livro", "grimorio")) {
            return livro(destaque);
        }
        if (contem(categoria, "adagas")) {
            return duasLaminas(destaque);
        }
        if (contem(categoria, "adaga")) {
            return espada(destaque, 0.36, 0.07, false);
        }
        if (contem(categoria, "katana")) {
            return espada(destaque, 0.95, 0.055, true);
        }
        if (contem(categoria, "espada longa", "espada pesada")) {
            return espada(destaque, 1.0, 0.12, false);
        }
        if (contem(categoria, "tridente")) {
            return tridente(destaque);
        }
        if (contem(categoria, "lanca", "arpao")) {
            return lanca(destaque);
        }
        if (contem(categoria, "foice")) {
            return foice(destaque);
        }
        if (contem(categoria, "machado")) {
            return machado(destaque);
        }
        if (contem(categoria, "martelo", "maca", "arma pesada")) {
            return martelo(destaque);
        }
        if (contem(categoria, "besta")) {
            return besta(destaque);
        }
        if (contem(categoria, "arco")) {
            return arco(destaque);
        }
        if (contem(categoria, "manopla")) {
            return manoplas(destaque);
        }
        if (contem(categoria, "chicote")) {
            return chicote(destaque);
        }
        if (contem(categoria, "corrente")) {
            return corrente(destaque);
        }
        if (contem(categoria, "orbe")) {
            return orbe(destaque);
        }
        if (contem(categoria, "catalisador", "implemento", "cajado")) {
            return cajado(destaque);
        }
        if (contem(categoria, "canhao", "lancador")) {
            return canhao(destaque);
        }
        if (contem(categoria, "pistola", "revolver")) {
            return pistola(destaque);
        }
        if (contem(categoria, "espingarda")) {
            return armaLonga(destaque, false, false, true);
        }
        if (contem(categoria, "metralhadora")) {
            return armaLonga(destaque, true, false, false);
        }
        if (contem(categoria, "precisao", "rifle", "fuzil")) {
            return armaLonga(destaque, categoria.contains("fuzil") && !categoria.contains("precisao"), true, false);
        }
        if (contem(categoria, "arma de fogo")) {
            return armaLonga(destaque, false, false, false);
        }
        if (contem(categoria, "espada")) {
            return espada(destaque, 0.78, 0.10, false);
        }
        // Categorias genéricas: o nome ainda pode indicar o tipo.
        if (contem(chave, "katana")) {
            return espada(destaque, 0.95, 0.055, true);
        }
        if (contem(chave, "espada", "lamina")) {
            return espada(destaque, 0.78, 0.10, false);
        }
        if (contem(chave, "cajado", "bastao")) {
            return cajado(destaque);
        }
        if (contem(chave, "arco")) {
            return arco(destaque);
        }
        String tipo = arma.getTipo() == null ? "" : normalizar(arma.getTipo());
        if (tipo.equals("ranged")) {
            return pistola(destaque);
        }
        if (tipo.equals("magico")) {
            return cajado(destaque);
        }
        return cristal(destaque);
    }

    public static Node armadura(Armadura armadura) {
        return armadura(armadura, ModeloArmadura3DCatalogo.getInstance());
    }

    /**
     * Constrói a miniatura 3D de uma armadura usando um catálogo específico, ou cai no fallback
     * procedural caso não haja modelo dedicado no catálogo.
     */
    public static Node armadura(Armadura armadura, ModeloArmadura3DCatalogo catalogo) {
        if (armadura != null && catalogo != null) {
            Optional<Modelo3DDef> modelo = catalogo.resolver(armadura);
            if (modelo.isPresent()) {
                return FABRICA_3D.construirEquipamento(modelo.get());
            }
        }
        return armaduraProcedural(armadura);
    }

    private static Node armaduraProcedural(Armadura armadura) {
        Color destaque = corDestaque(armadura);
        Color metal = Color.web("#5e6674").interpolate(destaque, 0.18);
        Color escuro = metal.darker().darker();
        Group g = new Group();
        g.getChildren().add(caixa(0.54, 0.58, 0.30, 0, 0.72, 0, metal));
        g.getChildren().add(caixa(0.46, 0.20, 0.27, 0, 0.34, 0, escuro));
        g.getChildren().add(caixa(0.58, 0.07, 0.33, 0, 0.45, 0, Color.web("#7a5a2e")));
        g.getChildren().add(cilindro(0.11, 0.10, 0, 1.05, 0, escuro));
        g.getChildren().add(esfera(0.15, -0.37, 0.98, 0, metal.brighter()));
        g.getChildren().add(esfera(0.15, 0.37, 0.98, 0, metal.brighter()));
        g.getChildren().add(cilindro(0.075, 0.36, -0.38, 0.70, 0, escuro));
        g.getChildren().add(cilindro(0.075, 0.36, 0.38, 0.70, 0, escuro));
        g.getChildren().add(caixa(0.12, 0.14, 0.015, 0, 0.78, -0.16, destaque.brighter(), true));
        g.getChildren().add(caixa(0.05, 0.30, 0.012, 0, 0.78, -0.158, destaque, true));
        g.getChildren().add(caixa(0.22, 0.14, 0.20, 0, 1.20, 0, metal.brighter()));
        g.getChildren().add(caixa(0.18, 0.035, 0.02, 0, 1.20, -0.105, Color.web("#10131a")));
        return g;
    }

    public static Node amuleto(Amuleto amuleto) {
        return amuleto(amuleto, ModeloAmuleto3DCatalogo.getInstance());
    }

    /**
     * Constrói a miniatura 3D de um amuleto usando um catálogo específico, ou cai no fallback
     * procedural caso não haja modelo dedicado no catálogo.
     */
    public static Node amuleto(Amuleto amuleto, ModeloAmuleto3DCatalogo catalogo) {
        if (amuleto != null && catalogo != null) {
            Optional<Modelo3DDef> modelo = catalogo.resolver(amuleto);
            if (modelo.isPresent()) {
                return FABRICA_3D.construirEquipamento(modelo.get());
            }
        }
        return amuletoProcedural(amuleto);
    }

    private static Node amuletoProcedural(Amuleto amuleto) {
        Color destaque = corDestaque(amuleto);
        Group g = new Group();
        int elos = 18;
        double raio = 0.34;
        for (int i = 0; i < elos; i++) {
            double angulo = Math.PI * 2 * i / elos;
            double x = Math.cos(angulo) * raio;
            double y = Math.sin(angulo) * raio * 1.15;
            if (y < -0.1) {
                continue;
            }
            g.getChildren().add(esfera(0.022, x, 0.85 - y, 0, Color.web("#c9a24a")));
        }
        Cylinder engaste = cilindro(0.15, 0.04, 0, 0.50, 0, Color.web("#b88a2e"));
        girar(engaste, 90, Rotate.X_AXIS);
        g.getChildren().add(engaste);
        Box joia = caixa(0.15, 0.15, 0.08, 0, 0.50, -0.03, destaque, true);
        girar(joia, 45, Rotate.Z_AXIS);
        g.getChildren().add(joia);
        g.getChildren().add(esfera(0.03, 0, 0.66, 0, Color.web("#c9a24a")));
        return g;
    }

    /** Figura humanoide genérica, com cor derivada do nome, para personagens sem modelo 3D. */
    public static Node figuraGenerica(Personagem personagem) {
        int hash = personagem == null || personagem.getNome() == null ? 7 : personagem.getNome().hashCode();
        double matiz = Math.floorMod(hash, 360);
        Color roupa = Color.hsb(matiz, 0.55, 0.62);
        Color detalhe = Color.hsb((matiz + 35) % 360, 0.65, 0.85);
        Color pele = Color.web("#e0b894");
        if (personagem != null && personagem.getArmaduraEquipada() != null) {
            roupa = roupa.interpolate(corDestaque(personagem.getArmaduraEquipada()), 0.25);
        }
        Group g = new Group();
        g.getChildren().add(cilindro(0.40, 0.04, 0, 0.02, 0, Color.web("#1e2028")));
        g.getChildren().add(caixa(0.14, 0.50, 0.15, -0.10, 0.29, 0, roupa.darker()));
        g.getChildren().add(caixa(0.14, 0.50, 0.15, 0.10, 0.29, 0, roupa.darker()));
        g.getChildren().add(caixa(0.36, 0.52, 0.22, 0, 0.80, 0, roupa));
        g.getChildren().add(caixa(0.38, 0.07, 0.24, 0, 0.56, 0, detalhe));
        g.getChildren().add(caixa(0.11, 0.48, 0.12, -0.24, 0.80, 0, roupa.brighter()));
        g.getChildren().add(caixa(0.11, 0.48, 0.12, 0.24, 0.80, 0, roupa.brighter()));
        g.getChildren().add(esfera(0.17, 0, 1.22, 0, pele));
        g.getChildren().add(caixa(0.24, 0.07, 0.24, 0, 1.33, 0, detalhe.darker()));
        FABRICA_3D.montarArmasEmFiguraGenerica(g, personagem);
        return g;
    }

    // =============================================
    // === Armas corpo a corpo
    // =============================================

    private static Node espada(Color destaque, double comprimentoLamina, double larguraLamina, boolean fina) {
        Color aco = Color.web("#c9d1db");
        Color ouro = Color.web("#c9a24a");
        Group g = new Group();
        g.getChildren().add(esfera(0.045, 0, 0.00, 0, ouro));
        g.getChildren().add(cilindro(0.03, 0.22, 0, 0.14, 0, Color.web("#5a3622")));
        if (fina) {
            g.getChildren().add(cilindro(0.085, 0.022, 0, 0.27, 0, ouro));
        } else {
            g.getChildren().add(caixa(Math.max(0.28, larguraLamina * 2.6), 0.05, 0.07, 0, 0.27, 0, ouro));
        }
        double baseLamina = 0.295;
        g.getChildren().add(caixa(larguraLamina, comprimentoLamina, 0.025, 0, baseLamina + comprimentoLamina / 2, 0, aco));
        g.getChildren().add(caixa(larguraLamina * 0.22, comprimentoLamina * 0.86, 0.032, 0, baseLamina + comprimentoLamina * 0.45, 0,
                destaque.interpolate(Color.web("#3b4350"), 0.55), true));
        Box ponta = caixa(larguraLamina * 0.72, larguraLamina * 0.72, 0.025, 0, baseLamina + comprimentoLamina + larguraLamina * 0.26, 0, aco);
        girar(ponta, 45, Rotate.Z_AXIS);
        g.getChildren().add(ponta);
        return g;
    }

    private static Node duasLaminas(Color destaque) {
        Group g = new Group();
        Node a = espada(destaque, 0.34, 0.07, false);
        Node b = espada(destaque, 0.34, 0.07, false);
        a.setTranslateX(-0.14);
        b.setTranslateX(0.14);
        girar(a, 12, Rotate.Z_AXIS);
        girar(b, -12, Rotate.Z_AXIS);
        g.getChildren().addAll(a, b);
        return g;
    }

    private static Node machado(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.032, 1.05, 0, 0.52, 0, Color.web("#6b4528")));
        g.getChildren().add(esfera(0.05, 0, 0.0, 0, Color.web("#c9a24a")));
        g.getChildren().add(caixa(0.12, 0.30, 0.09, 0.07, 0.90, 0, Color.web("#7b8492")));
        g.getChildren().add(caixa(0.07, 0.42, 0.04, 0.20, 0.90, 0, Color.web("#c9d1db")));
        g.getChildren().add(caixa(0.025, 0.46, 0.045, 0.245, 0.90, 0, destaque, true));
        g.getChildren().add(caixa(0.10, 0.07, 0.10, -0.07, 0.90, 0, Color.web("#7b8492")));
        return g;
    }

    private static Node martelo(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.035, 1.0, 0, 0.50, 0, Color.web("#6b4528")));
        g.getChildren().add(caixa(0.44, 0.22, 0.22, 0, 1.02, 0, Color.web("#7b8492")));
        g.getChildren().add(caixa(0.04, 0.24, 0.24, -0.23, 1.02, 0, Color.web("#c9d1db")));
        g.getChildren().add(caixa(0.04, 0.24, 0.24, 0.23, 1.02, 0, Color.web("#c9d1db")));
        g.getChildren().add(caixa(0.12, 0.05, 0.24, 0, 1.02, 0, destaque, true));
        g.getChildren().add(esfera(0.05, 0, 0.0, 0, Color.web("#c9a24a")));
        return g;
    }

    private static Node lanca(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.022, 1.45, 0, 0.72, 0, Color.web("#6b4528")));
        g.getChildren().add(caixa(0.10, 0.30, 0.025, 0, 1.58, 0, Color.web("#d4dbe4")));
        Box ponta = caixa(0.07, 0.07, 0.025, 0, 1.76, 0, Color.web("#d4dbe4"));
        girar(ponta, 45, Rotate.Z_AXIS);
        g.getChildren().add(ponta);
        g.getChildren().add(esfera(0.04, 0, 1.40, 0, Color.web("#c9a24a")));
        g.getChildren().add(caixa(0.025, 0.24, 0.03, 0, 1.58, 0, destaque, true));
        g.getChildren().add(esfera(0.03, 0, 0.0, 0, Color.web("#c9a24a")));
        return g;
    }

    private static Node tridente(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.025, 1.4, 0, 0.70, 0, Color.web("#8d6a3a")));
        g.getChildren().add(caixa(0.34, 0.04, 0.04, 0, 1.42, 0, Color.web("#c9a24a")));
        for (double x : new double[] {-0.15, 0, 0.15}) {
            double altura = x == 0 ? 0.42 : 0.30;
            g.getChildren().add(caixa(0.035, altura, 0.03, x, 1.42 + altura / 2, 0, x == 0 ? destaque.interpolate(Color.WHITE, 0.4) : Color.web("#d4dbe4"), x == 0));
        }
        return g;
    }

    private static Node foice(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.03, 1.35, 0, 0.67, 0, Color.web("#4a3a2a")));
        int segmentos = 6;
        double raio = 0.38;
        for (int i = 0; i < segmentos; i++) {
            double t = Math.PI * (0.05 + 0.80 * i / (segmentos - 1.0));
            double x = Math.cos(Math.PI - t) * raio + raio * 0.2;
            double y = 1.35 + Math.sin(t) * raio * 0.9;
            Box lamina = caixa(0.15 - i * 0.012, 0.07, 0.025, x, y, 0, i % 2 == 0 ? Color.web("#cfd6df") : destaque.interpolate(Color.web("#cfd6df"), 0.35), i == segmentos - 1);
            girar(lamina, Math.toDegrees(t) - 90 + 25, Rotate.Z_AXIS);
            g.getChildren().add(lamina);
        }
        g.getChildren().add(esfera(0.045, 0, 0.0, 0, Color.web("#7b8492")));
        return g;
    }

    private static Node manoplas(Color destaque) {
        Group g = new Group();
        for (int lado : new int[] {-1, 1}) {
            Group luva = new Group();
            luva.getChildren().add(cilindro(0.12, 0.26, 0, 0.12, 0.10, Color.web("#5e6674")));
            luva.getChildren().add(caixa(0.24, 0.20, 0.30, 0, 0.32, -0.02, Color.web("#7b8492")));
            for (int i = 0; i < 4; i++) {
                luva.getChildren().add(caixa(0.045, 0.07, 0.07, -0.085 + i * 0.057, 0.44, -0.16, destaque.interpolate(Color.web("#c9d1db"), 0.5), i == 1 || i == 2));
            }
            luva.getChildren().add(caixa(0.05, 0.14, 0.12, lado * 0.145, 0.30, -0.06, Color.web("#5e6674")));
            luva.setTranslateX(lado * 0.24);
            g.getChildren().add(luva);
        }
        return g;
    }

    private static Node chicote(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.04, 0.34, 0, 0.17, 0, Color.web("#5a3622")));
        g.getChildren().add(esfera(0.05, 0, 0.0, 0, Color.web("#c9a24a")));
        int voltas = 16;
        for (int i = 0; i < voltas; i++) {
            double t = i / (voltas - 1.0);
            double ang = t * Math.PI * 3.2;
            double raio = 0.05 + t * 0.2;
            double x = Math.cos(ang) * raio;
            double z = Math.sin(ang) * raio;
            double y = 0.36 + t * 0.9;
            g.getChildren().add(esfera(0.035 - t * 0.016, x, y, z, i > voltas - 4 ? destaque : Color.web("#7a4a2a"), i > voltas - 3));
        }
        return g;
    }

    private static Node corrente(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.04, 0.3, 0, 0.15, 0, Color.web("#5a3622")));
        for (int i = 0; i < 9; i++) {
            Box elo = caixa(i % 2 == 0 ? 0.10 : 0.035, 0.12, i % 2 == 0 ? 0.035 : 0.10, Math.sin(i * 0.5) * 0.06, 0.38 + i * 0.1, 0, Color.web("#aab2bd"));
            g.getChildren().add(elo);
        }
        g.getChildren().add(esfera(0.12, 0, 1.38, 0, destaque.interpolate(Color.web("#4a5160"), 0.5)));
        return g;
    }

    // =============================================
    // === Armas à distância e mágicas
    // =============================================

    private static Node arco(Color destaque) {
        Group g = new Group();
        int segmentos = 9;
        double raio = 0.55;
        double corda = 2 * raio * Math.sin(Math.PI * 0.31);
        double passo = Math.PI * 0.62 / (segmentos - 1);
        for (int i = 0; i < segmentos; i++) {
            double t = -Math.PI * 0.31 + passo * i;
            double x = -Math.cos(t) * raio + raio * 0.86;
            double y = 0.65 + Math.sin(t) * raio;
            Box pedaco = caixa(0.05, raio * passo * 1.25, 0.05, x, y, 0, i == segmentos / 2 ? destaque : Color.web("#7a4a2a"), i == segmentos / 2);
            girar(pedaco, Math.toDegrees(t), Rotate.Z_AXIS);
            g.getChildren().add(pedaco);
        }
        g.getChildren().add(caixa(0.012, corda, 0.012, raio * 0.86 - raio * Math.cos(Math.PI * 0.31), 0.65, 0, Color.web("#e8e2d0")));
        return g;
    }

    private static Node besta(Color destaque) {
        Group g = new Group();
        g.getChildren().add(caixa(0.07, 0.80, 0.09, 0, 0.45, 0, Color.web("#6b4528")));
        g.getChildren().add(caixa(0.80, 0.05, 0.06, 0, 0.78, 0, Color.web("#4a3a2a")));
        g.getChildren().add(caixa(0.012, 0.012, 0.012, 0, 0.78, 0, Color.web("#e8e2d0")));
        Box cordaEsq = caixa(0.012, 0.30, 0.012, -0.20, 0.61, 0, Color.web("#e8e2d0"));
        girar(cordaEsq, 56, Rotate.Z_AXIS);
        Box cordaDir = caixa(0.012, 0.30, 0.012, 0.20, 0.61, 0, Color.web("#e8e2d0"));
        girar(cordaDir, -56, Rotate.Z_AXIS);
        g.getChildren().addAll(cordaEsq, cordaDir);
        g.getChildren().add(caixa(0.04, 0.55, 0.012, 0, 0.84, 0, destaque, true));
        g.getChildren().add(caixa(0.10, 0.16, 0.06, 0, 0.08, 0, Color.web("#7b8492")));
        return g;
    }

    private static Node pistola(Color destaque) {
        Group g = new Group();
        g.getChildren().add(caixa(0.58, 0.075, 0.075, 0.15, 0.30, 0, Color.web("#8d96a3")));
        g.getChildren().add(caixa(0.34, 0.15, 0.10, -0.02, 0.27, 0, Color.web("#5e6674")));
        Box cabo = caixa(0.085, 0.26, 0.09, -0.15, 0.10, 0, Color.web("#5a3622"));
        girar(cabo, -14, Rotate.Z_AXIS);
        g.getChildren().add(cabo);
        g.getChildren().add(caixa(0.05, 0.05, 0.04, 0.0, 0.17, 0, Color.web("#2a2f38")));
        g.getChildren().add(caixa(0.05, 0.02, 0.012, 0.42, 0.35, 0, destaque, true));
        g.getChildren().add(caixa(0.025, 0.04, 0.04, -0.17, 0.355, 0, Color.web("#2a2f38")));
        return g;
    }

    private static Node armaLonga(Color destaque, boolean pente, boolean luneta, boolean espingarda) {
        Group g = new Group();
        Color aco = Color.web("#6c7480");
        double alturaCano = 0.36;
        double espessura = espingarda ? 0.09 : 0.06;
        g.getChildren().add(caixa(0.72, espessura, espessura, 0.34, alturaCano, 0, aco));
        if (espingarda) {
            g.getChildren().add(caixa(0.60, 0.05, 0.05, 0.28, alturaCano - 0.075, 0, aco.darker()));
        }
        g.getChildren().add(caixa(0.34, 0.13, 0.09, -0.10, 0.34, 0, Color.web("#3c424d")));
        Box coronha = caixa(0.34, 0.15, 0.07, -0.42, 0.28, 0, Color.web("#6b4528"));
        girar(coronha, -8, Rotate.Z_AXIS);
        g.getChildren().add(coronha);
        Box empunhadura = caixa(0.07, 0.18, 0.07, -0.08, 0.20, 0, Color.web("#5a3622"));
        girar(empunhadura, -12, Rotate.Z_AXIS);
        g.getChildren().add(empunhadura);
        if (pente) {
            g.getChildren().add(caixa(0.07, 0.22, 0.06, 0.04, 0.17, 0, Color.web("#2a2f38")));
        }
        if (luneta) {
            Cylinder tubo = cilindro(0.032, 0.30, -0.02, 0.46, 0, Color.web("#2a2f38"));
            girar(tubo, 90, Rotate.Z_AXIS);
            g.getChildren().add(tubo);
            Cylinder lente = cilindro(0.034, 0.012, 0.135, 0.46, 0, destaque);
            girar(lente, 90, Rotate.Z_AXIS);
            g.getChildren().add(lente);
        }
        g.getChildren().add(caixa(0.04, 0.02, 0.012, 0.66, alturaCano + 0.04, 0, destaque, true));
        return g;
    }

    private static Node canhao(Color destaque) {
        Group g = new Group();
        Cylinder cano = cilindro(0.09, 0.66, 0.1, 0.28, 0, Color.web("#5e6674"));
        girar(cano, 90, Rotate.Z_AXIS);
        g.getChildren().add(cano);
        for (double x : new double[] {-0.10, 0.12, 0.34}) {
            Cylinder anel = cilindro(0.108, 0.04, x, 0.28, 0, Color.web("#c9a24a"));
            girar(anel, 90, Rotate.Z_AXIS);
            g.getChildren().add(anel);
        }
        Cylinder boca = cilindro(0.06, 0.03, 0.435, 0.28, 0, destaque);
        girar(boca, 90, Rotate.Z_AXIS);
        g.getChildren().add(boca);
        g.getChildren().add(caixa(0.18, 0.12, 0.12, -0.20, 0.24, 0, Color.web("#3c424d")));
        Box cabo = caixa(0.09, 0.22, 0.09, -0.14, 0.08, 0, Color.web("#5a3622"));
        girar(cabo, -12, Rotate.Z_AXIS);
        g.getChildren().add(cabo);
        return g;
    }

    private static Node cajado(Color destaque) {
        Group g = new Group();
        g.getChildren().add(cilindro(0.028, 1.25, 0, 0.62, 0, Color.web("#5b4630")));
        g.getChildren().add(cilindro(0.045, 0.06, 0, 0.12, 0, Color.web("#c9a24a")));
        g.getChildren().add(cilindro(0.045, 0.06, 0, 0.55, 0, Color.web("#c9a24a")));
        g.getChildren().add(esfera(0.14, 0, 1.42, 0, destaque.interpolate(Color.web("#e8f4ff"), 0.25), true));
        for (int i = 0; i < 4; i++) {
            double ang = i * Math.PI / 2;
            Box garra = caixa(0.025, 0.24, 0.025, Math.cos(ang) * 0.12, 1.27, Math.sin(ang) * 0.12, Color.web("#c9a24a"));
            g.getChildren().add(garra);
        }
        return g;
    }

    private static Node orbe(Color destaque) {
        Group g = new Group();
        g.getChildren().add(esfera(0.27, 0, 0.60, 0, destaque.interpolate(Color.web("#a8d8ff"), 0.4), true));
        Cylinder anel = cilindro(0.40, 0.012, 0, 0.60, 0, Color.web("#c9a24a"));
        girar(anel, 68, Rotate.X_AXIS);
        g.getChildren().add(anel);
        Cylinder anel2 = cilindro(0.34, 0.012, 0, 0.60, 0, Color.web("#c9a24a"));
        girar(anel2, -62, Rotate.Z_AXIS);
        g.getChildren().add(anel2);
        g.getChildren().add(cilindro(0.16, 0.05, 0, 0.14, 0, Color.web("#4a3a2a")));
        g.getChildren().add(cilindro(0.06, 0.18, 0, 0.26, 0, Color.web("#c9a24a")));
        return g;
    }

    private static Node livro(Color destaque) {
        Group g = new Group();
        Color capa = Color.web("#5b2a3a").interpolate(destaque, 0.15);
        g.getChildren().add(caixa(0.52, 0.72, 0.03, 0, 0.40, -0.085, capa));
        g.getChildren().add(caixa(0.52, 0.72, 0.03, 0, 0.40, 0.085, capa));
        g.getChildren().add(caixa(0.045, 0.72, 0.20, -0.275, 0.40, 0, capa.darker()));
        g.getChildren().add(caixa(0.46, 0.66, 0.14, 0.01, 0.40, 0, Color.web("#efe4c8")));
        g.getChildren().add(caixa(0.14, 0.14, 0.012, 0.0, 0.42, -0.105, destaque, true));
        g.getChildren().add(caixa(0.05, 0.05, 0.012, 0.0, 0.42, -0.108, Color.web("#c9a24a"), true));
        g.getChildren().add(caixa(0.54, 0.03, 0.035, 0, 0.065, -0.085, Color.web("#c9a24a")));
        g.getChildren().add(caixa(0.54, 0.03, 0.035, 0, 0.735, -0.085, Color.web("#c9a24a")));
        return g;
    }

    private static Node cristal(Color destaque) {
        Group g = new Group();
        Box nucleo = caixa(0.32, 0.32, 0.32, 0, 0.55, 0, destaque.interpolate(Color.web("#bfe6ff"), 0.3), true);
        girar(nucleo, 45, Rotate.X_AXIS);
        Box giroZ = caixa(0.30, 0.30, 0.30, 0, 0.55, 0, destaque.interpolate(Color.WHITE, 0.2), true);
        girar(giroZ, 45, Rotate.Z_AXIS);
        g.getChildren().addAll(nucleo, giroZ);
        for (int i = 0; i < 3; i++) {
            double ang = i * Math.PI * 2 / 3;
            g.getChildren().add(esfera(0.04, Math.cos(ang) * 0.36, 0.55 + Math.sin(ang * 2) * 0.08, Math.sin(ang) * 0.36, Color.web("#c9a24a")));
        }
        g.getChildren().add(cilindro(0.14, 0.04, 0, 0.12, 0, Color.web("#4a3a2a")));
        return g;
    }

    // =============================================
    // === Primitivas
    // =============================================

    private static Box caixa(double w, double h, double d, double x, double yAcima, double z, Color cor) {
        return caixa(w, h, d, x, yAcima, z, cor, false);
    }

    private static Box caixa(double w, double h, double d, double x, double yAcima, double z, Color cor, boolean brilho) {
        Box b = new Box(Math.max(0.004, w), Math.max(0.004, h), Math.max(0.004, d));
        b.setMaterial(material(cor, brilho));
        posicionar(b, x, yAcima, z);
        return b;
    }

    private static Cylinder cilindro(double raio, double altura, double x, double yAcima, double z, Color cor) {
        Cylinder c = new Cylinder(Math.max(0.004, raio), Math.max(0.004, altura), 14);
        c.setMaterial(material(cor, false));
        posicionar(c, x, yAcima, z);
        return c;
    }

    private static Sphere esfera(double raio, double x, double yAcima, double z, Color cor) {
        return esfera(raio, x, yAcima, z, cor, false);
    }

    private static Sphere esfera(double raio, double x, double yAcima, double z, Color cor, boolean brilho) {
        Sphere s = new Sphere(Math.max(0.004, raio), 12);
        s.setMaterial(material(cor, brilho));
        posicionar(s, x, yAcima, z);
        return s;
    }

    private static void posicionar(Node no, double x, double yAcima, double z) {
        no.setTranslateX(x);
        no.setTranslateY(-yAcima);
        no.setTranslateZ(z);
    }

    private static void girar(Node no, double graus, Point3D eixo) {
        no.setRotationAxis(eixo);
        no.setRotate(graus);
    }

    private static PhongMaterial material(Color cor, boolean brilho) {
        String chave = (brilho ? "g:" : "s:") + cor;
        return MATERIAIS.computeIfAbsent(chave, k -> {
            PhongMaterial m = new PhongMaterial(cor);
            if (brilho) {
                m.setSpecularColor(cor.interpolate(Color.WHITE, 0.6));
                m.setSpecularPower(6);
            } else {
                m.setSpecularColor(Color.gray(0.30));
                m.setSpecularPower(18);
            }
            return m;
        });
    }

    private static boolean contem(String texto, String... trechos) {
        for (String trecho : trechos) {
            if (texto.contains(trecho)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }
}
