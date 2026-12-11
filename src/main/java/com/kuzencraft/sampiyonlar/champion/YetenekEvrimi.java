package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.EvrimDurumPayload;
import com.kuzencraft.sampiyonlar.network.EvrimSecPayload;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * <b>Yetenek evrimi</b> (Parti 20; LoL "evolve / augment"): bir yeteneğin maç boyu kalıcı güçlenmesi. Şampiyon sınıfı
 * {@link Evrilen}'i uygular, kural ona göre değişir:
 * <ul>
 *   <li>{@link Tur#SECIM}: şampiyon puan kazanır ({@link Evrilen#evrimPuani}: Boşluk Avcısı'nda ultinin her derecesi = 6/11/16.
 *       seviye; Demir Mucit'te biriken parça / {@link Evrilen#parcaBedeli}), oyuncu yuvayı istemcideki evrim ekranından seçer
 *       ({@link EvrimSecPayload}, sunucu {@link #sec} ile denetler; bot doğrudan {@link #sec} çağırır).</li>
 *   <li>{@link Tur#ESIK}: eşik tutunca kendiliğinden evrilir ({@link Evrilen#esikte}: Boşluk Gezgini'nde bonus stat).</li>
 * </ul>
 * Evrim json'daki {@code "evrimSuresi"} (sn) kadar sürer (LoL: 2 sn "evrilme"; süreyi sersem / susturulmuşken başlatamaz),
 * bitince yuvanın <b>durum bayrağı</b> açılır: şampiyon kodu {@link #evrildi(PlayerState, int)} ile sorar, görünüş değişiyorsa
 * {@link Evrilen#evrildi} içinde {@code ModelBayraklari.ayarla}. Durum {@link PlayerState} nesnesine bağlıdır: şampiyon değişince,
 * maç başında / sonunda (yeni durum) kendiliğinden sıfırlanır. İstemciye {@link EvrimDurumPayload} yalnız değişince gider
 * (HUD işareti {@code client/EvrimHud}, seçim ekranı {@code client/EvrimSecimEkrani}).
 */
public final class YetenekEvrimi {
	private YetenekEvrimi() {}

	public enum Tur {
		/** Puan harcanarak seçilir. */
		SECIM,
		/** Eşik tutunca kendiliğinden. */
		ESIK
	}

	/** Evrilen şampiyonun kuralı (şampiyon sınıfı uygular; motor şampiyona bağlanmaz). */
	public interface Evrilen {
		Tur evrimTuru();

		/** Evrilebilen yuvaların bit alanı (varsayılan dördü). */
		default int evrimYuvalari() {
			return 0b1111;
		}

		/** {@link Tur#SECIM}: bugüne dek kazanılan toplam puan (harcananlar dahil). Varsayılan: parça / bedel. */
		default int evrimPuani(ServerPlayer p, PlayerState s) {
			int bedel = parcaBedeli();
			return bedel > 0 ? parca(s) / bedel : 0;
		}

		/** Parçalı puanda bir evrimin parça bedeli (0 = parça yok). */
		default int parcaBedeli() {
			return 0;
		}

		/** Bu sırada bu yuva seçilebilir mi? (ör. Demir Mucit: ulti ancak üç temel yetenekten sonra) */
		default boolean evrilebilir(PlayerState s, int evrilen, int slot) {
			return true;
		}

		/** {@link Tur#ESIK}: bu yuvanın eşiği tuttu mu? */
		default boolean esikte(ServerPlayer p, PlayerState s, int slot) {
			return false;
		}

		/** {@link Tur#ESIK}: eşiğe ilerleme yüzdesi (0-100; HUD / ekran). */
		default int esikIlerleme(ServerPlayer p, PlayerState s, int slot) {
			return -1;
		}

		/** Evrim bitti (görünüş bayrağı, bekleme iadesi vb.). */
		default void evrildi(ServerPlayer p, PlayerState s, int slot) {}
	}

	/** Oyuncu durumu başına evrim kaydı. */
	public static final class Durum {
		int evrilen;
		int bekleyen = -1;
		long bitis;
		int toplamSure;
		int parca;
	}

	private static final Map<PlayerState, Durum> DURUMLAR = new WeakHashMap<>();
	private static final DegisinceGonder GONDER = new DegisinceGonder();
	/** Boş olmayan evrim durumu gönderilmiş oyuncular (şampiyon değişince bir kez BOS gider). */
	private static final Set<UUID> GONDERILDI = new HashSet<>();
	/** Testler: tamamlanan evrim sayısı. */
	public static int tamamlanan;

	/**
	 * İstemcide yerel oyuncunun son evrim durumu (istemci {@code EvrimHud} yazar): {@link Champion#nisan} göstergesi evrilmiş
	 * menzili gösterebilsin diye ({@link #gostergeEvrildi}). Sunucu kuralı bunu okumaz.
	 */
	public static volatile String istemciSampiyon = "";
	public static volatile int istemciEvrilen;

	/** Gösterge için: yerel oyuncunun bu şampiyonu ve yuvası evrildi mi (yalnız görüntü; kural {@link #evrildi(PlayerState, int)}). */
	public static boolean gostergeEvrildi(String id, int slot) {
		return id.equals(istemciSampiyon) && (istemciEvrilen & (1 << slot)) != 0;
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(EvrimDurumPayload.TYPE, EvrimDurumPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(EvrimSecPayload.TYPE, EvrimSecPayload.CODEC);
		PaketSiniri.al(EvrimSecPayload.TYPE, (payload, p) -> {
			String hata = sec(p, payload.slot());
			if (hata != null) p.sendOverlayMessage(Ceviri.coz(hata).withStyle(ChatFormatting.RED));
		});
		ServerTickEvents.END_SERVER_TICK.register(YetenekEvrimi::tick);
	}

	// --- Sorgular -----------------------------------------------------------------------------------------------------------

	private static Durum durum(PlayerState s) {
		return DURUMLAR.computeIfAbsent(s, k -> new Durum());
	}

	/** Yuvanın durum bayrağı: evrildi mi? (şampiyon kodunun tek sorusu) */
	public static boolean evrildi(PlayerState s, int slot) {
		if (s == null) return false;
		Durum d = DURUMLAR.get(s);
		return d != null && (d.evrilen & (1 << slot)) != 0;
	}

	/** Evrilmiş yuvaların bit alanı. */
	public static int evrilenler(PlayerState s) {
		Durum d = s == null ? null : DURUMLAR.get(s);
		return d == null ? 0 : d.evrilen;
	}

	/** Süren evrimin yuvası (-1 yok). */
	public static int bekleyen(PlayerState s) {
		Durum d = s == null ? null : DURUMLAR.get(s);
		return d == null ? -1 : d.bekleyen;
	}

	/** Biriken parça (Demir Mucit). */
	public static int parca(PlayerState s) {
		Durum d = s == null ? null : DURUMLAR.get(s);
		return d == null ? 0 : d.parca;
	}

	public static void parcaEkle(PlayerState s, int miktar) {
		if (s != null && miktar > 0) durum(s).parca += miktar;
	}

	/** Harcanmamış evrim puanı ({@link Tur#SECIM}; süren evrim harcanmış sayılır). */
	public static int puan(ServerPlayer p, PlayerState s) {
		if (s == null || !(s.sampiyon instanceof Evrilen e) || e.evrimTuru() != Tur.SECIM) return 0;
		if (KitOdunc.misafirMi(s)) return 0; // ödünç kit kaynağının evrimleriyle kalır, yenisi seçilmez
		Durum d = DURUMLAR.get(s);
		int harcanan = d == null ? 0 : Integer.bitCount(d.evrilen) + (d.bekleyen >= 0 ? 1 : 0);
		return Math.max(0, e.evrimPuani(p, s) - harcanan);
	}

	/** Şu an seçilebilen yuvaların bit alanı (puan var, yuva evrilmemiş, sıra uygun, süren evrim yok). */
	public static int secilebilirler(ServerPlayer p, PlayerState s) {
		if (s == null || !(s.sampiyon instanceof Evrilen e) || e.evrimTuru() != Tur.SECIM || puan(p, s) <= 0) return 0;
		Durum d = DURUMLAR.get(s);
		int evrilen = d == null ? 0 : d.evrilen;
		if (d != null && d.bekleyen >= 0) return 0;
		int m = 0;
		for (int i = 0; i < 4; i++) {
			if ((e.evrimYuvalari() & (1 << i)) == 0 || (evrilen & (1 << i)) != 0) continue;
			if (e.evrilebilir(s, evrilen, i)) m |= 1 << i;
		}
		return m;
	}

	/** Evrim başlatamaz mı (LoL: evrilme sersem / susturma / büyülenme altında başlamaz)? */
	public static boolean engelli(ServerPlayer p) {
		return KitleKontrol.sersemMi(p) || KitleKontrol.susturulduMu(p);
	}

	// --- Seçim --------------------------------------------------------------------------------------------------------------

	/**
	 * Oyuncu (ya da bot) bu yuvayı evrimleştirmek istiyor; null = başladı, değilse çevrilebilir hata kodu
	 * ({@link Ceviri#kod}).
	 */
	public static String sec(ServerPlayer p, int slot) {
		PlayerState s = AbilityManager.durum(p);
		if (s == null || !(s.sampiyon instanceof Evrilen e)) return Ceviri.kod("sampiyonlar.evrim.hata.yok");
		if (e.evrimTuru() != Tur.SECIM) return Ceviri.kod("sampiyonlar.evrim.hata.kendiliginden");
		if (slot < 0 || slot > 3 || (e.evrimYuvalari() & (1 << slot)) == 0) return Ceviri.kod("sampiyonlar.evrim.hata.yuva");
		Durum d = durum(s);
		if ((d.evrilen & (1 << slot)) != 0) return Ceviri.kod("sampiyonlar.evrim.hata.zaten");
		if (d.bekleyen >= 0) return Ceviri.kod("sampiyonlar.evrim.hata.suruyor");
		if (puan(p, s) <= 0) return Ceviri.kod("sampiyonlar.evrim.hata.puan");
		if (!e.evrilebilir(s, d.evrilen, slot)) return Ceviri.kod("sampiyonlar.evrim.hata.sira");
		if (engelli(p)) return Ceviri.kod("sampiyonlar.evrim.hata.kk");
		baslat(p, s, d, slot);
		return null;
	}

	private static void baslat(ServerPlayer p, PlayerState s, Durum d, int slot) {
		int sure = s.statlar == null || !s.statlar.veri.var("evrimSuresi") ? 0 : (int) Math.round(s.statlar.veri.sayi("evrimSuresi") * 20);
		d.bekleyen = slot;
		d.toplamSure = sure;
		d.bitis = p.level().getGameTime() + sure;
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.6F);
		if (sure <= 0) bitir(p, s, d);
	}

	private static void bitir(ServerPlayer p, PlayerState s, Durum d) {
		int slot = d.bekleyen;
		d.bekleyen = -1;
		if (slot < 0) return;
		d.evrilen |= 1 << slot;
		tamamlanan++;
		if (s.sampiyon instanceof Evrilen e) HataKalkani.oyuncu(p, s.sampiyon.id() + ".evrildi", () -> e.evrildi(p, s, slot));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.3F);
		p.sendOverlayMessage(Component.translatable("sampiyonlar.evrim.tamam", evrimAdi(s.sampiyon.id(), slot)).withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	/** Evrim adı (anahtar {@code sampiyonlar.evrim.<id>.<yuva>}; şampiyonun dil parçasında). */
	public static MutableComponent evrimAdi(String id, int slot) {
		return Component.translatable("sampiyonlar.evrim." + id + "." + slot);
	}

	/**
	 * Evrilmiş yuvaları sessizce (ses / mesaj yok) bu duruma işler: ödünç kit ({@link KitOdunc}) kaynağının evrimleriyle
	 * başlar. Şampiyonun {@code evrildi} kancası çalışır (görünüş bayrağı, stat).
	 */
	static void kopyala(ServerPlayer p, PlayerState s, int evrilen) {
		if (!(s.sampiyon instanceof Evrilen e)) return;
		Durum d = durum(s);
		for (int i = 0; i < 4; i++) {
			if ((evrilen & (1 << i)) == 0 || (d.evrilen & (1 << i)) != 0) continue;
			d.evrilen |= 1 << i;
			int slot = i;
			HataKalkani.calistir(s.sampiyon.id() + ".evrildi (ödünç)", () -> e.evrildi(p, s, slot));
		}
	}

	/** Testler: yuvayı beklemeden evrimleştir (kural denetimi yok). */
	public static void zorla(ServerPlayer p, PlayerState s, int slot) {
		Durum d = durum(s);
		if ((d.evrilen & (1 << slot)) != 0) return;
		d.bekleyen = slot;
		bitir(p, s, d);
	}

	/** Testler: süren evrimi hemen bitir. */
	public static void hemenBitir(ServerPlayer p, PlayerState s) {
		Durum d = s == null ? null : DURUMLAR.get(s);
		if (d != null && d.bekleyen >= 0) bitir(p, s, d);
	}

	// --- Tick ---------------------------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int simdi = server.getTickCount();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			HataKalkani.oyuncu(p, "yetenek evrimi", () -> oyuncuTick(p, simdi));
		}
	}

	private static void oyuncuTick(ServerPlayer p, int simdi) {
		PlayerState s = AbilityManager.durum(p);
		if (s == null || !(s.sampiyon instanceof Evrilen e)) {
			if (GONDERILDI.remove(p.getUUID())) gonder(p, EvrimDurumPayload.BOS, simdi);
			return;
		}
		Durum d = durum(s);
		long zaman = p.level().getGameTime();
		if (d.bekleyen >= 0 && zaman >= d.bitis) bitir(p, s, d);
		if (e.evrimTuru() == Tur.ESIK && d.bekleyen < 0 && zaman % 5 == 0 && !engelli(p) && !KitOdunc.misafirMi(s)) {
			for (int i = 0; i < 4; i++) {
				if ((e.evrimYuvalari() & (1 << i)) == 0 || (d.evrilen & (1 << i)) != 0) continue;
				if (e.esikte(p, s, i)) {
					baslat(p, s, d, i);
					break;
				}
			}
		}
		List<Integer> ilerleme = new ArrayList<>(4);
		for (int i = 0; i < 4; i++) {
			ilerleme.add(e.evrimTuru() == Tur.ESIK && (e.evrimYuvalari() & (1 << i)) != 0 ? Math.max(0, Math.min(100, e.esikIlerleme(p, s, i))) : -1);
		}
		int kalan = d.bekleyen >= 0 ? (int) Math.max(0, d.bitis - zaman) : 0;
		EvrimDurumPayload pl = new EvrimDurumPayload(s.sampiyon.id(), e.evrimTuru().ordinal(), d.evrilen, secilebilirler(p, s), puan(p, s),
				d.bekleyen, kalan, d.toplamSure, e.parcaBedeli() > 0 ? d.parca : -1, e.parcaBedeli(), ilerleme);
		GONDERILDI.add(p.getUUID());
		gonder(p, pl, simdi);
	}

	private static void gonder(ServerPlayer p, EvrimDurumPayload pl, int simdi) {
		if (!ServerPlayNetworking.canSend(p, EvrimDurumPayload.TYPE)) return;
		// Süren evrimin kalanı her tick değişir: kalan hariç karşılaştır (istemci kalanı kendi sayar)
		EvrimDurumPayload kiyas = new EvrimDurumPayload(pl.sampiyon(), pl.tur(), pl.evrilen(), pl.secilebilir(), pl.puan(), pl.bekleyen(), 0,
				pl.toplam(), pl.parca(), pl.parcaBedeli(), pl.ilerleme());
		if (GONDER.gerekli(p, kiyas, simdi)) ServerPlayNetworking.send(p, pl);
	}

	/** Testler / maç sınırı: bütün kayıtları sil. */
	public static void sifirla() {
		DURUMLAR.clear();
		GONDER.temizle();
		GONDERILDI.clear();
	}

	static { MacDurumu.kaydet("YetenekEvrimi", YetenekEvrimi::sifirla); MacDurumu.kanca("YetenekEvrimi.tamamlanan", () -> tamamlanan = 0); } // sıfırlama defteri
}
