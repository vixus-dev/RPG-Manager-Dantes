package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import java.util.*;

/** Construção de malhas em memória, executável sem toolkit JavaFX e fora da thread de UI. */
public final class GeometriaTabuleiro {
    public static final int TAMANHO_BLOCO = 16;
    public record Celula(int x, int y, String material, boolean parede, boolean[] vizinhos,
            List<String> marcas) { }
    public record Dados(String material, boolean parede, float[] pontos, int[] faces,
            List<CoordenadaMapa> coordenadasFaces) { }
    /** Setor visual em coordenadas do tabuleiro; ângulos em radianos. */
    public record Mascara(double x, double z, double raio, double inicio, double abertura) { }

    public static List<Dados> construir(List<Celula> celulas) {
        Map<String, Construtor> grupos = new LinkedHashMap<>();
        for (Celula c : celulas) {
            if (Thread.currentThread().isInterrupted()) return List.of();
            CoordenadaMapa coord = new CoordenadaMapa(c.x(), c.y());
            Construtor chao = grupos.computeIfAbsent(c.material(), k -> new Construtor(k, false));
            float x = c.x(), z = c.y();
            chao.quad(coord, x, 0, z, x+1, 0, z,
                    x+1, 0, z+1, x, 0, z+1);
            if (c.parede()) {
                Construtor muro = grupos.computeIfAbsent("parede:"+c.material(), k -> new Construtor(k, true));
                muro.quad(coord, x, -1, z, x+1, -1, z, x+1, -1, z+1, x, -1, z+1);
                if (!c.vizinhos()[0]) muro.quad(coord, x, 0, z, x+1, 0, z, x+1, -1, z, x, -1, z);
                if (!c.vizinhos()[1]) muro.quad(coord, x+1, 0, z+1, x, 0, z+1, x, -1, z+1, x+1, -1, z+1);
                if (!c.vizinhos()[2]) muro.quad(coord, x, 0, z+1, x, 0, z, x, -1, z, x, -1, z+1);
                if (!c.vizinhos()[3]) muro.quad(coord, x+1, 0, z, x+1, 0, z+1, x+1, -1, z+1, x+1, -1, z);
            }
            int camada = 0;
            float alturaBase = c.parede() ? -1.012f : -.012f;
            int idxOverlay = 0;
            int idxDominio = 0;
            int idxAura = 0;
            int idxDestaque = 0;
            int idxAlcance = 0;
            for (String marca : ordenarMarcasPorPrioridade(c.marcas())) {
                Construtor overlay = grupos.computeIfAbsent("marca:"+marca, k -> new Construtor(k, false));
                int prio = prioridadeMarca(marca);
                float altura;
                if (c.parede()) {
                    altura = alturaBase - .005f * camada++;
                } else {
                    altura = switch (prio) {
                        case 0 -> -.012f - .003f * idxOverlay++;
                        case 1 -> -.028f - .003f * idxDominio++;
                        case 2 -> -.042f - .003f * idxAura++;
                        case 3 -> -.056f - .003f * idxDestaque++;
                        default -> -.070f - .003f * idxAlcance++;
                    };
                }
                overlay.quad(coord, x+.05f, altura, z+.05f, x+.95f, altura, z+.05f,
                        x+.95f, altura, z+.95f, x+.05f, altura, z+.95f);
            }
        }
        List<Dados> resultado = new ArrayList<>(grupos.values().stream().map(Construtor::finalizar).toList());
        resultado.sort(Comparator.comparingInt(d -> prioridadeGrupo3D(d.material(), d.parede())));
        return resultado;
    }

    private static int prioridadeGrupo3D(String material, boolean parede) {
        if (material == null) {
            return 0;
        }
        if (!material.startsWith("marca:") && !material.startsWith("preview:")) {
            return parede ? 1 : 0;
        }
        if (material.startsWith("marca:")) {
            return 2 + prioridadeMarca(material.substring("marca:".length()));
        }
        return 10;
    }

    /** Ordena marcas de camada do fundo para o topo: Overlays -> Domínios -> Auras -> Destaques -> Movimentação/Ataque. */
    public static List<String> ordenarMarcasPorPrioridade(List<String> marcas) {
        if (marcas == null || marcas.size() <= 1) {
            return marcas == null ? List.of() : marcas;
        }
        List<String> ordenadas = new ArrayList<>(marcas);
        ordenadas.sort(Comparator.comparingInt(GeometriaTabuleiro::prioridadeMarca));
        return ordenadas;
    }

    private static int prioridadeMarca(String marca) {
        if (marca == null) {
            return 0;
        }
        if (marca.contains("movimento-alcance") || marca.contains("ataque-alcance")
                || marca.equals("movimento") || marca.startsWith("ataque-")) {
            return 4;
        }
        if (marca.startsWith("arremesso-") || marca.equals("alvo-parede-destacada")
                || marca.startsWith("alcance-")) {
            return 3;
        }
        if (marca.startsWith("zona-aura-")) {
            return 2;
        }
        if (marca.startsWith("zona-dominio-") || marca.startsWith("fimbulwinter-") || marca.contains("hougou")) {
            return 1;
        }
        if (marca.startsWith("efeito:") || marca.equals("tempestade-agua-overlay") || marca.startsWith("effect-")) {
            return 0;
        }
        return 1;
    }

    public static Dados marcacao(Collection<CoordenadaMapa> celulas, String nome) {
        Construtor c = new Construtor(nome, false);
        for (CoordenadaMapa p : celulas) {
            float x=p.x(), z=p.y();
            c.quad(p,x+.08f,-.045f,z+.08f,x+.92f,-.045f,z+.08f,x+.92f,-.045f,z+.92f,x+.08f,-.045f,z+.92f);
        }
        return c.finalizar();
    }

    /** Máscaras suaves, recortadas ao tabuleiro; as células de impacto continuam independentes. */
    public static List<Dados> mascaras(Collection<Mascara> mascaras, int largura, int altura) {
        Construtor contorno = new Construtor("preview:mascara-contorno", false);
        for (Mascara mascara : mascaras) {
            double abertura = Math.min(2 * Math.PI, Math.max(0, mascara.abertura()));
            double raio = Math.max(0, mascara.raio());
            if (raio == 0 || abertura == 0) continue;
            int segmentos = Math.max(2, (int) Math.ceil(96 * abertura / (2 * Math.PI)));
            Ponto centro = new Ponto(mascara.x(), mascara.z());
            Ponto primeiro = pontoNaCircunferencia(mascara, mascara.inicio(), raio);
            Ponto anterior = primeiro;
            for (int i = 1; i <= segmentos; i++) {
                Ponto atual = pontoNaCircunferencia(mascara, mascara.inicio() + abertura * i / segmentos, raio);
                adicionarLinha(contorno, anterior, atual, largura, altura);
                anterior = atual;
            }
            if (abertura < 2 * Math.PI - 1e-6) {
                adicionarLinha(contorno, centro, primeiro, largura, altura);
                adicionarLinha(contorno, anterior, centro, largura, altura);
            }
        }
        return List.of(contorno.finalizar());
    }

    private record Ponto(double x, double z) { }

    private static Ponto pontoNaCircunferencia(Mascara m, double angulo, double raio) {
        return new Ponto(m.x() + Math.cos(angulo) * raio, m.z() + Math.sin(angulo) * raio);
    }

    private static void adicionarLinha(Construtor c, Ponto a, Ponto b, int largura, int altura) {
        double dx=b.x()-a.x(), dz=b.z()-a.z(), comprimento=Math.hypot(dx,dz);
        if (comprimento == 0) return;
        double nx=-dz/comprimento*.035, nz=dx/comprimento*.035;
        adicionarRecortado(c, List.of(new Ponto(a.x()+nx,a.z()+nz), new Ponto(b.x()+nx,b.z()+nz),
                new Ponto(b.x()-nx,b.z()-nz), new Ponto(a.x()-nx,a.z()-nz)), largura, altura, -.065f);
    }

    private static void adicionarRecortado(Construtor c, List<Ponto> pontos, int largura, int altura, float y) {
        List<Ponto> poligono=pontos;
        for (int borda=0; borda<4 && !poligono.isEmpty(); borda++) {
            List<Ponto> resultado=new ArrayList<>();
            Ponto anterior=poligono.getLast();
            for (Ponto atual : poligono) {
                double da=distanciaBorda(anterior,borda,largura,altura);
                double db=distanciaBorda(atual,borda,largura,altura);
                if ((da>=0)!=(db>=0)) {
                    double t=da/(da-db);
                    resultado.add(new Ponto(anterior.x()+(atual.x()-anterior.x())*t,
                            anterior.z()+(atual.z()-anterior.z())*t));
                }
                if (db>=0) resultado.add(atual);
                anterior=atual;
            }
            poligono=resultado;
        }
        for (int i=1;i+1<poligono.size();i++) c.triangulo(limitar(poligono.getFirst(),largura,altura),
                limitar(poligono.get(i),largura,altura),limitar(poligono.get(i+1),largura,altura),y);
    }

    private static Ponto limitar(Ponto p, int largura, int altura) {
        return new Ponto(Math.max(0,Math.min(largura,p.x())),Math.max(0,Math.min(altura,p.z())));
    }

    private static double distanciaBorda(Ponto p, int borda, int largura, int altura) {
        return switch (borda) { case 0 -> p.x(); case 1 -> largura-p.x(); case 2 -> p.z(); default -> altura-p.z(); };
    }

    private static final class Construtor {
        final String material;
        final boolean parede;
        final List<Float> pontos = new ArrayList<>();
        final List<Integer> faces = new ArrayList<>();
        final List<CoordenadaMapa> coords = new ArrayList<>();
        Construtor(String material, boolean parede) { this.material=material; this.parede=parede; }
        void quad(CoordenadaMapa coord, float... vertices) {
            int inicio=pontos.size()/3;
            for (float v : vertices) pontos.add(v);
            for (int indice : new int[]{0,1,2,0,2,3}) { faces.add(inicio+indice); faces.add(indice); }
            coords.add(coord); coords.add(coord);
        }
        void triangulo(Ponto a, Ponto b, Ponto c, float y) {
            int inicio=pontos.size()/3;
            for (Ponto p : List.of(a,b,c)) { pontos.add((float)p.x()); pontos.add(y); pontos.add((float)p.z()); }
            for (int indice : new int[]{0,1,2}) { faces.add(inicio+indice); faces.add(indice); }
            coords.add(new CoordenadaMapa(-1,-1));
        }
        Dados finalizar() {
            float[] p = new float[pontos.size()]; int[] f = new int[faces.size()];
            for(int i=0;i<p.length;i++) p[i]=pontos.get(i);
            for(int i=0;i<f.length;i++) f[i]=faces.get(i);
            return new Dados(material,parede,p,f,List.copyOf(coords));
        }
    }
    private GeometriaTabuleiro() { }
}
