package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.Bukkit;
import org.bukkit.Instrument;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Note;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.NoteBlock;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Vesmírné předměty a bloky survivalu.
 * Vlastní bloky = nota-bloky v nevyužitém stavu (banjo, nota 1–9) s vlastní texturou z resource packu.
 * Předměty = obyčejné předměty s vlastním modelem (item_model squarestar:<id>) a značkou ss_sv.
 */
public final class SvItems {
    private SvItems() {}
    public static final String TAG = "ss_sv";

    /** id -> {materiál, název, popis} */
    public static final Map<String, String[]> DEF = new LinkedHashMap<>();
    /** vlastní bloky: id -> číslo noty (nástroj banjo) */
    public static final Map<String, Integer> BLOCK = new LinkedHashMap<>();
    /** stav bloku, který v přírodě nikdy nevznikne; resource pack ho kreslí prázdný */
    private static final org.bukkit.block.data.BlockData BODY = Bukkit.createBlockData("minecraft:trial_spawner[ominous=true,trial_spawner_state=inactive]");
    static {
        // suroviny
        d("meteorit_raw", "FLINT", "&5☄ Surový meteorit", "&7Z kráteru po dopadu meteoritu");
        d("meteorit_dust", "GUNPOWDER", "&5Meteoritový prach", "&7Z drtiče – roztav ho v peci");
        d("meteorit_plate", "ECHO_SHARD", "&5Meteoritový plát", "&7Základ solárních panelů a strojů");
        d("titan_raw", "PRISMARINE_SHARD", "&f⬡ Surový titan", "&7Hluboko v zemi (pod Y 40)");
        d("titan_dust", "SUGAR", "&fTitanový prach", "&7Z drtiče – roztav ho v peci");
        d("titan_ingot", "NETHER_BRICK", "&f⬡ Titanový ingot", "&7Lehký a pevný kov pro rakety");
        d("uran_raw", "LIME_DYE", "&a☢ Surový uran", "&7Jen na Venuši");
        d("uran_dust", "GLOWSTONE_DUST", "&aUranový prach", "&7Z drtiče – roztav ho v peci");
        d("uran_ingot", "PRISMARINE_CRYSTALS", "&a☢ Uranová tyč", "&7Silné palivo");
        // díly rakety
        d("fuel_cell", "BLAZE_POWDER", "&6⛽ Palivový článek", "&7Na jeden let raketou");
        d("uran_cell", "SLIME_BALL", "&a⛽ Uranový článek", "&7Na jeden let – i na Venuši");
        d("hull", "IRON_BLOCK", "&f🛡 Trup rakety", "&7Montážní linka");
        d("engine", "BLAST_FURNACE", "&c🔥 Raketový motor", "&7Montážní linka");
        d("navigation", "COMPASS", "&b🧭 Navigace", "&7Montážní linka");
        d("heat_shield", "NETHERITE_SCRAP", "&6🔥 Tepelný štít", "&7Bez něj neletíš na Venuši");
        d("rocket", "FIREWORK_ROCKET", "&c&l🚀 Raketa", "&7Postav se na raketovou rampu", "&7a klikni na ni pravým tlačítkem");
        d("oxygen_helmet", "IRON_HELMET", "&b🫧 Kyslíková helma", "&7Bez ní se na Měsíci a Venuši dusíš");
        d("wrench", "IRON_HOE", "&e🔧 Klíč", "&7Pravý klik na stroj = ukáže stav pohonu", "&7Pravý klik na díl vozidla = otočí ho", "&7Shift + pravý klik = sebere stroj");
        d("iron_plate", "IRON_NUGGET", "&fŽelezný plech", "&7Z lisu – materiál pro montážní linku");
        d("copper_plate", "COPPER_INGOT", "&6Měděný plech", "&7Z lisu – materiál pro montážní linku");
        d("titan_plate", "PRISMARINE_SHARD", "&b⬡ Titanový plech", "&7Z lisu – materiál pro montážní linku");
        d("steel_ingot", "IRON_INGOT", "&9Ocelový ingot", "&7Z mixéru: 2 železo + 2 uhlí");
        d("plan", "PAPER", "&b&l📐 Stavební plánek", "&7Pravý klik = vybereš raketu, auto, letadlo…", "&7Pak klikni na zem a postaví se samo", "&7Shift + klik = jiná stavba");
        d("belt_arrow", "STICK", "&eŠipka pásu", "&8(model pro dopravník)");
        d("fx_web", "STICK", "&7web", "&8(efekt moba)"); d("fx_bolt", "STICK", "&7blesk", "&8(efekt moba)"); d("fx_orb", "STICK", "&7koule", "&8(efekt moba)"); d("fx_ring", "STICK", "&7kruh", "&8(efekt moba)");
        d("copper_heart", "HEART_OF_THE_SEA", "&c❤ Měděné srdce", "&7Padá z měděného bosse v Trial Chambers", "&7Vyrobíš z něj &bBleskovou hůl");
        d("lightning_staff", "STICK", "&b&l⚡ Blesková hůl", "&7Uhoď moba – udeří do něj &bmodrý blesk", "&7Tobě nic neudělá  •  nabíjení &f3 s");
        d("cog", "STICK", "&7Ozubené kolo", "&8(model pro stroje)");
        // stroje a rudy (vlastní bloky)
        b("meteorit_ore", 1, "&5☄ Meteoritová ruda", "&7Těž krumpáčem");
        b("titan_ore", 2, "&f⬡ Titanová ruda", "&7Těž krumpáčem");
        b("uran_ore", 3, "&a☢ Uranová ruda", "&7Těž krumpáčem");
        b("solar", 4, "&e☀ Solární panel", "&7Vyrábí pohon, když na něj svítí slunce", "&7Napoj ho hřídelí nebo kabelem ke strojům");
        b("motor", 5, "&6⚙ Motor", "&7Vyrábí pohon z uhlí (pravý klik s uhlím)");
        b("crusher", 6, "&7⚒ Drtič", "&7Z 1 suroviny udělá 2 prachy", "&7Pravý klik se surovinou v ruce");
        b("assembler", 7, "&b🔩 Montážní linka", "&7Vyrábí díly rakety (pravý klik)");
        b("launchpad", 8, "&c🚀 Raketová rampa", "&7Postav, stoupni si a klikni s raketou");
        b("press", 10, "&7🗜 Lis", "&7Z ingotů dělá plechy", "&7Pravý klik s ingotem v ruce");
        b("mixer", 11, "&3🌀 Mixér", "&7Míchá slitiny (ocel)", "&7Pravý klik se surovinou v ruce");
        b("boiler", 12, "&6♨ Kotel", "&7Velký zdroj pohonu: palivo + voda", "&7Pravý klik s kbelíkem vody a s palivem");
        b("conveyor", 13, "&e➜ Dopravník", "&7Veze věci ve směru, kam ses díval", "&7Strčí je do stroje na konci pásu");
        b("battery", 9, "&a🔋 Baterie", "&7Ukládá pohon na noc");
        b("wheel", 14, "&f🛞 Kolo", "&7Díl vozidla – bez kol vozidlo nepojede");
        b("seat", 15, "&c💺 Sedačka", "&7Díl vozidla – tady sedí řidič");
        b("steer", 16, "&e🔄 Signálovač", "&7Díl vozidla – umožní zatáčet (A/D)");
        b("cable", 17, "&6⚡ Kabel", "&7Vede pohon / elektřinu mezi stroji");
        b("drill", 18, "&7⛏ Vrták", "&7S pohonem těží blok před sebou", "&7Na vozidle vrtá, kam jedeš");
        b("coupler", 19, "&8🔗 Spojovač", "&7Spojí dvě vozidla (vagony, přívěs)", "&7Postav spojovače k sobě a spoj magnetem");
        b("propeller", 20, "&f✈ Vrtule", "&7S pohonem táhne vozidlo dopředu (letadlo)");
        b("wing", 21, "&f🪽 Křídlo", "&7Drží letadlo ve vzduchu, když letí rychle");
        b("rotor", 22, "&f🚁 Rotor", "&7S pohonem zvedá vozidlo svisle (vrtulník)");
        b("burner", 23, "&6🔥 Hořák", "&7Ohřívá vzduch v balónu – spaluje palivo");
        b("sail", 24, "&f🎈 Plachtovina", "&7Z ní postavíš balón (aspoň 4 kusy)");
        b("rocket_engine", 25, "&c🚀 Raketový motor", "&7Obrovský tah – spaluje hodně paliva", "&7Vyleť nad výšku 300 = let na jinou planetu");
        b("hull_plate", 26, "&f⬜ Trupová deska", "&7Kovový plášť rakety a letadel");
        b("cockpit", 27, "&b🪟 Kokpit", "&7Sedačka se sklem – místo pro pilota");
        b("nosovka", -1, "&f🔺 Nosní špička", "&7Špičatý předek rakety nebo letadla");
        b("valec", -1, "&f⬭ Kulatý trup", "&7Trup letadla a rakety s okénky");
        b("tryska", -1, "&6🔥 Tryska", "&7Tlačí letadlo dopředu a udrží ho ve vzduchu", "&f3 trysky &7doletí i na Měsíc");
        b("ploutev", -1, "&c◣ Ocasní ploutev", "&7Zadní křídlo letadla nebo rakety");
        b("cannon", 28, "&f💥 Dioritový kanón", "&7Díl vozidla – &flevý klik&7 za jízdy vystřelí kouli", "&7Náboje: pravý klik na vozidlo s &fdioritem");
        b("machinegun", 29, "&f🔫 Kulomet", "&7Díl vozidla – &flevý klik&7 = dávka kamínků", "&7Potřebuje pohon • náboje: &fdioritové kamínky");
        b("shaft", 30, "&f⚙ Hřídel", "&7Vede pohon mezi stroji a točí se", "&7V zatáčce se z ní sama stane převodovka");
        b("ozub_male", -1, "&6⚙ Malé ozubené kolo", "&7Vedle sebe se kola točí opačně", "&7S velkým kolem mění otáčky &f1 : 2");
        b("ozub_velke", -1, "&6⚙ Velké ozubené kolo", "&7Zapadá do malého kola &fšikmo &7(přes roh)", "&7Velké točí malým &f2× rychleji");
        b("klika", -1, "&e✋ Ruční klika", "&7Drž pravé tlačítko a točíš", "&7Pro začátek stačí na jeden stroj");
        b("vodni_kolo", -1, "&9💧 Vodní kolo", "&7Točí ho tekoucí voda, zadarmo a pořád", "&7Pomalé: &f8 ot/min&7, zrychli ho koly");
        b("vetrnik", -1, "&f🌬 Větrná turbína", "&7Potřebuje oblohu a volno 5×5 před sebou", "&f16 ot/min &7a dost síly na víc strojů");
        b("vetrak", -1, "&f🌀 Větrák", "&7Odfoukne věci i moby", "&7Skrz &6lávu &7peče, skrz &bvodu &7pere");
        b("depo", -1, "&7▭ Odkládací stolek", "&7Polož na něj věc, o 2 bloky výš dej &flis");
        b("kad", -1, "&7⬓ Káď", "&7Vhoď suroviny, o 2 bloky výš dej &fmixér");
        b("nasypka", -1, "&6⏷ Násypka", "&7Shift + klik na truhlu, stolek nebo káď", "&7Pravý klik = vydává ven / sbírá dovnitř");
        d("slitina", "ARMADILLO_SCUTE", "&7Strojní slitina", "&7Základ všech mechanických strojů", "&7Andezit + železné nugety"); d("mosaz", "RABBIT_HIDE", "&6Mosazný ingot", "&7Z mixéru: 2 měď + 3 zlaté nugety");
        d("bryle", "LEATHER_HORSE_ARMOR", "&6👓 Brýle inženýra", "&7Nasaď si je a podívej se na stroj:", "&7uvidíš otáčky, směr a zátěž");
        d("pebble", "FLINT", "&fDioritový kamínek", "&7Náboj do praku a kulometu");
        d("cannonball", "FLINT", "&fDioritová koule", "&8(náboj kanónu)");
        d("cutora", "DISC_FRAGMENT_5", "&b💧 Čutora", "&7Drž pravé tlačítko = napij se (6 doušků)", "&7Pravý klik na vodu = naplníš ji");
        d("hulka", "BREEZE_ROD", "&d✨ Kouzelná hůlka", "&7Pravý klik = kouzlo", "&7Levý klik do vzduchu = další kouzlo", "&7Shift + pravý klik = kniha kouzel");
        d("mobil", "MUSIC_DISC_5", "&b&l📱 Mobil", "&7Pravý klik = otevřít", "&7Zprávy, foťák, emoty, hry a svítilna");
        d("jantar", "RESIN_CLUMP", "&6🍯 Jantar", "&7Z pravěku. Uvnitř spí pravěký komár", "&7Na vejce dinosaurů a vylepšení výbavy");
        d("supina", "TURTLE_SCUTE", "&a🛡 Dinosauří šupina", "&7Padá z dinosaurů", "&7Na vylepšení výbavy");
        d("zub", "FLINT", "&c🦷 Zub T-Rexe", "&7Jen od bosse každou 5. úroveň", "&7Na nejsilnější vylepšení");
        for (String[] v : new String[][]{{"raptor", "&aVejce raptora"}, {"trike", "&2Vejce triceratopse"}, {"ptero", "&6Vejce pteranodona"}, {"trex", "&c&lVejce T-Rexe"}}) d("vejce_" + v[0], "CLAY_BALL", "🥚 " + v[1], "&7Pravý klik na zem = vylíhne se", "&7Bude tvůj a můžeš na něm jezdit");
        d("sling", "STICK", "&f🪨 Dioritový prak", "&7Drž pravé tlačítko = natáhni, pusť = výstřel", "&7Čím déle natahuješ, tím silněji");
        d("hammer", "STONE_AXE", "&f🔨 Dioritové kladivo", "&7Silný úder rozhodí moby kolem");
        d("grenade", "SNOWBALL", "&f💣 Dioritový granát", "&7Hoď ho – rozprskne se na ostré střepy", "&7Bloky neničí");
        d("diorite_shield", "SHIELD", "&f🛡 Dioritový štít", "&7Odolnější než obyčejný štít");
        d("uspavacka", "STICK", "&a💉 Uspávací puška", "&7Pravý klik = vystřelí uspávací šipku", "&7Shift = puškohled", "&7Velký dinosaurus potřebuje víc zásahů");
        d("sipka_uspavaci", "FLINT", "&aUspávací šipka", "&7Náboj do uspávací pušky");
        d("auto_dzip", "STICK", "&e&l🚙 Džíp do pravěku", "&7Klikni na zem a postavíš ho", "&7Místo pro 4 hráče"); d("auto_vyhlidka", "STICK", "&2&l🚙 Vyhlídkové auto", "&7Klikni na zem a postavíš ho", "&7Prosklená střecha, místo pro 4 hráče");
        d("auto_sport", "STICK", "&c&l🏎 Sportovní auto", "&7Klikni na zem a postavíš ho", "&7Nejrychlejší na silnici", "&7Místo pro 2 hráče");
        d("auto_pickup", "STICK", "&9&l🛻 Pickup", "&7Klikni na zem a postavíš ho", "&7Vzadu má korbu na &f27 &7věcí", "&7Klikni na auto zezadu a otevřeš ji", "&7Místo pro 2 hráče");
        d("auto_bugina", "STICK", "&6&l🏜 Bugina", "&7Klikni na zem a postavíš ho", "&7Velká kola, prudce zatáčí", "&7Místo pro 2 hráče");
        d("auto_policie", "STICK", "&9&l🚓 Policejní auto", "&7Klikni na zem a postavíš ho", "&7Mezerník = siréna a majáky", "&7Místo pro 4 hráče");
        d("auto_taxi", "STICK", "&e&l🚕 Taxi", "&7Klikni na zem a postavíš ho", "&7Sveze tebe a 3 kamarády");
        d("auto_formule", "STICK", "&a&l🏁 Formule", "&7Klikni na zem a postavíš ho", "&7Úplně nejrychlejší auto", "&7Místo jen pro řidiče");
        d("brana", "STICK", "&6&l🦖 Brána pravěkého parku", "&710 bloků široká, 9 vysoká", "&7Sama se otevře tobě a kamarádům", "&7Klikni na zem = postavíš ji");
        d("trim_meteorit", "PRISMARINE_SHARD", "&d&l☄ Meteoritový vzor", "&7Šablona na brnění &8(kovářský stůl)", "&7Krátery, vesmírné lodě nebo výroba");
        d("trim_dino", "PRISMARINE_SHARD", "&a&l🦖 Dinosauří vzor", "&7Šablona na brnění &8(kovářský stůl)", "&7Kostra leviatana a T-Rex");
        d("trim_mars", "PRISMARINE_SHARD", "&6&l♂ Marsovský vzor", "&7Šablona na brnění &8(kovářský stůl)", "&7Observatoř a geoda");
        d("trim_koruna", "PRISMARINE_SHARD", "&e&l👑 Královský vzor", "&7Šablona na brnění &8(kovářský stůl)", "&7Kolos, aréna a pyramida");
        d("kryt_had", "PRISMARINE_SHARD", "&b&l📱 Kryt na mobil: Had", "&7Nový vzhled mobilu", "&eKlikni pravým a nasadí se");
        d("kryt_zlaty", "PRISMARINE_SHARD", "&b&l📱 Kryt na mobil: Zlatý", "&7Nový vzhled mobilu", "&eKlikni pravým a nasadí se");
        d("kryt_meteorit", "PRISMARINE_SHARD", "&b&l📱 Kryt na mobil: Meteorit", "&7Nový vzhled mobilu", "&eKlikni pravým a nasadí se");
        d("kryt_dino", "PRISMARINE_SHARD", "&b&l📱 Kryt na mobil: Dinosaur", "&7Nový vzhled mobilu", "&eKlikni pravým a nasadí se");
        d("kryt_neon", "PRISMARINE_SHARD", "&b&l📱 Kryt na mobil: Neon", "&7Nový vzhled mobilu", "&eKlikni pravým a nasadí se");
        d("kryt_lava", "PRISMARINE_SHARD", "&b&l📱 Kryt na mobil: Láva", "&7Nový vzhled mobilu", "&eKlikni pravým a nasadí se");
        d("kryt_led", "PRISMARINE_SHARD", "&b&l📱 Kryt na mobil: Led", "&7Nový vzhled mobilu", "&eKlikni pravým a nasadí se");
        d("modul_antena", "PRISMARINE_SHARD", "&a&l📱 Anténa", "&7Do mobilu přidá radar staveb", "&eKlikni pravým a vylepší mobil");
        d("modul_cocka", "PRISMARINE_SHARD", "&a&l📱 Čočka", "&7Foťák umí zoom 10× a noční vidění", "&eKlikni pravým a vylepší mobil");
        d("modul_pamet", "PRISMARINE_SHARD", "&a&l📱 Paměťová karta", "&7Vejde se 80 fotek", "&eKlikni pravým a vylepší mobil");
        d("modul_zarovka", "PRISMARINE_SHARD", "&a&l📱 Silná žárovka", "&7Svítilna dosvítí třikrát dál", "&eKlikni pravým a vylepší mobil");
        d("tel_flip", "PRISMARINE_SHARD", "&b&l📱 Flip", "&7Rozevírací telefon", "&eKlikni pravým a je tvůj");
        d("tel_ultra", "PRISMARINE_SHARD", "&b&l📱 Ultra", "&7Telefon s velkým displejem", "&eKlikni pravým a je tvůj");
        d("tel_fold", "PRISMARINE_SHARD", "&d&l📱 Fold", "&7Telefon se dvěma displeji", "&eKlikni pravým a je tvůj");
        b("medovec_ruda", 48, "&6🍯 Medovcová ruda", "&7Z Obrova. Těž krumpáčem");
        b("drobit_ruda", 49, "&b💎 Drobitová ruda", "&7Z Mrňova. Těž krumpáčem");
        d("medovec", "PRISMARINE_CRYSTALS", "&6🍯 Medovec", "&7Ztuhlý med z Obrova", "&ePravý klik = na minutu se zmenšíš");
        d("drobit", "PRISMARINE_CRYSTALS", "&b💎 Drobit", "&7Krystal z Mrňova", "&ePravý klik = na minutu jsi obr");
        d("zlate_vejce", "PRISMARINE_SHARD", "&6&l🥚 Zlaté vejce", "&7Snesla ho Kvokna Veliká", "&7Patří k němu něco &ckrálovského");
        d("pecet", "PRISMARINE_SHARD", "&c&l📜 Královská pečeť", "&7Vzdal se jí král Drobek", "&7Patří k ní něco &6zlatého");
        d("houbomet", "PRISMARINE_SHARD", "&d&l🍄 Houbomet", "&7Pravý klik = vyber si, kam skočíš", "&aObrov&7, &bMrňov&7 nebo domů");
        d("kral_koruna", "PRISMARINE_SHARD", "&e&l👑 Koruna krále Drobka", "&7Nasaď si ji na hlavu", "&e2× rychle Shift = přiběhne garda");
        d("powerbanka", "PRISMARINE_SHARD", "&a&l🔋 Powerbanka", "&7Dobije mobil o &f60 %", "&eKlikni pravým");
        d("magnet", "STICK", "&c🧲 Magnet", "&7Pravý klik na stavbu = &fspojit do vozidla", "&7Shift + pravý klik na vozidlo = &frozložit");
    }
    static { Nabytek.register(); }
    private static void d(String id, String mat, String name, String... lore) { DEF.put(id, new String[]{mat, name, String.join("\n", lore)}); }
    private static void b(String id, int note, String name, String... lore) { BLOCK.put(id, note); DEF.put(id, new String[]{SvBlocks.FULL.contains(id) ? "NOTE_BLOCK" : "TRIAL_SPAWNER", name, String.join("\n", lore)}); }

    public static ItemStack item(String id, int amount) {
        String[] d = DEF.get(id);
        ItemStack it = U.item(Material.valueOf(d[0]), amount, d[1], d[2].split("\n"));
        ItemMeta m = it.getItemMeta();
        m.setItemModel(new NamespacedKey("squarestar", id));
        if (BLOCK.containsKey(id)) {
            m.setMaxStackSize(64);
            // hra položí blok hned po kliknutí, ještě než odpoví server: ruda se rovnou ukáže jako ruda a stroj jako pevné, ale neviditelné tělo (blockstates/trial_spawner.json)
            if (m instanceof org.bukkit.inventory.meta.BlockDataMeta bm) bm.setBlockData(SvBlocks.FULL.contains(id) ? note(id) : BODY);
            m.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);   // jinak by hra psala nápovědu ke spawneru
        }
        it.setItemMeta(m);
        it = U.tag(it, TAG, id);
        if (id.equals("sling")) SvWeapons.sling(it);
        if (id.equals("mobil")) { it.unsetData(io.papermc.paper.datacomponent.DataComponentTypes.JUKEBOX_PLAYABLE); it.setData(io.papermc.paper.datacomponent.DataComponentTypes.RARITY, ItemRarity.UNCOMMON); }
        if (id.equals("cutora")) Zizen.fill(it, 0);
        if (SvArms.ARMS.containsKey(id)) SvArms.finish(it, id);
        // helma se na hlavě ukáže jako 3D model (bez vzhledu železné zbroje)
        if (id.equals("oxygen_helmet") || id.equals("bryle") || id.equals("kral_koruna")) it.setData(io.papermc.paper.datacomponent.DataComponentTypes.EQUIPPABLE, io.papermc.paper.datacomponent.item.Equippable.equippable(EquipmentSlot.HEAD).build());
        if (id.equals("diorite_shield")) it.setData(io.papermc.paper.datacomponent.DataComponentTypes.MAX_DAMAGE, 1000);
        return it;
    }
    public static String id(ItemStack it) {
        String id = U.tagOf(it, TAG);
        return "hull".equals(id) && it.getType() == Material.NOTE_BLOCK ? "hull_plate" : id;   // staré desky měly stejné id jako trup rakety
    }
    /** starý stroj / díl (nota-blok) převede na nový předmět, aby neproblikával a skládal se s novými */
    public static ItemStack fresh(ItemStack it) {
        if (it == null || it.getType() != Material.NOTE_BLOCK && it.getType() != Material.STRUCTURE_VOID) return it;
        String id = id(it); if (id == null || !BLOCK.containsKey(id)) return it;
        ItemStack now = item(id, it.getAmount()); return now.isSimilar(it) ? it : now;
    }
    static void fresh(Inventory inv) { for (int i = 0; i < inv.getSize(); i++) { ItemStack a = inv.getItem(i), b = fresh(a); if (a != b) inv.setItem(i, b); } }
    public static boolean is(ItemStack it, String id) { return id.equals(id(it)); }

    // ---------------- vlastní bloky ----------------
    static NoteBlock note(String id) {
        if (Nabytek.DEK.get(id) != null) return Nabytek.state(Nabytek.DEK.get(id));
        NoteBlock nb = (NoteBlock) Material.NOTE_BLOCK.createBlockData();
        int n = BLOCK.get(id); nb.setInstrument(n >= 25 ? Instrument.BIT : Instrument.BANJO); nb.setNote(new Note(n % 25)); nb.setPowered(false);
        return nb;
    }
    public static void place(Block b, String id) { place(b, id, org.bukkit.block.BlockFace.NORTH); }
    /** rudy a plné desky = nota-blok, ostatní = 3D blok s natočením (SvBlocks) */
    public static void place(Block b, String id, org.bukkit.block.BlockFace face) {
        if (SvBlocks.FULL.contains(id) || !SvBlocks.on(b.getWorld())) b.setBlockData(note(id), false); else SvBlocks.place(b, id, face);
    }
    /** id vlastního bloku, nebo null */
    public static String blockId(Block b) {
        if (SvBlocks.host(b.getType())) { SvBlocks.CB c = SvBlocks.at(b); return c == null ? null : c.id; }
        if (b.getType() != Material.NOTE_BLOCK || !(b.getBlockData() instanceof NoteBlock nb)) return null;
        if (nb.isPowered()) return Nabytek.dek(nb);
        if (nb.getInstrument() != Instrument.BANJO && nb.getInstrument() != Instrument.BIT) return null;
        int n = nb.getNote().getId() + (nb.getInstrument() == Instrument.BIT ? 25 : 0);
        for (var e : BLOCK.entrySet()) if (e.getValue() == n) return e.getKey();
        return null;
    }

    // ---------------- recepty ----------------
    public static void recipes(SquareStar pl) {
        RecipeChoice met = new RecipeChoice.MaterialChoice(Material.ECHO_SHARD), ti = new RecipeChoice.MaterialChoice(Material.NETHER_BRICK);   // značku hlídá Machines.craft
        shaped(pl, "solar", 2, new String[]{"GGG", "MDM", "III"}, 'G', new RecipeChoice.MaterialChoice(Material.GLASS), 'M', met, 'D', new RecipeChoice.MaterialChoice(Material.DAYLIGHT_DETECTOR), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        shaped(pl, "motor", 1, new String[]{"ITI", "IFI", "IRI"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'T', ti, 'F', new RecipeChoice.MaterialChoice(Material.FURNACE), 'R', new RecipeChoice.MaterialChoice(Material.REDSTONE));
        shaped(pl, "crusher", 1, new String[]{"IPI", "MSM", "III"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'P', new RecipeChoice.MaterialChoice(Material.PISTON), 'M', met, 'S', new RecipeChoice.MaterialChoice(Material.STONECUTTER));
        shaped(pl, "assembler", 1, new String[]{"TCT", "RMR", "TTT"}, 'T', ti, 'C', new RecipeChoice.MaterialChoice(Material.CRAFTING_TABLE), 'R', new RecipeChoice.MaterialChoice(Material.REDSTONE_BLOCK), 'M', met);
        shaped(pl, "launchpad", 1, new String[]{"YTY", "TTT"}, 'Y', new RecipeChoice.MaterialChoice(Material.YELLOW_CONCRETE), 'T', ti);
        shaped(pl, "battery", 1, new String[]{"TRT", "TCT", "TRT"}, 'T', ti, 'R', new RecipeChoice.MaterialChoice(Material.REDSTONE_BLOCK), 'C', new RecipeChoice.MaterialChoice(Material.COPPER_BLOCK));
        shaped(pl, "wrench", 1, new String[]{" I ", " MI", "I  "}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'M', met);
        shaped(pl, "press", 1, new String[]{"III", "TPT", "MMM"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'T', ti, 'P', new RecipeChoice.MaterialChoice(Material.PISTON), 'M', met);
        shaped(pl, "mixer", 1, new String[]{"ITI", "ICI", "MMM"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'T', ti, 'C', new RecipeChoice.MaterialChoice(Material.CAULDRON), 'M', met);
        shaped(pl, "wheel", 4, new String[]{" B ", "BIB", " B "}, 'B', new RecipeChoice.MaterialChoice(Material.BLACK_DYE), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        shaped(pl, "seat", 1, new String[]{"W  ", "WWW", "P P"}, 'W', new RecipeChoice.MaterialChoice(Material.RED_WOOL), 'P', new RecipeChoice.MaterialChoice(Material.OAK_PLANKS));
        shaped(pl, "steer", 1, new String[]{" G ", "IRI", " I "}, 'G', new RecipeChoice.MaterialChoice(Material.GOLD_INGOT), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'R', new RecipeChoice.MaterialChoice(Material.REPEATER));
        shaped(pl, "cable", 8, new String[]{"WWW", "CCC", "WWW"}, 'W', new RecipeChoice.MaterialChoice(Material.BLACK_WOOL), 'C', new RecipeChoice.MaterialChoice(Material.COPPER_INGOT));
        shaped(pl, "shaft", 8, new String[]{"C", "I", "C"}, 'C', new RecipeChoice.MaterialChoice(Material.COPPER_INGOT), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        RecipeChoice sl = new RecipeChoice.MaterialChoice(Material.ARMADILLO_SCUTE), ms = new RecipeChoice.MaterialChoice(Material.RABBIT_HIDE), pr = new RecipeChoice.MaterialChoice(new java.util.ArrayList<>(org.bukkit.Tag.PLANKS.getValues())), fe = new RecipeChoice.MaterialChoice(Material.IRON_INGOT), cu = new RecipeChoice.MaterialChoice(Material.COPPER_INGOT);
        shaped(pl, "trim_meteorit", 1, new String[]{"MAM", "ADA", "MAM"}, 'M', new RecipeChoice.MaterialChoice(Material.ECHO_SHARD), 'A', new RecipeChoice.MaterialChoice(Material.AMETHYST_SHARD), 'D', new RecipeChoice.MaterialChoice(Material.DIAMOND));
        shaped(pl, Kolej.ID, 4, new String[]{"I", "I"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        shaped(pl, "slitina", 2, new String[]{"AN", "NA"}, 'A', new RecipeChoice.MaterialChoice(Material.ANDESITE), 'N', new RecipeChoice.MaterialChoice(Material.IRON_NUGGET));
        shaped(pl, "ozub_male", 2, new String[]{" P ", "PSP", " P "}, 'P', pr, 'S', sl); shaped(pl, "ozub_velke", 1, new String[]{"PPP", "PSP", "PPP"}, 'P', pr, 'S', sl);
        shaped(pl, "klika", 1, new String[]{"PP", " S"}, 'P', pr, 'S', sl); shaped(pl, "vodni_kolo", 1, new String[]{"LPL", "PSP", "LPL"}, 'L', new RecipeChoice.MaterialChoice(new java.util.ArrayList<>(org.bukkit.Tag.LOGS.getValues())), 'P', pr, 'S', sl);
        shaped(pl, "vetrnik", 1, new String[]{"WPW", "PSP", "WPW"}, 'W', new RecipeChoice.MaterialChoice(Material.WHITE_WOOL), 'P', pr, 'S', sl); shaped(pl, "vetrak", 1, new String[]{"SCS", "CIC", "SCS"}, 'S', sl, 'C', cu, 'I', fe);
        shaped(pl, "depo", 1, new String[]{"S", "P"}, 'S', sl, 'P', pr); shaped(pl, "kad", 1, new String[]{"S S", "SSS"}, 'S', sl); shaped(pl, "nasypka", 2, new String[]{"M M", " C "}, 'M', ms, 'C', cu); shaped(pl, "bryle", 1, new String[]{" L ", "GMG"}, 'L', new RecipeChoice.MaterialChoice(Material.LEATHER), 'G', new RecipeChoice.MaterialChoice(Material.GLASS), 'M', ms);
        shaped(pl, "plan", 1, new String[]{"PPP", "PBP"}, 'P', new RecipeChoice.MaterialChoice(Material.PAPER), 'B', new RecipeChoice.MaterialChoice(Material.BLUE_DYE));
        shaped(pl, "drill", 1, new String[]{"III", "IDI", " C "}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'D', new RecipeChoice.MaterialChoice(Material.DIAMOND), 'C', new RecipeChoice.MaterialChoice(Material.COPPER_INGOT));
        shaped(pl, "coupler", 2, new String[]{" C ", "IHI", " C "}, 'C', new RecipeChoice.MaterialChoice(Material.IRON_CHAIN), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'H', new RecipeChoice.MaterialChoice(Material.TRIPWIRE_HOOK));
        shaped(pl, "propeller", 1, new String[]{" P ", "PIP", " P "}, 'P', new RecipeChoice.MaterialChoice(Material.OAK_PLANKS), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        shaped(pl, "wing", 2, new String[]{"WWW", "SSS"}, 'W', new RecipeChoice.MaterialChoice(Material.WHITE_WOOL), 'S', new RecipeChoice.MaterialChoice(Material.STICK));
        shaped(pl, "rotor", 1, new String[]{"III", " C ", " I "}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'C', new RecipeChoice.MaterialChoice(Material.COPPER_INGOT));
        shaped(pl, "burner", 1, new String[]{" F ", "CBC"}, 'F', new RecipeChoice.MaterialChoice(Material.FLINT_AND_STEEL), 'C', new RecipeChoice.MaterialChoice(Material.COPPER_INGOT), 'B', new RecipeChoice.MaterialChoice(Material.BLAST_FURNACE));
        shaped(pl, "sail", 4, new String[]{"WWW", "WSW", "WWW"}, 'W', new RecipeChoice.MaterialChoice(Material.WHITE_WOOL), 'S', new RecipeChoice.MaterialChoice(Material.STRING));
        shaped(pl, "rocket_engine", 1, new String[]{"IBI", "IFI", "N N"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_BLOCK), 'B', new RecipeChoice.MaterialChoice(Material.BLAZE_ROD), 'F', new RecipeChoice.MaterialChoice(Material.BLAST_FURNACE), 'N', new RecipeChoice.MaterialChoice(Material.NETHERITE_SCRAP));
        shaped(pl, "hull_plate", 8, new String[]{"III", "I I", "III"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        shaped(pl, "nosovka", 1, new String[]{" R ", "HHH"}, 'R', new RecipeChoice.MaterialChoice(Material.RED_DYE), 'H', new RecipeChoice.ExactChoice(item("hull_plate", 1)));
        shaped(pl, "valec", 2, new String[]{" H ", "HGH", " H "}, 'H', new RecipeChoice.ExactChoice(item("hull_plate", 1)), 'G', new RecipeChoice.MaterialChoice(Material.GLASS_PANE));
        shaped(pl, "tryska", 1, new String[]{"CHC", "HFH", " B "}, 'C', new RecipeChoice.MaterialChoice(Material.COPPER_INGOT), 'H', new RecipeChoice.ExactChoice(item("hull_plate", 1)), 'F', new RecipeChoice.MaterialChoice(Material.BLAST_FURNACE), 'B', new RecipeChoice.MaterialChoice(Material.BLAZE_ROD));
        shaped(pl, "ploutev", 1, new String[]{"R ", "HH"}, 'R', new RecipeChoice.MaterialChoice(Material.RED_DYE), 'H', new RecipeChoice.ExactChoice(item("hull_plate", 1)));
        shaped(pl, "cockpit", 1, new String[]{"GGG", "GSG", "III"}, 'G', new RecipeChoice.MaterialChoice(Material.GLASS), 'S', new RecipeChoice.ExactChoice(item("seat", 1)), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        shaped(pl, "nab_truhlar", 1, new String[]{"II", "PP", "PP"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'P', new RecipeChoice.MaterialChoice(org.bukkit.Tag.PLANKS));
        shaped(pl, "pebble", 4, new String[]{"D"}, 'D', new RecipeChoice.MaterialChoice(Material.DIORITE));
        shaped(pl, "cutora", 1, new String[]{" I ", "L L", "LLL"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'L', new RecipeChoice.MaterialChoice(Material.LEATHER));
        shaped(pl, "hulka", 1, new String[]{" AA", " GA", "S  "}, 'A', new RecipeChoice.MaterialChoice(Material.AMETHYST_SHARD), 'G', new RecipeChoice.MaterialChoice(Material.GOLD_INGOT), 'S', new RecipeChoice.MaterialChoice(Material.STICK));
        shaped(pl, "mobil", 1, new String[]{"III", "GRG", "IAI"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_NUGGET), 'G', new RecipeChoice.MaterialChoice(Material.GLASS_PANE), 'R', new RecipeChoice.MaterialChoice(Material.REDSTONE), 'A', new RecipeChoice.MaterialChoice(Material.AMETHYST_SHARD));
        shaped(pl, "powerbanka", 2, new String[]{"ICI", "RRR", "ICI"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_NUGGET), 'C', new RecipeChoice.MaterialChoice(Material.COPPER_INGOT), 'R', new RecipeChoice.MaterialChoice(Material.REDSTONE));
        shaped(pl, "sling", 1, new String[]{"S S", "LSL", " S "}, 'S', new RecipeChoice.MaterialChoice(Material.STICK), 'L', new RecipeChoice.MaterialChoice(Material.LEATHER));
        shaped(pl, "hammer", 1, new String[]{"DDD", "DSD", " S "}, 'D', new RecipeChoice.MaterialChoice(Material.DIORITE), 'S', new RecipeChoice.MaterialChoice(Material.STICK));
        shaped(pl, "grenade", 2, new String[]{" I ", "DGD", " D "}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_NUGGET), 'D', new RecipeChoice.MaterialChoice(Material.DIORITE), 'G', new RecipeChoice.MaterialChoice(Material.GUNPOWDER));
        shaped(pl, "diorite_shield", 1, new String[]{"DGD", "DDD", " D "}, 'D', new RecipeChoice.MaterialChoice(Material.DIORITE), 'G', new RecipeChoice.MaterialChoice(Material.GOLD_INGOT));
        shaped(pl, "cannon", 1, new String[]{"DDD", "GOI", "AAA"}, 'D', new RecipeChoice.MaterialChoice(Material.POLISHED_DIORITE), 'G', new RecipeChoice.MaterialChoice(Material.GOLD_INGOT), 'O', new RecipeChoice.MaterialChoice(Material.DISPENSER), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'A', new RecipeChoice.MaterialChoice(Material.ANDESITE));
        shaped(pl, "machinegun", 1, new String[]{"III", "GOD", "AAA"}, 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'G', new RecipeChoice.MaterialChoice(Material.GOLD_INGOT), 'O', new RecipeChoice.MaterialChoice(Material.DISPENSER), 'D', new RecipeChoice.MaterialChoice(Material.POLISHED_DIORITE), 'A', new RecipeChoice.MaterialChoice(Material.ANDESITE));
        shaped(pl, "magnet", 1, new String[]{"R B", "I I", "III"}, 'R', new RecipeChoice.MaterialChoice(Material.REDSTONE), 'B', new RecipeChoice.MaterialChoice(Material.LAPIS_LAZULI), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT));
        shaped(pl, "conveyor", 4, new String[]{"LLL", "IMI"}, 'L', new RecipeChoice.MaterialChoice(Material.LEATHER), 'I', new RecipeChoice.MaterialChoice(Material.IRON_INGOT), 'M', met);
        {   NamespacedKey k = new NamespacedKey(pl, "sv_lightning_staff"); Bukkit.removeRecipe(k);
            ShapedRecipe r = new ShapedRecipe(k, item("lightning_staff", 1)).shape(" RH", " S ", "S  ");
            r.setIngredient('R', Material.LIGHTNING_ROD); r.setIngredient('S', Material.STICK);
            r.setIngredient('H', new RecipeChoice.ExactChoice(item("copper_heart", 1))); Bukkit.addRecipe(r); }
        // pec: surovina -> 1 ingot, prach -> 1 ingot (drtič tedy zdvojnásobí výnos)
        meat(pl);
        smelt(pl, "meteorit_raw", "meteorit_plate"); smelt(pl, "meteorit_dust", "meteorit_plate");
        smelt(pl, "titan_raw", "titan_ingot"); smelt(pl, "titan_dust", "titan_ingot");
        smelt(pl, "uran_raw", "uran_ingot"); smelt(pl, "uran_dust", "uran_ingot");
    }
    /** recept -> potřebné vesmírné suroviny (id -> počet), hlídá se při craftění */
    public static final Map<String, Map<String, Integer>> NEED = new java.util.HashMap<>();
    /** suroviny v receptech, za kterými je náš předmět (značku hlídá Machines.craft) */
    static final Map<Material, String> MARK = Map.of(Material.ECHO_SHARD, "meteorit_plate", Material.NETHER_BRICK, "titan_ingot", Material.ARMADILLO_SCUTE, "slitina", Material.RABBIT_HIDE, "mosaz");
    /** pec: materiál -> id vesmírné suroviny, kterou smí tavit */
    public static final Map<Material, String> SMELT = new java.util.HashMap<>();
    private static void shaped(SquareStar pl, String out, int n, String[] shape, Object... keys) {
        Map<String, Integer> need = new java.util.HashMap<>();
        for (String row : shape) for (char c : row.toCharArray()) for (int i = 0; i < keys.length; i += 2) if ((Character) keys[i] == c && keys[i + 1] instanceof RecipeChoice.MaterialChoice mc) {
            Material m = mc.getChoices().get(0); String id = MARK.get(m);
            if (id != null) need.merge(id, 1, Integer::sum); }
        NEED.put("sv_" + out, need);
        NamespacedKey k = new NamespacedKey(pl, "sv_" + out);
        Bukkit.removeRecipe(k);
        ShapedRecipe r = new ShapedRecipe(k, item(out, n)).shape(shape);
        for (int i = 0; i < keys.length; i += 2) r.setIngredient((Character) keys[i], (RecipeChoice) keys[i + 1]);
        Bukkit.addRecipe(r);
    }
    /** shnilé maso převařené v peci, udírně nebo na ohništi = syrové maso, které jde dál upéct na steak */
    private static void meat(SquareStar pl) {
        RecipeChoice in = new RecipeChoice.MaterialChoice(Material.ROTTEN_FLESH); ItemStack out = new ItemStack(Material.BEEF);
        NamespacedKey a = new NamespacedKey(pl, "sv_smelt_meat"), b = new NamespacedKey(pl, "sv_smoke_meat"), c = new NamespacedKey(pl, "sv_fire_meat");
        for (NamespacedKey k : new NamespacedKey[]{a, b, c}) Bukkit.removeRecipe(k);
        Bukkit.addRecipe(new FurnaceRecipe(a, out, in, 0.1f, 200)); Bukkit.addRecipe(new SmokingRecipe(b, out, in, 0.1f, 100)); Bukkit.addRecipe(new CampfireRecipe(c, out, in, 0.1f, 600));
    }
    private static void smelt(SquareStar pl, String in, String out) {
        SMELT.put(Material.valueOf(DEF.get(in)[0]), in);
        NamespacedKey k = new NamespacedKey(pl, "sv_smelt_" + in);
        Bukkit.removeRecipe(k);
        Bukkit.addRecipe(new FurnaceRecipe(k, item(out, 1), new RecipeChoice.MaterialChoice(Material.valueOf(DEF.get(in)[0])), 0.7f, 160));
        NamespacedKey k2 = new NamespacedKey(pl, "sv_blast_" + in);
        Bukkit.removeRecipe(k2);
        Bukkit.addRecipe(new BlastingRecipe(k2, item(out, 1), new RecipeChoice.MaterialChoice(Material.valueOf(DEF.get(in)[0])), 0.7f, 80));
    }
}
