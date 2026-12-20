package br.com.dantesrpg.controller.service;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import br.com.dantesrpg.model.resources.JsonCatalogo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import br.com.dantesrpg.model.items.equipamentos.Amuleto;
import br.com.dantesrpg.model.items.equipamentos.DefinicaoEquipamento;
import br.com.dantesrpg.model.items.equipamentos.DistribuicaoEquipamentos;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.Armadura;
import br.com.dantesrpg.model.Classe;
import br.com.dantesrpg.model.items.equipamentos.Grimorio;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.items.equipamentos.ImplementoMagico;
import br.com.dantesrpg.model.Item;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.items.equipamentos.ArmaMelee;
import br.com.dantesrpg.model.items.equipamentos.ArmaRanged;
import br.com.dantesrpg.model.classes.ClassePlaceholder;
import br.com.dantesrpg.model.items.equipamentos.EfeitoOnHit;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.Raridade;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.items.Consumivel;
import br.com.dantesrpg.model.items.EssenciaInimigo;
import br.com.dantesrpg.model.FabricaCriaturas;
import br.com.dantesrpg.model.items.PocaoAlquimica;
import br.com.dantesrpg.model.racas.RaçaPlaceholder;
import br.com.dantesrpg.model.items.equipamentos.ArmaduraUtils;
import br.com.dantesrpg.model.resources.FileLoader;
import br.com.dantesrpg.model.habilidades.HabilidadeFactory;

public class CatalogoItensService {

	private Map<String, Map<String, Object>> armoryDatabase = new HashMap<>();
	private Map<String, Map<String, Object>> itempediaDatabase = new HashMap<>();
	private DistribuicaoEquipamentos distribuicao;

	public void carregarArmaria() {
		this.armoryDatabase = lerCatalogo("/data/armas.json", true);
		distribuicao = null;
		System.out.println("ARMORIA: Carregada com sucesso.");
	}

	public void carregarItempedia() {
		var itens = lerCatalogo("/data/consumiveis.json", false);
		for (String arquivo : List.of("/data/armaduras.json", "/data/amuletos.json")) {
			lerCatalogo(arquivo, true).forEach((id, dados) -> {
				if (itens.putIfAbsent(id, dados) != null)
					throw new IllegalArgumentException(arquivo + " [" + id + "] duplicado na itempedia");
			});
		}
		this.itempediaDatabase = itens;
		distribuicao = null;
	}

	public DistribuicaoEquipamentos getDistribuicaoEquipamentos() {
		if (distribuicao == null) {
			var unicas = lerCatalogo("/data/disponibilidadeArmasJava.json", false);
			distribuicao = new DistribuicaoEquipamentos(armoryDatabase, itempediaDatabase, unicas,
					this::instanciarArmaJava);
		}
		return distribuicao;
	}

	// Só publica o mapa depois de ler todas as definições. Recarga com erro mantém a versão anterior.
	private Map<String, Map<String, Object>> lerCatalogo(String arquivo, boolean equipamentos) {
		var fluxo = FileLoader.carregarArquivo(arquivo);
		if (fluxo == null) throw new IllegalStateException("Catálogo ausente: " + arquivo);
		try (var leitor = new InputStreamReader(fluxo, StandardCharsets.UTF_8)) {
			var raiz = JsonCatalogo.ler(arquivo, leitor);
			var gson = new Gson();
			var tipo = new TypeToken<Map<String, Object>>() {};
			Map<String, Map<String, Object>> dados = new java.util.LinkedHashMap<>();
			for (var entrada : raiz.entrySet()) {
				String id = entrada.getKey();
				if (id.isBlank() || !entrada.getValue().isJsonObject())
					throw new IllegalArgumentException(arquivo + " [" + id + "]: esperado ID e objeto");
				var item = gson.fromJson(entrada.getValue(), tipo);
				try {
					var plano = equipamentos ? DefinicaoEquipamento.normalizar(item) : item;
					if (equipamentos && item.containsKey("ataque")) mapearArma(plano, id);
					dados.put(id, plano);
				} catch (RuntimeException e) {
					throw new IllegalArgumentException(arquivo + " [" + id + "]." + e.getMessage(), e);
				}
			}
			return dados;
		} catch (IOException e) {
			throw new IllegalStateException("Erro ao ler " + arquivo, e);
		}
	}

	public Map<String, Map<String, Object>> getArmoryDatabase() {
		return armoryDatabase;
	}

	public Map<String, Map<String, Object>> getItempediaDatabase() {
		return itempediaDatabase;
	}

	public List<String> getListaNomesArmas() {
		if (armoryDatabase == null) {
			return new ArrayList<>();
		}
		return new ArrayList<>(armoryDatabase.keySet());
	}

	public Arma getArma(String nomeArma) {
		if (nomeArma == null || nomeArma.isEmpty()) {
			return null;
		}

		Arma arma = instanciarArma(nomeArma);
		if (arma != null) {
			arma.setChaveCatalogo(nomeArma);
			return arma;
		}

		System.err.println("FÁBRICA DE ARMAS: Arma '" + nomeArma + "' não encontrada em .java ou .json!");
		return null;
	}

	private Arma instanciarArma(String nomeArma) {
		Arma unica = instanciarArmaJava(nomeArma);
		if (unica != null) return unica;
		var dados = armoryDatabase.get(nomeArma);
		return dados == null ? null : mapearArma(dados, nomeArma);
	}

	private Arma instanciarArmaJava(String nomeArma) {
		if (nomeArma.equals("Punho Infinito"))
			return new br.com.dantesrpg.model.armas.unicas.PunhoInfinito();
		if (nomeArma.equals("Astrapí Vasiléas Sword"))
			return new br.com.dantesrpg.model.armas.unicas.AstrapiVasileasSword();
		if (nomeArma.equals("Murasame"))
			return new br.com.dantesrpg.model.armas.unicas.Murasame();
		if (nomeArma.equals("Terrore"))
			return new br.com.dantesrpg.model.armas.unicas.Terrore();
		if (nomeArma.equals("Pálida Vigília"))
			return new br.com.dantesrpg.model.armas.unicas.PalidaVigilia();
		if (nomeArma.equals("Rubrum"))
			return new br.com.dantesrpg.model.armas.unicas.Rubrum();
		if (nomeArma.equals("Laminas Do Exterminio"))
			return new br.com.dantesrpg.model.armas.unicas.LaminasDoExterminio();
		if (nomeArma.equals("Yaweh"))
			return new br.com.dantesrpg.model.armas.unicas.Yaweh();
		if (nomeArma.equals("Machado Jötunbani"))
			return new br.com.dantesrpg.model.armas.unicas.MachadoJotunbani();

		if (nomeArma.equals("Bastão Primordial Behemoth"))
			return new br.com.dantesrpg.model.armas.unicas.BastaoPrimordialBehemoth();
		if (nomeArma.equals("Espada-Serra"))
			return new br.com.dantesrpg.model.armas.boss.EspadaSerra();
		if (nomeArma.equals("LivroDeMalkaresh"))
			return new br.com.dantesrpg.model.armas.boss.LivroDeMalkaresh();
		if (nomeArma.equals("Justiça & Esplendor"))
			return new br.com.dantesrpg.model.armas.boss.JusticaESplendor();

		return null;
	}

	public Item getItem(String tipoItem, Map<String, Map<String, Object>> bestiarioDatabase) {
		if (tipoItem == null)
			return null;

		if (tipoItem.startsWith("PocaoAlquimica_")) {
			String[] parts = tipoItem.split("_");
			if (parts.length >= 3) {
				String tipoPocao = parts[1];
				int is = 10;
				try {
					is = Integer.parseInt(parts[2]);
				} catch (NumberFormatException e) {
					e.printStackTrace();
				}
				boolean isV2 = tipoItem.contains("_V2_");
				int roll = 0;
				if (isV2 && parts.length >= 5) {
					try {
						roll = Integer.parseInt(parts[4]);
					} catch (NumberFormatException e) {
						e.printStackTrace();
					}
				}
				return new PocaoAlquimica(tipoItem, tipoPocao, is, isV2, roll);
			}
		}

		if (itempediaDatabase != null && itempediaDatabase.containsKey(tipoItem)) {
			try {
				Map<String, Object> data = itempediaDatabase.get(tipoItem);
				String classeItem = (String) data.getOrDefault("classeItem", "Consumivel");
				String descricao = (String) data.getOrDefault("descricao", "Sem descrição.");
				String tipoMoeda = (String) data.getOrDefault("tipoMoeda", "BRONZE");
				int valor = ((Number) data.getOrDefault("valorMoedas", 0.0)).intValue();

				String nome = (String) data.getOrDefault("nome", tipoItem);
				Map<String, Double> modStatus = parseModificadoresStatus(
						(Map<String, Double>) data.get("modificadoresStatus"));

				if ("Consumivel".equalsIgnoreCase(classeItem)) {
					int custoTU = ((Number) data.getOrDefault("custoTU", 100.0)).intValue();
					boolean usavel = (Boolean) data.getOrDefault("usavelEmCombate", false);
					Map<String, Double> efeitos = (Map<String, Double>) data.get("efeitos");
					Consumivel consumivel = new Consumivel(tipoItem, nome, descricao, valor, custoTU, usavel, efeitos);
					consumivel.setTipoMoeda(tipoMoeda);
					return consumivel;
				}

				if ("Armadura".equalsIgnoreCase(classeItem)) {
					Armadura armadura = mapearArmadura(data);
					if (armadura != null) armadura.setChaveCatalogo(tipoItem);
					return armadura;
				}

				if ("Amuleto".equalsIgnoreCase(classeItem)) {
					Amuleto amuleto = mapearAmuleto(data);
					if (amuleto != null) amuleto.setChaveCatalogo(tipoItem);
					return amuleto;
				}
			} catch (Exception e) {
				System.err.println("Erro ao mapear Item da Itempedia: " + tipoItem);
				e.printStackTrace();
				return null;
			}
		}

		if (tipoItem.startsWith("Essência de ")) {
			return criarEssencia(tipoItem, bestiarioDatabase);
		}

		Item itemComoEquipamento = getArma(tipoItem);
		if (itemComoEquipamento != null) {
			return itemComoEquipamento;
		}

		System.err.println("FÁBRICA DE ITENS: Tipo de item desconhecido: " + tipoItem);
		return null;
	}

	private Item criarEssencia(String tipoItem, Map<String, Map<String, Object>> bestiarioDatabase) {
		String nomeSujo = tipoItem.substring("Essência de ".length());
		String nomeMonstroAlvo = tipoItem.substring("Essência de ".length());
		String nomeLimpo = nomeSujo.replaceAll("[0-9]+$", "").trim();
		System.out.println("DEBUG ESSÊNCIA: Sujo='" + nomeSujo + "' -> Limpo='" + nomeLimpo + "'");
		String idMonstro = null;
		Map<String, Object> dadosMonstro = null;

		if (bestiarioDatabase != null) {
			for (Map.Entry<String, Map<String, Object>> entry : bestiarioDatabase.entrySet()) {
				String nomeNoBestiario = (String) entry.getValue().get("nome");
				if (nomeNoBestiario != null && nomeNoBestiario.trim().equalsIgnoreCase(nomeLimpo)) {
					idMonstro = entry.getKey();
					dadosMonstro = entry.getValue();
					break;
				}
			}
		}

		if (dadosMonstro != null) {
			int vida = ((Double) dadosMonstro.getOrDefault("vida", 10.0)).intValue();
			int def = ((Double) dadosMonstro.getOrDefault("defesa", 0.0)).intValue();
			int agilidade = ((Double) dadosMonstro.getOrDefault("agilidade", 1.0)).intValue();
			String nomeArma = (String) dadosMonstro.getOrDefault("arma", null);

			Map<Atributo, Integer> atr = new HashMap<>();
			for (Atributo atributo : Atributo.values()) {
				atr.put(atributo, 1);
			}
			atr.put(Atributo.DESTREZA, agilidade);

			Classe classe = new ClassePlaceholder();
			Personagem dummy = new Personagem(nomeMonstroAlvo, new RaçaPlaceholder(), classe, 1, atr, vida, 0);
			FabricaCriaturas.aplicarIdentidade(dummy, idMonstro, dadosMonstro, this::getArma);
			dummy.setArmaduraNatural(ArmaduraUtils.calcularPontosParaReducaoPercentual(def));
			if (nomeArma != null) {
				dummy.setArmaEquipada(getArma(nomeArma));
			}

			return new EssenciaInimigo(dummy);
		}

		System.err.println(
				"Aviso: Essência de '" + nomeMonstroAlvo + "' não encontrada no bestiário. Criando genérica.");
		Personagem dummyGenerico = new Personagem(nomeMonstroAlvo, new RaçaPlaceholder(),
				new ClassePlaceholder(), 1, new HashMap<>(), 10, 0);
		return new EssenciaInimigo(dummyGenerico);
	}

	public Arma mapearArmaEquipadaSalva(Object armaInfo) {
		if (armaInfo instanceof String) {
			return getArma((String) armaInfo);
		}
		if (!(armaInfo instanceof Map)) {
			return null;
		}

		Map<String, Object> armaData = (Map<String, Object>) armaInfo;
		String nomeArma = (String) armaData.get("nome");
		Arma arma = getArma(nomeArma);
		if (arma == null) {
			return null;
		}

		if (armaData.containsKey("overclock")) {
			arma.setGrauOverclock(((Number) armaData.get("overclock")).intValue());
		}
		if (arma.isRequerMunicao() && armaData.containsKey("municaoAtual")) {
			arma.setMunicaoAtual(((Number) armaData.get("municaoAtual")).intValue());
		}

		if (arma instanceof Grimorio && armaData.containsKey("magiasSalvas")) {
			Grimorio grimorio = (Grimorio) arma;
			grimorio.getMagiasArmazenadas().clear();
			List<String> magiasSalvas = (List<String>) armaData.get("magiasSalvas");
			for (String nomeMagia : magiasSalvas) {
				Habilidade habilidade = HabilidadeFactory.criarHabilidadePorNome(nomeMagia);
				if (habilidade != null) {
					grimorio.aprenderMagia(habilidade);
				}
			}
			System.out.println("GRIMORIO CARREGADO: " + nomeArma + " com " + magiasSalvas.size()
					+ " magias customizadas.");
		}

		return arma;
	}

	public Object criarDadosArmaEquipada(Arma arma) {
		if (arma == null) {
			return null;
		}
		if (!(arma instanceof Grimorio) && !arma.isRequerMunicao() && arma.getGrauOverclock() <= 0) {
			return arma.getChaveCatalogo();
		}

		Map<String, Object> armaData = new HashMap<>();
		armaData.put("nome", arma.getChaveCatalogo());
		if (arma.getGrauOverclock() > 0) {
			armaData.put("overclock", arma.getGrauOverclock());
		}
		if (arma.isRequerMunicao()) {
			armaData.put("municaoAtual", arma.getMunicaoAtual());
		}
		if (arma instanceof Grimorio) {
			Grimorio grimorio = (Grimorio) arma;
			List<String> nomesMagias = grimorio.getMagiasArmazenadas().stream()
					.map(Habilidade::getIdCatalogo)
					.collect(Collectors.toList());
			armaData.put("magiasSalvas", nomesMagias);
		}
		return armaData;
	}

	public Arma mapearArma(Map<String, Object> armaData) {
		return mapearArma(DefinicaoEquipamento.normalizar(armaData), (String) armaData.get("nome"));
	}

	private Arma mapearArma(Map<String, Object> armaData, String id) {
		try {
			String nome = (String) armaData.getOrDefault("nome", "Arma Desconhecida");
			String categoria = (String) armaData.getOrDefault("categoria", "Desconhecida");
			String descricao = (String) armaData.getOrDefault("descricao", "Uma arma.");
			String tipoMoeda = (String) armaData.getOrDefault("tipoMoeda", "BRONZE");
			Raridade raridade = Raridade.valueOf(((String) armaData.getOrDefault("raridade", "COMUM")).toUpperCase());
			int danoBase = ((Number) armaData.getOrDefault("danoBase", 1.0)).intValue();
			int valorMoedas = ((Number) armaData.getOrDefault("valorMoedas", 0.0)).intValue();
			int ticks = ((Number) armaData.getOrDefault("ticksDeDano", 1.0)).intValue();
			Atributo atributo = Atributo
					.valueOf(((String) armaData.getOrDefault("atributoMultiplicador", "FORCA")).toUpperCase());
			int custoTU = ((Number) armaData.getOrDefault("custoTU", 100.0)).intValue();
			int wielding = ((Number) armaData.getOrDefault("wielding", 1.0)).intValue();

			List<EfeitoOnHit> efeitosOnHit = parseEfeitosOnHit(armaData);

			int alcanceJson = -1;
			if (armaData.containsKey("alcance")) {
				alcanceJson = ((Number) armaData.get("alcance")).intValue();
			}

			String tipo = (String) armaData.getOrDefault("tipo", "Melee");
			Map<String, ? extends Number> modsJson = (Map<String, ? extends Number>) armaData.get("modificadoresDeAtributo");
			Map<Atributo, Integer> modsFinais = modsJson == null ? null : parseModificadores(modsJson);

			Map<String, Double> modsStatusJson = (Map<String, Double>) armaData.get("modificadoresStatus");
			Map<String, Double> modsStatusFinais = parseModificadoresStatus(modsStatusJson);

			Arma armaFinal = null;
			if ("Melee".equalsIgnoreCase(tipo)) {
				int alcanceFinal = (alcanceJson != -1) ? alcanceJson : 1;
				armaFinal = new ArmaMelee(nome, categoria, descricao, raridade, valorMoedas,
						danoBase, ticks, atributo, custoTU, alcanceFinal);
			} else if ("Ranged".equalsIgnoreCase(tipo)) {
				int alcanceFinal = (alcanceJson != -1) ? alcanceJson : 5;
				int municao = ((Number) armaData.getOrDefault("municaoMaxima", 6.0)).intValue();
				armaFinal = new ArmaRanged(nome, categoria, descricao, raridade, valorMoedas,
						danoBase, ticks, atributo, custoTU, alcanceFinal, municao);
			} else if ("Magico".equalsIgnoreCase(tipo)) {
				int alcanceFinal = (alcanceJson != -1) ? alcanceJson : 3;
				armaFinal = new ImplementoMagico(nome, categoria, descricao, raridade,
						valorMoedas, danoBase, atributo, custoTU, alcanceFinal);
			} else if ("Grimorio".equalsIgnoreCase(tipo)) {
				int maxSlots = ((Number) armaData.getOrDefault("maxSlots", 3.0)).intValue();
				int alcanceFinal = (alcanceJson != -1) ? alcanceJson : 4;

				Grimorio grimorio = new Grimorio(nome, categoria, descricao, raridade, valorMoedas, danoBase, atributo,
						custoTU, alcanceFinal, maxSlots);
				List<String> nomesMagias = (List<String>) armaData.get("magias");
				if (nomesMagias != null) {
					for (String nomeMagia : nomesMagias) {
						Habilidade habilidade = HabilidadeFactory.criarHabilidadePorNome(nomeMagia);
						if (habilidade != null) {
							grimorio.aprenderMagia(habilidade);
						}
					}
				}
				armaFinal = grimorio;
			}

			if (armaFinal != null) {
				armaFinal.setShiny(Boolean.TRUE.equals(armaData.get("shiny")));
				armaFinal.setEfeitosOnHit(efeitosOnHit);
				Object penetracaoObj = armaData.get("penetracaoArmadura");
				if (penetracaoObj instanceof Number) {
					double penetracao = ((Number) penetracaoObj).doubleValue();
					if (penetracao > 1.0) {
						penetracao /= 100.0;
					}
					armaFinal.setPenetracaoArmadura(penetracao);
				}

				adicionarHabilidades(armaFinal, armaData);
				String tipoAlvoStr = (String) armaData.getOrDefault("tipoAlvo", "INDIVIDUAL");
				armaFinal.setTipoAlvo(TipoAlvo.valueOf(tipoAlvoStr.toUpperCase(java.util.Locale.ROOT)));

				int tamanhoArea = ((Number) armaData.getOrDefault("tamanhoArea", 0.0)).intValue();
				armaFinal.setTamanhoArea(tamanhoArea);

				armaFinal.setTipoMoeda(tipoMoeda);
				armaFinal.setWielding(wielding);
				armaFinal.setModificadoresDeAtributo(modsFinais);
				armaFinal.setModificadoresStatus(modsStatusFinais);

				// --- Ataque Especial ---
				Boolean hasSpecial = (Boolean) armaData.getOrDefault("HasSpecialAttack", false);
				if (hasSpecial != null && hasSpecial) {
					armaFinal.setHasSpecialAttack(true);

					String specialName = (String) armaData.getOrDefault("SpecialAttackName", null);
					if (specialName != null && !specialName.isEmpty()) {
						armaFinal.setSpecialAttackName(specialName);
					} else {
						armaFinal.setSpecialAttackName("Ataque Especial");
					}

					Object dmgObj = armaData.get("SpecialAttackDMG");
					if (dmgObj instanceof Number) {
						armaFinal.setSpecialAttackDmg(((Number) dmgObj).doubleValue());
					}

					Object cdObj = armaData.get("SpecialAttackCD");
					if (cdObj instanceof Number) {
						armaFinal.setSpecialAttackCd(((Number) cdObj).doubleValue());
					}

					String specialType = (String) armaData.getOrDefault("SpecialAttackType", "INDIVIDUAL");
					armaFinal.setSpecialAttackType(specialType);

					Object sizeObj = armaData.containsKey("SpecialAttackSize")
							? armaData.get("SpecialAttackSize") : armaData.get("specialAttackSize");
					if (sizeObj instanceof Number) {
						armaFinal.setSpecialAttackSize(((Number) sizeObj).intValue());
					}

					Object rangeObj = armaData.get("SpecialAttackRange");
					if (rangeObj instanceof Number) {
						armaFinal.setSpecialAttackRange(((Number) rangeObj).intValue());
					}

					String effectName = (String) armaData.getOrDefault("SpecialAttackEffect", null);
					if (effectName != null && !effectName.isBlank()) {
						armaFinal.setSpecialAttackEffect(effectName);
						Object effectChanceObj = armaData.get("SpecialAttackEffectChance");
						armaFinal.setSpecialAttackEffectChance(effectChanceObj instanceof Number
								? ((Number) effectChanceObj).doubleValue() : 1.0);
					}

					System.out.println("ARMORIA: Arma '" + nome + "' possui Ataque Especial: "
							+ armaFinal.getSpecialAttackName());
				}

				armaFinal.setChaveCatalogo(id);
				armaFinal.configurarAtaques(armaData);
				return armaFinal;
			}

			throw new IllegalArgumentException("Tipo de arma não reconhecido: " + tipo);
		} catch (Exception e) {
			if (armaData.containsKey("ataque")) throw new IllegalArgumentException("Arma [" + id + "]: " + e.getMessage(), e);
			System.err.println("Erro ao mapear dados da arma do JSON:");
			e.printStackTrace();
			return null;
		}
	}

	public Armadura mapearArmadura(Map<String, Object> data) {
		if (data == null)
			return null;
		try {
			data = DefinicaoEquipamento.normalizar(data);
			String nome = (String) data.getOrDefault("nome", "Armadura Desconhecida");
			String descricao = (String) data.getOrDefault("descricao", "Uma armadura resistente.");
			String tipoMoeda = (String) data.getOrDefault("tipoMoeda", "BRONZE");
			Raridade raridade = parseRaridade(data.get("raridade"));
			int valor = data.containsKey("valorMoedas") ? ((Number) data.get("valorMoedas")).intValue() : 0;
			int armaduraBase = ((Number) data.getOrDefault("armaduraBase", 0.0)).intValue();

			Map<Atributo, Integer> modificadores = parseModificadores(
					(Map<String, Double>) data.get("modificadoresDeAtributo"));
			Map<String, Double> modStatus = parseModificadoresStatus(
					(Map<String, Double>) data.get("modificadoresStatus"));
			Armadura armadura = new Armadura(nome, descricao, valor, armaduraBase, modificadores, modStatus);
			armadura.setRaridade(raridade);
			armadura.setShiny(Boolean.TRUE.equals(data.get("shiny")));
			armadura.setTipoMoeda(tipoMoeda);

			if (data.containsKey("efeitoAoTomarDano")) {
				armadura.setNomeEfeitoOnDamageTaken((String) data.get("efeitoAoTomarDano"));
			}
			if (data.containsKey("chanceEfeitoAoTomarDano")) {
				armadura.setChanceEfeitoOnDamageTaken(((Number) data.get("chanceEfeitoAoTomarDano")).doubleValue());
			}
			if (data.containsKey("alvoEfeitoAoTomarDano")) {
				armadura.setAlvoEfeitoOnDamageTaken((String) data.get("alvoEfeitoAoTomarDano"));
			}

			adicionarHabilidades(armadura, data);
			return armadura;
		} catch (Exception e) {
			System.err.println("Erro ao mapear dados da Armadura do JSON:");
			e.printStackTrace();
			return null;
		}
	}

	public Amuleto mapearAmuleto(Map<String, Object> data) {
		if (data == null)
			return null;
		try {
			data = DefinicaoEquipamento.normalizar(data);
			String nome = (String) data.getOrDefault("nome", "Amuleto Desconhecido");
			String descricao = (String) data.getOrDefault("descricao", "Sem descrição.");
			String tipoMoeda = (String) data.getOrDefault("tipoMoeda", "BRONZE");
			Raridade raridade = parseRaridade(data.get("raridade"));
			int valor = data.containsKey("valorMoedas") ? ((Number) data.get("valorMoedas")).intValue() : 0;
			int armaduraBonus = ((Number) data.getOrDefault("armaduraBonus", 0.0)).intValue();

			Map<Atributo, Integer> modificadores = parseModificadores(
					(Map<String, Double>) data.get("modificadoresDeAtributo"));
			Map<String, Double> modStatus = parseModificadoresStatus(
					(Map<String, Double>) data.get("modificadoresStatus"));
			Amuleto amuleto = new Amuleto(nome, descricao, valor, armaduraBonus, modificadores, modStatus);
			amuleto.setRaridade(raridade);
			amuleto.setShiny(Boolean.TRUE.equals(data.get("shiny")));
			amuleto.setTipoMoeda(tipoMoeda);

			adicionarHabilidades(amuleto, data);
			return amuleto;
		} catch (Exception e) {
			System.err.println("Erro ao mapear dados do Amuleto do JSON:");
			e.printStackTrace();
			return null;
		}
	}

	private static void adicionarHabilidades(Item item, Map<String, Object> dados) {
		if (dados.get("habilidadeConcedida") instanceof String id) item.addHabilidadeConcedida(id);
		if (dados.get("habilidadesConcedidas") instanceof List<?> ids) {
			for (Object id : ids) item.addHabilidadeConcedida((String) id);
		}
	}

	public Map<String, Double> parseModificadoresStatus(Map<String, Double> input) {
		if (input == null)
			return new HashMap<>();
		return new HashMap<>(input);
	}

	private Raridade parseRaridade(Object valor) {
		if (!(valor instanceof String) || ((String) valor).isBlank()) {
			return null;
		}
		try {
			return Raridade.valueOf(((String) valor).toUpperCase());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private List<EfeitoOnHit> parseEfeitosOnHit(Map<String, Object> armaData) {
		List<EfeitoOnHit> efeitos = new ArrayList<>();
		Object efeitosNovos = armaData.get("efeitosAoAcertar");

		if (efeitosNovos instanceof List<?>) {
			for (Object item : (List<?>) efeitosNovos) {
				if (!(item instanceof Map<?, ?>)) {
					continue;
				}
				Map<?, ?> efeitoData = (Map<?, ?>) item;
				Object nomeObj = efeitoData.containsKey("efeito") ? efeitoData.get("efeito") : efeitoData.get("nome");
				Object chanceObj = efeitoData.get("chance");

				if (nomeObj instanceof String && chanceObj instanceof Number) {
					efeitos.add(new EfeitoOnHit((String) nomeObj, ((Number) chanceObj).doubleValue()));
				}
			}
			return efeitos;
		}

		String efeitoLegado = (String) armaData.getOrDefault("efeitoAoAcertar", null);
		Object chanceObj = armaData.get("chanceEfeito");
		if (efeitoLegado != null && !efeitoLegado.isBlank() && chanceObj instanceof Number) {
			efeitos.add(new EfeitoOnHit(efeitoLegado, ((Number) chanceObj).doubleValue()));
		}
		return efeitos;
	}

	public Arma criarCopiaDaArma(Arma original) {
		if (original == null)
			return null;

		Arma copia = mapearArmaEquipadaSalva(criarDadosArmaEquipada(original));
		// Clones recebem o carregador cheio, como no fluxo anterior de invocação.
		if (copia != null) {
			copia.copiarAtaquesDe(original);
			if (copia.isRequerMunicao()) copia.recarregar();
		}
		return copia;
	}

	private Map<Atributo, Integer> parseModificadores(Map<String, ? extends Number> modsJson) {
		Map<Atributo, Integer> mods = new HashMap<>();
		if (modsJson != null) {
			for (var entry : modsJson.entrySet()) {
				try {
					mods.put(Atributo.valueOf(entry.getKey().toUpperCase()), entry.getValue().intValue());
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		}
		return mods;
	}
}
