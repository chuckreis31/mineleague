package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Maçtaki kuleler ve inhibitörler (LoL kuralları, değerler {@code lol_degerleri.json → yapilar}):
 * <ul>
 *   <li><b>Sıra:</b> bir koridorda yalnızca en dıştaki ayakta yapı vurulabilir: dış → iç → inhibitör kulesi → inhibitör.
 *       Nexus kuleleri en az bir inhibitör yıkılınca, nexus iki nexus kulesi de yıkılınca açılır.</li>
 *   <li><b>Koruma:</b> dış kuleler ilk 5 dk %50 az hasar alır; yakında düşman minyonu yokken yapılar %80 az hasar alır (arka kapı).</li>
 *   <li><b>Yenilenme:</b> inhibitör kulesi 3, nexus kulesi 6 can/sn (eşiklere kadar); inhibitör 15 can/sn.</li>
 *   <li><b>Yeniden doğma:</b> inhibitör 5 dk sonra tam canla, nexus kulesi 3 dk sonra %40 canla.</li>
 *   <li><b>Altın:</b> kule yıkılınca rakip takımın herkesine küresel altın; ilk kule +300 (yakındakilere bölünür); inhibitör
 *       son vuruşa 50.</li>
 * </ul>
 */
public final class Yapilar {
	private record Bekleyen(VadiNoktalari.YapiNoktasi nokta, int tick, double canOrani) {}

	private static final List<VadiYapisi> YAPILAR = new ArrayList<>();
	private static final List<Bekleyen> DOGACAK = new ArrayList<>();
	/** "takım/koridor" → dış kulenin yıkıldığı oyun tick'i (ARAM inhibitör kulesi koruması, {@link #disDusunceKoruma}). */
	private static final java.util.Map<String, Integer> DIS_YIKILIS = new java.util.HashMap<>();
	private static boolean ilkKuleYikildi;

	private Yapilar() {}

	public static List<VadiYapisi> hepsi() {
		return Collections.unmodifiableList(YAPILAR);
	}

	/** Maçın yıkılacak bütün yapıları: kuleler, inhibitörler ve iki takımın nexusu (botların hedef taraması). */
	public static List<MacYapisi> macYapilari() {
		List<MacYapisi> l = new ArrayList<>(YAPILAR);
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			Nexus x = Mac.nexus(t);
			if (x != null) l.add(x);
		}
		return l;
	}

	/** Maç başı: haritanın yapılarını kur. */
	public static void kur(MinecraftServer server) {
		sifirla();
		for (VadiNoktalari.YapiNoktasi n : VadiNoktalari.get(server).yapilar()) dogur(server, n, 1.0);
	}

	public static void sifirla() {
		for (VadiYapisi y : YAPILAR) {
			if (y.level().getServer() != null) y.level().getServer().getScoreboard().removePlayerFromTeam(y.getScoreboardName());
			y.discard();
		}
		YAPILAR.clear();
		DOGACAK.clear();
		YapiYikimi.hepsiniGeriYukle(); // yıkılan kulelerin taşları yerine
		DIS_YIKILIS.clear();
		ilkKuleYikildi = false;
	}

	private static VadiYapisi dogur(MinecraftServer server, VadiNoktalari.YapiNoktasi n, double canOrani) {
		ServerLevel level = VadiNoktalari.seviye(server);
		VadiYapisi.Tur tur = VadiYapisi.Tur.bul(n.tur);
		EntityType<? extends VadiYapisi> tip = tur == VadiYapisi.Tur.INHIBITOR ? Sampiyonlar.INHIBITOR : Sampiyonlar.KULE;
		VadiYapisi y = tip.create(level, EntitySpawnReason.EVENT);
		if (y == null) return null;
		JsonObject v = tur == VadiYapisi.Tur.INHIBITOR ? LolVeri.yapilar().getAsJsonObject("inhibitor")
				: LolVeri.yapilar().getAsJsonObject("kuleler").getAsJsonObject(tur.id);
		// ARAM: kule canı + rakip şampiyon başına ek (canRakipBasi; klasikte yok)
		double can = v.get("can").getAsDouble() + (v.has("canRakipBasi") ? v.get("canRakipBasi").getAsDouble() * rakipSayisi(server, n.takim) : 0);
		y.kur(tur, n.takim, n.koridor, can, v.get("zirh").getAsDouble(), v.get("buyuDirenci").getAsDouble());
		y.setHealth((float) (y.getMaxHealth() * canOrani));
		if (y instanceof Kule k) {
			k.kaplamaKur();
			if (n.menzil != null) k.menzilAyarla(n.menzil);
			if (n.serit != null && n.serit.length == 3) k.seritAyarla(n.serit[0], n.serit[1], n.serit[2]);
		}
		double zemin = zeminY(level, n.x, n.z, tur.genislik / 2 + 1.5);
		y.snapTo(n.x, zemin, n.z, 0, 0);
		// Haritada taş yapının tepesi: ortasındaki sütunun en üstü (düz dünyada zemin → türün varsayılan boyu)
		double tepe = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(n.x), (int) Math.floor(n.z));
		if (tepe - zemin > tur.yukseklik) y.boyAyarla((float) (tepe - zemin + 0.3));
		level.addFreshEntity(y);
		server.getScoreboard().addPlayerToTeam(y.getScoreboardName(), Takimlar.takim(server.getScoreboard(), n.takim));
		YAPILAR.add(y);
		return y;
	}

	/** Maç kadrosunda {@code takim}'ın rakibi olan şampiyon sayısı (çevrimdışı da sayılır; ARAM kule canı). */
	static int rakipSayisi(MinecraftServer server, String takim) {
		int n = 0;
		for (Mac.Istatistik s : Mac.istatistikler()) if (s.takim != null && !s.takim.equals(takim)) n++;
		return n;
	}

	/** Yapının dibindeki zemin: çevresindeki halkada en alçak yüzey (yapının kendi tepesi değil). */
	static double zeminY(ServerLevel level, double x, double z, double r) {
		int en = Integer.MAX_VALUE;
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI / 8;
			int bx = (int) Math.floor(x + Math.cos(a) * r), bz = (int) Math.floor(z + Math.sin(a) * r);
			en = Math.min(en, VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz));
		}
		return en;
	}

	// --- Kurallar ----------------------------------------------------------------------------------------

	private static boolean ayakta(String takim, String koridor, VadiYapisi.Tur tur) {
		for (VadiYapisi y : YAPILAR) {
			if (y.isAlive() && y.tur() == tur && y.takim().equals(takim) && (koridor == null || koridor.equals(y.koridor))) return true;
		}
		return false;
	}

	/** Bu takımın bu türde ayakta yapısı var mı (koridor fark etmez; ARAM üs kapısının çıkışı)? */
	public static boolean ayaktaMi(String takim, VadiYapisi.Tur tur) {
		return ayakta(takim, null, tur);
	}

	private static boolean varMi(String takim, VadiYapisi.Tur tur) {
		for (VadiYapisi y : YAPILAR) if (y.tur() == tur && y.takim().equals(takim)) return true;
		for (Bekleyen b : DOGACAK) if (b.nokta().takim.equals(takim) && VadiYapisi.Tur.bul(b.nokta().tur) == tur) return true;
		return false;
	}

	/** Yıkılmış (ya da yeniden doğmayı bekleyen) inhibitörü var mı? */
	private static boolean inhibitorYikik(String takim) {
		for (Bekleyen b : DOGACAK) if (b.nokta().takim.equals(takim) && "inhibitor".equals(b.nokta().tur)) return true;
		return false;
	}

	/** Bu yapı şu an hasar almaz mı? */
	static boolean korunuyor(VadiYapisi y) {
		String t = y.takim(), k = y.koridor;
		return switch (y.tur()) {
			case DIS -> false;
			case IC -> ayakta(t, k, VadiYapisi.Tur.DIS);
			// İç kulesi olmayan koridorda (ARAM) inhibitör kulesini dış kule korur; SR'de iç kule hep haritada: davranış aynı
			case INHIB_KULE -> ayakta(t, k, VadiYapisi.Tur.IC) || !haritadaVar(y, t, k, VadiYapisi.Tur.IC) && ayakta(t, k, VadiYapisi.Tur.DIS);
			case INHIBITOR -> ayakta(t, k, VadiYapisi.Tur.INHIB_KULE);
			case NEXUS_KULE -> varMi(t, VadiYapisi.Tur.INHIBITOR) && !inhibitorYikik(t);
		};
	}

	/** Kurulu haritanın tanımında bu takımın bu koridorunda o türde yapı var mı (yıkılmış olsa da)? */
	private static boolean haritadaVar(VadiYapisi y, String takim, String koridor, VadiYapisi.Tur tur) {
		MinecraftServer server = y.level().getServer();
		if (server == null) return true;
		for (VadiNoktalari.YapiNoktasi n : VadiNoktalari.get(server).yapilar()) {
			if (n.takim.equals(takim) && java.util.Objects.equals(n.koridor, koridor) && VadiYapisi.Tur.bul(n.tur) == tur) return true;
		}
		return false;
	}

	/** Nexus vurulabilir mi? Yapısız haritada her zaman; yoksa iki nexus kulesi de yıkık ve en az bir inhibitör yıkık. */
	public static boolean nexusAcik(String takim) {
		if (ayakta(takim, null, VadiYapisi.Tur.NEXUS_KULE)) return false;
		return !varMi(takim, VadiYapisi.Tur.INHIBITOR) || inhibitorYikik(takim);
	}

	/**
	 * Gelen hasar çarpanı: yakında düşman minyonu yoksa arka kapı koruması (Reinforced Armor, %80). Minyon gelince hemen
	 * kalkar, minyon gidince 3 sn sonra geri gelir. (Erken koruma Vadi'de 25.05'ten beri yok.)
	 */
	static double hasarCarpani(VadiYapisi y) {
		double c = arkaKapiAktif(y) ? 1 - LolVeri.yapilar().get("arkaKapiAzaltma").getAsDouble() : 1;
		return c * (1 - disDusunceKoruma(y));
	}

	/**
	 * ARAM (Turret → Howling Abyss, "Fortification"): dış kule yıkılınca aynı koridorun inhibitör kulesi {@code sure} sn boyunca
	 * {@code oran} az hasar alır ({@code kuleler.inhibKule.disDusunceKoruma}; klasikte yok → 0).
	 */
	public static double disDusunceKoruma(VadiYapisi y) {
		if (y.tur() != VadiYapisi.Tur.INHIB_KULE) return 0;
		JsonObject k = LolVeri.yapilar().getAsJsonObject("kuleler").getAsJsonObject(y.tur().id);
		if (!k.has("disDusunceKoruma")) return 0;
		Integer t = DIS_YIKILIS.get(y.takim() + "/" + y.koridor);
		JsonObject d = k.getAsJsonObject("disDusunceKoruma");
		if (t == null || Mac.oyunSuresi() - t > d.get("sure").getAsDouble() * 20) return 0;
		return d.get("oran").getAsDouble();
	}

	/**
	 * Arka kapı koruması etkin mi? (Kristal Büyümesi de bu sırada tüketilmez.) "Son minyon" zamanını {@link #tick} yarım
	 * saniyede bir günceller ({@link #minyonKaydi}). Eskiden yalnız vuruş anında güncelleniyordu: minyonların yanında hiç
	 * vurulmamış yapıda, minyonlar ölünce 3 sn'lik gecikme işlemiyor, koruma hemen geri geliyordu (M8). Her vuruşta varlık
	 * araması da yok: yakın zamanda minyon görüldüyse (dalga kuledeyken her vuruş) doğrudan "korumasız" döner; yalnız koruma
	 * etkin görünürken bir kez bakılır (minyon yeni geldiyse koruma aynı tick'te kalksın).
	 */
	public static boolean arkaKapiAktif(VadiYapisi y) {
		int simdi = Mac.oyunSuresi();
		double gecikme = LolVeri.yapilar().get("arkaKapiGecikme").getAsDouble() * 20;
		if (simdi - y.sonMinyonTick <= gecikme) return false;
		minyonKaydi(y, simdi);
		return simdi - y.sonMinyonTick > gecikme;
	}

	/** Yapının yakınında (arka kapı menzili) canlı düşman minyonu varsa "son minyon" zamanını şimdi yapar. */
	static void minyonKaydi(VadiYapisi y, int oyunTick) {
		double r = LolVeri.blok(LolVeri.yapilar().get("arkaKapiMenzili").getAsDouble());
		boolean minyonVar = !y.level().getEntitiesOfClass(Minyon.class, y.getBoundingBox().inflate(r, 6, r),
				m -> m.isAlive() && !m.takim().equals(y.takim())).isEmpty();
		if (minyonVar) y.sonMinyonTick = oyunTick;
	}

	/** Bir takımın {@code koridor}'una çıkacak süper minyon sayısı (rakibin o koridordaki inhibitörü yıkıksa 1, hepsi yıkıksa 2). */
	public static int superMinyon(String takim, String koridor) {
		return superMinyon(takim, koridor, Mac.oyunSuresi(), Minyonlar.dalgaAraligiTick(Mac.oyunSuresi() / 20.0));
	}

	/**
	 * Bu dalgada bu koridora kaç süper minyon (0-2). LoL: rakibin inhibitörü yıkık koridorda 1 (üçü de yıkıksa 2);
	 * inhibitörün yeniden doğmasına {@code superDurmaDalga} (2) dalga kala o koridorda artık çıkmaz (wiki Super minion).
	 * @param simdi dalganın oyun tick'i, {@code dalgaAraligi} o andaki dalga aralığı (tick)
	 */
	public static int superMinyon(String takim, String koridor, int simdi, int dalgaAraligi) {
		String rakip = Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI;
		int durma = LolVeri.minyonlar().get("superDurmaDalga").getAsInt() * dalgaAraligi;
		int yikik = 0;
		boolean buKoridor = false;
		for (Bekleyen b : DOGACAK) {
			if (b.nokta().takim.equals(rakip) && "inhibitor".equals(b.nokta().tur)) {
				yikik++;
				if (koridor.equals(b.nokta().koridor) && b.tick() - simdi >= durma) buKoridor = true;
			}
		}
		if (!buKoridor) return 0;
		return yikik >= 3 ? 2 : 1;
	}

	/** Testler için: bu takımın bu koridordaki yıkık inhibitörünün yeniden doğmasına kalan tick (yıkık değilse -1). */
	public static int inhibitorKalan(String takim, String koridor) {
		for (Bekleyen b : DOGACAK) {
			if (b.nokta().takim.equals(takim) && "inhibitor".equals(b.nokta().tur) && koridor.equals(b.nokta().koridor)) {
				return b.tick() - Mac.oyunSuresi();
			}
		}
		return -1;
	}

	// --- Tick ------------------------------------------------------------------------------------------

	public static void tick(MinecraftServer server, int oyunTick) {
		ServerLevel level = VadiNoktalari.seviye(server);
		for (VadiYapisi y : YAPILAR) {
			if (y instanceof Kule k && k.isAlive()) k.kuleTick(level, oyunTick);
		}
		if (oyunTick % 10 == 0) {
			YAPILAR.removeIf(y -> !y.isAlive());
			for (VadiYapisi y : YAPILAR) minyonKaydi(y, oyunTick); // arka kapı gecikmesi vuruş olmasa da işlesin (M8)
			for (VadiYapisi y : YAPILAR) y.korumaAyarla(korunuyor(y));
		}
		if (oyunTick % 20 == 0) {
			for (VadiYapisi y : YAPILAR) yenile(y);
			for (int i = DOGACAK.size() - 1; i >= 0; i--) {
				Bekleyen b = DOGACAK.get(i);
				if (oyunTick < b.tick()) continue;
				DOGACAK.remove(i);
				YapiYikimi.geriYukle(b.nokta().takim, b.nokta().koridor, b.nokta().tur);
				VadiYapisi y = dogur(server, b.nokta(), b.canOrani());
				if (y != null) Takimlar.duyurGoreli(server, y.takim(), dost -> Component.translatable(dost ? "sampiyonlar.yapi.dogdu.dost" : "sampiyonlar.yapi.dogdu.rakip",
						Component.translatable("sampiyonlar.yapi." + y.tur().id)).withStyle(dost ? ChatFormatting.BLUE : ChatFormatting.RED));
				if (y != null && y.tur() == VadiYapisi.Tur.INHIBITOR) Duyurular.spiker(server, y.takim(), "inhib_dogdu");
			}
		}
	}

	/** Saniyede bir: yenilenme (eşik kuralıyla: canın bulunduğu basamağın üstüne çıkmaz). */
	private static void yenile(VadiYapisi y) {
		if (!y.isAlive()) return;
		JsonObject v = y.tur() == VadiYapisi.Tur.INHIBITOR ? LolVeri.yapilar().getAsJsonObject("inhibitor")
				: LolVeri.yapilar().getAsJsonObject("kuleler").getAsJsonObject(y.tur().id);
		double hiz = v.get("yenilenme").getAsDouble();
		if (hiz <= 0 || y.getHealth() >= y.getMaxHealth()) return;
		double oran = y.getHealth() / y.getMaxHealth(), sinir = 1;
		if (v.has("yenilenmeEsikleri")) {
			JsonArray e = v.getAsJsonArray("yenilenmeEsikleri");
			for (int i = e.size() - 1; i >= 0; i--) if (oran < e.get(i).getAsDouble()) sinir = e.get(i).getAsDouble();
		}
		y.setHealth((float) Math.min(y.getMaxHealth() * sinir, y.getHealth() + hiz));
	}

	// --- Olaylar ---------------------------------------------------------------------------------------

	static void vuruldu(VadiYapisi y, ServerPlayer saldiran) {
		Minyonlar.saldiriKaydi(saldiran, y);
	}

	static void yikildi(VadiYapisi y, DamageSource kaynak) {
		MinecraftServer server = ((ServerLevel) y.level()).getServer();
		server.getScoreboard().removePlayerFromTeam(y.getScoreboardName());
		// Paralı Gözcü bu kuleye vurduysa yeniden binilebilir (kule listeden hemen silindiği için burada haber verilir)
		if (y instanceof Kule && Gozcu.parali() != null) Gozcu.parali().kuleYikildi(y);
		if (Mac.asama() != Mac.Asama.OYUN) return;
		JsonObject v = LolVeri.yapilar();
		String rakip = y.mavi() ? Takimlar.KIRMIZI : Takimlar.MAVI;
		ServerPlayer olduren = kaynak.getEntity() instanceof ServerPlayer p && rakip.equals(Takimlar.takimi(p)) ? p : null;
		MacSonu.yapiYikildi(rakip, y, olduren);
		ServerLevel level = (ServerLevel) y.level();
		YapiYikimi.baslat(y); // haritadaki taş yapı yukarıdan aşağı silinir, yerde moloz kalır
		Sis.yapidan(() -> {
			level.playSound(null, y.getX(), y.getY(), y.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5F, 0.7F);
			com.kuzencraft.sampiyonlar.champion.GorselEfekt.patlama(level, com.kuzencraft.sampiyonlar.champion.GorselEfekt.STIL_YAPI_PATLAMA,
					y.position().add(0, y.getBbHeight() * 0.6, 0), 3.0, 20);
		});
		Object yer = y.koridor == null ? "" : Component.translatable("sampiyonlar.yapi.yer", koridorAdi(y.koridor));
		Takimlar.duyurGoreli(server, y.takim(), dost -> Component.translatable(dost ? "sampiyonlar.yapi.yikildi.dost" : "sampiyonlar.yapi.yikildi.rakip",
				Component.translatable("sampiyonlar.yapi." + y.tur().id), yer)
				.withStyle(dost ? ChatFormatting.RED : ChatFormatting.GOLD, ChatFormatting.BOLD));
		Duyurular.yapi(server, rakip, olduren, y.tur().id, !ilkKuleYikildi && y.tur() != VadiYapisi.Tur.INHIBITOR);
		VadiNoktalari.YapiNoktasi n = new VadiNoktalari.YapiNoktasi(y.takim(), y.koridor, y.tur().id, y.getX(), y.getZ());
		if (y.tur() == VadiYapisi.Tur.DIS) DIS_YIKILIS.put(y.takim() + "/" + y.koridor, Mac.oyunSuresi());
		if (y.tur() == VadiYapisi.Tur.INHIBITOR) {
			JsonObject i = v.getAsJsonObject("inhibitor");
			if (olduren != null) altinVer(olduren, (int) i.get("altin").getAsDouble());
			DOGACAK.add(new Bekleyen(n, Mac.oyunSuresi() + (int) (i.get("yenidenDogma").getAsDouble() * 20), 1.0));
			Takimlar.duyurGoreli(server, rakip, dost -> Component.translatable(dost ? "sampiyonlar.yapi.super.dost" : "sampiyonlar.yapi.super.rakip", koridorAdi(y.koridor)).withStyle(ChatFormatting.YELLOW));
			return;
		}
		JsonObject k = v.getAsJsonObject("kuleler").getAsJsonObject(y.tur().id);
		// Dış kule aşınması küresel altını da düşürür
		int kuresel = (int) k.get("kureselAltin").getAsDouble() - (y instanceof Kule kk ? kk.asinmaAltini() : 0);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (rakip.equals(Takimlar.takimi(p))) altinVer(p, kuresel);
		}
		if (olduren != null) RolGorevi.yapiPuan(olduren);
		String hedefTur = HedefOdulu.yapiTuru(y.tur());
		if (hedefTur != null) HedefOdulu.odulVer(server, rakip, hedefTur);
		if (!ilkKuleYikildi) {
			ilkKuleYikildi = true;
			double r = LolVeri.blok(v.get("yerelAltinMenzili").getAsDouble());
			List<ServerPlayer> yakin = new ArrayList<>();
			for (ServerPlayer p : Mac.yasayanDostlar(server, rakip)) if (p.distanceTo(y) <= r + y.getBbWidth() / 2) yakin.add(p);
			if (olduren != null && !yakin.contains(olduren)) yakin.add(olduren);
			int pay = yakin.isEmpty() ? 0 : (int) Math.round(v.get("ilkKuleAltin").getAsDouble() / yakin.size());
			for (ServerPlayer p : yakin) altinVer(p, pay);
			if (pay > 0) duyur(server, Component.translatable("sampiyonlar.yapi.ilk_kule", (int) v.get("ilkKuleAltin").getAsDouble()).withStyle(ChatFormatting.GOLD));
		}
		if (k.has("yenidenDogma")) {
			DOGACAK.add(new Bekleyen(n, Mac.oyunSuresi() + (int) (k.get("yenidenDogma").getAsDouble() * 20), k.get("yenidenDogmaCan").getAsDouble()));
		}
	}

	/**
	 * Kaplama düştü: 120 × adet yerel altın, kulenin 1200 birimindeki canlı rakip şampiyonlar + kıran şampiyon + son 10 sn'de
	 * kuleye hasar veren rakip şampiyonlar (bu ikisi menzil ve ölüm fark etmeden) arasında eşit bölünür. Kaplamayı minyon
	 * kırsa da yakındakiler alır; yakında kimse yoksa altın yanar (LoL wiki Turret, V14.19: "All alive champions within 1200
	 * units of the turret at the time of its plating stage being destroyed earn the reward"; 26.01: 14:00'te kalkmıyor,
	 * iç ve inhibitör kulelerinde de var). {@code kiran} şampiyon değilse null.
	 */
	static void kaplamaAltini(Kule k, ServerPlayer kiran, int adet) {
		if (Mac.asama() != Mac.Asama.OYUN || adet <= 0) return;
		MinecraftServer server = ((ServerLevel) k.level()).getServer();
		List<ServerPlayer> alanlar = kaplamaAlanlari(k, kiran, Mac.katilimcilar(server));
		if (!alanlar.isEmpty()) {
			JsonObject v = LolVeri.yapilar().getAsJsonObject("kaplama");
			kaplamaPayiVer(alanlar, adet, (int) Math.round(v.get("altin").getAsDouble() * adet));
		}
		Sis.yapidan(() -> ((ServerLevel) k.level()).playSound(null, k.getX(), k.getY() + k.getBbHeight() * 0.6, k.getZ(),
				SoundEvents.ANVIL_BREAK, SoundSource.HOSTILE, 1.0F, 0.9F));
	}

	/** Kaplama altınını kimler alır (adaylar: maçtaki oyuncular; testler sahte oyuncu da verebilir). */
	public static List<ServerPlayer> kaplamaAlanlari(Kule k, ServerPlayer kiran, java.util.Collection<ServerPlayer> adaylar) {
		JsonObject v = LolVeri.yapilar().getAsJsonObject("kaplama");
		String rakip = Takimlar.MAVI.equals(k.takim()) ? Takimlar.KIRMIZI : Takimlar.MAVI;
		double r = LolVeri.blok(v.get("yerelMenzil").getAsDouble()) + k.getBbWidth() / 2;
		var asistler = k.sonHasarVerenler(v.get("asistSure").getAsDouble());
		List<ServerPlayer> alanlar = new ArrayList<>();
		for (ServerPlayer p : adaylar) {
			if (!rakip.equals(Takimlar.takimi(p)) || p.isSpectator()) continue;
			double dx = p.getX() - k.getX(), dz = p.getZ() - k.getZ();
			boolean yakinda = !Mac.oluMu(p) && p.isAlive() && dx * dx + dz * dz <= r * r;
			// kıran ve son 10 sn'de hasar veren: menzil ve ölüm fark etmez
			if (yakinda || p == kiran || asistler.contains(p.getUUID())) alanlar.add(p);
		}
		return alanlar;
	}

	/** Toplam altını alanlara eşit böler; her alana kendi payıyla sohbet mesajı. Kişi başı payı döndürür. */
	public static int kaplamaPayiVer(List<ServerPlayer> alanlar, int adet, int toplam) {
		int pay = (int) Math.round((double) toplam / alanlar.size());
		// Sohbette görünür bildirim (yalnız altını alanlara; overlay'deki "+N altın" başka mesajlarla hemen eziliyordu)
		Object paylasim = alanlar.size() > 1 ? Component.translatable("sampiyonlar.yapi.paylasim", toplam, alanlar.size()) : "";
		Component mesaj = (adet > 1 ? Component.translatable("sampiyonlar.yapi.kaplama_cok", adet, pay, paylasim)
				: Component.translatable("sampiyonlar.yapi.kaplama", pay, paylasim)).withStyle(ChatFormatting.GOLD);
		for (ServerPlayer p : alanlar) {
			altinVer(p, pay);
			p.sendSystemMessage(mesaj);
		}
		return pay;
	}

	private static void altinVer(ServerPlayer p, int miktar) {
		Dukkan.altinVer(p, miktar);
	}

	private static String takimAdi(String takim) {
		return Takimlar.MAVI.equals(takim) ? "Mavi" : "Kırmızı";
	}

		private static Component koridorAdi(String k) {
		return Component.translatable("sampiyonlar.koridor." + switch (k == null ? "" : k) {
			case "ust", "orta", "alt" -> k;
			default -> "us";
		});
	}

	private static void duyur(MinecraftServer server, Component c) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(c);
	}

	static { MacDurumu.kaydet("Yapilar", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
