package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.LobiIslemPayload;
import com.kuzencraft.sampiyonlar.network.LobiPayload;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Takım seçme lobisi: komut yazmadan takım kurmak için. {@code /vadi baslat} (op) maçı hemen başlatmaz, lobiyi açar; bütün
 * çevrimiçi oyunculara lobi ekranı gelir (istemcide {@code LobiEkrani}): Mavi takım, Kırmızı takım (5'er yuva), İzleyiciler
 * (takımsız çevrimiçi oyuncular). Herkes boş yuvalı takıma katılır, izleyici olur ya da karşı takımdan biriyle yer
 * değiştirmeyi ister (karşıdaki kabul/ret eder, bot hemen kabul eder; istek {@code mcLobiIstekSuresi} sn'de düşer).
 * Takımdaki oyuncu koridorunu/rolünü burada seçer ({@link #rolSec}; seçim ekranındaki rol düğmeleri yalnız filtre): bir rolü
 * takımda bir insan tutar, botlar boşalan rollere geçer ({@link Botlar#rolleriDagit}); takıma katılan rolsüz (ya da rolü
 * takımdaki bir insanda olan) oyuncuya ilk boş rol verilir.
 * Yönetici bot ekler/çıkarır/doldurur, oyuncu taşır, maçı başlatır ({@link Mac#baslat}) ya da lobiyi kapatır.
 * <p>Lobi {@link Mac.Asama#BEKLEME} içinde bir bayraktır: {@link Mac#katilimciMi} vb. kurallar değişmez. Maç başlayınca
 * (hangi yoldan olursa olsun) ya da iptal edilince lobi kapanır, ekran herkeste kapanır. Lobi kapalıyken istemciye hiçbir
 * şey gitmez (sessiz mod). {@code /vadi katil}, {@code /vadi ayril}, {@code /vadi bot ...} de çalışır; durum her tick
 * hesaplanır, yalnız değişince gönderilir.
 */
public final class Lobi {
	private Lobi() {}

	/** Sonradan giren oyuncuya ekran bu kadar tick sonra gelir (dünya yükleme ekranı kapansın). */
	private static final int GIRIS_GECIKMESI = 20;
	/** Sonuç mesajı ekranda kalma süresi (tick). */
	private static final int MESAJ_SURESI = 80;

	private static boolean acik;
	/** Lobi açıkken görülmüş oyuncular (ekran bir kez kendiliğinden açılır). */
	private static final Set<UUID> GORULEN = new HashSet<>();
	/** Ekranı açılacak oyuncu → açılacağı tick. */
	private static final Map<UUID, Integer> ACILACAK = new HashMap<>();

	/** Yer değiştirme isteği: {@code kaynak} {@code hedef}'le yer değiştirmek istiyor; ikisinin istek anındaki takımı. */
	private record Istek(UUID kaynak, UUID hedef, String kaynakTakim, String hedefTakim, int bitis) {}

	/** Hedef → ona gelen istek (oyuncu başına bir gelen, bir giden). */
	private static final Map<UUID, Istek> ISTEKLER = new HashMap<>();

	private record Mesaj(String kod, boolean hata, int bitis) {}

	private static final Map<UUID, Mesaj> MESAJLAR = new HashMap<>();
	/** Oyuncunun son yer değiştirme isteğinin tick'i (istek seli sınırı). */
	private static final Map<UUID, Integer> SON_ISTEK = new HashMap<>();
	/** İki istek arasında en az (tick). */
	private static final int ISTEK_ARALIGI = 40;
	private static final DegisinceGonder GONDERICI = new DegisinceGonder();

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(LobiPayload.TYPE, LobiPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(LobiIslemPayload.TYPE, LobiIslemPayload.CODEC);
		PaketSiniri.al(LobiIslemPayload.TYPE, (payload, p) -> islem(p, payload));
		ServerTickEvents.END_SERVER_TICK.register(Lobi::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> cikti(handler.getPlayer())));
	}

	// --- Sorgular ------------------------------------------------------------------------------------------

	public static boolean acik() {
		return acik;
	}

	/** Yönetici mi (op, {@link Commands#LEVEL_GAMEMASTERS}): bot, taşıma, başlatma, iptal. */
	public static boolean yetkili(ServerPlayer p) {
		return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
	}

	/** Mavi ya da kırmızı; başka takım (ya da takımsız) = null. */
	private static String takimi(ServerPlayer p) {
		String t = Takimlar.takimi(p);
		return Takimlar.MAVI.equals(t) || Takimlar.KIRMIZI.equals(t) ? t : null;
	}

	/** Takımdaki çevrimiçi oyuncu sayısı (botlar dahil), {@code haric} sayılmaz. */
	private static int sayi(MinecraftServer sv, String takim, ServerPlayer haric) {
		int n = 0;
		for (ServerPlayer d : Mac.takimdakiler(sv)) if (d != haric && takim.equals(Takimlar.takimi(d))) n++;
		return n;
	}

	/** Lobide gösterilecek mi: gerçek oyuncular ve botlar (başka modların sahte oyuncuları değil). */
	private static boolean listede(ServerPlayer p) {
		return p instanceof Bot || !(p instanceof FakePlayer);
	}

	// --- Aç / kapat ----------------------------------------------------------------------------------------

	/**
	 * Lobiyi açar ve herkese ekranı gösterir (zaten açıksa yalnız yeniden gösterir). {@code /vadi baslat}.
	 * @return hata kodu ({@link Ceviri#kod}) ya da null
	 */
	public static String ac(MinecraftServer sv) {
		if (Mac.asama() != Mac.Asama.BEKLEME) return Ceviri.kod("sampiyonlar.mac.zaten_suruyor", Mac.asama());
		if (!VadiNoktalari.get(sv).hazir()) return Ceviri.kod("sampiyonlar.mac.us_yok");
		if (!acik) {
			acik = true;
			GORULEN.clear();
			ACILACAK.clear();
			ISTEKLER.clear();
			MESAJLAR.clear();
			GONDERICI.temizle();
		}
		int simdi = sv.getTickCount();
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer) continue;
			GORULEN.add(p.getUUID());
			ACILACAK.put(p.getUUID(), simdi);
		}
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) { // oyuncu başına: bağlantıdaki komut oyuncunun dilinde
			if (!(p instanceof FakePlayer)) p.sendSystemMessage(Component.translatable("sampiyonlar.lobi.acildi", acmaBaglantisi(p)).withStyle(ChatFormatting.GOLD));
		}
		return null;
	}

	/** Lobiyi kapatır: herkeste ekran kapanır. @param duyur sohbete "lobi kapatıldı" yazılsın mı (iptal) */
	public static void kapat(MinecraftServer sv, boolean duyur) {
		if (!acik) return;
		acik = false;
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			if (!(p instanceof FakePlayer) && ServerPlayNetworking.canSend(p, LobiPayload.TYPE)) ServerPlayNetworking.send(p, LobiPayload.KAPALI);
		}
		sifirla();
		if (duyur) sv.getPlayerList().broadcastSystemMessage(Component.translatable("sampiyonlar.lobi.kapatildi").withStyle(ChatFormatting.GRAY), false);
	}

	/** {@code /vadi lobi}: lobi açıksa ekranı yeniden açar. @return hata kodu ya da null */
	public static String goster(ServerPlayer p) {
		if (!acik) return Ceviri.kod("sampiyonlar.lobi.kapali");
		if (!ServerPlayNetworking.canSend(p, LobiPayload.TYPE)) return Ceviri.kod("sampiyonlar.secim_mesaj.istemci_yok");
		MinecraftServer sv = p.level().getServer();
		int simdi = sv.getTickCount();
		LobiPayload d = durum(sv, p, satirlar(sv), simdi);
		GONDERICI.gerekli(p, d, simdi);
		ServerPlayNetworking.send(p, d.acarak());
		return null;
	}

	/**
	 * Sohbette tıklanabilir {@code /vadi lobi}; komut alıcının dilinde yazılır (istemcinin komut ağacında yalnız kendi dilinin
	 * adı var, başka dilin adına tıklayınca istemci onay sorar: KomutDili).
	 */
	private static MutableComponent acmaBaglantisi(ServerPlayer alici) {
		String komut = "/" + com.kuzencraft.sampiyonlar.KomutDili.yol(com.kuzencraft.sampiyonlar.KomutDili.dil(alici), "vadi lobi");
		return Component.translatable("sampiyonlar.lobi.ac_komut").withStyle(st -> st.withColor(ChatFormatting.AQUA).withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand(komut))
				.withHoverEvent(new HoverEvent.ShowText(Component.translatable("sampiyonlar.lobi.ac_ipucu"))));
	}

	private static void sifirla() {
		acik = false;
		GORULEN.clear();
		ACILACAK.clear();
		ISTEKLER.clear();
		MESAJLAR.clear();
		SON_ISTEK.clear();
		GONDERICI.temizle();
	}

	private static void cikti(ServerPlayer p) {
		UUID u = p.getUUID();
		GORULEN.remove(u);
		ACILACAK.remove(u);
		MESAJLAR.remove(u);
		SON_ISTEK.remove(u);
		GONDERICI.unut(p);
		ISTEKLER.values().removeIf(i -> i.kaynak.equals(u) || i.hedef.equals(u));
	}

	// --- Tick ----------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer sv) {
		if (!acik) return;
		if (Mac.asama() != Mac.Asama.BEKLEME) {
			kapat(sv, false); // maç başladı (lobiden, /vadi baslat hemen ya da doğrudan): kadroya seçim ekranı zaten açılıyor
			return;
		}
		int simdi = sv.getTickCount();
		MESAJLAR.values().removeIf(m -> simdi >= m.bitis);
		// Süresi dolan ya da geçersizleşen (biri çıktı, takımı başka yoldan değişti) istekler düşer
		for (Istek i : new ArrayList<>(ISTEKLER.values())) {
			ServerPlayer k = sv.getPlayerList().getPlayer(i.kaynak), h = sv.getPlayerList().getPlayer(i.hedef);
			boolean gecersiz = k == null || h == null || !Objects.equals(takimi(k), i.kaynakTakim) || !Objects.equals(takimi(h), i.hedefTakim);
			if (!gecersiz && simdi < i.bitis) continue;
			ISTEKLER.remove(i.hedef);
			if (k != null) mesaj(k, Ceviri.kod(gecersiz ? "sampiyonlar.lobi.istek_gecersiz" : "sampiyonlar.lobi.istek_zaman_asimi"), true);
		}
		List<LobiPayload.Satir> satirlar = satirlar(sv);
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer || !ServerPlayNetworking.canSend(p, LobiPayload.TYPE)) continue;
			UUID u = p.getUUID();
			if (GORULEN.add(u)) {
				// Lobi açıkken sunucuya giren: ekran (yükleme ekranı kapandıktan sonra) gelir, sohbete de yeniden açma satırı
				ACILACAK.put(u, simdi + GIRIS_GECIKMESI);
				p.sendSystemMessage(Component.translatable("sampiyonlar.lobi.acik_bilgi", acmaBaglantisi(p)).withStyle(ChatFormatting.GOLD));
			}
			LobiPayload d = durum(sv, p, satirlar, simdi);
			Integer ac = ACILACAK.get(u);
			if (ac != null && simdi >= ac) {
				ACILACAK.remove(u);
				GONDERICI.gerekli(p, d, simdi);
				ServerPlayNetworking.send(p, d.acarak());
			} else if (GONDERICI.gerekli(p, d, simdi)) {
				ServerPlayNetworking.send(p, d);
			}
		}
	}

	private static List<LobiPayload.Satir> satirlar(MinecraftServer sv) {
		List<LobiPayload.Satir> l = new ArrayList<>();
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			if (!listede(p)) continue;
			String t = takimi(p);
			int bolum = Takimlar.MAVI.equals(t) ? LobiPayload.MAVI : Takimlar.KIRMIZI.equals(t) ? LobiPayload.KIRMIZI : LobiPayload.IZLEYICI;
			l.add(new LobiPayload.Satir(p.getScoreboardName(), bolum, p instanceof Bot, t == null ? "" : Roller.rol(p)));
		}
		return l;
	}

	private static LobiPayload durum(MinecraftServer sv, ServerPlayer p, List<LobiPayload.Satir> satirlar, int simdi) {
		UUID u = p.getUUID();
		Istek gelen = ISTEKLER.get(u), giden = null;
		for (Istek i : ISTEKLER.values()) if (i.kaynak.equals(u)) giden = i;
		Mesaj m = MESAJLAR.get(u);
		return new LobiPayload(true, false, yetkili(p), satirlar,
				gelen == null ? "" : ad(sv, gelen.kaynak), gelen == null ? 0 : kalanSn(gelen, simdi),
				giden == null ? "" : ad(sv, giden.hedef), giden == null ? 0 : kalanSn(giden, simdi),
				m == null ? "" : m.kod, m != null && m.hata, HaritaTanimi.hazir().kimlik(), List.copyOf(HaritaTanimi.kimlikler()), MacModu.secili().kimlik);
	}

	private static int kalanSn(Istek i, int simdi) {
		return Math.max(0, (i.bitis - simdi + 19) / 20);
	}

	private static String ad(MinecraftServer sv, UUID u) {
		ServerPlayer p = sv.getPlayerList().getPlayer(u);
		return p == null ? "" : p.getScoreboardName();
	}

	private static void mesaj(ServerPlayer p, String kod, boolean hata) {
		MESAJLAR.put(p.getUUID(), new Mesaj(kod, hata, p.level().getServer().getTickCount() + MESAJ_SURESI));
	}

	// --- İşlemler ------------------------------------------------------------------------------------------

	/** İstemciden gelen lobi işlemi: denetlenir, sonucu oyuncunun ekranına mesaj olarak gider. */
	public static void islem(ServerPlayer p, LobiIslemPayload x) {
		String hata;
		if (!acik) hata = Ceviri.kod("sampiyonlar.lobi.kapali");
		else if (Mac.takimKontrol() != null) hata = Mac.takimKontrol();
		else hata = switch (x.islem()) {
			case LobiIslemPayload.KATIL -> katil(p, takimAdi(x.hedef()));
			case LobiIslemPayload.IZLEYICI_OL -> ayril(p);
			case LobiIslemPayload.DEGIS_ISTE -> degisIste(p, x.hedef());
			case LobiIslemPayload.DEGIS_KABUL -> degisKabul(p);
			case LobiIslemPayload.DEGIS_RET -> degisRet(p);
			case LobiIslemPayload.ROL -> rolSec(p, x.hedef());
			default -> yetkili(p) ? yonetici(p, x) : Ceviri.kod("sampiyonlar.lobi.yetki_yok");
		};
		if (hata != null && acik) mesaj(p, hata, true);
	}

	private static String takimAdi(String s) {
		return Takimlar.MAVI.equals(s) ? Takimlar.MAVI : Takimlar.KIRMIZI.equals(s) ? Takimlar.KIRMIZI : null;
	}

	private static BotZeka.Zorluk zorluk(int i) {
		BotZeka.Zorluk[] z = BotZeka.Zorluk.values();
		return i >= 0 && i < z.length ? z[i] : BotZeka.Zorluk.ORTA;
	}

	private static String yonetici(ServerPlayer p, LobiIslemPayload x) {
		MinecraftServer sv = p.level().getServer();
		switch (x.islem()) {
			case LobiIslemPayload.BOT_EKLE -> {
				String takim = takimAdi(x.hedef());
				return takim == null ? Ceviri.kod("sampiyonlar.lobi.gecersiz") : Botlar.ekle(sv, takim, null, zorluk(x.sayi()));
			}
			case LobiIslemPayload.BOT_CIKAR -> {
				if (!(sv.getPlayerList().getPlayerByName(x.hedef()) instanceof Bot b)) return Ceviri.kod("sampiyonlar.lobi.bot_degil", x.hedef());
				Botlar.kaldir(sv, b);
				return null;
			}
			case LobiIslemPayload.BOT_DOLDUR -> {
				List<String> hatalar = new ArrayList<>();
				int n = Botlar.doldur(sv, zorluk(x.sayi()), hatalar);
				if (!hatalar.isEmpty()) return hatalar.getFirst();
				mesaj(p, Ceviri.kod("sampiyonlar.bot.dolduruldu", n), false);
				return null;
			}
			case LobiIslemPayload.TASI -> {
				return tasi(sv, x.hedef(), x.sayi());
			}
			case LobiIslemPayload.BASLAT -> {
				// Lobide İzleyiciler bölümünde kalan gerçek oyuncular: oyun başlayınca komut yazmadan izlemeye alınır (Izleyiciler)
				List<UUID> izleyecek = new ArrayList<>();
				for (ServerPlayer d : sv.getPlayerList().getPlayers()) {
					if (!(d instanceof FakePlayer) && takimi(d) == null && GORULEN.contains(d.getUUID())) izleyecek.add(d.getUUID());
				}
				String hata = Mac.baslat(sv);
				if (hata == null) {
					Izleyiciler.oyunBaslayincaIzlet(izleyecek);
					kapat(sv, false);
				}
				return hata;
			}
			case LobiIslemPayload.IPTAL -> {
				kapat(sv, true);
				return null;
			}
			case LobiIslemPayload.HARITA -> { // Ar-Ge 26 aşama 4d: lobide harita seçimi (/vadi harita ile aynı kural)
				return HaritaSecimi.sec(sv, x.hedef());
			}
			case LobiIslemPayload.MOD -> { // lobide mod seçimi (/vadi mod ile aynı kural)
				return MacModu.sec(x.hedef());
			}
			default -> {
				return Ceviri.kod("sampiyonlar.lobi.gecersiz");
			}
		}
	}

	/**
	 * Oyuncuyu takıma koyar (takım başına {@link Botlar#TAKIM_BOYU}, botlar dahil, kendisi hariç). {@code /vadi katil} de
	 * bunu kullanır. @param takim null = az kişili takım. @return hata kodu ya da null
	 */
	public static String katil(ServerPlayer p, String takim) {
		String hata = Mac.takimKontrol();
		if (hata != null) return hata;
		MinecraftServer sv = p.level().getServer();
		// Lobi sayımı: maç yok (takimKontrol), kadro değil takım
		int mavi = sayi(sv, Takimlar.MAVI, p), kirmizi = sayi(sv, Takimlar.KIRMIZI, p);
		if (takim == null) takim = mavi <= kirmizi ? Takimlar.MAVI : Takimlar.KIRMIZI;
		if (takim.equals(Takimlar.takimi(p))) return null;
		if ((Takimlar.MAVI.equals(takim) ? mavi : kirmizi) >= Botlar.TAKIM_BOYU) {
			return Ceviri.kod("sampiyonlar.vadi.takim_dolu", Ceviri.ref("sampiyonlar.takim." + takim), Botlar.TAKIM_BOYU);
		}
		Takimlar.katil(p, takim);
		if (p instanceof Bot) Mac.usseIsinla(p);
		else rolUydur(sv, p);
		katildiDuyur(sv, p, takim);
		return null;
	}

	/**
	 * Lobide rol (koridor) seçimi: oyuncu takımda olmalı; rolü takımdaki başka bir insan tutuyorsa olmaz (botlar yer açar).
	 * Rol kuralları (Orman → Çarpma) {@link Roller#sec}'te. @return hata kodu ya da null
	 */
	public static String rolSec(ServerPlayer p, String rol) {
		String takim = takimi(p);
		if (takim == null) return Ceviri.kod("sampiyonlar.lobi.rol_takimsiz");
		if (Roller.bul(rol) == null) return Ceviri.kod("sampiyonlar.rol.bilinmeyen");
		if (!Botlar.rolGecerli(rol)) return Ceviri.kod("sampiyonlar.rol.aram_orman"); // ARAM: orman yok (Ar-Ge 26)
		MinecraftServer sv = p.level().getServer();
		ServerPlayer tutan = rolTutan(sv, takim, rol, p);
		if (tutan != null) return Ceviri.kod("sampiyonlar.lobi.rol_alinmis", Ceviri.ref("sampiyonlar.rol." + rol), tutan.getScoreboardName());
		String hata = Roller.sec(p, rol);
		if (hata != null) return hata;
		Botlar.rolleriDagit(sv, takim);
		return null;
	}

	/** Takımda bu rolü tutan insan ({@code haric} dışında; bot sayılmaz: yer açar), yoksa null. */
	private static ServerPlayer rolTutan(MinecraftServer sv, String takim, String rol, ServerPlayer haric) {
		for (ServerPlayer d : Botlar.takimdakiler(sv, takim)) {
			if (d != haric && !(d instanceof Bot) && rol.equals(Roller.rol(d))) return d;
		}
		return null;
	}

	/** Takıma katılan insanın rolü yoksa ya da takımdaki başka bir insandaysa ilk boş rolü alır; botlar yer açar. */
	private static void rolUydur(MinecraftServer sv, ServerPlayer p) {
		String takim = takimi(p);
		if (takim == null) return;
		String rol = Roller.rol(p);
		if (rol.isEmpty() || Roller.bul(rol) == null || !Botlar.rolGecerli(rol) || rolTutan(sv, takim, rol, p) != null) {
			for (String r : Botlar.rolSirasi()) {
				if (rolTutan(sv, takim, r, p) == null) {
					Roller.sec(p, r);
					break;
				}
			}
		}
		Botlar.rolleriDagit(sv, takim);
	}

	private static void katildiDuyur(MinecraftServer sv, ServerPlayer p, String takim) {
		boolean mavi = Takimlar.MAVI.equals(takim);
		sv.getPlayerList().broadcastSystemMessage(Component.translatable(mavi ? "sampiyonlar.vadi.mavi_katildi" : "sampiyonlar.vadi.kirmizi_katildi",
				p.getScoreboardName()).withStyle(mavi ? ChatFormatting.BLUE : ChatFormatting.RED), false);
	}

	/** Takımdan çıkar (izleyici olur). {@code /vadi ayril} de bunu kullanır. @return hata kodu ya da null */
	public static String ayril(ServerPlayer p) {
		String hata = Mac.takimKontrol();
		if (hata != null) return hata;
		Takimlar.katil(p, null);
		return null;
	}

	/** Yönetici: oyuncuyu başka bölüme taşır (bot izleyiciye taşınırsa oyundan çıkar). */
	private static String tasi(MinecraftServer sv, String ad, int bolum) {
		ServerPlayer h = sv.getPlayerList().getPlayerByName(ad);
		if (h == null || !listede(h)) return Ceviri.kod("sampiyonlar.lobi.oyuncu_yok", ad);
		String yeni = bolum == LobiPayload.MAVI ? Takimlar.MAVI : bolum == LobiPayload.KIRMIZI ? Takimlar.KIRMIZI : null;
		if (yeni != null) return katil(h, yeni);
		if (h instanceof Bot b) Botlar.kaldir(sv, b);
		else Takimlar.katil(h, null);
		return null;
	}

	/** Karşı takımdaki biriyle yer değiştirme isteği (izleyici de takımdaki biriyle ister); bot hemen kabul eder. */
	private static String degisIste(ServerPlayer p, String ad) {
		MinecraftServer sv = p.level().getServer();
		ServerPlayer h = sv.getPlayerList().getPlayerByName(ad);
		if (h == null || !listede(h)) return Ceviri.kod("sampiyonlar.lobi.oyuncu_yok", ad);
		String benim = takimi(p), onun = takimi(h);
		if (onun == null) return Ceviri.kod("sampiyonlar.lobi.degis_takimsiz", ad);
		if (onun.equals(benim)) return Ceviri.kod("sampiyonlar.lobi.degis_ayni", ad);
		UUID u = p.getUUID();
		int simdi = sv.getTickCount();
		Istek var = ISTEKLER.get(h.getUUID());
		if (var != null && var.kaynak.equals(u)) return null; // aynı istek zaten bekliyor: yineleme sohbete yazılmaz
		// İstek seli olmasın: oyuncu başına İSTEK_ARALIGI tick'te bir istek (hedefin sohbeti dolmasın)
		Integer son = SON_ISTEK.get(u);
		if (son != null && simdi - son < ISTEK_ARALIGI && simdi >= son) return Ceviri.kod("sampiyonlar.lobi.degis_bekle");
		SON_ISTEK.put(u, simdi);
		ISTEKLER.values().removeIf(i -> i.kaynak.equals(u)); // bir giden istek: yenisi eskisinin yerine
		if (h instanceof Bot) {
			degistir(sv, p, h);
			return null;
		}
		if (var != null) return Ceviri.kod("sampiyonlar.lobi.degis_mesgul", ad);
		int sure = (int) Math.round(LolVeri.mac("mcLobiIstekSuresi") * 20);
		ISTEKLER.put(h.getUUID(), new Istek(u, h.getUUID(), benim, onun, simdi + sure));
		mesaj(p, Ceviri.kod("sampiyonlar.lobi.istek_gonderildi", ad), false);
		// Ekranı kapalıysa da görsün: sohbete tıklanabilir satır
		h.sendSystemMessage(Component.translatable("sampiyonlar.lobi.istek_geldi_sohbet", p.getScoreboardName(), acmaBaglantisi(h)).withStyle(ChatFormatting.YELLOW));
		return null;
	}

	private static String degisKabul(ServerPlayer p) {
		MinecraftServer sv = p.level().getServer();
		Istek i = ISTEKLER.remove(p.getUUID());
		if (i == null) return Ceviri.kod("sampiyonlar.lobi.istek_yok");
		ServerPlayer k = sv.getPlayerList().getPlayer(i.kaynak);
		if (k == null || !Objects.equals(takimi(k), i.kaynakTakim) || !Objects.equals(takimi(p), i.hedefTakim)) {
			return Ceviri.kod("sampiyonlar.lobi.istek_gecersiz");
		}
		degistir(sv, k, p);
		return null;
	}

	private static String degisRet(ServerPlayer p) {
		Istek i = ISTEKLER.remove(p.getUUID());
		if (i == null) return null;
		ServerPlayer k = p.level().getServer().getPlayerList().getPlayer(i.kaynak);
		if (k != null) mesaj(k, Ceviri.kod("sampiyonlar.lobi.istek_reddedildi", p.getScoreboardName()), true);
		return null;
	}

	/**
	 * {@code a} ile {@code b} yer değiştirir (sayı değişmez, 5 sınırı bozulmaz). {@code a} izleyiciyse {@code b} izleyici olur;
	 * {@code b} bot ise oyundan çıkar (bot izlemez), {@code a} onun yerine geçer.
	 */
	private static void degistir(MinecraftServer sv, ServerPlayer a, ServerPlayer b) {
		String at = takimi(a), bt = takimi(b);
		if (at == null && b instanceof Bot bot) Botlar.kaldir(sv, bot);
		else {
			Takimlar.katil(b, at);
			if (b instanceof Bot) Mac.usseIsinla(b);
		}
		Takimlar.katil(a, bt);
		if (a instanceof Bot) Mac.usseIsinla(a);
		// Yeni takımda rol çakışmasın (insan: ilk boş rol; botlar yer açar)
		if (!(a instanceof Bot)) rolUydur(sv, a);
		if (!(b instanceof Bot) && takimi(b) != null) rolUydur(sv, b);
		ISTEKLER.values().removeIf(i -> i.kaynak.equals(a.getUUID()) || i.hedef.equals(a.getUUID()) || i.kaynak.equals(b.getUUID()) || i.hedef.equals(b.getUUID()));
		sv.getPlayerList().broadcastSystemMessage(Component.translatable("sampiyonlar.lobi.yer_degisti", a.getScoreboardName(), b.getScoreboardName())
				.withStyle(ChatFormatting.YELLOW), false);
	}

	static { MacDurumu.kaydet("Lobi", Lobi::sifirla); } // sıfırlama defteri: maç başı/sonu, sunucu duruşu
}
