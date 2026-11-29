package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.TeslimPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * LoL teslim olma ve yeniden başlatma (remake) oylaması — sayılar {@code lol_degerleri.json → teslim} (LoL wiki Surrender).
 * <pre>
 * /ff  ya da /teslim            teslim oylaması aç (oylama sürüyorsa evet oyu)
 * /ff evet | /ff hayir          süren oylamada oy ver (sohbetteki [Evet] [Hayır] düğmeleri de bunu çalıştırır)
 * /ff yeniden  ya da /remake    yeniden başlatma oylaması aç
 * </pre>
 * <ul>
 *   <li>Teslim 15:00'ten; oylama 25 sn; en az %70 evet (5 kişide 4, 4'te 3, 3 ve altı oybirliği). Çağıranın oyu evet,
 *       oy vermeyen hayır sayılır; hayırlar evetin yetişemeyeceği kadar çoğalınca oylama hemen düşer.</li>
 *   <li>Başarısız teslimden sonra takım 3 dk, çağıran 6 dk yeni oylama açamaz.</li>
 *   <li>Kopuk takım arkadaşı varken 3:30'dan itibaren oybirliğiyle erken teslim.</li>
 *   <li>Yeniden başlatma: bir takım arkadaşı 55 sn kesintisiz kopuksa 0:55-2:25 arası; bağlı oyuncuların %30'u evet
 *       (4 kişide 2); rakip ilk kanı aldıysa yok; maç berabere biter (Mac.iptal).</li>
 *   <li>Kabul edilen teslimde takımın Nexus'u kendini yok eder; maç normal bozgunla biter (Mac.nexusYikildi → bitir).</li>
 * </ul>
 * <p><b>Kim sayılır:</b> yalnızca takımdaki <i>bağlı insan</i> oyuncular seçmendir. Wiki'ye göre bağlantısı kopan
 * (AFK) oyuncu oylamada sayılmaz; oy verip çıkanın oyu da düşer (görev notundaki "kopuk = evet" eski kuraldı; %70
 * oranında 5 kişilik takımda sonuç aynı çıkar: 4 bağlıdan 3 evet). Botlar (bot desteği ayrı oturumda geliyor) ne
 * seçmen ne de "kopuk takım arkadaşı" sayılır: {@link #botMu} ve Fabric {@code FakePlayer} buna bakar.
 */
public final class Teslim {
	public enum Tur { TESLIM, YENIDEN }

	public enum Sonuc { SURUYOR, KABUL, RED }

	/**
	 * Bu UUID bir bot mu? {@code Botlar.init} bunu kendi kaydıyla değiştirir ({@code Teslim.botMu = Botlar::botUuidMu}: temizlenen bot da bot sayılır). Botlar oy
	 * vermez, seçmen sayılmaz, çevrimdışı görünseler bile "kopuk oyuncu" sayılmaz (remake/erken teslim açmaz).
	 */
	public static Predicate<UUID> botMu = u -> false;

	/** Testler için: maçta olmayan sahte bağlı seçmenler (UUID → takım). */
	public static final Map<UUID, String> TEST_SECMEN = new LinkedHashMap<>();
	/** Testler için: sahte kopuk takım arkadaşları (UUID → takım). */
	public static final Map<UUID, String> TEST_KOPUK = new LinkedHashMap<>();

	/** Süren bir oylama. */
	public static final class Oylama {
		public final Tur tur;
		public final String takim;
		public final UUID cagiran;
		/** Erken (AFK) teslim: herkes evet demeli. */
		public final boolean oybirligi;
		/** Oylamanın biteceği oyun tick'i. */
		public final int bitis;
		public final Map<UUID, Boolean> oylar = new LinkedHashMap<>();

		Oylama(Tur tur, String takim, UUID cagiran, boolean oybirligi, int bitis) {
			this.tur = tur;
			this.takim = takim;
			this.cagiran = cagiran;
			this.oybirligi = oybirligi;
			this.bitis = bitis;
		}

		public int evet() {
			return (int) oylar.values().stream().filter(b -> b).count();
		}

		public int hayir() {
			return (int) oylar.values().stream().filter(b -> !b).count();
		}
	}

	/** takım → süren oylama */
	private static final Map<String, Oylama> AKTIF = new HashMap<>();
	/** takım → yeni teslim oylamasının açılabileceği oyun tick'i */
	private static final Map<String, Integer> TAKIM_BEKLEME = new HashMap<>();
	/** çağıran → yeni oylama açabileceği oyun tick'i */
	private static final Map<UUID, Integer> CAGIRAN_BEKLEME = new HashMap<>();
	/** kopuk katılımcı → kesintisiz kopukluğun başladığı oyun tick'i */
	private static final Map<UUID, Integer> KOPUK = new HashMap<>();
	/** Rakibe karşı ilk kanı vermiş takımlar (yeniden başlatma kapanır). */
	private static final Set<String> ILK_KAN = new LinkedHashSet<>();
	/** Son tick'te seçmen olanlar (oylama bitince HUD'u kapatmak için). */
	private static final Map<String, List<UUID>> HUD_ALICI = new HashMap<>();

	private Teslim() {}

	// --- Kurallar (saf; TeslimTest doğrudan dener) -----------------------------------------------

	private static JsonObject v() {
		return LolVeri.teslim();
	}

	private static JsonObject yv() {
		return v().getAsJsonObject("yenidenBaslatma");
	}

	private static int sn(JsonObject o, String ad) {
		return (int) Math.round(o.get(ad).getAsDouble() * 20);
	}

	/** Kabul için gereken evet: oybirliğinde seçmenin tamamı, yoksa {@code ⌈oran × seçmen⌉} (en az 1). */
	public static int gerekliOy(int secmen, double oran, boolean oybirligi) {
		if (secmen <= 0) return 1;
		if (oybirligi) return secmen;
		return Math.max(1, (int) Math.ceil(oran * secmen - 1e-9));
	}

	/** Teslim için gereken evet (oran json'dan: 5 → 4, 4 → 3, 3 → 3, 2 → 2, 1 → 1). */
	public static int teslimGerekli(int secmen, boolean oybirligi) {
		return gerekliOy(secmen, v().get("oran").getAsDouble(), oybirligi);
	}

	/** Yeniden başlatma için gereken evet (bağlı oyuncuların %30'u: 4 → 2). */
	public static int yenidenGerekli(int secmen) {
		return gerekliOy(secmen, yv().get("oran").getAsDouble(), false);
	}

	/** Oylamanın durumu. Hayırlar, oy vermeyenlerin hepsi evet dese bile yetmeyecek kadar çoksa hemen RED. */
	public static Sonuc sonuc(int secmen, int evet, int hayir, int gerekli, boolean sureBitti) {
		if (evet >= gerekli) return Sonuc.KABUL;
		if (secmen - hayir < gerekli) return Sonuc.RED;
		return sureBitti ? Sonuc.RED : Sonuc.SURUYOR; // süre bitince oy vermeyen hayır sayılır
	}

	/**
	 * Teslim bu anda açılabilir mi?
	 * @return null = normal teslim, "" = yalnız oybirliğiyle erken (AFK) teslim, başka = hata kodu
	 */
	public static String teslimZamani(int oyunTick, boolean kopukVar) {
		if (oyunTick >= sn(v(), "baslangic")) return null;
		if (kopukVar && oyunTick >= sn(v(), "afkBaslangic")) return "";
		return Ceviri.kod("sampiyonlar.teslim.erken", dakika(sn(v(), "baslangic")));
	}

	/** Yeniden başlatma bu anda açılabilir mi? (hata kodu ya da null) */
	public static String yenidenZamani(int oyunTick, int enUzunKopukTick, boolean ilkKanVerdi) {
		if (oyunTick > sn(yv(), "kapanis")) return Ceviri.kod("sampiyonlar.teslim.yeniden_gec", dakika(sn(yv(), "kapanis")));
		if (enUzunKopukTick < sn(yv(), "kopukSure")) return Ceviri.kod("sampiyonlar.teslim.yeniden_kopuk_yok", sn(yv(), "kopukSure") / 20);
		if (ilkKanVerdi) return Ceviri.kod("sampiyonlar.teslim.yeniden_ilk_kan");
		return null;
	}

	private static String dakika(int tick) {
		int s = tick / 20;
		return String.format("%d:%02d", s / 60, s % 60);
	}

	// --- Durum sorguları -----------------------------------------------------------------------

	public static Oylama oylama(String takim) {
		return AKTIF.get(takim);
	}

	/** İnsan mı? (bot ya da Fabric sahte oyuncusu değil) */
	public static boolean insanMi(ServerPlayer p) {
		return p != null && !(p instanceof net.fabricmc.fabric.api.entity.FakePlayer) && !botMu.test(p.getUUID());
	}

	/** Takımın oy verebilecek oyuncuları: bağlı insan katılımcılar (+ test seçmenleri). */
	public static List<UUID> secmenler(MinecraftServer server, String takim) {
		List<UUID> l = new ArrayList<>();
		for (Map.Entry<UUID, Mac.Istatistik> en : Mac.kayitlar().entrySet()) {
			if (!takim.equals(en.getValue().takim)) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p != null && insanMi(p)) l.add(en.getKey());
		}
		TEST_SECMEN.forEach((u, t) -> {
			if (t.equals(takim)) l.add(u);
		});
		return l;
	}

	/** Takımdaki en uzun kesintisiz kopukluk (tick; kopuk yoksa -1). Botlar sayılmaz. */
	public static int enUzunKopuk(String takim, int oyunTick) {
		int enUzun = -1;
		for (Map.Entry<UUID, Integer> en : KOPUK.entrySet()) {
			Mac.Istatistik s = Mac.istatistikUuid(en.getKey());
			String t = s != null ? s.takim : TEST_KOPUK.get(en.getKey());
			if (takim.equals(t)) enUzun = Math.max(enUzun, oyunTick - en.getValue());
		}
		return enUzun;
	}

	// --- Komutlar ----------------------------------------------------------------------------------

	public static void komutKaydet(CommandDispatcher<CommandSourceStack> d) {
		d.register(agac("ff"));
		d.register(agac("teslim"));
		d.register(Commands.literal("remake").executes(ctx -> calistir(ctx, p -> baslat(p, Tur.YENIDEN))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> agac(String ad) {
		return Commands.literal(ad)
				.executes(ctx -> calistir(ctx, p -> baslat(p, Tur.TESLIM)))
				.then(Commands.literal("evet").executes(ctx -> calistir(ctx, p -> oyVer(p, true))))
				.then(Commands.literal("hayir").executes(ctx -> calistir(ctx, p -> oyVer(p, false))))
				.then(Commands.literal("yeniden").executes(ctx -> calistir(ctx, p -> baslat(p, Tur.YENIDEN))));
	}

	private static int calistir(CommandContext<CommandSourceStack> ctx, java.util.function.Function<ServerPlayer, String> f) {
		ServerPlayer p = ctx.getSource().getPlayer();
		if (p == null) return 0;
		String hata = f.apply(p);
		if (hata != null) {
			ctx.getSource().sendFailure(Ceviri.coz(hata));
			return 0;
		}
		return 1;
	}

	// --- Oylama ------------------------------------------------------------------------------------

	/** Oylama açar (aynı türde oylama sürüyorsa evet oyu verir). @return hata kodu ya da null */
	public static String baslat(ServerPlayer p, Tur tur) {
		if (Mac.asama() != Mac.Asama.OYUN || !Mac.mactaMi(p)) return Ceviri.kod("sampiyonlar.teslim.mac_yok");
		if (!insanMi(p)) return Ceviri.kod("sampiyonlar.teslim.mac_yok");
		String takim = Mac.istatistik(p).takim;
		return baslat(p.level().getServer(), p.getUUID(), p.getScoreboardName(), takim, tur);
	}

	/** {@link #baslat(ServerPlayer, Tur)}'ın oyuncusuz hâli (testte sahte seçmen çağırabilsin). */
	public static String baslat(MinecraftServer server, UUID cagiran, String ad, String takim, Tur tur) {
		int t = Mac.oyunSuresi();
		Oylama o = AKTIF.get(takim);
		if (o != null) {
			if (o.tur == tur) return oyVer(server, cagiran, takim, true);
			return Ceviri.kod("sampiyonlar.teslim.zaten");
		}
		boolean oybirligi = false;
		if (tur == Tur.TESLIM) {
			int bek = TAKIM_BEKLEME.getOrDefault(takim, Integer.MIN_VALUE);
			if (t < bek) return Ceviri.kod("sampiyonlar.teslim.takim_bekleme", (bek - t + 19) / 20);
			int cb = CAGIRAN_BEKLEME.getOrDefault(cagiran, Integer.MIN_VALUE);
			if (t < cb) return Ceviri.kod("sampiyonlar.teslim.cagiran_bekleme", (cb - t + 19) / 20);
			String z = teslimZamani(t, enUzunKopuk(takim, t) >= 0);
			if (z != null && !z.isEmpty()) return z;
			oybirligi = z != null;
		} else {
			String z = yenidenZamani(t, enUzunKopuk(takim, t), ILK_KAN.contains(takim));
			if (z != null) return z;
		}
		int sure = tur == Tur.TESLIM ? sn(v(), "oySure") : sn(yv(), "oySure");
		o = new Oylama(tur, takim, cagiran, oybirligi, t + sure);
		AKTIF.put(takim, o);
		if (tur == Tur.TESLIM) CAGIRAN_BEKLEME.put(cagiran, t + sn(v(), "cagiranBekleme"));
		o.oylar.put(cagiran, true);
		Oylama yeni = o;
		takimaDuyur(server, takim, p -> acilisMesaji(yeni, ad, com.kuzencraft.sampiyonlar.KomutDili.dil(p)));
		takimaSes(server, takim, SoundEvents.NOTE_BLOCK_BELL, 1.2F);
		if (!degerlendir(server, o) && AKTIF.get(takim) == o) hudGonder(server, o); // sayaç hemen görünsün
		return null;
	}

	/** Süren oylamada oy. @return hata kodu ya da null */
	public static String oyVer(ServerPlayer p, boolean evet) {
		if (Mac.asama() != Mac.Asama.OYUN || !Mac.mactaMi(p) || !insanMi(p)) return Ceviri.kod("sampiyonlar.teslim.mac_yok");
		return oyVer(p.level().getServer(), p.getUUID(), Mac.istatistik(p).takim, evet);
	}

	public static String oyVer(MinecraftServer server, UUID oyuncu, String takim, boolean evet) {
		Oylama o = AKTIF.get(takim);
		if (o == null) return Ceviri.kod("sampiyonlar.teslim.oylama_yok");
		if (o.oylar.containsKey(oyuncu)) return Ceviri.kod("sampiyonlar.teslim.zaten_oy");
		if (!secmenler(server, takim).contains(oyuncu)) return Ceviri.kod("sampiyonlar.teslim.mac_yok");
		o.oylar.put(oyuncu, evet);
		List<UUID> secmen = secmenler(server, takim);
		int gerekli = gerekli(o, secmen.size());
		takimaDuyur(server, takim, Component.translatable(evet ? "sampiyonlar.teslim.oy_evet" : "sampiyonlar.teslim.oy_hayir",
				ad(server, oyuncu), o.evet(), gerekli).withStyle(evet ? ChatFormatting.GREEN : ChatFormatting.RED));
		if (!degerlendir(server, o) && AKTIF.get(takim) == o) hudGonder(server, o); // sayaç hemen görünsün
		return null;
	}

	private static int gerekli(Oylama o, int secmen) {
		return o.tur == Tur.TESLIM ? teslimGerekli(secmen, o.oybirligi) : yenidenGerekli(secmen);
	}

	/** Mac.oyunTick çağırır. */
	static void tick(MinecraftServer server, int oyunTick) {
		// Kesintisiz kopukluk (bot ve çevrimiçi olanlar sayılmaz)
		for (Map.Entry<UUID, Mac.Istatistik> en : Mac.kayitlar().entrySet()) {
			UUID u = en.getKey();
			boolean kopuk = server.getPlayerList().getPlayer(u) == null && !botMu.test(u);
			if (kopuk) KOPUK.putIfAbsent(u, oyunTick);
			else KOPUK.remove(u);
		}
		for (UUID u : TEST_KOPUK.keySet()) KOPUK.putIfAbsent(u, oyunTick);
		// İlk kan: ilk şampiyon öldürmesini yiyen takım için yeniden başlatma kapanır (aynı tick'te ikisi de olursa ikisi)
		if (ILK_KAN.isEmpty()) {
			if (Mac.skor(Takimlar.MAVI) > 0) ILK_KAN.add(Takimlar.KIRMIZI);
			if (Mac.skor(Takimlar.KIRMIZI) > 0) ILK_KAN.add(Takimlar.MAVI);
		}
		for (Oylama o : new ArrayList<>(AKTIF.values())) {
			if (AKTIF.get(o.takim) != o) continue;
			if (degerlendir(server, o)) return; // maç bitti/sıfırlandı
			if (oyunTick % 10 == 0 && AKTIF.get(o.takim) == o) hudGonder(server, o);
		}
	}

	/** Oylamayı değerlendirir; maç bittiyse true. */
	private static boolean degerlendir(MinecraftServer server, Oylama o) {
		List<UUID> secmen = secmenler(server, o.takim);
		o.oylar.keySet().retainAll(secmen); // oy verip çıkanın oyu düşer (wiki)
		int gerekli = gerekli(o, secmen.size());
		Sonuc s = sonuc(secmen.size(), o.evet(), o.hayir(), gerekli, Mac.oyunSuresi() >= o.bitis);
		if (s == Sonuc.SURUYOR) {
			HUD_ALICI.put(o.takim, secmen);
			return false;
		}
		AKTIF.remove(o.takim);
		hudKapat(server, o.takim, secmen);
		if (s == Sonuc.RED) {
			if (o.tur == Tur.TESLIM) TAKIM_BEKLEME.put(o.takim, Mac.oyunSuresi() + sn(v(), "takimBekleme"));
			takimaDuyur(server, o.takim, Component.translatable(o.tur == Tur.TESLIM ? "sampiyonlar.teslim.reddedildi" : "sampiyonlar.teslim.yeniden_reddedildi",
					o.evet(), Math.max(0, secmen.size() - o.evet())).withStyle(ChatFormatting.GRAY));
			return false;
		}
		if (o.tur == Tur.TESLIM) teslimOl(server, o.takim, o.evet(), secmen.size());
		else yenidenBaslat(server, o.takim);
		return true;
	}

	/** Kabul edilen teslim: takımın Nexus'u kendini yok eder, maç bozgunla biter. */
	private static void teslimOl(MinecraftServer server, String takim, int evet, int secmen) {
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable(dost ? "sampiyonlar.teslim.kabul_dost" : "sampiyonlar.teslim.kabul_rakip",
				evet, secmen - evet).withStyle(dost ? ChatFormatting.RED : ChatFormatting.GOLD, ChatFormatting.BOLD));
		Nexus x = Mac.nexus(takim);
		if (x != null && x.isAlive()) {
			x.kill((ServerLevel) x.level()); // die → Mac.nexusYikildi → bitir (kazanan rakip)
		}
		if (Mac.asama() == Mac.Asama.OYUN) Mac.bitir(server, Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI);
	}

	/** Kabul edilen yeniden başlatma: maç berabere biter (kazanan yok). */
	private static void yenidenBaslat(MinecraftServer server, String takim) {
		Takimlar.duyurGoreli(server, takim, dost -> Component.translatable("sampiyonlar.teslim.yeniden_kabul").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		Mac.iptal(server);
	}

	/** Mac.sifirlaVeri: maç başı/sonu. */
	static void sifirla() {
		AKTIF.clear();
		TAKIM_BEKLEME.clear();
		CAGIRAN_BEKLEME.clear();
		KOPUK.clear();
		ILK_KAN.clear();
		HUD_ALICI.clear();
		TEST_SECMEN.clear();
		TEST_KOPUK.clear();
	}

	// --- Mesaj ve HUD ------------------------------------------------------------------------------

	/** Düğmelerin komutu oyuncunun dilinde: istemcinin ağacında yalnız o dilin adı var (yoksa tıklayınca onay sorulur). */
	private static Component acilisMesaji(Oylama o, String ad, String dil) {
		String evetKomut = "/" + com.kuzencraft.sampiyonlar.KomutDili.yol(dil, "ff evet");
		String hayirKomut = "/" + com.kuzencraft.sampiyonlar.KomutDili.yol(dil, "ff hayir");
		MutableComponent evet = Component.translatable("sampiyonlar.teslim.dugme_evet").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(evetKomut))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(evetKomut))));
		MutableComponent hayir = Component.translatable("sampiyonlar.teslim.dugme_hayir").withStyle(s -> s.withColor(ChatFormatting.RED).withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(hayirKomut))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(hayirKomut))));
		String anahtar = o.tur == Tur.YENIDEN ? "sampiyonlar.teslim.yeniden_basladi"
				: o.oybirligi ? "sampiyonlar.teslim.basladi_oybirligi" : "sampiyonlar.teslim.basladi";
		return Component.translatable(anahtar, ad).withStyle(ChatFormatting.YELLOW)
				.append(" ").append(evet).append(" ").append(hayir);
	}

	private static Component ad(MinecraftServer server, UUID u) {
		Mac.Istatistik s = Mac.istatistikUuid(u);
		return Component.literal(s != null ? s.ad : u.toString().substring(0, 8));
	}

	private static void takimaDuyur(MinecraftServer server, String takim, Component c) {
		takimaDuyur(server, takim, p -> c);
	}

	/** Oyuncuya göre değişen mesaj (ör. dilindeki komut). */
	private static void takimaDuyur(MinecraftServer server, String takim, java.util.function.Function<ServerPlayer, Component> c) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Mac.Istatistik s = Mac.istatistik(p);
			if (s != null && takim.equals(s.takim)) p.sendSystemMessage(c.apply(p));
		}
	}

	private static void takimaSes(MinecraftServer server, String takim, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> ses, float perde) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Mac.Istatistik s = Mac.istatistik(p);
			if (s != null && takim.equals(s.takim)) p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(ses, SoundSource.PLAYERS,
					p.getX(), p.getEyeY(), p.getZ(), 0.8F, perde, p.getRandom().nextLong()));
		}
	}

	private static void hudGonder(MinecraftServer server, Oylama o) {
		List<UUID> secmen = secmenler(server, o.takim);
		int gerekli = gerekli(o, secmen.size());
		int kalan = Math.max(0, o.bitis - Mac.oyunSuresi());
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Mac.Istatistik s = Mac.istatistik(p);
			if (s == null || !o.takim.equals(s.takim) || !ServerPlayNetworking.canSend(p, TeslimPayload.TYPE)) continue;
			Boolean oy = o.oylar.get(p.getUUID());
			ServerPlayNetworking.send(p, new TeslimPayload(o.tur == Tur.TESLIM ? 1 : 2, o.evet(), o.hayir(), gerekli, secmen.size(), kalan,
					oy == null ? -1 : oy ? 1 : 0));
		}
	}

	private static void hudKapat(MinecraftServer server, String takim, List<UUID> secmen) {
		Set<UUID> alici = new LinkedHashSet<>(secmen);
		List<UUID> eski = HUD_ALICI.remove(takim);
		if (eski != null) alici.addAll(eski);
		for (UUID u : alici) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			if (p != null && ServerPlayNetworking.canSend(p, TeslimPayload.TYPE)) ServerPlayNetworking.send(p, new TeslimPayload(0, 0, 0, 0, 0, 0, -1));
		}
	}

	static { MacDurumu.kaydet("Teslim", null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
