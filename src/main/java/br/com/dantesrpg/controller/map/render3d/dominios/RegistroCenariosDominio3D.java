package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.Dominio;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Registro central que resolve o {@link CenarioDominio3D} correspondente a um {@link Dominio}.
 * Suporta correspondência por ID exato, prefixo dinâmico (ex.: {@code heatWave_*}) e fallback
 * por {@code cssClass} (exceto IDs genéricos de QA terminados em {@code _qa}).
 */
public final class RegistroCenariosDominio3D {

    public static final String ID_RINGUE = "ringue_alexei";
    public static final String ID_LYRIA = "dominio_lyria";
    public static final String ID_FIMBULWINTER = "fimbulwinter_brunhilda";
    public static final String ID_JIHO = "jiho_lillith";
    public static final String ID_LUA_SOMBRIA = "lua_sombria";
    public static final String ID_ASTRAPI = "cerca_eletrica_astrapi";
    public static final String ID_ASTRAPI_ALIAS = "astrapi_vasileas";
    public static final String PREFIXO_ONDA_DE_CALOR = "heatwave_";
    public static final String ID_FALSA_JUSTICA = "falsa_justica";

    public static final String CSS_RINGUE = "zona-dominio-alexei";
    public static final String CSS_LYRIA = "zona-dominio-lyria";
    public static final String CSS_FIMBULWINTER = "zona-dominio-fimbulwinter";
    public static final String CSS_JIHO = "zona-dominio-lillith";
    public static final String CSS_LUA_SOMBRIA = "zona-dominio-luasombria";
    public static final String CSS_ASTRAPI = "zona-dominio-cerca-eletrica";
    public static final String CSS_ONDA_DE_CALOR = "zona-heatwave";
    public static final String CSS_FALSA_JUSTICA = "zona-dominio-justiceiro";

    private static final Map<String, Function<ContextoDominio3D, CenarioDominio3D>> POR_ID = new LinkedHashMap<>();
    private static final Map<String, Function<ContextoDominio3D, CenarioDominio3D>> POR_CSS = new LinkedHashMap<>();

    static {
        registrar(ID_RINGUE, CSS_RINGUE, CenarioRingueVontade3D::new);
        registrar(ID_LYRIA, CSS_LYRIA, CenarioEstacaoTrem3D::new);
        registrar(ID_FIMBULWINTER, CSS_FIMBULWINTER, CenarioFimbulwinter3D::new);
        registrar(ID_JIHO, CSS_JIHO, CenarioJihoGekkyuden3D::new);
        registrar(ID_LUA_SOMBRIA, CSS_LUA_SOMBRIA, CenarioLuaSombria3D::new);
        registrar(ID_ASTRAPI, CSS_ASTRAPI, CenarioAstrapiVasileas3D::new);
        registrar(ID_ASTRAPI_ALIAS, null, CenarioAstrapiVasileas3D::new);
        registrar(null, CSS_ONDA_DE_CALOR, CenarioOndaDeCalor3D::new);
        registrar(ID_FALSA_JUSTICA, CSS_FALSA_JUSTICA, CenarioSalaoDoTrono3D::new);
    }

    private RegistroCenariosDominio3D() {
    }

    private static void registrar(String id, String css, Function<ContextoDominio3D, CenarioDominio3D> fabrica) {
        if (id != null && !id.isBlank()) {
            POR_ID.put(id.toLowerCase(Locale.ROOT), fabrica);
        }
        if (css != null && !css.isBlank()) {
            POR_CSS.put(css.toLowerCase(Locale.ROOT), fabrica);
        }
    }

    /** Cria o cenário 3D customizado para o domínio informado, se houver registro correspondente. */
    public static Optional<CenarioDominio3D> criar(ContextoDominio3D contexto) {
        if (contexto == null || contexto.dominio() == null) {
            return Optional.empty();
        }
        Function<ContextoDominio3D, CenarioDominio3D> fabrica = resolverFabrica(contexto.dominio());
        if (fabrica == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(fabrica.apply(contexto));
    }

    /** Verifica se o domínio informado possui cenário 3D customizado registrado. */
    public static boolean possuiCenario(Dominio dominio) {
        return dominio != null && resolverFabrica(dominio) != null;
    }

    /** Verifica se o domínio (direto ou por fusão) corresponde ao Fimbulwinter. */
    public static boolean isFimbulwinter(Dominio dominio) {
        if (dominio == null) {
            return false;
        }
        String id = normalizar(dominio.getId());
        if (id.endsWith("_qa")) {
            return false;
        }
        if (ID_FIMBULWINTER.equals(id)) {
            return true;
        }
        String css = normalizar(dominio.getCssClass());
        if (CSS_FIMBULWINTER.equals(css)) {
            return true;
        }
        if (dominio.isFusao()) {
            for (Dominio original : dominio.getDominiosOriginais()) {
                if (isFimbulwinter(original)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Function<ContextoDominio3D, CenarioDominio3D> resolverFabrica(Dominio dominio) {
        String id = normalizar(dominio.getId());
        if (!id.isEmpty()) {
            Function<ContextoDominio3D, CenarioDominio3D> direta = POR_ID.get(id);
            if (direta != null) {
                return direta;
            }
            if (id.startsWith(PREFIXO_ONDA_DE_CALOR)) {
                Function<ContextoDominio3D, CenarioDominio3D> calor = POR_CSS.get(CSS_ONDA_DE_CALOR);
                if (calor != null) {
                    return calor;
                }
            }
            // Preserva domínios genéricos de teste (ex.: dominio_esfera_qa / dominio_irrestrito_qa)
            if (id.endsWith("_qa")) {
                return null;
            }
        }

        String css = normalizar(dominio.getCssClass());
        if (!css.isEmpty()) {
            Function<ContextoDominio3D, CenarioDominio3D> porCss = POR_CSS.get(css);
            if (porCss != null) {
                return porCss;
            }
        }

        if (dominio.isFusao()) {
            for (Dominio original : dominio.getDominiosOriginais()) {
                if (original != null) {
                    Function<ContextoDominio3D, CenarioDominio3D> f = resolverFabrica(original);
                    if (f != null) {
                        return f;
                    }
                }
            }
        }
        return null;
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
    }
}
