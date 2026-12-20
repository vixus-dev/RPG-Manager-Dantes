package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.habilidades.boss.*;
import br.com.dantesrpg.model.habilidades.classe.*;
import br.com.dantesrpg.model.habilidades.fantasmasnobres.DestruirSangue;
import br.com.dantesrpg.model.habilidades.fantasmasnobres.DobrarSangue;
import br.com.dantesrpg.model.habilidades.fantasmasnobres.PrenderSangue;
import br.com.dantesrpg.model.habilidades.fantasmasnobres.DancaMetamoru;
import br.com.dantesrpg.model.habilidades.fantasmasnobres.Kamehameha;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

public class HabilidadeFactory {

	private static final Map<String, Supplier<Habilidade>> CONSTRUTORES = new TreeMap<>();

	private static class RegistroJava {
		void put(String id, Supplier<Habilidade> construtor) {
			if (CONSTRUTORES.putIfAbsent(id, () -> construtor.get().vincularIdCatalogo(id)) != null) {
				throw new IllegalStateException("HabilidadeFactory.java: ID duplicado [" + id + "]");
			}
		}
	}

	static {
		RegistroJava registro = new RegistroJava();
		// Genéricas
		registro.put("Baforada", Baforada::new);
		registro.put("O desbravador", ODesbravador::new);
		registro.put("Whirlwind", Whirlwind::new);
		registro.put("Grito de Honra", GritoDeHonra::new);
		registro.put("Baforada sombria", BaforadaSombria::new);
		registro.put("Estilhaços Glaciais", EstilhacosGlaciais::new);
		registro.put("????", () -> new AtaqueCorruptor(false));
		registro.put("????+", () -> new AtaqueCorruptor(true));
		registro.put("Whirlwind+", WhirlwindPlus::new);
		registro.put("Grito de HORROR", GritoDeHorror::new);
		registro.put("Paleta de Cores", PaletaDeCores::new);
		registro.put("Iaijutsu", Iaijutsu::new);
		registro.put("Passo Sombrio", PassoSombrio::new);
		registro.put("Investida Flamejante", InvestidaDeChamas::new);
		registro.put("Nano-Guarda", NanoGuarda::new);
		registro.put("Campo de Força", CampoDeForça::new);
		registro.put("Campo de Força II", CampoDeForça::new);
		registro.put("Cura I", Cura_Tier1::new);
		registro.put("Bombardeio", Bombardeio::new);
		registro.put("Investida Serra-Espada", InvestidaDeSerraEspada::new);
		registro.put("Rodar Serra-Espada", RodarDeSerraEspada::new);
		registro.put("Arremesso Serra-Espada", ArremessoDeSerraEspada::new);
		registro.put("DoubleDown", DoubleDown::new);
		registro.put("Pisotear", PisarOrb::new);
		registro.put("Morte Viltrumita", MorteViltrumita::new);
		registro.put("Barragem de Espadas", LaminasDaJustiça::new);
		registro.put("Cura Suprema", CuraSuprema::new);
		registro.put("Mordida", Mordida::new);
		registro.put("Tecnica de Amplificação", TecnicaDeAmplificação::new);
		registro.put("MordidaQuente", MordidaQuente::new);
		registro.put("SLAM", SLAM::new);
		registro.put("SLAP", SLAP::new);
		registro.put("HOOK", HOOK::new);
		registro.put("Roubo de Essência", RouboDeEssencia::new);
		registro.put("Ceifa Ampla", DescargaEletrica::new);
		registro.put("Presença do Zero", PresencaDoZero::new);
		registro.put("Invocar Tentáculo", InvocarImp::new);
		registro.put("Puxar Essencia", PuxarEssencia::new);
		registro.put("Carga Dimensional", CargaDimensional::new);
		registro.put("Lâminas Espectrais", LaminasEspectrais::new);
		registro.put("Lightning Strike", LightningStrike::new);
		registro.put("Corte Temporal", CorteTemporal::new);
		registro.put("Arremesso de Machado", ArremessoDeMachad::new);
		registro.put("Olho de Heimdall", OlhoDeHeimdall::new);
		registro.put("Sverð Bifröst", SverdBifrost::new);
		registro.put("Facho de Gjallar", FachoDeGjallar::new);
		registro.put("Travessia dos Nove Reinos", TravessiaDosNoveReinos::new);
		registro.put("Julgamento", Julgamento::new);
		registro.put("Rodar Sol", RodarSol::new);
		registro.put("Destruição Sísmica", DestruicaoSismica::new);
		registro.put("Sex in the air", SexInTheAir::new);
		registro.put("True love!", TrueLove::new);
		registro.put("Eternal Love!", EternalLove::new);
		registro.put("Invocar Imp", InvocarImp::new);
		registro.put("Projetil Explosivo", ProjetilExplosivo::new);
		registro.put("Pulo Pesado", PularStompLuxuria::new);
		registro.put("Chamar Reforços", ChamarReforços::new);
		registro.put("Descarga eletrica", DescargaEletrica::new);
		registro.put("Dilacerar", Dilacerar::new);
		registro.put("Invocar Filth de Sangue", InvocarFilthDeSangue::new);
		registro.put("Coagular", Coagular::new);
		registro.put("Arremesso", Arremesso::new);
		registro.put("Enraizar", Enraizar::new);
		registro.put("Cardial", Cardial::new);
		registro.put("Destructa", Destructa::new);
		registro.put("Sanctum", Sanctum::new);
		registro.put("Purus", Purus::new);
		registro.put("Locus", Locus::new);
		registro.put("MEAT...", Meat::new);
		registro.put("Sentinela", SentinelaSkill::new);
		registro.put("Hide and Build", HideAndBuild::new);
		registro.put("Poison Was Lethal", PoisonWasLethal::new);
		registro.put("Sit in Balance", SitInBalance::new);
		registro.put("Sacrifício Sangrento", SacrificioSangrento::new);
		registro.put("Parada Cardíaca", ParadaCardiaca::new);
		registro.put("Respirar", Respirar::new);
		registro.put("Estocada Divina", EstocadaDivina::new);
		registro.put("Corte Divino", CorteDivino::new);
		registro.put("Quebra-Elmo", QuebraElmo::new);
		registro.put("Arremesso Divino", ArremessoDivino::new);
		registro.put("pisarOrb", PisarOrb::new);
		registro.put("Corte de Punição", CorteDePunicao::new);
		registro.put("Recarga de Areia", RecargaDeAreia::new);
		registro.put("Corte de Apófis", CorteDeApofis::new);
		registro.put("Véu de Sombras", VeuDeSombras::new);
		registro.put("Bênção de Maat", BencaoDeMaat::new);
		registro.put("Sacrifício de Maat", SacrificioDeMaat::new);

		// YAWEH Grimoire Spells
		registro.put("Benção Divina", BencaoDivina::new);
		registro.put("Proteção dos Céus", ProtecaoDosCeus::new);
		registro.put("Visão Divina", VisaoDivina::new);
		registro.put("Holy Spirit", HolySpirit::new);
		registro.put("Postura de Bloqueio", PosturaDeBloqueio::new);
		registro.put("Arremesso de Escudo", ArremessoDeEscudo::new);
		registro.put("Arremesso de Tridente", ArremessoDeTridente::new);

		// Lua Profana
		registro.put("sweet dreams", SweetDreams::new);
		registro.put("bitter Hunt", BitterHunt::new);
		registro.put("moonshine", Moonshine::new);

		// Elion
		registro.put("lighting thunder", LightingThunder::new);
		registro.put("lighting vegeance", LightingVengeance::new);

		// Classes
		registro.put("Técnica de Barreira", TecnicaDeBarreira::new);
		registro.put("Reversão de Feitiço", ReversaoDeFeitico::new);
		registro.put("Purificar", Purificar::new);
		registro.put("Bênção", Bencao::new);
		registro.put("Trocado", Trocado::new);
		registro.put("DeadEye", DeadEye::new);
		registro.put("Gatilho Veloz", GatilhoVeloz::new);
		registro.put("Descarregar Tambor", DescarregarTambor::new);
		registro.put("Justiça Dourada", JusticaDourada::new);
		registro.put("Combo!", Combo::new);
		registro.put("Overpunch", Overpunch::new);
		registro.put("Passo Escuro", PassoEscuro::new);
		registro.put("Passo ao Outro Lado", () -> new PassoEscuro(true));
		registro.put("Destruidor de Guardiões", DestruidorDeGuardioes::new);
		registro.put("Destruidor de Campeões", () -> new DestruidorDeGuardioes(true));
		registro.put("Investida Triunfante", InvestidaTriunfante::new);
		registro.put("Evisceração Triunfante", () -> new InvestidaTriunfante(true));
		registro.put("Sussurro Sombrio", SussurroSombrio::new);
		registro.put("Dor Compartilhada", DorCompartilhada::new);
		registro.put("Retaliação", Retaliacao::new);
		registro.put("Ilusão", Ilusao::new);
		registro.put("Rezar", Rezar::new);
		registro.put("Auto-Guarda", AutoGuarda::new);
		registro.put("Invocar Golem", InvocarGolem::new);
		registro.put("Invocar Guardião", InvocarGuardiao::new);
		registro.put("Bash Strike", BashStrike::new);
		registro.put("Impacto Vingativo", ImpactoVingativo::new);
		registro.put("Drenagem de Efeitos", DrenagemDeEfeitos::new);
		registro.put("Raiva Imparável", RaivaImparavel::new);
		registro.put("Raiva Indescritível", () -> new RaivaImparavel(true));
		registro.put("Balanço Temerário", BalancoTemerario::new);
		registro.put("Grito de Guerra", GritoDeGuerra::new);
		registro.put("Golpe Devastador", GolpeDevastador::new);
		registro.put("SANGUE...", Sangue::new);
		registro.put("Fome...", Fome::new);
		registro.put("Sintetizar Poção", SintetizarPocao::new);
		registro.put("Aprimorar Poção", AprimorarPocao::new);
		registro.put("Arremessar Poção", ArremessarPocao::new);
		registro.put("Mestre Filosofal", MestreFilosofal::new);
		registro.put("Esfera Arcana", EsferaArcana::new);
		registro.put("Lança Arcana", LancaArcana::new);
		registro.put("Escudo Mágico", EscudoMagico::new);
		registro.put("Toque de Mana", ToqueDeMana::new);
		registro.put("Arqui-magia", ArquiMagia::new);
		registro.put("Bênção Solar", br.com.dantesrpg.model.habilidades.BencaoSolar::new);
		registro.put("Ampliação elemental", AmpliaçãoElemental::new);
		registro.put("Manipulação elemental", ManipulacaoElemental::new);
		registro.put("Maestria elemental", MaestriaElemental::new);
		registro.put("Mastermind", Mastermind::new);

		// BloodMoon
		registro.put("Prender Sangue", PrenderSangue::new);
		registro.put("Dobrar Sangue", DobrarSangue::new);
		registro.put("Destruir Sangue", DestruirSangue::new);

		// O Anjo Nascido no Inferno
		registro.put("Kamehameha", Kamehameha::new);
		registro.put("Dança Metamoru", DancaMetamoru::new);

		// KuangLi - Profeta de Behemoth
		registro.put("Mergulho", Mergulho::new);
		registro.put("Pedregulho", Pedregulho::new);
		registro.put("Fortificar", Fortificar::new);
		registro.put("Paredão de Pedra", ParedaoDePedra::new);
		registro.put("Meteoro", Meteoro::new);
		registro.put("Terremoto", Terremoto::new);

		// Inimigos do Recife
		registro.put("Carapaça de Pedra", CarapacaDePedra::new);
		registro.put("Auto-Guarda II", AutoGuarda2::new);
		registro.put("Orbe Coral", OrbeCoral::new);
		registro.put("Enraizar Coral", EnraizarCoral::new);
		registro.put("Dash Cerberus", DashCerberus::new);

		// Xebros - A Temperança
		registro.put("Hood rook", HoodRook::new);
		registro.put("Right HIT", RightHit::new);
		registro.put("Maniac STEAM", ManiacSteam::new);
		registro.put("im... the bone of my sword...", AllOutPirate::new);
		registro.put("IS THAT ALL YOU GOT?", IsThatAllYouGot::new);
		registro.put("WHERE IS YOUR DREAM?", WhereIsYourDream::new);
		registro.put("THIS IS MY SEA.", ThisIsMySea::new);

		// GutterMan
		registro.put("Shield Bash", ShieldBash::new);
		registro.put("shield Restock", ShieldRestock::new);
		registro.put("ROCKET LAUNCHER", RocketLauncher::new);
		registro.put("GasLeak", GasLeak::new);

		// A Torre Devastada - XVI
		registro.put("Multiplos Detritos", MultiplosDetritos::new);
		registro.put("Gravity Punch", GravityPunch::new);

		CONSTRUTORES.putAll(CatalogoHabilidades.carregar(CONSTRUTORES.keySet()));
	}

	public static Habilidade criarHabilidadePorNome(String nome) {
		if (nome == null || !CONSTRUTORES.containsKey(nome)) {
			System.err.println("Factory: Habilidade '" + nome + "' não encontrada.");
			return null;
		}
		return CONSTRUTORES.get(nome).get();
	}

	public static Set<String> getNomesDisponiveis() {
		return Collections.unmodifiableSet(CONSTRUTORES.keySet());
	}
}
